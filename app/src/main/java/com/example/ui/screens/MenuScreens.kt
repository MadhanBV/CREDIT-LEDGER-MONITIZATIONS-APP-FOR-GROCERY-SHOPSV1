package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.MonthlySummary
import com.example.ui.components.EmptyNoticeBox
import com.example.ui.components.LedgerTopBar
import com.example.ui.theme.KhataBackground
import com.example.ui.theme.KhataDue
import com.example.ui.theme.KhataDueSoft
import com.example.ui.theme.KhataLine
import com.example.ui.theme.KhataMutedText
import com.example.ui.theme.KhataPrimary
import com.example.ui.theme.KhataReceived
import com.example.ui.theme.KhataSurface
import com.example.ui.theme.KhataText
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat

@Composable
fun MenuScreen(
    shopName: String,
    hiddenCount: Int,
    onBack: () -> Unit,
    onOpenMonthlySummary: () -> Unit,
    onOpenShopSettings: () -> Unit,
    onOpenHiddenCustomers: () -> Unit,
    onBuildCsv: () -> String,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    BackHandler { onBack() }
    val context = LocalContext.current

    val csvSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val csv = onBuildCsv()
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(csv.toByteArray(Charsets.UTF_8))
                }
                onShowMessage("Backup saved")
            } catch (e: Exception) {
                onShowMessage("Could not save backup: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KhataBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding(),
    ) {
        LedgerTopBar(title = "Menu", onBack = onBack)

        Column(modifier = Modifier.fillMaxWidth().background(KhataSurface)) {
            MenuRow(
                icon = Icons.Filled.BarChart,
                title = "Monthly summary",
                subtitle = "Credit given and money received, last 6 months",
                onClick = onOpenMonthlySummary,
                testTag = "menu_monthly_summary",
            )
            HorizontalDivider(thickness = 1.dp, color = KhataLine)
            MenuRow(
                icon = Icons.Filled.Download,
                title = "Download backup (CSV)",
                subtitle = "Save customers and entries to your phone",
                onClick = {
                    val fileName = "shop-khata-${DateFormatUtil.formatIsoDate(System.currentTimeMillis())}.csv"
                    csvSaveLauncher.launch(fileName)
                },
                testTag = "menu_download_backup",
            )
            HorizontalDivider(thickness = 1.dp, color = KhataLine)
            MenuRow(
                icon = Icons.Filled.Settings,
                title = "Shop settings",
                subtitle = "$shopName • ${com.example.data.DEFAULT_OWNER_NAME}",
                onClick = onOpenShopSettings,
                testTag = "menu_shop_settings",
            )
            HorizontalDivider(thickness = 1.dp, color = KhataLine)
            MenuRow(
                icon = Icons.Filled.VisibilityOff,
                title = "Hidden customers",
                subtitle = if (hiddenCount == 0) "None hidden" else "$hiddenCount hidden",
                onClick = onOpenHiddenCustomers,
                testTag = "menu_hidden_customers",
            )
            HorizontalDivider(thickness = 1.dp, color = KhataLine)
            MenuRow(
                icon = Icons.AutoMirrored.Filled.Logout,
                title = "Sign out",
                subtitle = "Make sure entries have synced before signing out",
                onClick = onSignOut,
                testTag = "menu_sign_out",
            )
            HorizontalDivider(thickness = 1.dp, color = KhataLine)
        }
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = KhataPrimary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = KhataText,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = KhataMutedText,
            )
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = KhataMutedText,
        )
    }
}

