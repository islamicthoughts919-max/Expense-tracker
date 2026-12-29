package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.PeriodFilter
import com.example.domain.CurrencyFormatter
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DateRangeSheet(
    selectedPeriod: PeriodFilter?,
    customStartMillis: Long?,
    customEndMillis: Long?,
    includeAllDatesOption: Boolean = false,
    onSelectPreset: (PeriodFilter) -> Unit,
    onSelectAllDates: (() -> Unit)? = null,
    onOpenCustomPicker: () -> Unit,
    onDismiss: () -> Unit
) {
    val presets = listOf(
        PeriodFilter.TODAY,
        PeriodFilter.YESTERDAY,
        PeriodFilter.THIS_WEEK,
        PeriodFilter.LAST_WEEK,
        PeriodFilter.THIS_MONTH,
        PeriodFilter.LAST_MONTH,
        PeriodFilter.THIS_YEAR,
        PeriodFilter.LAST_YEAR
    )

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Choose date range",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Pick a preset or select exact From – To dates",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (includeAllDatesOption && onSelectAllDates != null) {
                    FilterChip(
                        selected = selectedPeriod == null && customStartMillis == null && customEndMillis == null,
                        onClick = {
                            onSelectAllDates()
                            onDismiss()
                        },
                        label = { Text("All dates") },
                        leadingIcon = if (selectedPeriod == null && customStartMillis == null && customEndMillis == null) {
                            { Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.testTag("date_preset_all")
                    )
                }

                presets.forEach { preset ->
                    val isSelected = selectedPeriod == preset
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onSelectPreset(preset)
                            onDismiss()
                        },
                        label = { Text(preset.label) },
                        leadingIcon = if (isSelected) {
                            { Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.testTag("date_preset_${preset.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            val customRangeText = if (customStartMillis != null && customEndMillis != null) {
                "${CurrencyFormatter.formatShortDate(customStartMillis)} – ${CurrencyFormatter.formatShortDate(customEndMillis)}"
            } else {
                "Select start and end dates"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        onDismiss()
                        onOpenCustomPicker()
                    }
                    .padding(vertical = 10.dp, horizontal = 6.dp)
                    .testTag("date_custom_range_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.DateRange,
                    contentDescription = "Custom date range",
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Custom date range…",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = customRangeText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "Pick",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomDateRangeDialog(
    initialStartMillis: Long? = null,
    initialEndMillis: Long? = null,
    onConfirm: (startMillis: Long, endMillis: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialStartMillis,
        initialSelectedEndDateMillis = initialEndMillis
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        VaultCard(
            cornerRadius = 28.dp,
            contentPadding = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Select date range",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }

            Spacer(Modifier.height(4.dp))

            DateRangePicker(
                state = state,
                title = null,
                headline = {
                    val start = state.selectedStartDateMillis
                    val end = state.selectedEndDateMillis
                    val label = when {
                        start != null && end != null ->
                            "${CurrencyFormatter.formatShortDate(start)} – ${CurrencyFormatter.formatShortDate(end)}"
                        start != null -> "${CurrencyFormatter.formatShortDate(start)} – End date"
                        else -> "Tap start & end dates"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                },
                colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Close")
                }
                Button(
                    enabled = state.selectedStartDateMillis != null,
                    onClick = {
                        val rawStart = state.selectedStartDateMillis ?: return@Button
                        val rawEnd = state.selectedEndDateMillis ?: rawStart
                        val startCal = Calendar.getInstance().apply {
                            timeInMillis = rawStart
                            set(Calendar.HOUR_OF_DAY, 0)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        val endCal = Calendar.getInstance().apply {
                            timeInMillis = rawEnd
                            set(Calendar.HOUR_OF_DAY, 23)
                            set(Calendar.MINUTE, 59)
                            set(Calendar.SECOND, 59)
                            set(Calendar.MILLISECOND, 999)
                        }
                        onConfirm(startCal.timeInMillis, endCal.timeInMillis)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_date_range_apply")
                ) {
                    Text("Apply range")
                }
            }
        }
    }
}
