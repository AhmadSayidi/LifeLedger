package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lifeLedgerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lifeledger_preferences"
)

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isPrivacyEnabled: Boolean = false,
    val isAppLockEnabled: Boolean = false,
    val isBiometricEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val habitReminderEnabled: Boolean = true,
    val scheduleReminderEnabled: Boolean = true,
    val journalReminderEnabled: Boolean = false,
    val journalReminderTime: String = "21:00",
    val widgetMaskBalances: Boolean = false,
    val lastBackupAt: Long = 0L
)

class UserPreferencesStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PRIVACY_ENABLED = booleanPreferencesKey("privacy_enabled")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val HABIT_REMINDER = booleanPreferencesKey("habit_reminder")
        val SCHEDULE_REMINDER = booleanPreferencesKey("schedule_reminder")
        val JOURNAL_REMINDER = booleanPreferencesKey("journal_reminder")
        val JOURNAL_REMINDER_TIME = stringPreferencesKey("journal_reminder_time")
        val WIDGET_MASK_BALANCES = booleanPreferencesKey("widget_mask_balances")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
    }

    val preferences: Flow<UserPreferences> = context.lifeLedgerDataStore.data.map { prefs ->
        val themeRaw = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val theme = ThemeMode.entries.firstOrNull { it.name == themeRaw } ?: ThemeMode.SYSTEM
        UserPreferences(
            themeMode = theme,
            isPrivacyEnabled = prefs[Keys.PRIVACY_ENABLED] ?: false,
            isAppLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            isBiometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            pinSalt = prefs[Keys.PIN_SALT] ?: "",
            habitReminderEnabled = prefs[Keys.HABIT_REMINDER] ?: true,
            scheduleReminderEnabled = prefs[Keys.SCHEDULE_REMINDER] ?: true,
            journalReminderEnabled = prefs[Keys.JOURNAL_REMINDER] ?: false,
            journalReminderTime = prefs[Keys.JOURNAL_REMINDER_TIME] ?: "21:00",
            widgetMaskBalances = prefs[Keys.WIDGET_MASK_BALANCES] ?: false,
            lastBackupAt = prefs[Keys.LAST_BACKUP_AT] ?: 0L
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.lifeLedgerDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setPrivacyEnabled(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.PRIVACY_ENABLED] = enabled }
    }

    suspend fun savePin(hash: String, salt: String, enableLock: Boolean = true) {
        context.lifeLedgerDataStore.edit {
            it[Keys.PIN_HASH] = hash
            it[Keys.PIN_SALT] = salt
            it[Keys.APP_LOCK_ENABLED] = enableLock
        }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun clearPin() {
        context.lifeLedgerDataStore.edit {
            it[Keys.PIN_HASH] = ""
            it[Keys.PIN_SALT] = ""
            it[Keys.APP_LOCK_ENABLED] = false
            it[Keys.BIOMETRIC_ENABLED] = false
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setHabitReminder(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.HABIT_REMINDER] = enabled }
    }

    suspend fun setScheduleReminder(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.SCHEDULE_REMINDER] = enabled }
    }

    suspend fun setJournalReminder(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.JOURNAL_REMINDER] = enabled }
    }

    suspend fun setWidgetMaskBalances(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.WIDGET_MASK_BALANCES] = enabled }
    }

    suspend fun setLastBackupAt(timestamp: Long) {
        context.lifeLedgerDataStore.edit { it[Keys.LAST_BACKUP_AT] = timestamp }
    }
}
