package com.example

import android.app.Application
import com.example.core.di.AppContainer
import com.example.notification.HabitAlarmScheduler
import com.example.notification.ScheduleReminderScheduler
import com.example.widget.WidgetUpdater
import com.example.worker.AutoBackupScheduler
import com.example.worker.DailySummaryScheduler
import com.example.worker.RecurringBillReminderScheduler
import com.example.worker.SmartNightTxReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class LifeLedgerApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.reminderScheduler.initializeChannels()
        com.example.notification.SocialNotificationHelper.ensureChannel(this)
        appScope.launch {
            val prefs = container.preferencesStore.preferences.first()
            val hasExistingLocalData = container.database.accountDao().count() > 0
            if (hasExistingLocalData && !prefs.hasCompletedOnboarding) {
                // Legacy user upgrading from older version: preserve all existing data & skip welcome gate
                container.preferencesStore.setSessionFlags(
                    hasCompletedOnboarding = true,
                    isDemoMode = prefs.isDemoMode
                )
            }
            container.repository.ensureDefaultTransferPresets()
            container.repository.ensureGamificationProfileAndStreak()
            HabitAlarmScheduler.rescheduleAllActiveAlarms(this@LifeLedgerApp)
            ScheduleReminderScheduler.rescheduleAllActive(this@LifeLedgerApp)
            AutoBackupScheduler.applySchedule(this@LifeLedgerApp, prefs.autoBackupMode)
            RecurringBillReminderScheduler.applySchedule(this@LifeLedgerApp, prefs.recurringBillsEnabled)
            DailySummaryScheduler.applySchedule(this@LifeLedgerApp, prefs.dailySummaryNotifEnabled)
            SmartNightTxReminderScheduler.applySchedule(
                this@LifeLedgerApp,
                prefs.nightTxReminderEnabled,
                prefs.nightTxReminderTime
            )
            WidgetUpdater.refreshAllSuspend(this@LifeLedgerApp)
        }
    }
}
