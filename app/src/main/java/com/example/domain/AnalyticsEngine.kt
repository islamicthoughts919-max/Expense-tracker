package com.example.domain

import com.example.data.db.CategoryEntity
import com.example.data.db.SplitAllocationEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.BillKind
import com.example.data.model.PaymentMethod
import com.example.data.model.PeriodFilter
import com.example.data.model.PeriodRange
import com.example.data.model.PurchaseChannel
import com.example.data.model.ReviewStatus
import com.example.data.model.TransactionType
import java.util.Calendar
import kotlin.math.abs

data class CategoryBreakdownItem(
    val categoryId: String,
    val categoryName: String,
    val colorKey: String,
    val iconKey: String,
    val amountMinorUnits: Long,
    val previousAmountMinorUnits: Long,
    val sharePercent: Float,
    val count: Int
)

data class MerchantBreakdownItem(
    val merchantName: String,
    val totalMinorUnits: Long,
    val count: Int,
    val averageMinorUnits: Long,
    val lastTransactionAt: Long,
    val primaryChannel: PurchaseChannel,
    val primaryCategoryId: String?
)

data class ChannelBreakdownItem(
    val channel: PurchaseChannel,
    val totalMinorUnits: Long,
    val sharePercent: Float,
    val count: Int
)

data class PaymentMethodBreakdownItem(
    val method: PaymentMethod,
    val totalMinorUnits: Long,
    val sharePercent: Float,
    val count: Int
)

data class TimeBucketBar(
    val label: String,
    val startMillis: Long,
    val endMillis: Long,
    val expenseMinorUnits: Long,
    val incomeMinorUnits: Long
)

data class RecurringCandidate(
    val merchantName: String,
    val categoryId: String?,
    val averageAmountMinorUnits: Long,
    val intervalDays: Int,
    val occurrences: Int,
    val lastDateMillis: Long,
    val nextEstimatedMillis: Long,
    val kind: BillKind = BillKind.BILL,
    val accountLabel: String = "",
    val autoPay: Boolean = false
)

data class EvidenceInsight(
    val id: String,
    val title: String,
    val detail: String,
    val filterCategoryId: String? = null,
    val filterChannel: PurchaseChannel? = null,
    val filterDayStart: Long? = null,
    val filterDayEnd: Long? = null,
    val isPositive: Boolean = true
)

data class PeriodAnalytics(
    val range: PeriodRange,
    val grossExpenseMinor: Long,
    val refundsMinor: Long,
    val netExpenseMinor: Long,
    val incomeMinor: Long,
    val netCashFlowMinor: Long,
    val transfersMinor: Long,
    val selfTransfersMinor: Long = 0L,
    val cardBillPaymentsMinor: Long = 0L,
    val investmentsMinor: Long = 0L,
    val cashWithdrawalsMinor: Long,
    val previousGrossExpenseMinor: Long,
    val expenseDeltaPercent: Float?,
    val transactionCount: Int,
    val needsReviewCount: Int,
    val categoryBreakdown: List<CategoryBreakdownItem>,
    val merchantBreakdown: List<MerchantBreakdownItem>,
    val channelBreakdown: List<ChannelBreakdownItem>,
    val paymentMethodBreakdown: List<PaymentMethodBreakdownItem>,
    val trendBars: List<TimeBucketBar>,
    val insights: List<EvidenceInsight>,
    val recurringCandidates: List<RecurringCandidate>,
    val dailyTotals: Map<Int, Long>
)

object AnalyticsEngine {

    fun computePeriodRange(
        filter: PeriodFilter,
        customStart: Long? = null,
        customEnd: Long? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): PeriodRange {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }

