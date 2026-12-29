package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountType
import com.example.domain.AccountSummary
import com.example.domain.CurrencyFormatter
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.VaultCard
import com.example.ui.components.frostedBackdrop
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.MainUiState

@Composable
fun AccountsScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onOpenAccount: (String) -> Unit,
    onOpenSyncCenter: () -> Unit
) {
    val ext = ExpenseTheme.extended
    val summaries = state.accountSummaries
    val creditCards = summaries.filter { it.accountType == AccountType.CREDIT_CARD }
    val bankAccounts = summaries.filter {
        it.accountType == AccountType.SAVINGS_ACCOUNT || it.accountType == AccountType.CURRENT_ACCOUNT || it.accountType == AccountType.LOAN
    }
    val walletsAndCash = summaries.filter {
        it.accountType == AccountType.WALLET || it.accountType == AccountType.CASH ||
            it.accountType == AccountType.DEBIT_CARD || it.accountType == AccountType.UNKNOWN
    }

    val totalCardSpend = creditCards.sumOf { it.totalSpendMinor }
    val totalBankSpend = bankAccounts.sumOf { it.totalSpendMinor }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .frostedBackdrop(
                baseColor = MaterialTheme.colorScheme.background,
                mintGlow = ext.backdropGlowMint,
                iceGlow = ext.backdropGlowIce,
                violetGlow = ext.backdropGlowViolet
            ),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("accounts_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Cards & Accounts", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "All expenses grouped by card or bank account",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (summaries.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.CreditCard,
                    title = "No cards or accounts yet",
                    message = "Once you sync bank SMS alerts, import a CSV statement, or log a transaction, each card and bank account appears here automatically.",
                    actionLabel = "Open Sync Center",
                    onAction = onOpenSyncCenter
                )
            }
        } else {
            // Compact summary row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VaultCard(modifier = Modifier.weight(1f), contentPadding = 14.dp, cornerRadius = 22.dp) {
                        Text("Credit Cards", style = MaterialTheme.typography.labelSmall, color = ext.textTertiary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            CurrencyFormatter.format(totalCardSpend, showDecimals = false),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = ext.expense
                        )
                        Text(
                            "${creditCards.size} card${if (creditCards.size == 1) "" else "s"} tracked",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    VaultCard(modifier = Modifier.weight(1f), contentPadding = 14.dp, cornerRadius = 22.dp) {
                        Text("Bank Accounts", style = MaterialTheme.typography.labelSmall, color = ext.textTertiary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            CurrencyFormatter.format(totalBankSpend, showDecimals = false),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "${bankAccounts.size} account${if (bankAccounts.size == 1) "" else "s"} tracked",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (creditCards.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Credit Cards",
                        subtitle = "Bill payments are tracked separately — never double-counted"
                    )
                }
                items(creditCards, key = { it.key }) { acc ->
                    AccountCardItem(summary = acc, onClick = { onOpenAccount(acc.key) })
                }
            }

            if (bankAccounts.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Bank Accounts",
                        subtitle = "Savings, current & UPI-linked accounts"
                    )
                }
                items(bankAccounts, key = { it.key }) { acc ->
                    AccountCardItem(summary = acc, onClick = { onOpenAccount(acc.key) })
                }
            }

            if (walletsAndCash.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Wallets, Debit & Cash",
                        subtitle = "Offline cash & wallet spends"
                    )
                }
                items(walletsAndCash, key = { it.key }) { acc ->
                    AccountCardItem(summary = acc, onClick = { onOpenAccount(acc.key) })
                }
            }
        }
    }
}

@Composable
private fun AccountCardItem(
    summary: AccountSummary,
    onClick: () -> Unit
) {
    val ext = ExpenseTheme.extended
    val (icon, tint) = when (summary.accountType) {
        AccountType.CREDIT_CARD -> Icons.Rounded.CreditCard to ext.expense
        AccountType.CASH -> Icons.Rounded.Payments to ext.warning
        AccountType.WALLET -> Icons.Rounded.AccountBalanceWallet to MaterialTheme.colorScheme.tertiary
        else -> Icons.Rounded.AccountBalance to MaterialTheme.colorScheme.primary
    }

    VaultCard(
        onClick = onClick,
        cornerRadius = 24.dp,
        contentPadding = 16.dp,
        modifier = Modifier.testTag("account_card_${summary.key}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = summary.accountType.label, tint = tint, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.displayLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val subtitleParts = buildList {
                    add(summary.accountType.shortLabel)
                    add("${summary.transactionCount} txn${if (summary.transactionCount == 1) "" else "s"}")
                    summary.topCategoryName?.let { add("Top: $it") }
                }
                Text(
                    text = subtitleParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (summary.accountType == AccountType.CREDIT_CARD && summary.cardBillPaymentsMinor > 0L) {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ext.income.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "Bills paid: ${CurrencyFormatter.format(summary.cardBillPaymentsMinor, showDecimals = false)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.income,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyFormatter.format(summary.totalSpendMinor, showDecimals = false),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (summary.totalSpendMinor > 0L) MaterialTheme.colorScheme.onSurface else ext.textTertiary
                )
                Text(
                    text = "spent",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textTertiary
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForwardIos,
                contentDescription = "View transactions",
                tint = ext.textTertiary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
