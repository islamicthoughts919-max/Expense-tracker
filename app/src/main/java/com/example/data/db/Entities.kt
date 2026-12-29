package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.AccountType
import com.example.data.model.ChangeOrigin
import com.example.data.model.MerchantType
import com.example.data.model.PaymentMethod
import com.example.data.model.PurchaseChannel
import com.example.data.model.ReviewStatus
import com.example.data.model.SourceType
import com.example.data.model.SyncStatus
import com.example.data.model.SyncTrigger
import com.example.data.model.TransactionType

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["transactionAt"]),
        Index(value = ["categoryId"]),
        Index(value = ["isDeleted"]),
        Index(value = ["merchantDisplayName"])
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val amountMinorUnits: Long,
    val currencyCode: String = "INR",
    val transactionType: String = TransactionType.EXPENSE.name,
    val categoryId: String? = null,
    val subcategoryId: String? = null,
    val merchantDisplayName: String = "Unknown Merchant",
    val merchantType: String = MerchantType.UNKNOWN.name,
    val purchaseChannel: String = PurchaseChannel.UNKNOWN.name,
    val paymentMethod: String = PaymentMethod.UNKNOWN.name,
    val accountType: String = AccountType.UNKNOWN.name,
    val accountLabel: String = "",
    val counterpartyAccount: String = "",
    val linkedTransferTxnId: String? = null,
    val transactionAt: Long,
    val detectedAt: Long,
    val description: String = "",
    val notes: String = "",
    val tagsCsv: String = "",
    val primarySource: String = SourceType.MANUAL.name,
    val reviewStatus: String = ReviewStatus.CONFIRMED.name,
    val reviewReason: String? = null,
    val parseConfidence: Float = 1f,
    val duplicateCandidateOfId: String? = null,
    val isExcludedFromAnalytics: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val isSampleData: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transaction_sources",
    indices = [
        Index(value = ["transactionId"]),
        Index(value = ["sourceType", "sourceItemId"], unique = true)
    ]
)
data class TransactionSourceEntity(
    @PrimaryKey val id: String,
    val transactionId: String,
    val sourceType: String,
    val sourceItemId: String,
    val sourceTimestamp: Long,
    val sourceSenderOrLabel: String = "",
    val sourceDescriptionSnippet: String = "",
    val sourceReferenceNumber: String = "",
    val parseConfidence: Float = 1f,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "field_overrides",
    primaryKeys = ["transactionId", "fieldName"]
)
data class FieldOverrideEntity(
    val transactionId: String,
    val fieldName: String,
    val detectedValue: String,
    val currentValue: String,
    val isUserOverridden: Boolean,
    val pendingSourceValue: String? = null,
    val lastChangedAt: Long = System.currentTimeMillis(),
    val changeOrigin: String = ChangeOrigin.USER.name
)

@Entity(
    tableName = "categories",
    indices = [Index(value = ["parentCategoryId"])]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val parentCategoryId: String? = null,
    val iconKey: String = "category",
    val colorKey: String = "slate",
    val sortOrder: Int = 0,
    val isArchived: Boolean = false,
    val isSystemDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "merchant_rules")
data class MerchantRuleEntity(
    @PrimaryKey val id: String,
    val matchPattern: String,
    val canonicalMerchantName: String? = null,
    val sourceConstraint: String? = null,
    val transactionType: String? = null,
    val categoryId: String? = null,
    val subcategoryId: String? = null,
    val merchantType: String? = null,
    val purchaseChannel: String? = null,
    val paymentMethod: String? = null,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val sourceType: String,
    val lastSuccessfulCheckpoint: String? = null,
    val lastSuccessfulTimestamp: Long = 0L,
    val lastSuccessfulSyncAt: Long? = null,
    val lastAttemptedSyncAt: Long? = null,
    val lastStatus: String = SyncStatus.IDLE.name,
    val lastError: String? = null,
    val isEnabled: Boolean = false,
    val lastScannedCount: Int = 0,
    val lastCreatedCount: Int = 0,
    val lastMatchedCount: Int = 0,
    val lastIgnoredCount: Int = 0,
    val lastReviewCount: Int = 0
)

@Entity(
    tableName = "sync_logs",
    indices = [Index(value = ["startedAt"])]
)
data class SyncLogEntity(
    @PrimaryKey val id: String,
    val sourceType: String,
    val triggerType: String = SyncTrigger.MANUAL.name,
    val startedAt: Long,
    val finishedAt: Long,
    val rangeStartLabel: String,
    val rangeEndLabel: String,
    val itemsScanned: Int = 0,
    val candidatesFound: Int = 0,
    val transactionsCreated: Int = 0,
    val transactionsMatched: Int = 0,
    val duplicatesIgnored: Int = 0,
    val needsReviewCount: Int = 0,
    val status: String = SyncStatus.SUCCESS.name,
    val errorSummary: String? = null
)

@Entity(
    tableName = "transaction_edit_history",
    indices = [Index(value = ["transactionId"])]
)
data class TransactionEditHistoryEntity(
    @PrimaryKey val id: String,
    val transactionId: String,
    val fieldName: String,
    val oldValue: String,
    val newValue: String,
    val changedAt: Long = System.currentTimeMillis(),
    val changeOrigin: String = ChangeOrigin.USER.name
)

@Entity(
    tableName = "split_allocations",
    indices = [Index(value = ["transactionId"])]
)
data class SplitAllocationEntity(
    @PrimaryKey val id: String,
    val transactionId: String,
    val categoryId: String,
    val subcategoryId: String? = null,
    val amountMinorUnits: Long,
    val notes: String = ""
)

@Entity(
    tableName = "ignored_sources",
    primaryKeys = ["sourceType", "sourceItemId"]
)
data class IgnoredSourceEntity(
    val sourceType: String,
    val sourceItemId: String,
    val reason: String = "User ignored",
    val senderOrLabel: String = "",
    val snippet: String = "",
    val ignoredAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "category_budgets")
data class BudgetEntity(
    @PrimaryKey val categoryId: String,
    val monthlyLimitMinorUnits: Long,
    val enabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bill_reminders",
    indices = [Index(value = ["nextDueAt"]), Index(value = ["kind"])]
)
data class BillReminderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val kind: String = "BILL", // BillKind name
    val amountMinorUnits: Long,
    val frequency: String = "MONTHLY", // BillFrequency name
    val dueDayOfMonth: Int = 1,
    val nextDueAt: Long,
    val accountLabel: String = "",
    val categoryId: String? = null,
    val remindDaysBefore: Int = 2,
    val autoPay: Boolean = false,
    val totalInstallments: Int? = null,
    val remainingInstallments: Int? = null,
    val source: String = "MANUAL", // MANUAL, AUTO_SMS, AUTO_DETECTED
    val notes: String = "",
    val isPaidThisCycle: Boolean = false,
    val lastPaidAt: Long? = null,
    val lastNotifiedAt: Long? = null,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
