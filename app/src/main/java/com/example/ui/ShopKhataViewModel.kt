package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Customer
import com.example.data.DEFAULT_SHOP_NAME
import com.example.data.ENTRY_TYPE_CREDIT
import com.example.data.ENTRY_TYPE_PAYMENT
import com.example.data.EntryItem
import com.example.data.LedgerEntry
import com.example.data.LedgerMath
import com.example.data.LedgerSnapshot
import com.example.data.MonthlySummary
import com.example.data.RecentItemSuggestion
import com.example.data.ShopKhataRepository
import com.example.data.ShopProfile
import com.example.data.TodayTotals
import com.example.util.MoneyFormat
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShopKhataUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val shopName: String = DEFAULT_SHOP_NAME,
    val upiId: String = "",
    val profileExists: Boolean = false,
    val allCustomers: List<Customer> = emptyList(),
    val activeCustomers: List<Customer> = emptyList(),
    val hiddenCustomers: List<Customer> = emptyList(),
    val allEntries: List<LedgerEntry> = emptyList(),
    val totalToCollectPaise: Long = 0L,
    val todayTotals: TodayTotals = TodayTotals(),
    val monthlySummaries: List<MonthlySummary> = emptyList(),
    val recentItems: List<RecentItemSuggestion> = emptyList(),
    val hasPendingWrites: Boolean = false,
    val pendingCustomerIds: Set<String> = emptySet(),
    val pendingEntryIds: Set<String> = emptySet(),
)

private sealed interface StreamState<out T> {
    data object Loading : StreamState<Nothing>
    data class Data<T>(val value: T) : StreamState<T>
    data class Error(val message: String) : StreamState<Nothing>
}