        fun startOfDay(c: Calendar): Calendar = (c.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        fun endOfDay(c: Calendar): Calendar = (c.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }

        return when (filter) {
            PeriodFilter.TODAY -> {
                val s = startOfDay(cal)
                val e = endOfDay(cal)
                val ps = (s.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
                val pe = (e.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
                PeriodRange(s.timeInMillis, e.timeInMillis, "Today", ps.timeInMillis, pe.timeInMillis)
            }
            PeriodFilter.YESTERDAY -> {
                val y = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
                val s = startOfDay(y)
                val e = endOfDay(y)
                val ps = (s.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
                val pe = (e.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
                PeriodRange(s.timeInMillis, e.timeInMillis, "Yesterday", ps.timeInMillis, pe.timeInMillis)
            }
            PeriodFilter.THIS_WEEK -> {
                val s = startOfDay(cal).apply { firstDayOfWeek = Calendar.MONDAY; set(Calendar.DAY_OF_WEEK, Calendar.MONDAY) }
                val e = endOfDay((s.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 6) })
                val ps = (s.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -7) }
                val pe = (e.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -7) }
                PeriodRange(s.timeInMillis, e.timeInMillis, "This Week", ps.timeInMillis, pe.timeInMillis)
            }
            PeriodFilter.LAST_WEEK -> {
                val s = startOfDay(cal).apply {
                    firstDayOfWeek = Calendar.MONDAY
                    set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                    add(Calendar.DAY_OF_YEAR, -7)
                }
                val e = endOfDay((s.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 6) })
                val ps = (s.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -7) }
                val pe = (e.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -7) }
                PeriodRange(s.timeInMillis, e.timeInMillis, "Last Week", ps.timeInMillis, pe.timeInMillis)
            }
            PeriodFilter.THIS_MONTH -> {
                val s = startOfDay(cal).apply { set(Calendar.DAY_OF_MONTH, 1) }
                val e = endOfDay((s.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH)) })
                val ps = (s.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
                val pe = endOfDay((ps.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH)) })
                PeriodRange(s.timeInMillis, e.timeInMillis, "This Month", ps.timeInMillis, pe.timeInMillis)
            }
            PeriodFilter.LAST_MONTH -> {
                val lm = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, -1) }
                val s = startOfDay(lm)
                val e = endOfDay((lm.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH)) })
                val ps = (s.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
                val pe = endOfDay((ps.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH)) })
                PeriodRange(s.timeInMillis, e.timeInMillis, "Last Month", ps.timeInMillis, pe.timeInMillis)
            }
            PeriodFilter.THIS_YEAR -> {
                val s = startOfDay(cal).apply { set(Calendar.MONTH, Calendar.JANUARY); set(Calendar.DAY_OF_MONTH, 1) }
                val e = endOfDay(cal).apply { set(Calendar.MONTH, Calendar.DECEMBER); set(Calendar.DAY_OF_MONTH, 31) }
                val ps = (s.clone() as Calendar).apply { add(Calendar.YEAR, -1) }
                val pe = (e.clone() as Calendar).apply { add(Calendar.YEAR, -1) }
                PeriodRange(s.timeInMillis, e.timeInMillis, "This Year", ps.timeInMillis, pe.timeInMillis)
            }
            PeriodFilter.LAST_YEAR -> {
                val s = startOfDay(cal).apply { add(Calendar.YEAR, -1); set(Calendar.MONTH, Calendar.JANUARY); set(Calendar.DAY_OF_MONTH, 1) }
                val e = endOfDay(cal).apply { add(Calendar.YEAR, -1); set(Calendar.MONTH, Calendar.DECEMBER); set(Calendar.DAY_OF_MONTH, 31) }
                val ps = (s.clone() as Calendar).apply { add(Calendar.YEAR, -1) }
                val pe = (e.clone() as Calendar).apply { add(Calendar.YEAR, -1) }
                PeriodRange(s.timeInMillis, e.timeInMillis, "Last Year", ps.timeInMillis, pe.timeInMillis)
            }
            PeriodFilter.CUSTOM -> {
                val s = customStart ?: (nowMillis - 30L * 86_400_000L)
                val e = customEnd ?: nowMillis
                val span = (e - s).coerceAtLeast(86_400_000L)
                PeriodRange(
                    s, e,
                    "${CurrencyFormatter.formatShortDate(s)} – ${CurrencyFormatter.formatShortDate(e)}",
                    s - span, s - 1
                )
            }
        }
    }

    fun analyze(
        allTransactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        allSplits: List<SplitAllocationEntity>,
        range: PeriodRange
    ): PeriodAnalytics {
        val catMap = categories.associateBy { it.id }
        val splitMap = allSplits.groupBy { it.transactionId }

        val eligible = allTransactions.filter {
            !it.isDeleted &&
                !it.isExcludedFromAnalytics &&
                it.reviewStatus != ReviewStatus.IGNORED.name &&
                it.reviewStatus != ReviewStatus.DUPLICATE_CANDIDATE.name
        }

        val currentTxns = eligible.filter { it.transactionAt in range.startMillis..range.endMillis }
        val prevTxns = eligible.filter { it.transactionAt in range.previousStartMillis..range.previousEndMillis }

        fun parseType(s: String): TransactionType =
            runCatching { TransactionType.valueOf(s) }.getOrDefault(TransactionType.OTHER)

        var grossExpense = 0L
        var refunds = 0L
        var income = 0L
        var transfers = 0L
        var selfTransfers = 0L
        var cardBillPayments = 0L
        var investments = 0L
        var cashWithdrawals = 0L

        currentTxns.forEach { t ->
            when (parseType(t.transactionType)) {
                TransactionType.EXPENSE, TransactionType.FEE -> grossExpense += t.amountMinorUnits
                TransactionType.REFUND -> refunds += t.amountMinorUnits
                TransactionType.INCOME -> income += t.amountMinorUnits
                TransactionType.SELF_TRANSFER -> selfTransfers += t.amountMinorUnits
                TransactionType.CARD_BILL_PAYMENT -> cardBillPayments += t.amountMinorUnits
                TransactionType.TRANSFER -> transfers += t.amountMinorUnits
                TransactionType.INVESTMENT -> investments += t.amountMinorUnits
                TransactionType.CASH_WITHDRAWAL -> cashWithdrawals += t.amountMinorUnits
                TransactionType.REVERSAL, TransactionType.OTHER -> Unit
            }
        }

        val netExpense = (grossExpense - refunds).coerceAtLeast(0L)
        val netCashFlow = income - netExpense

        val prevGrossExpense = prevTxns
            .filter { parseType(it.transactionType).countsAsExpense }
            .sumOf { it.amountMinorUnits }

        val expenseDelta = if (prevGrossExpense > 0L) {
            ((grossExpense - prevGrossExpense).toFloat() / prevGrossExpense.toFloat()) * 100f
        } else null

        val needsReviewCount = allTransactions.count {
            !it.isDeleted &&
                (it.reviewStatus == ReviewStatus.NEEDS_REVIEW.name || it.reviewStatus == ReviewStatus.DUPLICATE_CANDIDATE.name)
        }

        // Category breakdown (respecting SplitAllocationEntity!)
        val catTotals = mutableMapOf<String, Long>()
        val catCounts = mutableMapOf<String, Int>()
        val prevCatTotals = mutableMapOf<String, Long>()

        fun accumulateCategory(txns: List<TransactionEntity>, totals: MutableMap<String, Long>, counts: MutableMap<String, Int>?) {
            for (t in txns) {
                if (!parseType(t.transactionType).countsAsExpense) continue
                val splits = splitMap[t.id]
                if (!splits.isNullOrEmpty()) {
                    for (sp in splits) {
                        val key = sp.categoryId
                        totals[key] = (totals[key] ?: 0L) + sp.amountMinorUnits
                        counts?.let { it[key] = (it[key] ?: 0) + 1 }
                    }
                } else {
                    val key = t.categoryId ?: "uncategorised"
                    totals[key] = (totals[key] ?: 0L) + t.amountMinorUnits
                    counts?.let { it[key] = (it[key] ?: 0) + 1 }
                }
            }
        }

        accumulateCategory(currentTxns, catTotals, catCounts)
        accumulateCategory(prevTxns, prevCatTotals, null)

        val categoryBreakdown = catTotals.entries
            .sortedByDescending { it.value }
            .map { (catId, amount) ->
                val cat = catMap[catId]
                CategoryBreakdownItem(
                    categoryId = catId,
                    categoryName = cat?.name ?: "Needs category",
                    colorKey = cat?.colorKey ?: "amber",
                    iconKey = cat?.iconKey ?: "category",
                    amountMinorUnits = amount,
                    previousAmountMinorUnits = prevCatTotals[catId] ?: 0L,
                    sharePercent = if (grossExpense > 0) (amount.toFloat() / grossExpense) * 100f else 0f,
                    count = catCounts[catId] ?: 0
                )
            }

        // Merchant breakdown (treats split payments as one purchase)
        val expenseTxns = currentTxns.filter { parseType(it.transactionType).countsAsExpense }
        val merchantBreakdown = expenseTxns
            .groupBy { it.merchantDisplayName.ifBlank { "Unknown" } }
            .map { (name, list) ->
                val total = list.sumOf { it.amountMinorUnits }
                val channel = list.groupingBy { runCatching { PurchaseChannel.valueOf(it.purchaseChannel) }.getOrDefault(PurchaseChannel.UNKNOWN) }
                    .eachCount().maxByOrNull { it.value }?.key ?: PurchaseChannel.UNKNOWN
                MerchantBreakdownItem(
                    merchantName = name,
                    totalMinorUnits = total,
                    count = list.size,
                    averageMinorUnits = if (list.isNotEmpty()) total / list.size else 0L,
                    lastTransactionAt = list.maxOf { it.transactionAt },
                    primaryChannel = channel,
                    primaryCategoryId = list.firstOrNull()?.categoryId
                )
            }
            .sortedByDescending { it.totalMinorUnits }

        // Channel breakdown
        val channelBreakdown = listOf(PurchaseChannel.ONLINE, PurchaseChannel.OFFLINE, PurchaseChannel.CASH, PurchaseChannel.UNKNOWN)
            .mapNotNull { ch ->
                val list = expenseTxns.filter {
                    val parsed = runCatching { PurchaseChannel.valueOf(it.purchaseChannel) }.getOrDefault(PurchaseChannel.UNKNOWN)
                    parsed == ch || (ch == PurchaseChannel.UNKNOWN && parsed == PurchaseChannel.NOT_APPLICABLE)
                }
                if (list.isEmpty()) null else {
                    val total = list.sumOf { it.amountMinorUnits }
                    ChannelBreakdownItem(
                        channel = ch,
                        totalMinorUnits = total,
                        sharePercent = if (grossExpense > 0) (total.toFloat() / grossExpense) * 100f else 0f,
                        count = list.size
                    )
                }
            }

        // Payment method breakdown
        val paymentBreakdown = expenseTxns
            .groupBy { runCatching { PaymentMethod.valueOf(it.paymentMethod) }.getOrDefault(PaymentMethod.UNKNOWN) }
            .map { (method, list) ->
                val total = list.sumOf { it.amountMinorUnits }
                PaymentMethodBreakdownItem(
                    method = method,
                    totalMinorUnits = total,
                    sharePercent = if (grossExpense > 0) (total.toFloat() / grossExpense) * 100f else 0f,
                    count = list.size
                )
            }
            .sortedByDescending { it.totalMinorUnits }

        // Trend bars (6 monthly buckets for month/year views, or 6 slices for shorter ranges)
        val trendBars = buildTrendBars(eligible, currentTxns, range)

        // Daily totals map for calendar heatmap (keyed by YYYYMMDD integer)
        val dailyTotals = mutableMapOf<Int, Long>()
        for (t in eligible) {
            if (!parseType(t.transactionType).countsAsExpense) continue
            val c = Calendar.getInstance().apply { timeInMillis = t.transactionAt }
            val key = c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
            dailyTotals[key] = (dailyTotals[key] ?: 0L) + t.amountMinorUnits
        }

        val insights = buildEvidenceInsights(
            grossExpense = grossExpense,
            categoryBreakdown = categoryBreakdown,
            channelBreakdown = channelBreakdown,
            expenseTxns = expenseTxns,
            rangeLabel = range.label
        )

        val recurring = detectRecurring(eligible)

        return PeriodAnalytics(
            range = range,
            grossExpenseMinor = grossExpense,
            refundsMinor = refunds,
            netExpenseMinor = netExpense,
            incomeMinor = income,
            netCashFlowMinor = netCashFlow,
            transfersMinor = transfers,
            selfTransfersMinor = selfTransfers,
            cardBillPaymentsMinor = cardBillPayments,
            investmentsMinor = investments,
            cashWithdrawalsMinor = cashWithdrawals,
            previousGrossExpenseMinor = prevGrossExpense,
            expenseDeltaPercent = expenseDelta,
            transactionCount = currentTxns.size,
            needsReviewCount = needsReviewCount,
            categoryBreakdown = categoryBreakdown,
            merchantBreakdown = merchantBreakdown,
            channelBreakdown = channelBreakdown,
            paymentMethodBreakdown = paymentBreakdown,
            trendBars = trendBars,
            insights = insights,
            recurringCandidates = recurring,
            dailyTotals = dailyTotals
        )
    }

    private fun buildTrendBars(
        allEligible: List<TransactionEntity>,
        currentTxns: List<TransactionEntity>,
        range: PeriodRange
    ): List<TimeBucketBar> {
        val isMonthView = range.label == "This Month" || range.label == "Last Month"
        if (isMonthView) {
            val monthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            val endCal = Calendar.getInstance().apply {
                timeInMillis = range.endMillis
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return (5 downTo 0).map { offset ->
                val ms = (endCal.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
                val me = (ms.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }
                val slice = allEligible.filter { it.transactionAt in ms.timeInMillis..me.timeInMillis }
                val exp = slice.filter { runCatching { TransactionType.valueOf(it.transactionType) }.getOrNull()?.countsAsExpense == true }
                    .sumOf { it.amountMinorUnits }
                val inc = slice.filter { it.transactionType == TransactionType.INCOME.name }
                    .sumOf { it.amountMinorUnits }
                val lbl = "${monthNames[ms.get(Calendar.MONTH)]}\n${ms.get(Calendar.YEAR)}"
                TimeBucketBar(lbl, ms.timeInMillis, me.timeInMillis, exp, inc)
            }
        }
        val bucketCount = 6
        val totalSpan = (range.endMillis - range.startMillis).coerceAtLeast(1L)
        val step = (totalSpan + bucketCount - 1) / bucketCount
        return (0 until bucketCount).map { i ->
            val bs = range.startMillis + i * step
            val be = if (i == bucketCount - 1) range.endMillis else (bs + step - 1)
            val slice = currentTxns.filter { it.transactionAt in bs..be }
            val exp = slice.filter { runCatching { TransactionType.valueOf(it.transactionType) }.getOrNull()?.countsAsExpense == true }
                .sumOf { it.amountMinorUnits }
            val inc = slice.filter { it.transactionType == TransactionType.INCOME.name }
                .sumOf { it.amountMinorUnits }
            val label = CurrencyFormatter.formatShortDate(bs).split(" ").first()
            TimeBucketBar(label, bs, be, exp, inc)
        }
    }

    private fun buildEvidenceInsights(
        grossExpense: Long,
        categoryBreakdown: List<CategoryBreakdownItem>,
        channelBreakdown: List<ChannelBreakdownItem>,
        expenseTxns: List<TransactionEntity>,
        rangeLabel: String
    ): List<EvidenceInsight> {
        if (grossExpense <= 0L) return emptyList()
        val list = mutableListOf<EvidenceInsight>()

        // 1. Category comparison vs previous period
        categoryBreakdown.firstOrNull { it.previousAmountMinorUnits > 0 && it.amountMinorUnits > 0 }?.let { top ->
            val pct = (((top.amountMinorUnits - top.previousAmountMinorUnits).toFloat() / top.previousAmountMinorUnits) * 100f).toInt()
            if (abs(pct) >= 5) {
                val direction = if (pct > 0) "higher" else "lower"
                list.add(
                    EvidenceInsight(
                        id = "cat_cmp_${top.categoryId}",
                        title = "${top.categoryName} is ${abs(pct)}% $direction",
                        detail = "${CurrencyFormatter.format(top.amountMinorUnits, showDecimals = false)} vs ${CurrencyFormatter.format(top.previousAmountMinorUnits, showDecimals = false)} in previous period",
                        filterCategoryId = top.categoryId,
                        isPositive = pct <= 0
                    )
                )
            }
        }

        // 2. Online spending share
        channelBreakdown.firstOrNull { it.channel == PurchaseChannel.ONLINE && it.totalMinorUnits > 0 }?.let { online ->
            list.add(
                EvidenceInsight(
                    id = "online_share",
                    title = "Online accounts for ${online.sharePercent.toInt()}% of spending",
                    detail = "${CurrencyFormatter.format(online.totalMinorUnits, showDecimals = false)} across ${online.count} online transactions ($rangeLabel)",
                    filterChannel = PurchaseChannel.ONLINE,
                    isPositive = true
                )
            )
        }

        // 3. Highest-spend day
        val byDay = expenseTxns.groupBy { t ->
            Calendar.getInstance().apply {
                timeInMillis = t.transactionAt
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
        byDay.maxByOrNull { (_, items) -> items.sumOf { it.amountMinorUnits } }?.let { (dayStart, items) ->
            val total = items.sumOf { it.amountMinorUnits }
            list.add(
                EvidenceInsight(
                    id = "peak_day",
                    title = "Peak day: ${CurrencyFormatter.formatShortDate(dayStart)}",
                    detail = "${CurrencyFormatter.format(total, showDecimals = false)} spent across ${items.size} transactions",
                    filterDayStart = dayStart,
                    filterDayEnd = dayStart + 86_399_999L,
                    isPositive = false
                )
            )
        }

        return list
    }

    private fun detectRecurring(transactions: List<TransactionEntity>): List<RecurringCandidate> {
        val eligible = transactions.filter {
            val type = runCatching { TransactionType.valueOf(it.transactionType) }.getOrNull()
            type?.countsAsExpense == true || type == TransactionType.INVESTMENT
        }
        val groupedResults = eligible
            .groupBy { it.merchantDisplayName.trim().lowercase() }
            .mapNotNull { (_, items) ->
                if (items.size < 2) return@mapNotNull null
                val sorted = items.sortedBy { it.transactionAt }
                val intervals = sorted.zipWithNext { a, b -> ((b.transactionAt - a.transactionAt) / 86_400_000L).toInt() }
                val avgInterval = intervals.average().toInt()
                if (avgInterval !in 20..40 && avgInterval !in 6..9 && avgInterval !in 80..100 && avgInterval !in 350..380) return@mapNotNull null
                val avgAmt = items.map { it.amountMinorUnits }.average().toLong()
                val withinVariance = items.all { abs(it.amountMinorUnits - avgAmt) <= (avgAmt * 0.25).coerceAtLeast(100_00.0) }
                if (!withinVariance) return@mapNotNull null
                val last = sorted.last()
                val kind = classifyRecurringKind(last)
                RecurringCandidate(
                    merchantName = last.merchantDisplayName,
                    categoryId = last.categoryId,
                    averageAmountMinorUnits = avgAmt,
                    intervalDays = avgInterval,
                    occurrences = items.size,
                    lastDateMillis = last.transactionAt,
                    nextEstimatedMillis = last.transactionAt + avgInterval * 86_400_000L,
                    kind = kind,
                    accountLabel = last.accountLabel,
                    autoPay = last.paymentMethod == PaymentMethod.AUTO_DEBIT.name
                )
            }

        // Also surface single clear EMI / Loan / Subscription auto-debits so users see them right away
        val seenNames = groupedResults.map { it.merchantName.trim().lowercase() }.toSet()
        val singleClearSignals = eligible.filter { t ->
            val name = t.merchantDisplayName.trim().lowercase()
            if (name in seenNames) return@filter false
            val text = "${t.merchantDisplayName} ${t.description}".lowercase()
            text.contains(" emi") || text.startsWith("emi ") || text.contains("bajaj finserv") ||
                text.contains("home loan") || text.contains("car loan") || text.contains("personal loan") ||
                text.contains("nach") || text.contains("ecs debit") || t.paymentMethod == PaymentMethod.AUTO_DEBIT.name
        }.distinctBy { it.merchantDisplayName.trim().lowercase() }
            .map { t ->
                RecurringCandidate(
                    merchantName = t.merchantDisplayName,
                    categoryId = t.categoryId,
                    averageAmountMinorUnits = t.amountMinorUnits,
                    intervalDays = 30,
                    occurrences = 1,
                    lastDateMillis = t.transactionAt,
                    nextEstimatedMillis = t.transactionAt + 30L * 86_400_000L,
                    kind = classifyRecurringKind(t),
                    accountLabel = t.accountLabel,
                    autoPay = t.paymentMethod == PaymentMethod.AUTO_DEBIT.name || t.description.contains("nach", ignoreCase = true)
                )
            }

        return (groupedResults + singleClearSignals).sortedBy { it.nextEstimatedMillis }
    }

    private fun classifyRecurringKind(t: TransactionEntity): BillKind {
        val text = "${t.merchantDisplayName} ${t.description}".lowercase()
        return when {
            t.transactionType == TransactionType.INVESTMENT.name || text.contains("sip") || text.contains("gold") -> BillKind.INVESTMENT
            text.contains("emi") || text.contains("loan") || text.contains("bajaj finserv") || text.contains("nach") -> BillKind.EMI
            text.contains("rent") -> BillKind.RENT
            text.contains("insurance") || text.contains("premium") || text.contains("lic") -> BillKind.INSURANCE
            text.contains("netflix") || text.contains("spotify") || text.contains("prime") ||
                text.contains("hotstar") || text.contains("youtube") || text.contains("icloud") ||
                text.contains("google one") || text.contains("subscription") ||
                t.categoryId == "cat_entertainment" -> BillKind.SUBSCRIPTION
            else -> BillKind.BILL
        }
    }
}
