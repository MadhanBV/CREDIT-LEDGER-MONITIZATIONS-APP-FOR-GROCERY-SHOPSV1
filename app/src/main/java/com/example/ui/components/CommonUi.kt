package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.KhataDue
import com.example.ui.theme.KhataLine
import com.example.ui.theme.KhataMutedText
import com.example.ui.theme.KhataPrimary
import com.example.ui.theme.KhataReceived
import com.example.ui.theme.KhataSurface
import com.example.ui.theme.KhataText
import com.example.ui.theme.KhataWarning
import com.example.ui.theme.KhataWarningSoft
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat

@Composable
fun LedgerTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth().background(KhataSurface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("top_bar_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = KhataText,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = KhataText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
            )
            trailing()
        }
        HorizontalDivider(thickness = 1.dp, color = KhataLine)
    }
}

@Composable
fun WaitingToSyncBadge(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Row(
        modifier = modifier
            .background(KhataWarningSoft, RoundedCornerShape(4.dp))
            .border(1.dp, KhataWarning.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
            .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.CloudOff,
            contentDescription = "Waiting to sync",
            tint = KhataWarning,
            modifier = Modifier.size(12.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "Waiting to sync",
            style = MaterialTheme.typography.labelSmall,
            color = KhataWarning,
            maxLines = 1,
        )
    }
}

@Composable
fun ConfirmationStrip(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(KhataPrimary)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = KhataSurface,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("dismiss_confirmation_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Dismiss message",
                tint = KhataSurface,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Displays a customer balance using exact wording rules:
 * Red only for money owed ("Due"), green only for advance/received ("Advance"),
 * muted dark slate for zero ("Settled").
 */
@Composable
fun CustomerBalanceText(
    duePaise: Long,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = true,
) {
    val label = when {
        duePaise > 0L -> "Due"
        duePaise < 0L -> "Advance"
        else -> "Settled"
    }
    val amountColor = when {
        duePaise > 0L -> KhataDue
        duePaise < 0L -> KhataReceived
        else -> KhataMutedText
    }
    val amountText = when {
        duePaise > 0L -> MoneyFormat.formatRupees(duePaise)
        duePaise < 0L -> MoneyFormat.formatRupees(-duePaise)
        else -> "₹0"
    }
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        Text(
            text = amountText,
            style = MaterialTheme.typography.titleMedium,
            color = amountColor,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = amountColor,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PastDatePickerDialog(
    initialDateMillis: Long,
    onDismiss: () -> Unit,
    onDateSelected: (Long) -> Unit,
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialDateMillis,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val picked = state.selectedDateMillis ?: initialDateMillis
                    onDateSelected(DateFormatUtil.normalizeSelectedDate(picked))
                },
                modifier = Modifier.testTag("date_picker_confirm_button"),
            ) {
                Text("Select", color = KhataPrimary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = KhataMutedText)
            }
        },
    ) {
        DatePicker(state = state)
    }
}

@Composable
fun FlatSectionRow(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    val baseModifier = modifier
        .fillMaxWidth()
        .background(KhataSurface)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        .padding(horizontal = 16.dp, vertical = 14.dp)

    Row(
        modifier = baseModifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = KhataMutedText,
            )
            if (value.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = KhataText,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun EmptyNoticeBox(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = KhataMutedText,
        )
    }
}
