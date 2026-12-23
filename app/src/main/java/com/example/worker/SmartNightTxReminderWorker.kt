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
import com.example.core.util.toIsoDate
import com.example.core.util.todayIsoDate
import com.example.notification.LifeLedgerNotificationChannels
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Smart night reminder that only notifies when NO transaction has been recorded today.
 */
class SmartNightTxReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? LifeLedgerApp ?: return Result.success()
        val prefs = app.container.preferencesStore.preferences.first()
        if (!prefs.nightTxReminderEnabled) return Result.success()

        val todayIso = todayIsoDate()
        val hasAnyTransactionToday = app.container.database
            .transactionDao()
            .getAllOnce()
            .any { toIsoDate(it.occurredAt) == todayIso }

        if (hasAnyTransactionToday) return Result.success()

        LifeLedgerNotificationChannels.ensureCreated(applicationContext)
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
            ?: return Result.success()

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_QUICK_ADD_MODE, "TRANSACTION")
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            81_000,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(
            applicationContext,
            LifeLedgerNotificationChannels.CHANNEL_JOURNAL
        )
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Belum ada catatan transaksi hari ini")
            .setContentText("Yuk luangkan 1 menit untuk mencatat pengeluaran atau pemasukan hari ini.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        nm.notify(81_001, notification)
        return Result.success()
    }
}

object SmartNightTxReminderScheduler {
    private const val WORK_NAME = "lifeledger_smart_night_tx_reminder"

    fun applySchedule(context: Context, enabled: Boolean, timeHm: String = "20:30") {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val parts = timeHm.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 20
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 30

        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
        }
        val delay = (next.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
        val req = PeriodicWorkRequestBuilder<SmartNightTxReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
    }
}
