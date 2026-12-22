package com.example.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

/**
 * Local notification channel registration & scheduler scaffold for Phase 1.
 * Ready to connect WorkManager/AlarmManager triggers for schedules, habits, and nightly journal.
 */
object LifeLedgerNotificationChannels {
    const val CHANNEL_SCHEDULES = "lifeledger_schedules"
    const val CHANNEL_HABITS = "lifeledger_habits"
    const val CHANNEL_JOURNAL = "lifeledger_journal"

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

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
