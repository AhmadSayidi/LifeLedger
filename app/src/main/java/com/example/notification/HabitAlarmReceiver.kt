package com.example.notification

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.LifeLedgerApp
import com.example.R
import com.example.core.util.todayIsoDate
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class HabitAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        LifeLedgerNotificationChannels.ensureCreated(appContext)

        when (intent.action) {
            ACTION_TRIGGER_ALARM -> handleTriggerAlarm(appContext, intent)
            ACTION_COMPLETE_HABIT -> handleCompleteHabit(appContext, intent)
            ACTION_SNOOZE_HABIT -> handleSnoozeHabit(appContext, intent)
            ACTION_DISMISS_ALARM -> handleDismissAlarm(appContext, intent)
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> handleBootOrTimeChanged(appContext)
        }
    }

    private fun handleTriggerAlarm(context: Context, intent: Intent) {
        val habitId = intent.getLongExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, -1L)
        if (habitId <= 0L) return
        val habitName = intent.getStringExtra(HabitAlarmScheduler.EXTRA_HABIT_NAME) ?: "Kebiasaan Harian"
        val habitTime = intent.getStringExtra(HabitAlarmScheduler.EXTRA_HABIT_TIME) ?: ""
        val soundEnabled = intent.getBooleanExtra(HabitAlarmScheduler.EXTRA_SOUND_ENABLED, true)
        val vibrateEnabled = intent.getBooleanExtra(HabitAlarmScheduler.EXTRA_VIBRATE_ENABLED, true)
        val isSnooze = intent.getBooleanExtra(HabitAlarmScheduler.EXTRA_IS_SNOOZE, false)

        showAlarmNotification(
            context = context,
            habitId = habitId,
            habitName = habitName,
            habitTime = habitTime,
            soundEnabled = soundEnabled,
            vibrateEnabled = vibrateEnabled
        )

        // Schedule next repeating alarm occurrence automatically
        if (!isSnooze) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val app = context as? LifeLedgerApp
                    val habit = app?.container?.database?.habitDao()?.getHabitById(habitId)
                    if (habit != null && habit.alarmEnabled && !habit.isArchived) {
                        HabitAlarmScheduler.scheduleHabitAlarm(context, habit)
                    }
                } catch (e: Exception) {
                    Log.w("HabitAlarmReceiver", "Failed to reschedule next alarm: ${e.message}")
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    private fun showAlarmNotification(
        context: Context,
        habitId: Long,
        habitName: String,
        habitTime: String,
        soundEnabled: Boolean,
        vibrateEnabled: Boolean
    ) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val notifId = notificationId(habitId)

        val fullScreenIntent = Intent(context, HabitAlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, habitId)
            putExtra(HabitAlarmScheduler.EXTRA_HABIT_NAME, habitName)
            putExtra(HabitAlarmScheduler.EXTRA_HABIT_TIME, habitTime)
            putExtra(HabitAlarmScheduler.EXTRA_SOUND_ENABLED, soundEnabled)
            putExtra(HabitAlarmScheduler.EXTRA_VIBRATE_ENABLED, vibrateEnabled)
        }
        val fullScreenPi = PendingIntent.getActivity(
            context,
            notifId,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val completeIntent = Intent(context, HabitAlarmReceiver::class.java).apply {
            action = ACTION_COMPLETE_HABIT
            putExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, habitId)
        }
        val completePi = PendingIntent.getBroadcast(
            context,
            notifId + 1000,
            completeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, HabitAlarmReceiver::class.java).apply {
            action = ACTION_SNOOZE_HABIT
            putExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, habitId)
            putExtra(HabitAlarmScheduler.EXTRA_HABIT_NAME, habitName)
            putExtra(HabitAlarmScheduler.EXTRA_HABIT_TIME, habitTime)
            putExtra(HabitAlarmScheduler.EXTRA_SOUND_ENABLED, soundEnabled)
            putExtra(HabitAlarmScheduler.EXTRA_VIBRATE_ENABLED, vibrateEnabled)
        }
        val snoozePi = PendingIntent.getBroadcast(
            context,
            notifId + 2000,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, HabitAlarmReceiver::class.java).apply {
            action = ACTION_DISMISS_ALARM
            putExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, habitId)
        }
        val dismissPi = PendingIntent.getBroadcast(
            context,
            notifId + 3000,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, LifeLedgerNotificationChannels.CHANNEL_HABIT_ALARMS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("⏰ Alarm Kebiasaan: $habitName")
            .setContentText(
                if (habitTime.isNotBlank()) "Waktunya pukul $habitTime • Jaga streak tetap menyala!"
                else "Waktunya selesaikan kebiasaan hari ini!"
            )
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPi)
            .setFullScreenIntent(fullScreenPi, true)
            .setDeleteIntent(dismissPi)
            .addAction(0, "Selesai (Centang Habit)", completePi)
            .addAction(0, "Tunda 10 Menit", snoozePi)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            if (soundEnabled) {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                builder.setSound(uri)
            } else {
                builder.setSilent(true)
            }
            if (vibrateEnabled) {
                builder.setVibrate(longArrayOf(0, 600, 300, 600))
            }
        } else {
            if (!soundEnabled && !vibrateEnabled) {
                builder.setSilent(true)
            }
        }

        manager.notify(notifId, builder.build())
    }

    private fun handleCompleteHabit(context: Context, intent: Intent) {
        val habitId = intent.getLongExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, -1L)
        if (habitId <= 0L) return
        cancelNotification(context, habitId)
        HabitAlarmSoundPlayer.stop()

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context as? LifeLedgerApp ?: return@launch
                val today = todayIsoDate()
                val existing = app.container.database.habitDao().getLogForDate(habitId, today)
                if (existing == null || !existing.completed) {
                    app.container.repository.toggleHabitForDate(habitId, today)
                }
                WidgetUpdater.refreshAllSuspend(context)
            } catch (e: Exception) {
                Log.w("HabitAlarmReceiver", "Failed to complete habit from alarm: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun handleSnoozeHabit(context: Context, intent: Intent) {
        val habitId = intent.getLongExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, -1L)
        if (habitId <= 0L) return
        val habitName = intent.getStringExtra(HabitAlarmScheduler.EXTRA_HABIT_NAME) ?: "Kebiasaan Harian"
        val habitTime = intent.getStringExtra(HabitAlarmScheduler.EXTRA_HABIT_TIME) ?: ""
        val soundEnabled = intent.getBooleanExtra(HabitAlarmScheduler.EXTRA_SOUND_ENABLED, true)
        val vibrateEnabled = intent.getBooleanExtra(HabitAlarmScheduler.EXTRA_VIBRATE_ENABLED, true)

        cancelNotification(context, habitId)
        HabitAlarmSoundPlayer.stop()
        HabitAlarmScheduler.scheduleSnooze(
            context = context,
            habitId = habitId,
            habitName = habitName,
            habitTime = habitTime,
            soundEnabled = soundEnabled,
            vibrateEnabled = vibrateEnabled,
            delayMinutes = 10
        )
    }

    private fun handleDismissAlarm(context: Context, intent: Intent) {
        val habitId = intent.getLongExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, -1L)
        if (habitId > 0L) cancelNotification(context, habitId)
        HabitAlarmSoundPlayer.stop()
    }

    private fun handleBootOrTimeChanged(context: Context) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                HabitAlarmScheduler.rescheduleAllActiveAlarms(context)
            } catch (e: Exception) {
                Log.w("HabitAlarmReceiver", "Failed boot reschedule: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER_ALARM = "com.example.lifeledger.ACTION_TRIGGER_HABIT_ALARM"
        const val ACTION_COMPLETE_HABIT = "com.example.lifeledger.ACTION_COMPLETE_HABIT_FROM_ALARM"
        const val ACTION_SNOOZE_HABIT = "com.example.lifeledger.ACTION_SNOOZE_HABIT_ALARM"
        const val ACTION_DISMISS_ALARM = "com.example.lifeledger.ACTION_DISMISS_HABIT_ALARM"

        fun notificationId(habitId: Long): Int = 40_000 + habitId.toInt()

        fun cancelNotification(context: Context, habitId: Long) {
            context.getSystemService(NotificationManager::class.java)?.cancel(notificationId(habitId))
        }
    }
}
