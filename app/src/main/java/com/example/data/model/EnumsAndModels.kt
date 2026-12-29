package com.example.data.model

enum class TransactionType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income"),
    REFUND("Refund"),
    TRANSFER("Transfer"),
    CASH_WITHDRAWAL("Cash Withdrawal"),
    FEE("Bank Fee"),
    REVERSAL("Reversal"),
    OTHER("Other");

    val countsAsExpense: Boolean
        get() = this == EXPENSE || this == FEE

    val countsAsIncome: Boolean
        get() = this == INCOME
}

enum class PurchaseChannel(val label: String) {
    ONLINE("Online"),
    OFFLINE("Offline"),
    CASH("Cash"),
    UNKNOWN("Unknown"),
    NOT_APPLICABLE("N/A")
}

enum class PaymentMethod(val label: String) {
    UPI("UPI"),
    DEBIT_CARD("Debit Card"),
    CREDIT_CARD("Credit Card"),
    NET_BANKING("Net Banking"),
    WALLET("Wallet"),
    CASH("Cash"),
    BANK_TRANSFER("Bank Transfer"),
    AUTO_DEBIT("Auto-debit"),
    CHEQUE("Cheque"),
    UNKNOWN("Unknown")
}

enum class MerchantType(val label: String) {
    STORE("Store"),
    SUPERMARKET("Supermarket"),
    RESTAURANT("Restaurant"),
    FOOD_DELIVERY("Food Delivery"),
    UTILITY_PROVIDER("Utility Provider"),
    TRANSPORT_PROVIDER("Transport"),
    FUEL_STATION("Fuel Station"),
    MARKETPLACE("Marketplace"),
    SUBSCRIPTION("Subscription"),
    PHARMACY("Pharmacy"),
    EDUCATION("Education"),
    INDIVIDUAL("Individual"),
    BANK("Bank"),
    EMPLOYER("Employer"),
    UNKNOWN("Unknown")
}

enum class ReviewStatus(val label: String) {
    CONFIRMED("Confirmed"),
    NEEDS_REVIEW("Needs Review"),
    IGNORED("Ignored"),
    DUPLICATE_CANDIDATE("Duplicate")
}

enum class SourceType(val label: String) {
    SMS("SMS"),
    GMAIL("Gmail"),
    STATEMENT("Statement"),
    MANUAL("Manual")
}

enum class ChangeOrigin(val label: String) {
    DETECTED("Auto-detected"),
    PARSER_UPDATE("Parser update"),
    RULE_APPLIED("Merchant rule"),
    USER("Manual edit"),
    SAMPLE("Sample seed")
}

enum class SyncStatus(val label: String) {
    IDLE("Idle"),
    SYNCING("Syncing"),
    SUCCESS("Up to date"),
    PARTIAL("Partial"),
    FAILED("Failed"),
    PERMISSION_REQUIRED("Permission needed"),
    NOT_CONNECTED("Not connected")
}

enum class SyncTrigger(val label: String) {
    AUTOMATIC("Automatic"),
    MANUAL("Manual"),
    INITIAL_IMPORT("Initial import"),
    RETRY("Retry")
}

enum class PeriodFilter(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    THIS_WEEK("This Week"),
    LAST_WEEK("Last Week"),
    THIS_MONTH("This Month"),
    LAST_MONTH("Last Month"),
    THIS_YEAR("This Year"),
    LAST_YEAR("Last Year"),
    CUSTOM("Custom")
}

enum class SortOrder(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    HIGHEST("Highest"),
    LOWEST("Lowest")
}

enum class InitialImportRange(val label: String, val daysBack: Int?) {
    DAYS_7("7 days", 7),
    DAYS_30("30 days", 30),
    DAYS_90("90 days", 90),
    DAYS_180("180 days", 180),
    YEAR_1("1 year", 365),
    ALL("All history", null)
}

enum class SyncIntervalOption(val label: String, val minutes: Long) {
    MIN_15("15 min", 15),
    MIN_30("30 min", 30),
    HOUR_1("1 hour", 60),
    HOUR_3("3 hours", 180),
    HOUR_6("6 hours", 360)
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

data class PeriodRange(
    val startMillis: Long,
    val endMillis: Long,
    val label: String,
    val previousStartMillis: Long,
    val previousEndMillis: Long
)

data class TransactionFilters(
    val query: String = "",
    val type: TransactionType? = null,
    val categoryId: String? = null,
    val merchant: String? = null,
    val channel: PurchaseChannel? = null,
    val paymentMethod: PaymentMethod? = null,
    val source: SourceType? = null,
    val reviewStatus: ReviewStatus? = null,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val minAmountMinor: Long? = null,
    val maxAmountMinor: Long? = null,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val includeSample: Boolean = true
) {
    val activeFilterCount: Int
        get() = listOfNotNull(
            type, categoryId, merchant, channel, paymentMethod, source,
            reviewStatus, minAmountMinor, maxAmountMinor
        ).size + if (customStartMillis != null || customEndMillis != null) 1 else 0
}
