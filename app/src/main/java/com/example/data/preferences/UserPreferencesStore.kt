package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.AccentPalette
import com.example.core.model.FontScaleOption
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
    val lastBackupAt: Long = 0L,
    val autoBackupMode: String = "OFF", // "OFF", "DAILY", "WEEKLY"
    val lastAutoBackupAt: Long = 0L,
    val lastAutoBackupPath: String = "",
    val goalsBudgetEnabled: Boolean = false,
    val recurringBillsEnabled: Boolean = false,
    val lockInvestments: Boolean = false,
    val lockDebts: Boolean = false,
    val lockJournal: Boolean = false,
    val accentPalette: AccentPalette = AccentPalette.SALO_PURPLE,
    val fontScale: FontScaleOption = FontScaleOption.NORMAL,
    val dailySummaryNotifEnabled: Boolean = false,
    val minimalWidgetEnabled: Boolean = false,
    val wishlistCalcEnabled: Boolean = false,
    val backupShareSheetEnabled: Boolean = false,
    val notifAutoDetectEnabled: Boolean = false,
    val notifAllowedPackagesCsv: String = DEFAULT_NOTIF_PACKAGES_CSV,
    val modulePulsaEnabled: Boolean = true,
    val moduleInvestmentsEnabled: Boolean = true,
    val moduleSocialEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val isDemoMode: Boolean = false,
    val homeCoachMarksSeen: Boolean = false,
    val paydayCycleStartDay: Int = 1,
    val nightTxReminderEnabled: Boolean = false,
    val nightTxReminderTime: String = "20:30",
    val freshStartCompleted: Boolean = false,
    val tooltipFinanceSeen: Boolean = false,
    val tooltipActivitySeen: Boolean = false,
    val tooltipJournalSeen: Boolean = false
)

