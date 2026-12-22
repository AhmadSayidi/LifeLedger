package com.example

import android.app.Application
import com.example.core.di.AppContainer
import com.example.notification.HabitAlarmScheduler
import com.example.notification.ScheduleReminderScheduler
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LifeLedgerApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.reminderScheduler.initializeChannels()
        appScope.launch {
            container.seeder.seedIfEmpty()
            HabitAlarmScheduler.rescheduleAllActiveAlarms(this@LifeLedgerApp)
            ScheduleReminderScheduler.rescheduleAllActive(this@LifeLedgerApp)
            WidgetUpdater.refreshAllSuspend(this@LifeLedgerApp)
        }
    }
}
