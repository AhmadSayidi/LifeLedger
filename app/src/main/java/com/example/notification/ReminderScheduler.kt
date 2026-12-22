package com.example.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build

/**
 * Local notification channel registration & alarm scheduler support for LifeLedger.
 */
object LifeLedgerNotificationChannels {
    const val CHANNEL_SCHEDULES = "lifeledger_schedules"
    const val CHANNEL_HABITS = "lifeledger_habits"
    const val CHANNEL_HABIT_ALARMS = "lifeledger_habit_alarms"
    const val CHANNEL_JOURNAL = "lifeledger_journal"

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val alarmSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val alarmAudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channels = listOf(
            NotificationChannel(
                CHANNEL_SCHEDULES,
                "Pengingat Jadwal",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifikasi sebelum jadwal atau tenggat hutang dimulai."
            },
            NotificationChannel(
                CHANNEL_HABITS,
                "Pengingat Kebiasaan",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Pengingat halus untuk menjaga streak kebiasaan harian."
            },
            NotificationChannel(
                CHANNEL_HABIT_ALARMS,
                "Alarm Kebiasaan",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alarm tepat waktu dengan bunyi dan getar untuk kebiasaan harian."
                setSound(alarmSoundUri, alarmAudioAttributes)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 300, 600, 300, 600)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
            },
            NotificationChannel(
                CHANNEL_JOURNAL,
                "Refleksi Jurnal Malam",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Pengingat menulis refleksi harian setiap malam."
            }
        )
        manager.createNotificationChannels(channels)
    }
}

class ReminderSchedulerScaffold(private val context: Context) {
    fun initializeChannels() {
        LifeLedgerNotificationChannels.ensureCreated(context)
    }

    fun getScheduledStatusLabel(
        scheduleEnabled: Boolean,
        habitEnabled: Boolean,
        journalEnabled: Boolean
    ): String {
        val activeCount = listOf(scheduleEnabled, habitEnabled, journalEnabled).count { it }
        return if (activeCount == 0) {
            "Semua pengingat lokal nonaktif"
        } else {
            "$activeCount kanal pengingat siap & aktif"
        }
    }
}
