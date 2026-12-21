package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.ui.components.LedgerTopBar
import com.example.ui.theme.KhataBackground
import com.example.ui.theme.KhataDue
import com.example.ui.theme.KhataDueSoft
import com.example.ui.theme.KhataLine
import com.example.ui.theme.KhataPrimary
import com.example.ui.theme.KhataSurface
import com.example.ui.theme.KhataText
import com.example.util.MoneyFormat

@Composable
fun AddEditCustomerScreen(
    existingCustomer: Customer?,
    onBack: () -> Unit,
    onSave: (name: String, phone: String, place: String, openingDuePaise: Long, creditLimitPaise: Long) -> Result<*>,
) {
    BackHandler { onBack() }

    val isEdit = existingCustomer != null
    var name by rememberSaveable(existingCustomer?.id) { mutableStateOf(existingCustomer?.name ?: "") }
    var phone by rememberSaveable(existingCustomer?.id) { mutableStateOf(existingCustomer?.phone ?: "") }
    var place by rememberSaveable(existingCustomer?.id) { mutableStateOf(existingCustomer?.place ?: "") }
    var oldDueText by rememberSaveable(existingCustomer?.id) {
        mutableStateOf(
            if (existingCustomer != null && existingCustomer.openingDue > 0L) {
                MoneyFormat.paiseToInputString(existingCustomer.openingDue)
            } else ""
        )
    }
    var creditLimitText by rememberSaveable(existingCustomer?.id) {
        mutableStateOf(
            if (existingCustomer != null && existingCustomer.creditLimit > 0L) {
                MoneyFormat.paiseToInputString(existingCustomer.creditLimit)
            } else ""
        )
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = KhataPrimary,
        unfocusedBorderColor = KhataLine,
        focusedContainerColor = KhataSurface,
        unfocusedContainerColor = KhataSurface,
        focusedTextColor = KhataText,
        unfocusedTextColor = KhataText,
        focusedLabelColor = KhataPrimary,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KhataBackground)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        LedgerTopBar(
            title = if (isEdit) "Edit customer" else "Add customer",
            onBack = onBack,
        )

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
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorMessage = null },
                label = { Text("Customer name (required)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_name_input"),
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' }.take(16) },
                label = { Text("Phone number") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_phone_input"),
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = place,
                onValueChange = { place = it.take(80) },
                label = { Text("Place / street") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_place_input"),
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = oldDueText,
                onValueChange = { oldDueText = it; errorMessage = null },
                label = { Text("Old due from notebook (₹)") },
                placeholder = { Text("0") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_old_due_input"),
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = creditLimitText,
                onValueChange = { creditLimitText = it; errorMessage = null },
                label = { Text("Credit limit (optional ₹)") },
                placeholder = { Text("No limit") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_credit_limit_input"),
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
                    val cleanName = name.trim()
                    if (cleanName.isEmpty()) {
                        errorMessage = "Enter a customer name."
                        return@Button
                    }
                    val openingPaise = MoneyFormat.parseRupeesToPaise(oldDueText)
                    if (openingPaise == null) {
                        errorMessage = "Enter a valid old due amount."
                        return@Button
                    }
                    val limitPaise = MoneyFormat.parseRupeesToPaise(creditLimitText)
                    if (limitPaise == null) {
                        errorMessage = "Enter a valid credit limit."
                        return@Button
                    }
                    saving = true
                    val res = onSave(cleanName, phone.trim(), place.trim(), openingPaise, limitPaise)
                    if (res.isFailure) {
                        saving = false
                        errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Could not save customer."
                    }
                },
                enabled = !saving,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KhataPrimary,
                    contentColor = KhataSurface,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .height(54.dp)
                    .testTag("save_customer_button"),
            ) {
                Text(
                    text = if (isEdit) "Save changes" else "Save customer",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
