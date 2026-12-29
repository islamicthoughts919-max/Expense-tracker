package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountType
import com.example.data.model.PeriodFilter
import com.example.data.model.TransactionType
import com.example.domain.AccountSummaryEngine
import com.example.domain.AnalyticsEngine
import com.example.domain.CurrencyFormatter
import com.example.ui.components.CustomDateRangeDialog
import com.example.ui.components.DateRangeSheet
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.TransactionRow
import com.example.ui.components.VaultCard
import com.example.ui.components.frostedBackdrop
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.MainUiState

@Composable
fun AccountDetailScreen(
    accountKey: String,
    state: MainUiState,
    onBack: () -> Unit,
    onOpenTransaction: (String) -> Unit
) {
    val ext = ExpenseTheme.extended
    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val splitTxnIds = remember(state.splits) { state.splits.map { it.transactionId }.toSet() }
    var datePreset by remember { mutableStateOf<PeriodFilter?>(null) }
    var customRange by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var showDateSheet by remember { mutableStateOf(false) }
    var showCustomDialog by remember { mutableStateOf(false) }

    val rangeBounds = remember(datePreset, customRange) {
        when {
            customRange != null -> customRange
            datePreset != null -> {
                val r = AnalyticsEngine.computePeriodRange(datePreset!!)
                r.startMillis to r.endMillis
            }
            else -> null
        }
    }

    val allAccountTxns = remember(state.transactions, accountKey) {
        state.transactions.filter { !it.isDeleted && AccountSummaryEngine.canonicalKey(it) == accountKey }
            .sortedByDescending { it.transactionAt }
    }
    val filteredTxns = remember(allAccountTxns, rangeBounds) {
        if (rangeBounds == null) allAccountTxns
        else allAccountTxns.filter { it.transactionAt in rangeBounds.first..rangeBounds.second }
    }
    val summary = remember(filteredTxns, state.categories) {
        AccountSummaryEngine.buildSummaries(filteredTxns, state.categories).firstOrNull()
    }
    val overallSummary = remember(state.accountSummaries, accountKey) {
        state.accountSummaries.firstOrNull { it.key == accountKey }
    }

    val grouped = remember(filteredTxns) {
        filteredTxns.groupBy { CurrencyFormatter.formatMediumDate(it.transactionAt) }
    }

    val activeRangeLabel = when {
        customRange != null -> "${CurrencyFormatter.formatShortDate(customRange!!.first)} – ${CurrencyFormatter.formatShortDate(customRange!!.second)}"
        datePreset != null -> datePreset!!.label
        else -> "All dates"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .frostedBackdrop(
                baseColor = MaterialTheme.colorScheme.background,
                mintGlow = ext.backdropGlowMint,
                iceGlow = ext.backdropGlowIce,
                violetGlow = ext.backdropGlowViolet
            ),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("account_detail_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        overallSummary?.displayLabel ?: "Account",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        overallSummary?.accountType?.label ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilterChip(
                    selected = rangeBounds != null,
                    onClick = { showDateSheet = true },
                    label = { Text(activeRangeLabel, maxLines = 1) },
                    leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null, modifier = Modifier.size(16.dp)) },
                    shape = RoundedCornerShape(50)
                )
            }
        }

        // Stats summary card
        if (summary != null) {
            item {
                VaultCard(cornerRadius = 24.dp, contentPadding = 16.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Expenses", style = MaterialTheme.typography.labelSmall, color = ext.textTertiary)
                            Text(
                                CurrencyFormatter.format(summary.totalSpendMinor, showDecimals = false),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = ext.expense
                            )
                        }
                        if (summary.accountType == AccountType.CREDIT_CARD) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Bills paid", style = MaterialTheme.typography.labelSmall, color = ext.textTertiary)
                                Text(
                                    CurrencyFormatter.format(summary.cardBillPaymentsMinor, showDecimals = false),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ext.income
                                )
                            }
                        } else {
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Income / Credits", style = MaterialTheme.typography.labelSmall, color = ext.textTertiary)
                                Text(
                                    CurrencyFormatter.format(summary.totalIncomeMinor + summary.refundsMinor, showDecimals = false),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ext.income
                                )
                            }
                        }
                    }
                    if (summary.selfTransfersMinor > 0L || summary.investmentsMinor > 0L || summary.cashWithdrawalsMinor > 0L) {
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Spacer(Modifier.height(8.dp))
                        val extras = buildList {
                            if (summary.selfTransfersMinor > 0L) add("Self transfers ${CurrencyFormatter.format(summary.selfTransfersMinor, showDecimals = false)}")
                            if (summary.investmentsMinor > 0L) add("Investments ${CurrencyFormatter.format(summary.investmentsMinor, showDecimals = false)}")
                            if (summary.cashWithdrawalsMinor > 0L) add("ATM cash ${CurrencyFormatter.format(summary.cashWithdrawalsMinor, showDecimals = false)}")
                        }
                        Text(
                            extras.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (grouped.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "No transactions in this range",
                    message = "Try picking another date range or viewing all dates.",
                    actionLabel = "All dates",
                    onAction = {
                        datePreset = null
                        customRange = null
                    }
                )
            }
        } else {
            grouped.forEach { (dateLabel, txnsForDay) ->
                val dayNet = txnsForDay.fold(0L) { acc, t ->
                    when (runCatching { TransactionType.valueOf(t.transactionType) }.getOrNull()) {
                        TransactionType.EXPENSE, TransactionType.FEE -> acc - t.amountMinorUnits
                        TransactionType.INCOME, TransactionType.REFUND -> acc + t.amountMinorUnits
                        else -> acc
                    }
                }
                item(key = "ahdr_$dateLabel") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(dateLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (dayNet != 0L) {
                            Text(
                                (if (dayNet > 0) "+" else "-") + CurrencyFormatter.format(kotlin.math.abs(dayNet), showDecimals = false),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (dayNet > 0) ext.income else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                item(key = "agrp_$dateLabel") {
                    VaultCard(cornerRadius = 22.dp, contentPadding = 6.dp) {
                        txnsForDay.forEachIndexed { idx, txn ->
                            TransactionRow(
                                txn = txn,
                                category = txn.categoryId?.let { catMap[it] },
                                isSplit = splitTxnIds.contains(txn.id),
                                onClick = { onOpenTransaction(txn.id) }
                            )
                            if (idx < txnsForDay.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDateSheet) {
        DateRangeSheet(
            selectedPeriod = datePreset,
            customStartMillis = customRange?.first,
            customEndMillis = customRange?.second,
            includeAllDatesOption = true,
            onDismiss = { showDateSheet = false },
            onSelectAllDates = {
                datePreset = null
                customRange = null
                showDateSheet = false
            },
            onSelectPreset = { p ->
                datePreset = p
                customRange = null
                showDateSheet = false
            },
            onOpenCustomPicker = {
                showDateSheet = false
                showCustomDialog = true
            }
        )
    }

    if (showCustomDialog) {
        CustomDateRangeDialog(
            initialStartMillis = customRange?.first,
            initialEndMillis = customRange?.second,
            onDismiss = { showCustomDialog = false },
            onConfirm = { s, e ->
                customRange = s to e
                datePreset = PeriodFilter.CUSTOM
                showCustomDialog = false
            }
        )
    }
}
