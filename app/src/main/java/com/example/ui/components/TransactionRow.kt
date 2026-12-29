package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Atm
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.AccountType
import com.example.data.model.PaymentMethod
import com.example.data.model.ReviewStatus
import com.example.data.model.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.ui.theme.ExpenseTheme

/**
 * Frosted screenshot-styled transaction row:
 * - Pastel circular icon badge
 * - Bold category/semantic title ("Food & Dining", "Self Transfer", "Card Bill Payment", etc.)
 * - Account type + label line with card/wallet icon (e.g., "ICICI Card ••9012" or "HDFC ••4821 • UPI")
 * - Clean merchant / counterparty line underneath
 * - Bold right-aligned amount (coral/ink for expense, emerald for income, calm slate for self-transfers)
 */
@Composable
fun TransactionRow(
    txn: TransactionEntity,
    category: CategoryEntity?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSplit: Boolean = false
) {
    val ext = ExpenseTheme.extended
    val type = runCatching { TransactionType.valueOf(txn.transactionType) }.getOrDefault(TransactionType.OTHER)
    val accountType = runCatching { AccountType.valueOf(txn.accountType) }.getOrDefault(AccountType.UNKNOWN)
    val method = runCatching { PaymentMethod.valueOf(txn.paymentMethod) }.getOrDefault(PaymentMethod.UNKNOWN)
    val review = runCatching { ReviewStatus.valueOf(txn.reviewStatus) }.getOrDefault(ReviewStatus.CONFIRMED)

    // Semantic title: Self Transfers & Card Bill Payments NEVER show a bogus spending category!
    val needsCategory = category == null && !type.hidesSpendingCategory && type != TransactionType.INCOME
    val primaryTitle = when {
        type == TransactionType.SELF_TRANSFER -> "Self Transfer"
        type == TransactionType.CARD_BILL_PAYMENT -> "Card Bill Payment"
        type == TransactionType.TRANSFER -> "Transfer"
        type == TransactionType.CASH_WITHDRAWAL -> "ATM Cash"
        type == TransactionType.INVESTMENT -> category?.name ?: "Investment"
        isSplit -> "Split Expense"
        category != null -> category.name
        needsCategory -> "Needs category"
        else -> txn.merchantDisplayName
    }

    val badgeColor = when {
        type == TransactionType.SELF_TRANSFER -> ext.transfer
        type == TransactionType.CARD_BILL_PAYMENT -> ext.cardBillPay
        type == TransactionType.TRANSFER -> ext.transfer
        type == TransactionType.INVESTMENT -> ext.online
        type == TransactionType.CASH_WITHDRAWAL -> ext.warning
        type == TransactionType.INCOME -> ext.income
        type == TransactionType.REFUND -> ext.refund
        needsCategory -> ext.warning
        else -> colorForKey(category?.colorKey)
    }

    val badgeIcon = when (type) {
        TransactionType.SELF_TRANSFER -> Icons.Rounded.SwapHoriz
        TransactionType.CARD_BILL_PAYMENT -> Icons.Rounded.CreditCard
        TransactionType.TRANSFER -> Icons.Rounded.SwapHoriz
        TransactionType.INVESTMENT -> Icons.Rounded.TrendingUp
        TransactionType.CASH_WITHDRAWAL -> Icons.Rounded.Atm
        else -> iconForKey(category?.iconKey)
    }

    val amountColor = when (type) {
        TransactionType.INCOME -> ext.income
        TransactionType.REFUND -> ext.refund
        TransactionType.SELF_TRANSFER, TransactionType.TRANSFER, TransactionType.REVERSAL, TransactionType.OTHER -> ext.transfer
        TransactionType.CARD_BILL_PAYMENT -> ext.cardBillPay
        TransactionType.INVESTMENT -> ext.online
        TransactionType.CASH_WITHDRAWAL -> ext.warning
        TransactionType.EXPENSE, TransactionType.FEE -> MaterialTheme.colorScheme.onSurface
    }
    val prefix = when (type) {
        TransactionType.INCOME, TransactionType.REFUND -> "+"
        TransactionType.EXPENSE, TransactionType.FEE -> "-"
        else -> ""
    }

    val accountLine = buildString {
        if (txn.accountLabel.isNotBlank()) {
            append(txn.accountLabel)
        } else if (accountType != AccountType.UNKNOWN) {
            append(accountType.shortLabel)
        }
        if (method != PaymentMethod.UNKNOWN && !contains(method.label, ignoreCase = true)) {
            if (isNotEmpty()) append(" • ")
            append(method.label)
        }
        if (isEmpty()) append(type.label)
    }

    val accountIcon = if (accountType == AccountType.CREDIT_CARD || method == PaymentMethod.CREDIT_CARD) {
        Icons.Rounded.CreditCard
    } else {
        Icons.Rounded.AccountBalanceWallet
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag("txn_row_${txn.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Pastel circular category / semantic icon bubble
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(badgeColor.copy(alpha = if (ext.isDark) 0.22f else 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = badgeIcon,
                contentDescription = primaryTitle,
                tint = badgeColor,
                modifier = Modifier.size(21.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = primaryTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (txn.isSampleData) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            "Sample",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = accountIcon,
                    contentDescription = accountType.shortLabel,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = accountLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = txn.merchantDisplayName,
                style = MaterialTheme.typography.labelSmall,
                color = ext.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "$prefix${CurrencyFormatter.format(txn.amountMinorUnits, txn.currencyCode)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = amountColor
            )
            if (review == ReviewStatus.NEEDS_REVIEW || review == ReviewStatus.DUPLICATE_CANDIDATE) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = "Needs review",
                        tint = ext.warning,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = if (review == ReviewStatus.DUPLICATE_CANDIDATE) "Duplicate?" else "Review",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.warning
                    )
                }
            } else if (type.isSelfOrCardMovement) {
                Text(
                    text = "Excluded",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textTertiary
                )
            } else {
                Text(
                    text = CurrencyFormatter.formatTime(txn.transactionAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textTertiary
                )
            }
        }
    }
}
