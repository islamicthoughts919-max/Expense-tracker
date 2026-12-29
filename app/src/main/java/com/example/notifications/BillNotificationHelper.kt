package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.db.BillReminderEntity
import com.example.domain.CurrencyFormatter

object BillNotificationHelper {
    const val CHANNEL_BILLS = "bill_reminders"
    const val CHANNEL_BUDGETS = "budget_alerts"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val billsChannel = NotificationChannel(
                CHANNEL_BILLS,
                "Bills & EMI Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts before credit card bills, EMIs, subscriptions, and utilities are due"
            }
            val budgetChannel = NotificationChannel(
                CHANNEL_BUDGETS,
                "Budget Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Optional alerts when spending crosses 80% or 100% of a monthly budget"
            }
            nm.createNotificationChannel(billsChannel)
            nm.createNotificationChannel(budgetChannel)
        }
    }

    fun hasPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun notifyBill(context: Context, bill: BillReminderEntity, daysUntilDue: Int) {
        if (!hasPermission(context)) return
        ensureChannels(context)

        val amount = CurrencyFormatter.format(bill.amountMinorUnits, showDecimals = false)
        val timingText = when {
            daysUntilDue < 0 -> "Overdue by ${-daysUntilDue} day${if (daysUntilDue == -1) "" else "s"}"
            daysUntilDue == 0 -> "Due today"
            daysUntilDue == 1 -> "Due tomorrow"
            else -> "Due in $daysUntilDue days"
        }
        val extra = if (bill.autoPay) " · Auto-pay enabled" else ""
        val content = "$amount · $timingText$extra"

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            bill.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_BILLS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(bill.title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(bill.id.hashCode(), notification)
        }
    }

    fun notifyBudgetWarning(context: Context, categoryId: String, categoryName: String, percentUsed: Int, spentMinor: Long, limitMinor: Long) {
        if (!hasPermission(context)) return
        ensureChannels(context)

        val title = if (percentUsed >= 100) "$categoryName budget exceeded" else "$categoryName budget at $percentUsed%"
        val text = "${CurrencyFormatter.format(spentMinor, showDecimals = false)} of ${CurrencyFormatter.format(limitMinor, showDecimals = false)} spent this month."

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            categoryId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_BUDGETS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(("budget_$categoryId").hashCode(), notification)
        }
    }

    fun sendTestNotification(context: Context): Boolean {
        if (!hasPermission(context)) return false
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            9001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_BILLS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("ExpenseLens reminders are active")
            .setContentText("You'll be alerted before upcoming bills, EMIs, and credit card due dates.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        return runCatching {
            NotificationManagerCompat.from(context).notify(9001, notification)
            true
        }.getOrDefault(false)
    }
}