const val DEFAULT_NOTIF_PACKAGES_CSV =
    "com.bca,id.bmri.livin,id.co.bri.brimo,src.com.bni,com.jago.digitalBanking,id.co.bankbkemobile.digitalbank,com.gojek.app,ovo.id,id.dana,com.shopee.id"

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
        val AUTO_BACKUP_MODE = stringPreferencesKey("auto_backup_mode")
        val LAST_AUTO_BACKUP_AT = longPreferencesKey("last_auto_backup_at")
        val LAST_AUTO_BACKUP_PATH = stringPreferencesKey("last_auto_backup_path")
        val GOALS_BUDGET_ENABLED = booleanPreferencesKey("goals_budget_enabled")
        val RECURRING_BILLS_ENABLED = booleanPreferencesKey("recurring_bills_enabled")
        val LOCK_INVESTMENTS = booleanPreferencesKey("lock_investments")
        val LOCK_DEBTS = booleanPreferencesKey("lock_debts")
        val LOCK_JOURNAL = booleanPreferencesKey("lock_journal")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val DAILY_SUMMARY_NOTIF = booleanPreferencesKey("daily_summary_notif")
        val MINIMAL_WIDGET_ENABLED = booleanPreferencesKey("minimal_widget_enabled")
        val WISHLIST_CALC_ENABLED = booleanPreferencesKey("wishlist_calc_enabled")
        val BACKUP_SHARE_SHEET_ENABLED = booleanPreferencesKey("backup_share_sheet_enabled")
        val NOTIF_AUTO_DETECT_ENABLED = booleanPreferencesKey("notif_auto_detect_enabled")
        val NOTIF_ALLOWED_PACKAGES_CSV = stringPreferencesKey("notif_allowed_packages_csv")
        val MODULE_PULSA_ENABLED = booleanPreferencesKey("module_pulsa_enabled")
        val MODULE_INVESTMENTS_ENABLED = booleanPreferencesKey("module_investments_enabled")
        val MODULE_SOCIAL_ENABLED = booleanPreferencesKey("module_social_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val IS_DEMO_MODE = booleanPreferencesKey("is_demo_mode")
        val HOME_COACH_MARKS_SEEN = booleanPreferencesKey("home_coach_marks_seen")
        val PAYDAY_CYCLE_START_DAY = androidx.datastore.preferences.core.intPreferencesKey("payday_cycle_start_day")
        val NIGHT_TX_REMINDER_ENABLED = booleanPreferencesKey("night_tx_reminder_enabled")
        val NIGHT_TX_REMINDER_TIME = stringPreferencesKey("night_tx_reminder_time")
        val FRESH_START_COMPLETED = booleanPreferencesKey("fresh_start_completed")
        val TOOLTIP_FINANCE_SEEN = booleanPreferencesKey("tooltip_finance_seen")
        val TOOLTIP_ACTIVITY_SEEN = booleanPreferencesKey("tooltip_activity_seen")
        val TOOLTIP_JOURNAL_SEEN = booleanPreferencesKey("tooltip_journal_seen")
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
            lastBackupAt = prefs[Keys.LAST_BACKUP_AT] ?: 0L,
            autoBackupMode = prefs[Keys.AUTO_BACKUP_MODE] ?: "OFF",
            lastAutoBackupAt = prefs[Keys.LAST_AUTO_BACKUP_AT] ?: 0L,
            lastAutoBackupPath = prefs[Keys.LAST_AUTO_BACKUP_PATH] ?: "",
            goalsBudgetEnabled = prefs[Keys.GOALS_BUDGET_ENABLED] ?: false,
            recurringBillsEnabled = prefs[Keys.RECURRING_BILLS_ENABLED] ?: false,
            lockInvestments = prefs[Keys.LOCK_INVESTMENTS] ?: false,
            lockDebts = prefs[Keys.LOCK_DEBTS] ?: false,
            lockJournal = prefs[Keys.LOCK_JOURNAL] ?: false,
            accentPalette = AccentPalette.entries.firstOrNull { it.name == prefs[Keys.ACCENT_PALETTE] } ?: AccentPalette.SALO_PURPLE,
            fontScale = FontScaleOption.entries.firstOrNull { it.name == prefs[Keys.FONT_SCALE] } ?: FontScaleOption.NORMAL,
            dailySummaryNotifEnabled = prefs[Keys.DAILY_SUMMARY_NOTIF] ?: false,
            minimalWidgetEnabled = prefs[Keys.MINIMAL_WIDGET_ENABLED] ?: false,
            wishlistCalcEnabled = prefs[Keys.WISHLIST_CALC_ENABLED] ?: false,
            backupShareSheetEnabled = prefs[Keys.BACKUP_SHARE_SHEET_ENABLED] ?: false,
            notifAutoDetectEnabled = prefs[Keys.NOTIF_AUTO_DETECT_ENABLED] ?: false,
            notifAllowedPackagesCsv = prefs[Keys.NOTIF_ALLOWED_PACKAGES_CSV] ?: DEFAULT_NOTIF_PACKAGES_CSV,
            modulePulsaEnabled = prefs[Keys.MODULE_PULSA_ENABLED] ?: true,
            moduleInvestmentsEnabled = prefs[Keys.MODULE_INVESTMENTS_ENABLED] ?: true,
            moduleSocialEnabled = prefs[Keys.MODULE_SOCIAL_ENABLED] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: (prefs[Keys.ONBOARDING_COMPLETED] ?: false),
            isDemoMode = prefs[Keys.IS_DEMO_MODE] ?: false,
            homeCoachMarksSeen = prefs[Keys.HOME_COACH_MARKS_SEEN] ?: false,
            paydayCycleStartDay = (prefs[Keys.PAYDAY_CYCLE_START_DAY] ?: 1).coerceIn(1, 28),
            nightTxReminderEnabled = prefs[Keys.NIGHT_TX_REMINDER_ENABLED] ?: false,
            nightTxReminderTime = prefs[Keys.NIGHT_TX_REMINDER_TIME] ?: "20:30",
            freshStartCompleted = prefs[Keys.FRESH_START_COMPLETED] ?: false,
            tooltipFinanceSeen = prefs[Keys.TOOLTIP_FINANCE_SEEN] ?: false,
            tooltipActivitySeen = prefs[Keys.TOOLTIP_ACTIVITY_SEEN] ?: false,
            tooltipJournalSeen = prefs[Keys.TOOLTIP_JOURNAL_SEEN] ?: false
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

    suspend fun setAutoBackupMode(mode: String) {
        context.lifeLedgerDataStore.edit { it[Keys.AUTO_BACKUP_MODE] = mode }
    }

    suspend fun recordAutoBackup(timestamp: Long, path: String) {
        context.lifeLedgerDataStore.edit {
            it[Keys.LAST_AUTO_BACKUP_AT] = timestamp
            it[Keys.LAST_AUTO_BACKUP_PATH] = path
        }
    }

    suspend fun setGoalsBudgetEnabled(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.GOALS_BUDGET_ENABLED] = enabled }
    }

    suspend fun setRecurringBillsEnabled(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.RECURRING_BILLS_ENABLED] = enabled }
    }

    suspend fun setLockInvestments(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.LOCK_INVESTMENTS] = enabled }
    }

    suspend fun setLockDebts(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.LOCK_DEBTS] = enabled }
    }

    suspend fun setLockJournal(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.LOCK_JOURNAL] = enabled }
    }

    suspend fun clearModuleLocks() {
        context.lifeLedgerDataStore.edit {
            it[Keys.LOCK_INVESTMENTS] = false
            it[Keys.LOCK_DEBTS] = false
            it[Keys.LOCK_JOURNAL] = false
        }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.lifeLedgerDataStore.edit { it[Keys.ACCENT_PALETTE] = palette.name }
    }

    suspend fun setFontScale(option: FontScaleOption) {
        context.lifeLedgerDataStore.edit { it[Keys.FONT_SCALE] = option.name }
    }

    suspend fun setDailySummaryNotifEnabled(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.DAILY_SUMMARY_NOTIF] = enabled }
    }

    suspend fun setMinimalWidgetEnabled(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.MINIMAL_WIDGET_ENABLED] = enabled }
    }

    suspend fun setWishlistCalcEnabled(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.WISHLIST_CALC_ENABLED] = enabled }
    }

    suspend fun setBackupShareSheetEnabled(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.BACKUP_SHARE_SHEET_ENABLED] = enabled }
    }

    suspend fun setNotifAutoDetectEnabled(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.NOTIF_AUTO_DETECT_ENABLED] = enabled }
    }

    suspend fun setNotifAllowedPackagesCsv(csv: String) {
        context.lifeLedgerDataStore.edit { it[Keys.NOTIF_ALLOWED_PACKAGES_CSV] = csv }
    }

    suspend fun setModulePulsaEnabled(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.MODULE_PULSA_ENABLED] = enabled }
    }

    suspend fun setModuleInvestmentsEnabled(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.MODULE_INVESTMENTS_ENABLED] = enabled }
    }

    suspend fun setModuleSocialEnabled(enabled: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.MODULE_SOCIAL_ENABLED] = enabled }
    }

    suspend fun setHomeCoachMarksSeen(seen: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.HOME_COACH_MARKS_SEEN] = seen }
    }

    suspend fun setOnboardingCompleted(
        pulsaEnabled: Boolean,
        investmentsEnabled: Boolean,
        socialEnabled: Boolean = true,
        isDemoMode: Boolean = false
    ) {
        context.lifeLedgerDataStore.edit {
            it[Keys.MODULE_PULSA_ENABLED] = pulsaEnabled
            it[Keys.MODULE_INVESTMENTS_ENABLED] = investmentsEnabled
            it[Keys.MODULE_SOCIAL_ENABLED] = socialEnabled
            it[Keys.ONBOARDING_COMPLETED] = true
            it[Keys.HAS_COMPLETED_ONBOARDING] = true
            it[Keys.IS_DEMO_MODE] = isDemoMode
            it[Keys.HOME_COACH_MARKS_SEEN] = isDemoMode // skip empty-mode coach marks in Demo Mode
        }
    }

    suspend fun setSessionFlags(
        hasCompletedOnboarding: Boolean,
        isDemoMode: Boolean
    ) {
        context.lifeLedgerDataStore.edit {
            it[Keys.ONBOARDING_COMPLETED] = hasCompletedOnboarding
            it[Keys.HAS_COMPLETED_ONBOARDING] = hasCompletedOnboarding
            it[Keys.IS_DEMO_MODE] = isDemoMode
        }
    }

    suspend fun setPaydayCycleStartDay(day: Int) {
        context.lifeLedgerDataStore.edit {
            it[Keys.PAYDAY_CYCLE_START_DAY] = day.coerceIn(1, 28)
        }
    }

    suspend fun setNightTxReminder(enabled: Boolean, timeHm: String? = null) {
        context.lifeLedgerDataStore.edit {
            it[Keys.NIGHT_TX_REMINDER_ENABLED] = enabled
            if (timeHm != null) it[Keys.NIGHT_TX_REMINDER_TIME] = timeHm
        }
    }

    suspend fun setFreshStartCompleted(completed: Boolean) {
        context.lifeLedgerDataStore.edit { it[Keys.FRESH_START_COMPLETED] = completed }
    }

    suspend fun markTooltipSeen(tabKey: String) {
        context.lifeLedgerDataStore.edit {
            when (tabKey) {
                "FINANCE" -> it[Keys.TOOLTIP_FINANCE_SEEN] = true
                "ACTIVITY" -> it[Keys.TOOLTIP_ACTIVITY_SEEN] = true
                "JOURNAL" -> it[Keys.TOOLTIP_JOURNAL_SEEN] = true
            }
        }
    }
}
