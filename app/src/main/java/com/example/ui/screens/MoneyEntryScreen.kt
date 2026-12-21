package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Customer
import com.example.data.ENTRY_TYPE_CREDIT
import com.example.data.ENTRY_TYPE_PAYMENT
import com.example.data.EntryItem
import com.example.data.LedgerEntry
import com.example.data.PAYMENT_METHOD_CASH
import com.example.data.PAYMENT_METHOD_UPI
import com.example.data.RecentItemSuggestion
import com.example.ui.components.LedgerTopBar
import com.example.ui.components.NumberKeypad
import com.example.ui.components.PastDatePickerDialog
import com.example.ui.theme.KhataBackground
import com.example.ui.theme.KhataDue
import com.example.ui.theme.KhataDueSoft
import com.example.ui.theme.KhataLine
import com.example.ui.theme.KhataMutedText
import com.example.ui.theme.KhataPrimary
import com.example.ui.theme.KhataPrimarySoft
import com.example.ui.theme.KhataReceived
import com.example.ui.theme.KhataReceivedSoft
import com.example.ui.theme.KhataSurface
import com.example.ui.theme.KhataText
import com.example.ui.theme.KhataWarning
import com.example.ui.theme.KhataWarningSoft
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat

private data class DraftItem(
    val id: Long,
    val name: String = "",
    val quantity: String = "",
    val priceText: String = "",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneyEntryScreen(
    mode: String, // ENTRY_TYPE_CREDIT or ENTRY_TYPE_PAYMENT
    customers: List<Customer>,
    recentItems: List<RecentItemSuggestion>,
    initialCustomerId: String?,
    editingEntry: LedgerEntry? = null,
    onBack: () -> Unit,
    onAddNewCustomer: () -> Unit,
    onSave: (
        customer: Customer,
        amountPaise: Long,
        items: List<EntryItem>,
        method: String,
        note: String,
        dateMillis: Long,
    ) -> Result<*>,
) {
    BackHandler { onBack() }

    val isCredit = mode == ENTRY_TYPE_CREDIT
    val isEditing = editingEntry != null

    var selectedCustomerId by rememberSaveable(initialCustomerId, editingEntry?.id) {
        mutableStateOf(editingEntry?.customerId ?: initialCustomerId ?: customers.firstOrNull()?.id ?: "")
    }
    val selectedCustomer = remember(customers, selectedCustomerId) {
        customers.firstOrNull { it.id == selectedCustomerId }
    }

    var amountText by rememberSaveable(editingEntry?.id) {
        mutableStateOf(
            if (editingEntry != null) MoneyFormat.paiseToInputString(editingEntry.amount) else ""
        )
    }
    var paymentMethod by rememberSaveable(editingEntry?.id) {
        mutableStateOf(
            editingEntry?.method?.takeIf { it == PAYMENT_METHOD_CASH || it == PAYMENT_METHOD_UPI }
                ?: PAYMENT_METHOD_CASH
        )
    }
    var note by rememberSaveable(editingEntry?.id) {
        mutableStateOf(editingEntry?.note ?: "")
    }
    var selectedDateMillis by rememberSaveable(editingEntry?.id) {
        mutableLongStateOf(
            editingEntry?.effectiveTimeMillis?.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
    }
    var showItemsSection by rememberSaveable(editingEntry?.id) {
        mutableStateOf(editingEntry?.items?.isNotEmpty() == true)
    }
    val draftItems = remember(editingEntry?.id) {
        mutableStateListOf<DraftItem>().apply {
            editingEntry?.items?.forEachIndexed { idx, item ->
                add(
                    DraftItem(
                        id = idx.toLong() + 1L,
                        name = item.name,
                        quantity = item.quantity,
                        priceText = if (item.price > 0L) MoneyFormat.paiseToInputString(item.price) else "",
                    )
                )
            }
        }
    }
    var nextItemId by remember { mutableLongStateOf((editingEntry?.items?.size ?: 0).toLong() + 10L) }

    var showCustomerPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showKeypad by rememberSaveable { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val amountPaise = MoneyFormat.parseRupeesToPaise(amountText) ?: 0L

    // Base due before this entry (for Edit mode, reverse the old entry first)
    val baseDuePaise = remember(selectedCustomer, editingEntry) {
        val current = selectedCustomer?.duePaise ?: 0L
        if (editingEntry != null) {
            val oldDelta = if (editingEntry.isCredit) editingEntry.amount else -editingEntry.amount
            current - oldDelta
        } else {
            current
        }
    }
    val dueAfterPaise = if (isCredit) baseDuePaise + amountPaise else baseDuePaise - amountPaise
    val crossesLimit = isCredit &&
        selectedCustomer != null &&
        selectedCustomer.creditLimit > 0L &&
        amountPaise > 0L &&
        dueAfterPaise > selectedCustomer.creditLimit

    fun syncTotalFromItems() {
        val sum = draftItems.sumOf { MoneyFormat.parseRupeesToPaise(it.priceText) ?: 0L }
        amountText = if (sum > 0L) MoneyFormat.paiseToInputString(sum) else ""
    }

    val titleText = when {
        isEditing && isCredit -> "Edit credit"
        isEditing -> "Edit payment"
        isCredit -> "Give credit"
        else -> "Receive payment"
    }
    val accentColor = if (isCredit) KhataDue else KhataReceived

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KhataBackground)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        LedgerTopBar(
            title = titleText,
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            // 1. Customer selector row (locked when editing an existing entry)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KhataSurface)
                    .clickable(enabled = !isEditing) { showCustomerPicker = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("entry_customer_selector"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Customer",
                        style = MaterialTheme.typography.bodySmall,
                        color = KhataMutedText,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = selectedCustomer?.name ?: "Choose customer",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (selectedCustomer != null) KhataText else KhataPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (selectedCustomer != null) {
                        val currentLabel = when {
                            baseDuePaise > 0L -> "Current due: ${MoneyFormat.formatRupees(baseDuePaise)}"
                            baseDuePaise < 0L -> "Current advance: ${MoneyFormat.formatRupees(-baseDuePaise)}"
                            else -> "Current due: ₹0"
                        }
                        Text(
                            text = currentLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (baseDuePaise > 0L) KhataDue else KhataMutedText,
                        )
                    }
                }
                if (!isEditing) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Choose customer",
                        tint = KhataMutedText,
                    )
                }
            }
            HorizontalDivider(thickness = 1.dp, color = KhataLine)

            // 2. Amount display
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KhataSurface)
                    .clickable { showKeypad = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (isCredit) "Credit amount" else "Payment amount",
                        style = MaterialTheme.typography.bodySmall,
                        color = KhataMutedText,
                    )
                    // Date chip (supports past dates for old records)
                    Row(
                        modifier = Modifier
                            .border(1.dp, KhataLine, RoundedCornerShape(6.dp))
                            .clickable { showDatePicker = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("entry_date_button"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarToday,
                            contentDescription = "Change date",
                            tint = KhataPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = DateFormatUtil.formatShortDate(selectedDateMillis),
                            style = MaterialTheme.typography.labelMedium,
                            color = KhataText,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (amountText.isEmpty()) "₹0" else "₹$amountText",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 38.sp),
                    color = if (amountPaise > 0L) accentColor else KhataMutedText,
                    modifier = Modifier.testTag("entry_amount_display"),
                )

                // Receive payment: Full due shortcut + Due after this
                if (!isCredit) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val dueAfterLabel = when {
                            dueAfterPaise > 0L -> "Due after this: ${MoneyFormat.formatRupees(dueAfterPaise)}"
                            dueAfterPaise < 0L -> "Advance after this: ${MoneyFormat.formatRupees(-dueAfterPaise)}"
                            else -> "Due after this: ₹0"
                        }
                        Text(
                            text = dueAfterLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = when {
                                dueAfterPaise > 0L -> KhataDue
                                dueAfterPaise < 0L -> KhataReceived
                                else -> KhataText
                            },
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("due_after_payment_text"),
                        )
                        if (baseDuePaise > 0L) {
                            OutlinedButton(
                                onClick = {
                                    amountText = MoneyFormat.paiseToInputString(baseDuePaise)
                                    errorMessage = null
                                },
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, KhataReceived),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("full_due_shortcut_button"),
                            ) {
                                Text(
                                    text = "Full due",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = KhataReceived,
                                )
                            }
                        }
                    }
                } else if (crossesLimit && selectedCustomer != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(KhataWarningSoft, RoundedCornerShape(6.dp))
                            .border(1.dp, KhataWarning.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("credit_limit_warning"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = "Warning",
                            tint = KhataWarning,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "New due ${MoneyFormat.formatRupees(dueAfterPaise)} crosses credit limit of ${MoneyFormat.formatRupees(selectedCustomer.creditLimit)}. You can still save.",
                            style = MaterialTheme.typography.bodySmall,
                            color = KhataWarning,
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = KhataLine)

            // 3. Method toggle (Payment) OR Optional items (Credit)
            if (!isCredit) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(KhataSurface)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf(PAYMENT_METHOD_CASH to "Cash", PAYMENT_METHOD_UPI to "UPI").forEach { (key, label) ->
                        val selected = paymentMethod == key
                        OutlinedButton(
                            onClick = { paymentMethod = key },
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (selected) KhataPrimary else KhataLine),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) KhataPrimarySoft else KhataSurface,
                                contentColor = if (selected) KhataPrimary else KhataText,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("payment_method_$key"),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = KhataLine)
            } else {
                // Optional Add items section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(KhataSurface),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showItemsSection = !showItemsSection
                                if (showItemsSection) {
                                    showKeypad = false
                                    if (draftItems.isEmpty()) {
                                        draftItems.add(DraftItem(id = nextItemId++))
                                    }
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("toggle_add_items_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (showItemsSection) "Items (${draftItems.count { it.name.isNotBlank() }})" else "Add items (optional)",
                            style = MaterialTheme.typography.bodyLarge,
                            color = KhataPrimary,
                            fontWeight = FontWeight.Medium,
                        )
                        Icon(
                            imageVector = if (showItemsSection) Icons.Filled.Close else Icons.Filled.Add,
                            contentDescription = if (showItemsSection) "Hide items" else "Add items",
                            tint = KhataPrimary,
                        )
                    }

                    if (showItemsSection) {
                        // Recent items as one-tap chips
                        if (recentItems.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                recentItems.forEach { suggestion ->
                                    Row(
                                        modifier = Modifier
                                            .height(48.dp)
                                            .border(1.dp, KhataLine, RoundedCornerShape(6.dp))
                                            .background(KhataBackground, RoundedCornerShape(6.dp))
                                            .clickable {
                                                // Replace blank trailing row or append
                                                val emptyIdx = draftItems.indexOfFirst { it.name.isBlank() && it.priceText.isBlank() }
                                                val newItem = DraftItem(
                                                    id = nextItemId++,
                                                    name = suggestion.name,
                                                    quantity = suggestion.defaultQuantity,
                                                    priceText = if (suggestion.lastPricePaise > 0L) {
                                                        MoneyFormat.paiseToInputString(suggestion.lastPricePaise)
                                                    } else "",
                                                )
                                                if (emptyIdx >= 0) draftItems[emptyIdx] = newItem
                                                else draftItems.add(newItem)
                                                syncTotalFromItems()
                                            }
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = suggestion.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = KhataText,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        draftItems.forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = item.name,
                                    onValueChange = {
                                        draftItems[idx] = item.copy(name = it.take(100))
                                    },
                                    label = { Text("Item") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                    modifier = Modifier.weight(1.4f),
                                )
                                OutlinedTextField(
                                    value = item.quantity,
                                    onValueChange = {
                                        draftItems[idx] = item.copy(quantity = it.take(40))
                                    },
                                    label = { Text("Qty") },
                                    placeholder = { Text("2 kg") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.9f),
                                )
                                OutlinedTextField(
                                    value = item.priceText,
                                    onValueChange = {
                                        draftItems[idx] = item.copy(priceText = it)
                                        syncTotalFromItems()
                                    },
                                    label = { Text("₹") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(0.9f),
                                )
                                IconButton(
                                    onClick = {
                                        draftItems.removeAt(idx)
                                        syncTotalFromItems()
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove item",
                                        tint = KhataMutedText,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        TextButton(
                            onClick = { draftItems.add(DraftItem(id = nextItemId++)) },
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .testTag("add_another_item_button"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add another item")
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = KhataLine)
            }

            // Optional note field
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(300) },
                label = { Text("Note (optional)") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = KhataPrimary,
                    unfocusedBorderColor = KhataLine,
                    focusedContainerColor = KhataSurface,
                    unfocusedContainerColor = KhataSurface,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KhataSurface)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("entry_note_input"),
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = KhataDue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(KhataDueSoft)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }

        // Fixed bottom keypad + Save button
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(KhataBackground)
                .navigationBarsPadding(),
        ) {
            HorizontalDivider(thickness = 1.dp, color = KhataLine)
            if (showKeypad) {
                NumberKeypad(
                    onKeyPress = { key ->
                        amountText = MoneyFormat.appendKeypadKey(amountText, key)
                        errorMessage = null
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            } else {
                TextButton(
                    onClick = { showKeypad = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text("Show number keypad", color = KhataPrimary)
                }
            }
            Button(
                onClick = {
                    if (saving) return@Button
                    val customer = selectedCustomer
                    if (customer == null) {
                        errorMessage = "Choose a customer first."
                        return@Button
                    }
                    if (amountPaise <= 0L) {
                        errorMessage = "Enter an amount greater than ₹0."
                        return@Button
                    }
                    val parsedItems = if (isCredit) {
                        draftItems
                            .filter { it.name.trim().isNotEmpty() }
                            .map {
                                val itemPrice = MoneyFormat.parseRupeesToPaise(it.priceText) ?: 0L
                                EntryItem(
                                    name = it.name.trim(),
                                    quantity = it.quantity.trim(),
                                    price = itemPrice,
                                )
                            }
                    } else emptyList()

                    saving = true
                    val res = onSave(
                        customer,
                        amountPaise,
                        parsedItems,
                        if (isCredit) "" else paymentMethod,
                        note.trim(),
                        selectedDateMillis,
                    )
                    if (res.isFailure) {
                        saving = false
                        errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Could not save entry."
                    }
                },
                enabled = !saving,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = KhataSurface,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .height(54.dp)
                    .testTag("entry_save_button"),
            ) {
                val saveText = when {
                    isEditing -> "Save change"
                    isCredit -> "Save credit"
                    else -> "Save payment"
                }
                Text(text = saveText, style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (showDatePicker) {
        PastDatePickerDialog(
            initialDateMillis = selectedDateMillis,
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                selectedDateMillis = it
                showDatePicker = false
            },
        )
    }

    if (showCustomerPicker) {
        ModalBottomSheet(
            onDismissRequest = { showCustomerPicker = false },
            containerColor = KhataSurface,
        ) {
            Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Choose customer",
                        style = MaterialTheme.typography.titleLarge,
                        color = KhataText,
                    )
                    if (isCredit) {
                        TextButton(
                            onClick = {
                                showCustomerPicker = false
                                onAddNewCustomer()
                            },
                            modifier = Modifier.testTag("picker_add_new_customer"),
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add new")
                        }
                    }
                }
                HorizontalDivider(color = KhataLine)
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    if (customers.isEmpty()) {
                        item {
                            Text(
                                text = "No customers yet. Add a customer first.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = KhataMutedText,
                                modifier = Modifier.padding(24.dp),
                            )
                        }
                    } else {
                        items(customers, key = { it.id }) { cust ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedCustomerId = cust.id
                                        showCustomerPicker = false
                                        errorMessage = null
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cust.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = KhataText,
                                        fontWeight = if (cust.id == selectedCustomerId) FontWeight.Bold else FontWeight.Normal,
                                    )
                                    if (cust.place.isNotBlank()) {
                                        Text(
                                            text = cust.place,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = KhataMutedText,
                                        )
                                    }
                                }
                                Text(
                                    text = when {
                                        cust.duePaise > 0L -> "Due ${MoneyFormat.formatRupees(cust.duePaise)}"
                                        cust.duePaise < 0L -> "Advance ${MoneyFormat.formatRupees(-cust.duePaise)}"
                                        else -> "Settled"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when {
                                        cust.duePaise > 0L -> KhataDue
                                        cust.duePaise < 0L -> KhataReceived
                                        else -> KhataMutedText
                                    },
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            HorizontalDivider(color = KhataLine)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
