package com.example.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.LifeLedgerApp
import com.example.data.local.entity.HabitEntity
import kotlinx.coroutines.flow.first
import java.util.Calendar

object HabitAlarmScheduler {
    const val EXTRA_HABIT_ID = "extra_habit_id"
    const val EXTRA_HABIT_NAME = "extra_habit_name"
    const val EXTRA_HABIT_TIME = "extra_habit_time"
    const val EXTRA_SOUND_ENABLED = "extra_sound_enabled"
    const val EXTRA_VIBRATE_ENABLED = "extra_vibrate_enabled"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"

    val DAY_LABELS = listOf(
        1 to "Sen",
        2 to "Sel",
        3 to "Rab",
        4 to "Kam",
        5 to "Jum",
        6 to "Sab",
        7 to "Min"
    )

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    fun parseRepeatDays(csv: String): Set<Int> {
        val parsed = csv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
        return if (parsed.isEmpty()) setOf(1, 2, 3, 4, 5, 6, 7) else parsed
    }

    fun encodeRepeatDays(days: Set<Int>): String {
        val clean = days.filter { it in 1..7 }.sorted()
        return if (clean.isEmpty()) "1,2,3,4,5,6,7" else clean.joinToString(",")
    }

    fun formatRepeatDaysLabel(csv: String): String {
        val days = parseRepeatDays(csv)
        return when {
            days.size == 7 -> "Setiap hari"
            days == setOf(1, 2, 3, 4, 5) -> "Sen–Jum"
            days == setOf(6, 7) -> "Akhir pekan"
            else -> DAY_LABELS.filter { it.first in days }.joinToString(", ") { it.second }
        }
    }

    fun parseTimeHm(timeHm: String?): Pair<Int, Int> {
        if (timeHm.isNullOrBlank()) return 7 to 0
        val parts = timeHm.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 7
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        return h to m
    }

    fun formatTimeHm(hour: Int, minute: Int): String =
        String.format("%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    /**
     * Maps 1=Sen .. 7=Min to java.util.Calendar day constants.
     */
    private fun toIsoDayOfWeek(calendarDay: Int): Int = when (calendarDay) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        else -> 7 // SUNDAY
    }

    fun computeNextTriggerMillis(
        timeHm: String?,
        repeatDaysCsv: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val (hour, minute) = parseTimeHm(timeHm)
        val allowedDays = parseRepeatDays(repeatDaysCsv)
        val candidate = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Advance up to 8 days until finding a future timestamp on an allowed day
        for (offset in 0..7) {
            if (offset > 0) candidate.add(Calendar.DAY_OF_YEAR, 1)
            val isoDay = toIsoDayOfWeek(candidate.get(Calendar.DAY_OF_WEEK))
            if (isoDay in allowedDays && candidate.timeInMillis > nowMillis + 1_000L) {
                return candidate.timeInMillis
            }
        }
        return candidate.timeInMillis
    }

    private fun mainRequestCode(habitId: Long): Int = (habitId.toInt() * 10) + 1
    private fun snoozeRequestCode(habitId: Long): Int = (habitId.toInt() * 10) + 2

    fun scheduleHabitAlarm(context: Context, habit: HabitEntity): Boolean {
        if (!habit.alarmEnabled || habit.isArchived || habit.reminderTime.isNullOrBlank()) {
            cancelHabitAlarm(context, habit.id)
            return false
        }

        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        val triggerAt = computeNextTriggerMillis(habit.reminderTime, habit.alarmRepeatDays)

        val intent = Intent(context, HabitAlarmReceiver::class.java).apply {
            action = HabitAlarmReceiver.ACTION_TRIGGER_ALARM
            putExtra(EXTRA_HABIT_ID, habit.id)
            putExtra(EXTRA_HABIT_NAME, habit.name)
            putExtra(EXTRA_HABIT_TIME, habit.reminderTime)
            putExtra(EXTRA_SOUND_ENABLED, habit.alarmSoundEnabled)
            putExtra(EXTRA_VIBRATE_ENABLED, habit.alarmVibrateEnabled)
            putExtra(EXTRA_IS_SNOOZE, false)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            mainRequestCode(habit.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return try {
            if (canScheduleExactAlarms(context)) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            }
            true
        } catch (se: SecurityException) {
            Log.w("HabitAlarmScheduler", "Exact alarm blocked, using fallback: ${se.message}")
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            false
        }
    }

    fun scheduleSnooze(
        context: Context,
        habitId: Long,
        habitName: String,
        habitTime: String,
        soundEnabled: Boolean,
        vibrateEnabled: Boolean,
        delayMinutes: Int = 10
    ) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val triggerAt = System.currentTimeMillis() + (delayMinutes * 60_000L)

        val intent = Intent(context, HabitAlarmReceiver::class.java).apply {
            action = HabitAlarmReceiver.ACTION_TRIGGER_ALARM
            putExtra(EXTRA_HABIT_ID, habitId)
            putExtra(EXTRA_HABIT_NAME, habitName)
            putExtra(EXTRA_HABIT_TIME, habitTime)
            putExtra(EXTRA_SOUND_ENABLED, soundEnabled)
            putExtra(EXTRA_VIBRATE_ENABLED, vibrateEnabled)
            putExtra(EXTRA_IS_SNOOZE, true)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            snoozeRequestCode(habitId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (canScheduleExactAlarms(context)) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } catch (se: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    fun cancelHabitAlarm(context: Context, habitId: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        listOf(mainRequestCode(habitId), snoozeRequestCode(habitId)).forEach { reqCode ->
            val intent = Intent(context, HabitAlarmReceiver::class.java).apply {
                action = HabitAlarmReceiver.ACTION_TRIGGER_ALARM
            }
            val pi = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
    }

    suspend fun rescheduleAllActiveAlarms(context: Context) {
        val app = context.applicationContext as? LifeLedgerApp ?: return
        val habits = app.container.database.habitDao().observeActiveHabits().first()
        habits.forEach { habit ->
            if (habit.alarmEnabled && !habit.reminderTime.isNullOrBlank()) {
                scheduleHabitAlarm(context.applicationContext, habit)
            }
        }
    }
}