class ShopKhataViewModel(
    private val repository: ShopKhataRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _confirmationBanner = MutableStateFlow<String?>(null)
    val confirmationBanner: StateFlow<String?> = _confirmationBanner

    init {
        viewModelScope.launch {
            repository.syncErrors.collect { msg ->
                _toastMessage.tryEmit(msg)
            }
        }
    }

    private val profileFlow = repository.observeShopProfile(currentUserId)
        .mapToStreamState("profile")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StreamState.Loading)

    private val customersFlow = repository.observeCustomers(currentUserId)
        .mapToStreamState("customers")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StreamState.Loading)

    private val entriesFlow = repository.observeEntries(currentUserId)
        .mapToStreamState("entries")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StreamState.Loading)

    val uiState: StateFlow<ShopKhataUiState> = combine(
        profileFlow,
        customersFlow,
        entriesFlow,
    ) { profileState, customersState, entriesState ->
        val error = (profileState as? StreamState.Error)?.message
            ?: (customersState as? StreamState.Error)?.message
            ?: (entriesState as? StreamState.Error)?.message

        val profile = (profileState as? StreamState.Data)?.value
        val customersSnap = (customersState as? StreamState.Data)?.value ?: LedgerSnapshot()
        val entriesSnap = (entriesState as? StreamState.Data)?.value ?: LedgerSnapshot()

        val sortedCustomers = customersSnap.items.sortedWith(
            compareByDescending<Customer> { it.duePaise }
                .thenBy { it.name.lowercase() }
        )
        val active = sortedCustomers.filter { !it.archived }
        val hidden = sortedCustomers.filter { it.archived }

        val totalToCollect = active.sumOf { it.duePaise.coerceAtLeast(0L) }
        val now = System.currentTimeMillis()
        val today = LedgerMath.computeTodayTotals(entriesSnap.items, now)
        val monthly = LedgerMath.computeLast6MonthsSummary(entriesSnap.items, now)
        val recent = LedgerMath.recentItemSuggestions(entriesSnap.items)

        val stillLoading = (customersState is StreamState.Loading || entriesState is StreamState.Loading) &&
            error == null

        ShopKhataUiState(
            isLoading = stillLoading,
            errorMessage = error,
            shopName = profile?.shopName?.ifBlank { DEFAULT_SHOP_NAME } ?: DEFAULT_SHOP_NAME,
            upiId = profile?.upiId ?: "",
            profileExists = profile?.createdAt != null,
            allCustomers = sortedCustomers,
            activeCustomers = active,
            hiddenCustomers = hidden,
            allEntries = entriesSnap.items,
            totalToCollectPaise = totalToCollect,
            todayTotals = today,
            monthlySummaries = monthly,
            recentItems = recent,
            hasPendingWrites = customersSnap.hasPendingWrites || entriesSnap.hasPendingWrites,
            pendingCustomerIds = customersSnap.pendingIds,
            pendingEntryIds = entriesSnap.pendingIds,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = ShopKhataUiState(isLoading = true),
    )

    fun entriesForCustomer(customerId: String): List<LedgerEntry> =
        uiState.value.allEntries
            .filter { it.customerId == customerId }
            .sortedWith(
                compareByDescending<LedgerEntry> { it.effectiveTimeMillis }
                    .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .thenByDescending { it.id }
            )

    fun customerById(customerId: String): Customer? =
        uiState.value.allCustomers.firstOrNull { it.id == customerId }

    fun dismissConfirmation() {
        _confirmationBanner.value = null
    }

    fun showMessage(msg: String) {
        _toastMessage.tryEmit(msg)
    }

    fun saveShopSettings(shopName: String, upiId: String): Result<Unit> {
        val result = repository.saveShopSettings(
            shopName = shopName,
            upiId = upiId,
            profileExists = uiState.value.profileExists,
        )
        if (result.isSuccess) {
            _confirmationBanner.value = "Shop settings saved"
        }
        return result
    }

    fun addCustomer(
        name: String,
        phone: String,
        place: String,
        openingDuePaise: Long,
        creditLimitPaise: Long,
    ): Result<String> {
        val result = repository.addCustomer(name, phone, place, openingDuePaise, creditLimitPaise)
        if (result.isSuccess) {
            val dueText = MoneyFormat.formatRupees(openingDuePaise)
            _confirmationBanner.value = if (openingDuePaise > 0L) {
                "Added $name. Due $dueText"
            } else {
                "Added $name"
            }
        }
        return result
    }

    fun updateCustomer(
        customerId: String,
        name: String,
        phone: String,
        place: String,
        openingDuePaise: Long,
        creditLimitPaise: Long,
    ): Result<Unit> {
        val result = repository.updateCustomer(customerId, name, phone, place, openingDuePaise, creditLimitPaise)
        if (result.isSuccess) {
            _confirmationBanner.value = "Updated $name"
        }
        return result
    }

    fun setCustomerArchived(customer: Customer, archived: Boolean): Result<Unit> {
        val result = repository.setCustomerArchived(customer, archived)
        if (result.isSuccess) {
            _confirmationBanner.value = if (archived) {
                "${customer.name} hidden"
            } else {
                "${customer.name} restored"
            }
        }
        return result
    }

    fun saveNewEntry(
        customer: Customer,
        type: String,
        amountPaise: Long,
        items: List<EntryItem>,
        method: String,
        note: String,
        dateMillis: Long,
    ): Result<String> {
        val existingEntries = entriesForCustomer(customer.id)
        val result = repository.addEntryBatch(
            customer = customer,
            existingCustomerEntries = existingEntries,
            type = type,
            amountPaise = amountPaise,
            items = items,
            method = method,
            note = note,
            dateMillis = dateMillis,
        )
        if (result.isSuccess) {
            val newDue = if (type == ENTRY_TYPE_CREDIT) {
                customer.duePaise + amountPaise
            } else {
                customer.duePaise - amountPaise
            }
            val label = if (type == ENTRY_TYPE_CREDIT) "Credit saved" else "Payment saved"
            _confirmationBanner.value = "$label for ${customer.name}. ${formatDuePhrase(newDue)}"
        }
        return result
    }

    fun editEntry(
        customer: Customer,
        oldEntry: LedgerEntry,
        newType: String,
        newAmountPaise: Long,
        newItems: List<EntryItem>,
        newMethod: String,
        newNote: String,
        newDateMillis: Long,
    ): Result<String> {
        val existingEntries = entriesForCustomer(customer.id)
        val result = repository.editEntryBatch(
            customer = customer,
            customerEntries = existingEntries,
            oldEntry = oldEntry,
            newType = newType,
            newAmountPaise = newAmountPaise,
            newItems = newItems,
            newMethod = newMethod,
            newNote = newNote,
            newDateMillis = newDateMillis,
        )
        if (result.isSuccess) {
            val oldDelta = if (oldEntry.isCredit) oldEntry.amount else -oldEntry.amount
            val newDelta = if (newType == ENTRY_TYPE_CREDIT) newAmountPaise else -newAmountPaise
            val newDue = customer.duePaise - oldDelta + newDelta
            _confirmationBanner.value = "Entry updated. ${formatDuePhrase(newDue)}"
        }
        return result
    }

    fun cancelEntry(customer: Customer, entry: LedgerEntry): Result<Unit> {
        val existingEntries = entriesForCustomer(customer.id)
        val result = repository.cancelEntryBatch(customer, existingEntries, entry)
        if (result.isSuccess) {
            val delta = if (entry.isCredit) -entry.amount else entry.amount
            val newDue = customer.duePaise + delta
            _confirmationBanner.value = "Entry cancelled. ${formatDuePhrase(newDue)}"
        }
        return result
    }

    fun buildCsvBackup(): String =
        LedgerMath.buildBackupCsv(uiState.value.allCustomers, uiState.value.allEntries)

    private fun formatDuePhrase(duePaise: Long): String = when {
        duePaise > 0L -> "New due ${MoneyFormat.formatRupees(duePaise)}"
        duePaise < 0L -> "Advance ${MoneyFormat.formatRupees(-duePaise)}"
        else -> "Due settled ₹0"
    }

    private fun <T> kotlinx.coroutines.flow.Flow<T>.mapToStreamState(label: String) =
        kotlinx.coroutines.flow.flow<StreamState<T>> {
            this@mapToStreamState.collect { value ->
                emit(StreamState.Data(value))
            }
        }.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing $label", rootError)
            emit(StreamState.Error(rootError.message ?: "Failed to load $label"))
        }

    private companion object {
        const val TAG = "ShopKhataVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
