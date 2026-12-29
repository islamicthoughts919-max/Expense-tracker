package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.ExpenseLensApp
import com.example.data.model.PeriodFilter
import com.example.domain.AnalyticsEngine
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

class BillReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? ExpenseLensApp ?: return Result.failure()
        val prefs = app.container.preferences.preferencesFlow.first()
        val db = app.container.database
        val now = System.currentTimeMillis()

        if (prefs.billRemindersEnabled && BillNotificationHelper.hasPermission(applicationContext)) {
            val bills = db.billReminderDao().getAll()
            val todayStart = startOfDay(now)
            for (bill in bills) {
                if (!bill.enabled || bill.isPaidThisCycle) continue
                val alreadyNotifiedToday = (bill.lastNotifiedAt ?: 0L) >= todayStart
                if (alreadyNotifiedToday) continue
                val daysUntilDue = ((startOfDay(bill.nextDueAt) - todayStart) / 86_400_000L).toInt()
                if (daysUntilDue <= bill.remindDaysBefore) {
                    BillNotificationHelper.notifyBill(applicationContext, bill, daysUntilDue)
                    db.billReminderDao().upsert(bill.copy(lastNotifiedAt = now))
                }
            }
        }

        if (prefs.budgetAlertsEnabled && BillNotificationHelper.hasPermission(applicationContext)) {
            val budgets = db.budgetDao().getAll().filter { it.enabled && it.monthlyLimitMinorUnits > 0L }
            if (budgets.isNotEmpty()) {
                val txns = db.transactionDao().getAllActive()
                val cats = db.categoryDao().getAll()
                val splits = db.splitDao().getAll()
                val range = AnalyticsEngine.computePeriodRange(PeriodFilter.THIS_MONTH, nowMillis = now)
                val analytics = AnalyticsEngine.analyze(txns, cats, splits, range)
                val spentMap = analytics.categoryBreakdown.associate { it.categoryId to it.amountMinorUnits }
                val catMap = cats.associateBy { it.id }

                for (b in budgets) {
                    val spent = spentMap[b.categoryId] ?: 0L
                    val pct = ((spent.toFloat() / b.monthlyLimitMinorUnits.toFloat()) * 100f).toInt()
                    if (pct >= 80) {
                        val name = catMap[b.categoryId]?.name ?: "Category"
                        BillNotificationHelper.notifyBudgetWarning(
                            applicationContext, b.categoryId, name, pct, spent, b.monthlyLimitMinorUnits
                        )
                    }
                }
            }
        }

        return Result.success()
    }

    private fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    companion object {
        private const val UNIQUE_WORK_NAME = "expenselens_bill_reminders"

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<BillReminderWorker>(12, TimeUnit.HOURS).build()
            wm.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
