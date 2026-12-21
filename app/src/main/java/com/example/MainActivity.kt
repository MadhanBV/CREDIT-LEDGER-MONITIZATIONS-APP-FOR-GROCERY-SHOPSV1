package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.signOutUser
import com.example.data.ENTRY_TYPE_CREDIT
import com.example.data.ENTRY_TYPE_PAYMENT
import com.example.data.ShopKhataRepository
import com.example.ui.ShopKhataViewModel
import com.example.ui.screens.AddEditCustomerScreen
import com.example.ui.screens.CustomerDetailScreen
import com.example.ui.screens.HiddenCustomersScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MenuScreen
import com.example.ui.screens.MoneyEntryScreen
import com.example.ui.screens.MonthlySummaryScreen
import com.example.ui.screens.ShopSettingsScreen
import com.example.ui.theme.KhataSurface
import com.example.ui.theme.ShopKhataTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private sealed interface AppRoute {
    data object Home : AppRoute
    data class AddCustomer(val returnToMoneyMode: String? = null) : AppRoute
    data class EditCustomer(val customerId: String) : AppRoute
    data class MoneyEntry(
        val mode: String,
        val initialCustomerId: String? = null,
        val editingEntryId: String? = null,
    ) : AppRoute
    data class CustomerDetail(val customerId: String) : AppRoute
    data object Menu : AppRoute
    data object MonthlySummary : AppRoute
    data object ShopSettings : AppRoute
    data object HiddenCustomers : AppRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lightBar = SystemBarStyle.light(
            scrim = KhataSurface.toArgb(),
            darkScrim = KhataSurface.toArgb(),
        )
        enableEdgeToEdge(statusBarStyle = lightBar, navigationBarStyle = lightBar)
        setContent {
            ShopKhataTheme {
                ShopKhataRoot()
            }
        }
    }
}

@Composable
private fun ShopKhataRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedShopKhata(currentUserId = uid)
        }
    }
}

