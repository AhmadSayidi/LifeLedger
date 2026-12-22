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
import com.example.core.util.DailySummaryBuilder
import com.example.core.util.formatRupiah
import com.example.core.util.todayIsoDate
import com.example.notification.LifeLedgerNotificationChannels
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

class DailySummaryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? LifeLedgerApp ?: return Result.success()
        val prefs = app.container.preferencesStore.preferences.first()
        if (!prefs.dailySummaryNotifEnabled) return Result.success()

        val db = app.container.database
        val today = todayIsoDate()
        val summary = DailySummaryBuilder.build(
            isoDate = today,
            transactions = db.transactionDao().getAllOnce(),
            pulsaTransactions = db.pulsaTransactionDao().getAllOnce(),
            habits = db.habitDao().getAllHabitsOnce(),
            habitLogs = db.habitDao().getAllLogsOnce(),
            latestMoodToday = db.moodLogDao().getForDate(today)
        )

        LifeLedgerNotificationChannels.ensureCreated(applicationContext)
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
            ?: return Result.success()

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_DAILY_SUMMARY, true)
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            80_000,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val shortText = "Masuk ${formatRupiah(summary.incomeToday)} • Keluar ${formatRupiah(summary.expenseToday)} • Habit ${summary.habitsDone}/${summary.habitsTotal}"
        val expandedText = DailySummaryBuilder.formatAsPlainText(summary)

        val notification = NotificationCompat.Builder(applicationContext, LifeLedgerNotificationChannels.CHANNEL_JOURNAL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Rekap Hari Ini & Tutup Buku")
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        nm.notify(80_001, notification)
        return Result.success()
    }
}

object DailySummaryScheduler {
    private const val WORK_NAME = "lifeledger_daily_summary_2100"

    fun applySchedule(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 21)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
        }
        val delay = (next.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
        val req = PeriodicWorkRequestBuilder<DailySummaryWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
    }
}