@Composable
fun MonthlySummaryScreen(
    summaries: List<MonthlySummary>,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val maxAmount = remember(summaries) {
        summaries.maxOfOrNull { maxOf(it.creditPaise, it.receivedPaise) }?.coerceAtLeast(100L) ?: 100L
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KhataBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding(),
    ) {
        LedgerTopBar(title = "Monthly summary", onBack = onBack)

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(KhataSurface)
                        .padding(16.dp),
                ) {
                    Text(
                        text = "Last 6 months",
                        style = MaterialTheme.typography.titleMedium,
                        color = KhataText,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        LegendItem(color = KhataDue, label = "Credit given")
                        LegendItem(color = KhataReceived, label = "Money received")
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    // Grouped flat bar chart via Compose Canvas
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .testTag("monthly_summary_chart"),
                    ) {
                        val baselineY = size.height - 6.dp.toPx()
                        val chartHeight = baselineY - 8.dp.toPx()
                        val count = summaries.size.coerceAtLeast(1)
                        val groupWidth = size.width / count
                        val barWidth = (groupWidth * 0.28f).coerceAtMost(28.dp.toPx())
                        val gap = 4.dp.toPx()

                        // Baseline
                        drawLine(
                            color = KhataLine,
                            start = Offset(0f, baselineY),
                            end = Offset(size.width, baselineY),
                            strokeWidth = 1.5.dp.toPx(),
                        )

                        summaries.forEachIndexed { i, item ->
                            val centerX = groupWidth * i + groupWidth / 2f
                            val creditHeight = (item.creditPaise.toFloat() / maxAmount.toFloat()) * chartHeight
                            val receivedHeight = (item.receivedPaise.toFloat() / maxAmount.toFloat()) * chartHeight

                            drawRect(
                                color = KhataDue,
                                topLeft = Offset(centerX - gap / 2f - barWidth, baselineY - creditHeight),
                                size = Size(barWidth, creditHeight),
                            )
                            drawRect(
                                color = KhataReceived,
                                topLeft = Offset(centerX + gap / 2f, baselineY - receivedHeight),
                                size = Size(barWidth, receivedHeight),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        summaries.forEach { item ->
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = KhataMutedText,
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = KhataLine)
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(KhataBackground)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text("Month", style = MaterialTheme.typography.labelMedium, color = KhataMutedText, modifier = Modifier.weight(1f))
                    Text("Credit", style = MaterialTheme.typography.labelMedium, color = KhataDue, modifier = Modifier.weight(1f))
                    Text("Received", style = MaterialTheme.typography.labelMedium, color = KhataReceived, modifier = Modifier.weight(1f))
                }
                HorizontalDivider(thickness = 1.dp, color = KhataLine)
            }

            items(summaries.reversed()) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(KhataSurface)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = "${item.label} ${item.year}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KhataText,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = MoneyFormat.formatRupees(item.creditPaise),
                        style = MaterialTheme.typography.bodyMedium,
                        color = KhataDue,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = MoneyFormat.formatRupees(item.receivedPaise),
                        style = MaterialTheme.typography.bodyMedium,
                        color = KhataReceived,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = KhataLine)
            }
        }
    }
}

@Composable
private fun LegendItem(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(color, RoundedCornerShape(2.dp)),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = KhataText)
    }
}

@Composable
fun ShopSettingsScreen(
    initialShopName: String,
    initialUpiId: String,
    onBack: () -> Unit,
    onSave: (shopName: String, upiId: String) -> Result<Unit>,
) {
    BackHandler { onBack() }

    var shopName by rememberSaveable(initialShopName) { mutableStateOf(initialShopName) }
    var upiId by rememberSaveable(initialUpiId) { mutableStateOf(initialUpiId) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = KhataPrimary,
        unfocusedBorderColor = KhataLine,
        focusedContainerColor = KhataSurface,
        unfocusedContainerColor = KhataSurface,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KhataBackground)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        LedgerTopBar(title = "Shop settings", onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            if (errorMessage != null) {
                Text(
                    text = errorMessage ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = KhataDue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(KhataDueSoft, RoundedCornerShape(6.dp))
                        .padding(12.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            Text(
                text = "Owner: ${com.example.data.DEFAULT_OWNER_NAME}",
                style = MaterialTheme.typography.bodyMedium,
                color = KhataMutedText,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = shopName,
                onValueChange = { shopName = it.take(80); errorMessage = null },
                label = { Text("Shop name") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_shop_name_input"),
            )
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = upiId,
                onValueChange = { upiId = it.take(100); errorMessage = null },
                label = { Text("UPI ID (for WhatsApp reminders)") },
                placeholder = { Text("name@upi") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_upi_id_input"),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(KhataSurface)
                .navigationBarsPadding(),
        ) {
            HorizontalDivider(thickness = 1.dp, color = KhataLine)
            Button(
                onClick = {
                    if (saving) return@Button
                    saving = true
                    val res = onSave(shopName, upiId)
                    if (res.isFailure) {
                        saving = false
                        errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Could not save settings."
                    }
                },
                enabled = !saving,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = KhataPrimary, contentColor = KhataSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .height(54.dp)
                    .testTag("settings_save_button"),
            ) {
                Text("Save settings", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun HiddenCustomersScreen(
    hiddenCustomers: List<Customer>,
    onBack: () -> Unit,
    onRestore: (Customer) -> Unit,
) {
    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KhataBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding(),
    ) {
        LedgerTopBar(title = "Hidden customers", onBack = onBack)

        LazyColumn(modifier = Modifier.fillMaxSize().background(KhataSurface)) {
            if (hiddenCustomers.isEmpty()) {
                item {
                    EmptyNoticeBox(text = "No hidden customers.")
                }
            } else {
                items(hiddenCustomers, key = { it.id }) { customer ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = customer.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = KhataText,
                            )
                            Text(
                                text = "Settled ₹0",
                                style = MaterialTheme.typography.bodySmall,
                                color = KhataMutedText,
                            )
                        }
                        OutlinedButton(
                            onClick = { onRestore(customer) },
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, KhataPrimary),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Show again", color = KhataPrimary)
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = KhataLine)
                }
            }
        }
    }
}
