package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.LedgerEntry
import com.example.data.LedgerMath
import com.example.ui.components.ConfirmationStrip
import com.example.ui.components.EmptyNoticeBox
import com.example.ui.components.LedgerTopBar
import com.example.ui.components.WaitingToSyncBadge
import com.example.ui.theme.KhataBackground
import com.example.ui.theme.KhataDue
import com.example.ui.theme.KhataDueSoft
import com.example.ui.theme.KhataLine
import com.example.ui.theme.KhataMutedText
import com.example.ui.theme.KhataPrimary
import com.example.ui.theme.KhataReceived
import com.example.ui.theme.KhataReceivedSoft
import com.example.ui.theme.KhataSurface
import com.example.ui.theme.KhataText
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerDetailScreen(
    customer: Customer,
    entries: List<LedgerEntry>,
    pendingEntryIds: Set<String>,
    shopName: String,
    upiId: String,
    confirmationMessage: String?,
    onDismissConfirmation: () -> Unit,
    onBack: () -> Unit,
    onGiveCredit: () -> Unit,
    onReceivePayment: () -> Unit,
    onEditCustomer: () -> Unit,
    onEditEntry: (LedgerEntry) -> Unit,
    onCancelEntry: (LedgerEntry) -> Unit,
    onHideCustomer: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val balanceAfterMap = remember(customer.openingDue, entries) {
        LedgerMath.computeBalanceAfterEntries(customer.openingDue, entries)
    }

    var selectedEntryForActions by remember { mutableStateOf<LedgerEntry?>(null) }
    var entryToCancel by remember { mutableStateOf<LedgerEntry?>(null) }
    var showHideConfirm by remember { mutableStateOf(false) }

    val duePaise = customer.duePaise
    val dueTitle = when {
        duePaise > 0L -> "Due"
        duePaise < 0L -> "Advance"
        else -> "Settled"
    }
    val dueColor = when {
        duePaise > 0L -> KhataDue
        duePaise < 0L -> KhataReceived
        else -> KhataMutedText
    }
    val dueDisplay = when {
        duePaise > 0L -> MoneyFormat.formatRupees(duePaise)
        duePaise < 0L -> MoneyFormat.formatRupees(-duePaise)
        else -> "₹0"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KhataBackground)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        LedgerTopBar(
            title = customer.name,
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = onEditCustomer,
                    modifier = Modifier.testTag("customer_edit_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit customer",
                        tint = KhataPrimary,
                    )
                }
            },
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            // Balance summary + paid back bar
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(KhataSurface)
                        .padding(16.dp),
                ) {
                    if (customer.place.isNotBlank() || customer.phone.isNotBlank()) {
                        Text(
                            text = listOf(customer.place, customer.phone).filter { it.isNotBlank() }.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = KhataMutedText,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Text(
                        text = dueTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = dueColor,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = dueDisplay,
                        style = MaterialTheme.typography.displayLarge,
                        color = dueColor,
                        modifier = Modifier.testTag("customer_detail_due"),
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Total taken & total paid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "Total taken",
                                style = MaterialTheme.typography.bodySmall,
                                color = KhataMutedText,
                            )
                            Text(
                                text = MoneyFormat.formatRupees(customer.totalTakenPaise),
                                style = MaterialTheme.typography.titleMedium,
                                color = KhataText,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Total paid",
                                style = MaterialTheme.typography.bodySmall,
                                color = KhataMutedText,
                            )
                            Text(
                                text = MoneyFormat.formatRupees(customer.totalPaid),
                                style = MaterialTheme.typography.titleMedium,
                                color = KhataReceived,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // One flat bar showing how much is paid back
                    val ratio = customer.paidBackRatio
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(KhataLine),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(ratio)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(5.dp))
                                .background(KhataReceived),
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${(ratio * 100).toInt()}% paid back",
                        style = MaterialTheme.typography.labelSmall,
                        color = KhataMutedText,
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Call & WhatsApp reminder row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val digits = customer.phone.filter { it.isDigit() || it == '+' }
                                if (digits.isEmpty()) {
                                    onShowMessage("Add a phone number first.")
                                } else {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits"))
                                    try {
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        onShowMessage("No phone app found.")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, KhataLine),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("customer_call_button"),
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null, tint = KhataPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Call", color = KhataText, style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = {
                                val dateText = DateFormatUtil.formatDate(System.currentTimeMillis())
                                val url = LedgerMath.buildWhatsAppUrl(
                                    phone = customer.phone,
                                    customerName = customer.name,
                                    shopName = shopName,
                                    duePaise = duePaise,
                                    dateText = dateText,
                                    upiId = upiId,
                                )
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                try {
                                    context.startActivity(intent)
                                } catch (_: Exception) {
                                    onShowMessage("Could not open WhatsApp.")
                                }
                            },
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, KhataPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("customer_whatsapp_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = KhataPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("WhatsApp", color = KhataPrimary, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    // Hide customer allowed only when due is zero
                    Spacer(modifier = Modifier.height(10.dp))
                    if (duePaise == 0L && !customer.archived) {
                        OutlinedButton(
                            onClick = { showHideConfirm = true },
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, KhataLine),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("hide_customer_button"),
                        ) {
                            Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = KhataMutedText, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Hide customer", color = KhataMutedText, style = MaterialTheme.typography.labelLarge)
                        }
                    } else if (duePaise != 0L) {
                        Text(
                            text = "Hide customer is available when due is ₹0.",
                            style = MaterialTheme.typography.labelSmall,
                            color = KhataMutedText,
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = KhataLine)
            }

            // Section header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "History",
                        style = MaterialTheme.typography.titleMedium,
                        color = KhataText,
                    )
                    if (customer.openingDue > 0L) {
                        Text(
                            text = "Old due: ${MoneyFormat.formatRupees(customer.openingDue)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = KhataMutedText,
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = KhataLine)
            }

            if (entries.isEmpty()) {
                item {
                    EmptyNoticeBox(
                        text = "No entries yet.",
                        modifier = Modifier.background(KhataSurface),
                    )
                }
            } else {
                items(entries, key = { it.id }) { entry ->
                    HistoryEntryRow(
                        entry = entry,
                        balanceAfterPaise = balanceAfterMap[entry.id] ?: customer.openingDue,
                        isPendingSync = pendingEntryIds.contains(entry.id),
                        onClick = {
                            if (!entry.cancelled) {
                                selectedEntryForActions = entry
                            }
                        },
                    )
                    HorizontalDivider(thickness = 1.dp, color = KhataLine)
                }
            }
        }

        if (confirmationMessage != null) {
            ConfirmationStrip(
                message = confirmationMessage,
                onDismiss = onDismissConfirmation,
            )
        }

        // Bottom Give credit / Receive payment buttons
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(KhataSurface)
                .navigationBarsPadding(),
        ) {
            HorizontalDivider(thickness = 1.dp, color = KhataLine)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onGiveCredit,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KhataDue, contentColor = KhataSurface),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("customer_give_credit_button"),
                ) {
                    Text("Give credit", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onReceivePayment,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KhataReceived, contentColor = KhataSurface),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("customer_receive_payment_button"),
                ) {
                    Text("Receive payment", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    // Entry action sheet (Edit or Cancel — never delete)
    selectedEntryForActions?.let { entry ->
        ModalBottomSheet(
            onDismissRequest = { selectedEntryForActions = null },
            containerColor = KhataSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp),
            ) {
                Text(
                    text = "${if (entry.isCredit) "Credit" else "Payment"} ${MoneyFormat.formatRupees(entry.amount)}",
                    style = MaterialTheme.typography.titleLarge,
                    color = KhataText,
                )
                Text(
                    text = DateFormatUtil.formatDate(entry.effectiveTimeMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = KhataMutedText,
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = {
                        selectedEntryForActions = null
                        onEditEntry(entry)
                    },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, KhataPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("entry_action_edit_button"),
                ) {
                    Text("Edit entry", color = KhataPrimary, style = MaterialTheme.typography.labelLarge)
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        selectedEntryForActions = null
                        entryToCancel = entry
                    },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, KhataDue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("entry_action_cancel_button"),
                ) {
                    Text("Cancel entry", color = KhataDue, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    // Confirm cancel entry dialog
    entryToCancel?.let { entry ->
        AlertDialog(
            onDismissRequest = { entryToCancel = null },
            containerColor = KhataSurface,
            title = { Text("Cancel this entry?", color = KhataText) },
            text = {
                Text(
                    text = "This ${if (entry.isCredit) "credit" else "payment"} of ${MoneyFormat.formatRupees(entry.amount)} will be crossed out and totals will update. It will not be deleted.",
                    color = KhataMutedText,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = entry
                        entryToCancel = null
                        onCancelEntry(target)
                    },
                    modifier = Modifier.testTag("confirm_cancel_entry_button"),
                ) {
                    Text("Cancel entry", color = KhataDue, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { entryToCancel = null }) {
                    Text("Keep", color = KhataMutedText)
                }
            },
        )
    }

    // Confirm hide customer dialog
    if (showHideConfirm) {
        AlertDialog(
            onDismissRequest = { showHideConfirm = false },
            containerColor = KhataSurface,
            title = { Text("Hide ${customer.name}?", color = KhataText) },
            text = {
                Text(
                    text = "They will be moved to Hidden customers in the menu. You can bring them back anytime.",
                    color = KhataMutedText,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showHideConfirm = false
                        onHideCustomer()
                    },
                    modifier = Modifier.testTag("confirm_hide_customer_button"),
                ) {
                    Text("Hide", color = KhataPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showHideConfirm = false }) {
                    Text("Cancel", color = KhataMutedText)
                }
            },
        )
    }
}

@Composable
private fun HistoryEntryRow(
    entry: LedgerEntry,
    balanceAfterPaise: Long,
    isPendingSync: Boolean,
    onClick: () -> Unit,
) {
    val cancelled = entry.cancelled
    val textDecoration = if (cancelled) TextDecoration.LineThrough else TextDecoration.None
    val amountColor = when {
        cancelled -> KhataMutedText
        entry.isCredit -> KhataDue
        else -> KhataReceived
    }
    val typeLabel = when {
        cancelled -> "${if (entry.isCredit) "Credit" else "Received"} (cancelled)"
        entry.isCredit -> "Credit"
        entry.method.isNotBlank() -> "Received (${entry.method.uppercase()})"
        else -> "Received"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (cancelled) KhataBackground else KhataSurface)
            .clickable(enabled = !cancelled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("history_entry_${entry.id}"),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = DateFormatUtil.formatDate(entry.effectiveTimeMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = KhataMutedText,
                    textDecoration = textDecoration,
                )
                if (isPendingSync) {
                    WaitingToSyncBadge(compact = true)
                }
            }
            if (entry.items.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                val itemsText = entry.items.joinToString(", ") { item ->
                    val qty = item.quantity.trim()
                    if (qty.isNotEmpty()) "${item.name} ($qty)" else item.name
                }
                Text(
                    text = itemsText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (cancelled) KhataMutedText else KhataText,
                    textDecoration = textDecoration,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (entry.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = entry.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = KhataMutedText,
                    textDecoration = textDecoration,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            val balText = when {
                balanceAfterPaise > 0L -> "Balance: ${MoneyFormat.formatRupees(balanceAfterPaise)} due"
                balanceAfterPaise < 0L -> "Balance: ${MoneyFormat.formatRupees(-balanceAfterPaise)} advance"
                else -> "Balance: ₹0"
            }
            Text(
                text = balText,
                style = MaterialTheme.typography.labelSmall,
                color = KhataMutedText,
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = MoneyFormat.formatRupees(entry.amount),
                style = MaterialTheme.typography.titleMedium,
                color = amountColor,
                fontWeight = FontWeight.Bold,
                textDecoration = textDecoration,
            )
            Text(
                text = typeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = amountColor,
            )
        }
    }
}
