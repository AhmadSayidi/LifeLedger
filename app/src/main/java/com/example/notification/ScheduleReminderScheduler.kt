package com.example.notification

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.LifeLedgerApp
import com.example.MainActivity
import com.example.R
import com.example.core.util.formatDateTime
import com.example.data.local.entity.ScheduleEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object ScheduleReminderScheduler {
    const val ACTION_SCHEDULE_REMINDER = "com.example.lifeledger.ACTION_SCHEDULE_REMINDER"
    const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
    const val EXTRA_SCHEDULE_TITLE = "extra_schedule_title"
    const val EXTRA_SCHEDULE_DESC = "extra_schedule_desc"
    const val EXTRA_SCHEDULE_START = "extra_schedule_start"

    private fun requestCode(scheduleId: Long): Int = 50_000 + scheduleId.toInt()

    fun scheduleReminder(context: Context, schedule: ScheduleEntity): Boolean {
        val minutesBefore = schedule.reminderMinutesBefore
        if (schedule.isCompleted || minutesBefore == null) {
            cancelReminder(context, schedule.id)
            return false
        }

        val triggerAt = schedule.startTime - (minutesBefore * 60_000L)
        if (triggerAt <= System.currentTimeMillis() + 1_000L) {
            cancelReminder(context, schedule.id)
            return false
        }

        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        val intent = Intent(context, ScheduleReminderReceiver::class.java).apply {
            action = ACTION_SCHEDULE_REMINDER
            putExtra(EXTRA_SCHEDULE_ID, schedule.id)
            putExtra(EXTRA_SCHEDULE_TITLE, schedule.title)
            putExtra(EXTRA_SCHEDULE_DESC, schedule.description)
            putExtra(EXTRA_SCHEDULE_START, schedule.startTime)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode(schedule.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return try {
            if (HabitAlarmScheduler.canScheduleExactAlarms(context)) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
            true
        } catch (se: SecurityException) {
            Log.w("ScheduleReminder", "Exact alarm blocked, using fallback: ${se.message}")
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            false
        }
    }

    fun cancelReminder(context: Context, scheduleId: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, ScheduleReminderReceiver::class.java).apply {
            action = ACTION_SCHEDULE_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode(scheduleId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    suspend fun rescheduleAllActive(context: Context) {
        val app = context.applicationContext as? LifeLedgerApp ?: return
        val schedules = app.container.database.scheduleDao().observeAll().first()
        schedules.forEach { sch ->
            if (!sch.isCompleted && sch.reminderMinutesBefore != null) {
                scheduleReminder(context.applicationContext, sch)
            }
        }
    }
}

class ScheduleReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        LifeLedgerNotificationChannels.ensureCreated(appContext)

        when (intent.action) {
            ScheduleReminderScheduler.ACTION_SCHEDULE_REMINDER -> {
                val id = intent.getLongExtra(ScheduleReminderScheduler.EXTRA_SCHEDULE_ID, -1L)
                if (id <= 0L) return
                val title = intent.getStringExtra(ScheduleReminderScheduler.EXTRA_SCHEDULE_TITLE) ?: "Pengingat Jadwal"
                val desc = intent.getStringExtra(ScheduleReminderScheduler.EXTRA_SCHEDULE_DESC).orEmpty()
                val startTime = intent.getLongExtra(ScheduleReminderScheduler.EXTRA_SCHEDULE_START, System.currentTimeMillis())

                val openIntent = Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val openPi = PendingIntent.getActivity(
                    appContext,
                    60_000 + id.toInt(),
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val body = buildString {
                    append(formatDateTime(startTime))
                    if (desc.isNotBlank()) append(" • $desc")
                }

                val notification = NotificationCompat.Builder(appContext, LifeLedgerNotificationChannels.CHANNEL_SCHEDULES)
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .setContentTitle("📅 $title")
                    .setContentText(body)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(openPi)
                    .build()

                appContext.getSystemService(NotificationManager::class.java)
                    ?.notify(60_000 + id.toInt(), notification)
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        ScheduleReminderScheduler.rescheduleAllActive(appContext)
                    } catch (e: Exception) {
                        Log.w("ScheduleReminder", "Boot reschedule failed: ${e.message}")
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}
