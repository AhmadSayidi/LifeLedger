package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.LifeLedgerApp
import com.example.core.util.LocalDownloadsWriter
import com.example.core.util.todayIsoDate
import java.util.Calendar
import java.util.concurrent.TimeUnit

class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? LifeLedgerApp ?: return Result.failure()
        return try {
            val (json, _) = app.container.backupManager.buildBackupJson()
            val fileName = "lifeledger_auto_backup_${todayIsoDate()}.json"
            val writeResult = LocalDownloadsWriter.writeText(
                context = applicationContext,
                fileName = fileName,
                mimeType = "application/json",
                content = json
            )
            val path = writeResult.getOrElse { return Result.retry() }
            app.container.preferencesStore.recordAutoBackup(System.currentTimeMillis(), path)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

object AutoBackupScheduler {
    private const val WORK_NAME = "lifeledger_auto_backup_work"

    fun applySchedule(context: Context, mode: String) {
        val wm = WorkManager.getInstance(context.applicationContext)
        when (mode.uppercase()) {
            "DAILY" -> {
                val delayMillis = computeDelayUntilNextHour(targetHour = 22, targetDayOfWeek = null)
                val req = PeriodicWorkRequestBuilder<AutoBackupWorker>(24, TimeUnit.HOURS)
                    .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                    .build()
                wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
            }
            "WEEKLY" -> {
                val delayMillis = computeDelayUntilNextHour(targetHour = 22, targetDayOfWeek = Calendar.SUNDAY)
                val req = PeriodicWorkRequestBuilder<AutoBackupWorker>(7, TimeUnit.DAYS)
                    .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                    .build()
                wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
            }
            else -> wm.cancelUniqueWork(WORK_NAME)
        }
    }

    private fun computeDelayUntilNextHour(targetHour: Int, targetDayOfWeek: Int?): Long {
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, targetHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (targetDayOfWeek != null) {
                set(Calendar.DAY_OF_WEEK, targetDayOfWeek)
                if (timeInMillis <= now.timeInMillis) add(Calendar.WEEK_OF_YEAR, 1)
            } else {
                if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return (next.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
    }
}
