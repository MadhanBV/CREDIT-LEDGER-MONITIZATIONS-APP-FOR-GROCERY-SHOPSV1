package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.ui.ShopKhataUiState
import com.example.ui.components.ConfirmationStrip
import com.example.ui.components.CustomerBalanceText
import com.example.ui.components.EmptyNoticeBox
import com.example.ui.components.WaitingToSyncBadge
import com.example.ui.theme.KhataBackground
import com.example.ui.theme.KhataDue
import com.example.ui.theme.KhataDueSoft
import com.example.ui.theme.KhataLine
import com.example.ui.theme.KhataMutedText
import com.example.ui.theme.KhataPrimary
import com.example.ui.theme.KhataReceived
import com.example.ui.theme.KhataSurface
import com.example.ui.theme.KhataText
import com.example.util.MoneyFormat

@Composable
fun HomeScreen(
    uiState: ShopKhataUiState,
    confirmationMessage: String?,
    onDismissConfirmation: () -> Unit,
    onOpenMenu: () -> Unit,
    onAddCustomer: () -> Unit,
    onCustomerClick: (String) -> Unit,
    onGiveCredit: () -> Unit,
    onReceivePayment: () -> Unit,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val nowMillis = remember(uiState.activeCustomers) { System.currentTimeMillis() }

    val filteredCustomers = remember(uiState.activeCustomers, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) uiState.activeCustomers
        else uiState.activeCustomers.filter { c ->
            c.name.lowercase().contains(q) ||
                c.place.lowercase().contains(q) ||
                c.phone.contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KhataBackground),
    ) {
        // Header: Shop name + menu icon + summary total + today line
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(KhataSurface)
                .windowInsetsPadding(WindowInsets.statusBars),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.shopName,
                        style = MaterialTheme.typography.titleMedium,
                        color = KhataText,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = com.example.data.DEFAULT_OWNER_NAME,
                        style = MaterialTheme.typography.labelSmall,
                        color = KhataMutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (uiState.hasPendingWrites) {
                    WaitingToSyncBadge(modifier = Modifier.padding(end = 4.dp))
                }
                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier.testTag("home_menu_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = "Open menu",
                        tint = KhataText,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 14.dp),
            ) {
                Text(
                    text = "To collect",
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhataMutedText,
                )
                Text(
                    text = MoneyFormat.formatRupees(uiState.totalToCollectPaise),
                    style = MaterialTheme.typography.displayLarge,
                    color = if (uiState.totalToCollectPaise > 0L) KhataDue else KhataText,
                    modifier = Modifier.testTag("home_total_to_collect"),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Today: ",
                        style = MaterialTheme.typography.bodySmall,
                        color = KhataMutedText,
                    )
                    Text(
                        text = "credit ${MoneyFormat.formatRupees(uiState.todayTotals.creditPaise)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.todayTotals.creditPaise > 0L) KhataDue else KhataMutedText,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = ", ",
                        style = MaterialTheme.typography.bodySmall,
                        color = KhataMutedText,
                    )
                    Text(
                        text = "received ${MoneyFormat.formatRupees(uiState.todayTotals.receivedPaise)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.todayTotals.receivedPaise > 0L) KhataReceived else KhataMutedText,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = KhataLine)

            // Search + Add customer row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .background(KhataBackground, RoundedCornerShape(6.dp))
                        .border(1.dp, KhataLine, RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = KhataMutedText,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = KhataText),
                        cursorBrush = SolidColor(KhataPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_search_input"),
                        decorationBox = { innerTextField ->
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search customer",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = KhataMutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            innerTextField()
                        },
                    )
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.testTag("home_search_clear"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = KhataMutedText,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onAddCustomer,
                    shape = RoundedCornerShape(6.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, KhataPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("home_add_customer_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = null,
                        tint = KhataPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Add",
                        style = MaterialTheme.typography.labelLarge,
                        color = KhataPrimary,
                    )
                }
            }
            HorizontalDivider(thickness = 1.dp, color = KhataLine)
        }

        if (uiState.errorMessage != null) {
            Text(
                text = uiState.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = KhataDue,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KhataDueSoft)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }

        // Customer list
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(KhataSurface)
                .testTag("home_customer_list"),
        ) {
            if (uiState.isLoading && uiState.activeCustomers.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(
                            color = KhataPrimary,
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 2.5.dp,
                        )
                    }
                }
            } else if (uiState.activeCustomers.isEmpty()) {
                item {
                    EmptyNoticeBox(
                        text = "No customers yet. Add your first customer from your notebook."
                    )
                }
            } else if (filteredCustomers.isEmpty()) {
                item {
                    EmptyNoticeBox(text = "No customer matches \"$searchQuery\".")
                }
            } else {
                items(
                    items = filteredCustomers,
                    key = { it.id },
                ) { customer ->
                    CustomerRow(
                        customer = customer,
                        isPendingSync = uiState.pendingCustomerIds.contains(customer.id),
                        isOverdue30 = customer.hasNoPaymentIn30Days(nowMillis),
                        onClick = { onCustomerClick(customer.id) },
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

        // Two large buttons fixed at the bottom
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
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KhataDue,
                        contentColor = KhataSurface,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("home_give_credit_button"),
                ) {
                    Text(
                        text = "Give credit",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Button(
                    onClick = onReceivePayment,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KhataReceived,
                        contentColor = KhataSurface,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("home_receive_payment_button"),
                ) {
                    Text(
                        text = "Receive payment",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomerRow(
    customer: Customer,
    isPendingSync: Boolean,
    isOverdue30: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("customer_row_${customer.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = customer.name,
                style = MaterialTheme.typography.bodyLarge,
                color = KhataText,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Paid ${MoneyFormat.formatRupees(customer.totalPaid)}",
                style = MaterialTheme.typography.bodySmall,
                color = KhataMutedText,
            )
            if (isOverdue30 || isPendingSync) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isOverdue30) {
                        Text(
                            text = "No payment in 30 days",
                            style = MaterialTheme.typography.labelSmall,
                            color = KhataDue,
                            modifier = Modifier
                                .background(KhataDueSoft, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    if (isPendingSync) {
                        WaitingToSyncBadge(compact = true)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        CustomerBalanceText(duePaise = customer.duePaise)
    }
}
