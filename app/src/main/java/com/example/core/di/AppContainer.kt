package com.example.core.di

import android.content.Context
import com.example.data.backup.JsonBackupManager
import com.example.data.import_pulsa.PulsaImportCoordinator
import com.example.data.local.db.AppDatabase
import com.example.data.local.db.DatabaseSeeder
import com.example.data.preferences.UserPreferencesStore
import com.example.data.social.ChatSplitBillRepository
import com.example.data.social.SocialRepository
import com.example.data.update.AppUpdateChecker
import com.example.domain.repository.LifeLedgerRepository
import com.example.notification.ReminderSchedulerScaffold

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val database: AppDatabase by lazy { AppDatabase.build(appContext) }
    val seeder: DatabaseSeeder by lazy { DatabaseSeeder(database) }
    val repository: LifeLedgerRepository by lazy { LifeLedgerRepository(database) }
    val socialRepository: SocialRepository by lazy { SocialRepository(appContext) }
    val chatSplitBillRepository: ChatSplitBillRepository by lazy { ChatSplitBillRepository(appContext) }
    val preferencesStore: UserPreferencesStore by lazy { UserPreferencesStore(appContext) }
    val backupManager: JsonBackupManager by lazy { JsonBackupManager(appContext, database) }
    val pulsaImportCoordinator: PulsaImportCoordinator by lazy { PulsaImportCoordinator(appContext) }
    val reminderScheduler: ReminderSchedulerScaffold by lazy { ReminderSchedulerScaffold(appContext) }
    val appUpdateChecker: AppUpdateChecker by lazy { AppUpdateChecker(appContext) }
}
