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
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.TableChart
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
import com.example.data.model.PaymentMethod
import com.example.data.model.ReviewStatus
import com.example.data.model.SourceType
import com.example.data.model.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.ui.theme.ExpenseTheme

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
    val method = runCatching { PaymentMethod.valueOf(txn.paymentMethod) }.getOrDefault(PaymentMethod.UNKNOWN)
    val source = runCatching { SourceType.valueOf(txn.primarySource) }.getOrDefault(SourceType.MANUAL)
    val review = runCatching { ReviewStatus.valueOf(txn.reviewStatus) }.getOrDefault(ReviewStatus.CONFIRMED)

    val catColor = colorForKey(category?.colorKey)
    val amountColor = when (type) {
        TransactionType.INCOME -> ext.income
        TransactionType.REFUND -> ext.refund
        TransactionType.TRANSFER, TransactionType.REVERSAL, TransactionType.OTHER -> ext.transfer
        TransactionType.CASH_WITHDRAWAL -> ext.warning
        TransactionType.EXPENSE, TransactionType.FEE -> MaterialTheme.colorScheme.onSurface
    }
    val prefix = when (type) {
        TransactionType.INCOME, TransactionType.REFUND -> "+"
        TransactionType.EXPENSE, TransactionType.FEE -> "-"
        else -> ""
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag("txn_row_${txn.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Category icon bubble
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(catColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = iconForKey(category?.iconKey),
                contentDescription = category?.name ?: "Category",
                tint = catColor,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = txn.merchantDisplayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (txn.isSampleData) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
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
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = when (source) {
                        SourceType.SMS -> Icons.Rounded.Sms
                        SourceType.GMAIL -> Icons.Rounded.MailOutline
                        SourceType.STATEMENT -> Icons.Rounded.TableChart
                        SourceType.MANUAL -> Icons.Rounded.EditNote
                    },
                    contentDescription = source.label,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp)
                )
                val catLabel = if (isSplit) "Split" else (category?.name ?: "Uncategorised")
                Text(
                    text = "$catLabel • ${method.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