@Composable
private fun AuthenticatedShopKhata(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: ShopKhataViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = ShopKhataRepository.createConfiguredFirestore(app)
                ShopKhataViewModel(ShopKhataRepository(db), currentUserId)
            }
        }
    )

    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val confirmationMessage by vm.confirmationBanner.collectAsStateWithLifecycle()

    LaunchedEffect(vm) {
        vm.toastMessage.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }

    val backStack = remember(currentUserId) { mutableStateListOf<AppRoute>(AppRoute.Home) }
    val currentRoute = backStack.lastOrNull() ?: AppRoute.Home

    fun push(route: AppRoute) {
        backStack.add(route)
    }

    fun pop() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    when (currentRoute) {
        is AppRoute.Home -> {
            HomeScreen(
                uiState = uiState,
                confirmationMessage = confirmationMessage,
                onDismissConfirmation = vm::dismissConfirmation,
                onOpenMenu = { push(AppRoute.Menu) },
                onAddCustomer = { push(AppRoute.AddCustomer()) },
                onCustomerClick = { id -> push(AppRoute.CustomerDetail(id)) },
                onGiveCredit = { push(AppRoute.MoneyEntry(mode = ENTRY_TYPE_CREDIT)) },
                onReceivePayment = { push(AppRoute.MoneyEntry(mode = ENTRY_TYPE_PAYMENT)) },
            )
        }

        is AppRoute.AddCustomer -> {
            AddEditCustomerScreen(
                existingCustomer = null,
                onBack = ::pop,
                onSave = { name, phone, place, openingDue, limit ->
                    val res = vm.addCustomer(name, phone, place, openingDue, limit)
                    res.onSuccess { newCustomerId ->
                        val returnMode = currentRoute.returnToMoneyMode
                        if (returnMode != null) {
                            pop()
                            // Replace top money-entry route so the newly added customer is pre-selected
                            if (backStack.lastOrNull() is AppRoute.MoneyEntry) {
                                backStack[backStack.lastIndex] = AppRoute.MoneyEntry(
                                    mode = returnMode,
                                    initialCustomerId = newCustomerId,
                                )
                            } else {
                                push(AppRoute.MoneyEntry(mode = returnMode, initialCustomerId = newCustomerId))
                            }
                        } else {
                            pop()
                        }
                    }
                    res
                },
            )
        }

        is AppRoute.EditCustomer -> {
            val customer = uiState.allCustomers.firstOrNull { it.id == currentRoute.customerId }
            if (customer == null) {
                LaunchedEffect(Unit) { pop() }
            } else {
                AddEditCustomerScreen(
                    existingCustomer = customer,
                    onBack = ::pop,
                    onSave = { name, phone, place, openingDue, limit ->
                        val res = vm.updateCustomer(customer.id, name, phone, place, openingDue, limit)
                        res.onSuccess { pop() }
                        res
                    },
                )
            }
        }

        is AppRoute.MoneyEntry -> {
            val editingEntry = currentRoute.editingEntryId?.let { id ->
                uiState.allEntries.firstOrNull { it.id == id }
            }
            MoneyEntryScreen(
                mode = currentRoute.mode,
                customers = uiState.activeCustomers,
                recentItems = uiState.recentItems,
                initialCustomerId = currentRoute.initialCustomerId,
                editingEntry = editingEntry,
                onBack = ::pop,
                onAddNewCustomer = {
                    push(AppRoute.AddCustomer(returnToMoneyMode = currentRoute.mode))
                },
                onSave = { customer, amountPaise, items, method, note, dateMillis ->
                    val res = if (editingEntry != null) {
                        vm.editEntry(
                            customer = customer,
                            oldEntry = editingEntry,
                            newType = currentRoute.mode,
                            newAmountPaise = amountPaise,
                            newItems = items,
                            newMethod = method,
                            newNote = note,
                            newDateMillis = dateMillis,
                        )
                    } else {
                        vm.saveNewEntry(
                            customer = customer,
                            type = currentRoute.mode,
                            amountPaise = amountPaise,
                            items = items,
                            method = method,
                            note = note,
                            dateMillis = dateMillis,
                        )
                    }
                    res.onSuccess { pop() }
                    res
                },
            )
        }

        is AppRoute.CustomerDetail -> {
            val customer = uiState.allCustomers.firstOrNull { it.id == currentRoute.customerId }
            if (customer == null) {
                LaunchedEffect(Unit) { pop() }
            } else {
                val entries = remember(uiState.allEntries, customer.id) {
                    vm.entriesForCustomer(customer.id)
                }
                CustomerDetailScreen(
                    customer = customer,
                    entries = entries,
                    pendingEntryIds = uiState.pendingEntryIds,
                    shopName = uiState.shopName,
                    upiId = uiState.upiId,
                    confirmationMessage = confirmationMessage,
                    onDismissConfirmation = vm::dismissConfirmation,
                    onBack = ::pop,
                    onGiveCredit = {
                        push(AppRoute.MoneyEntry(mode = ENTRY_TYPE_CREDIT, initialCustomerId = customer.id))
                    },
                    onReceivePayment = {
                        push(AppRoute.MoneyEntry(mode = ENTRY_TYPE_PAYMENT, initialCustomerId = customer.id))
                    },
                    onEditCustomer = { push(AppRoute.EditCustomer(customer.id)) },
                    onEditEntry = { entry ->
                        push(
                            AppRoute.MoneyEntry(
                                mode = entry.type,
                                initialCustomerId = customer.id,
                                editingEntryId = entry.id,
                            )
                        )
                    },
                    onCancelEntry = { entry ->
                        vm.cancelEntry(customer, entry)
                    },
                    onHideCustomer = {
                        val res = vm.setCustomerArchived(customer, true)
                        if (res.isSuccess) pop()
                    },
                    onShowMessage = vm::showMessage,
                )
            }
        }

        is AppRoute.Menu -> {
            MenuScreen(
                shopName = uiState.shopName,
                hiddenCount = uiState.hiddenCustomers.size,
                onBack = ::pop,
                onOpenMonthlySummary = { push(AppRoute.MonthlySummary) },
                onOpenShopSettings = { push(AppRoute.ShopSettings) },
                onOpenHiddenCustomers = { push(AppRoute.HiddenCustomers) },
                onBuildCsv = vm::buildCsvBackup,
                onShowMessage = vm::showMessage,
                onSignOut = {
                    signOutUser(credentialManager = credentialManager, scope = scope)
                },
            )
        }

        is AppRoute.MonthlySummary -> {
            MonthlySummaryScreen(
                summaries = uiState.monthlySummaries,
                onBack = ::pop,
            )
        }

        is AppRoute.ShopSettings -> {
            ShopSettingsScreen(
                initialShopName = uiState.shopName,
                initialUpiId = uiState.upiId,
                onBack = ::pop,
                onSave = { name, upi ->
                    val res = vm.saveShopSettings(name, upi)
                    res.onSuccess { pop() }
                    res
                },
            )
        }

        is AppRoute.HiddenCustomers -> {
            HiddenCustomersScreen(
                hiddenCustomers = uiState.hiddenCustomers,
                onBack = ::pop,
                onRestore = { customer ->
                    vm.setCustomerArchived(customer, false)
                },
            )
        }
    }
}
