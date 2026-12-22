package com.example.worker

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.LifeLedgerApp
import com.example.MainActivity
import com.example.R
import com.example.core.util.formatRupiah
import com.example.core.util.todayIsoDate
import com.example.notification.LifeLedgerNotificationChannels
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

class RecurringBillReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? LifeLedgerApp ?: return Result.success()
        val prefs = app.container.preferencesStore.preferences.first()
        if (!prefs.recurringBillsEnabled) return Result.success()

        val monthKey = todayIsoDate().take(7)
        val todayDay = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        val bills = app.container.database.recurringBillDao().getAllOnce()
            .filter { bill ->
                bill.isActive &&
                    bill.lastPaidMonthKey != monthKey &&
                    (bill.dueDayOfMonth - todayDay) in 0..3
            }

        if (bills.isEmpty()) return Result.success()

        LifeLedgerNotificationChannels.ensureCreated(applicationContext)
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
            ?: return Result.success()

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            70_000,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = if (bills.size == 1) {
            val b = bills.first()
            val diff = b.dueDayOfMonth - todayDay
            val whenLbl = if (diff == 0) "hari ini" else "H-$diff"
            "${b.name} (${formatRupiah(b.amount)}) jatuh tempo $whenLbl."
        } else {
            "${bills.size} tagihan rutin jatuh tempo dalam 3 hari ke depan."
        }

        val notification = NotificationCompat.Builder(applicationContext, LifeLedgerNotificationChannels.CHANNEL_SCHEDULES)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Pengingat Tagihan Rutin")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        nm.notify(70_001, notification)
        return Result.success()
    }
}

object RecurringBillReminderScheduler {
    private const val WORK_NAME = "lifeledger_recurring_bills_check"

    fun applySchedule(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (enabled) {
            val req = PeriodicWorkRequestBuilder<RecurringBillReminderWorker>(24, TimeUnit.HOURS)
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
        } else {
            wm.cancelUniqueWork(WORK_NAME)
        }
    }
}
