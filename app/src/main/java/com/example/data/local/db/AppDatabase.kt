package com.example.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.local.dao.AccountDao
import com.example.data.local.dao.ActivityLogDao
import com.example.data.local.dao.CategoryBudgetDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.CustomerNoteDao
import com.example.data.local.dao.DebtDao
import com.example.data.local.dao.DebtPaymentDao
import com.example.data.local.dao.GamificationDao
import com.example.data.local.dao.HabitDao
import com.example.data.local.dao.InvestmentDao
import com.example.data.local.dao.JournalDao
import com.example.data.local.dao.MoodLogDao
import com.example.data.local.dao.NotificationTxDraftDao
import com.example.data.local.dao.PulsaCostHistoryDao
import com.example.data.local.dao.PulsaTransactionDao
import com.example.data.local.dao.RecurringBillDao
import com.example.data.local.dao.SavingGoalDao
import com.example.data.local.dao.ScheduleDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.dao.TransferPresetDao
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.ActivityLogEntity
import com.example.data.local.entity.CategoryBudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.CustomerNoteEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.DebtPaymentEntity
import com.example.data.local.entity.GamificationEventEntity
import com.example.data.local.entity.GamificationProfileEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.InvestmentEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.MoodLogEntity
import com.example.data.local.entity.NotificationTxDraftEntity
import com.example.data.local.entity.PulsaCostHistoryEntity
import com.example.data.local.entity.PulsaTransactionEntity
import com.example.data.local.entity.RecurringBillEntity
import com.example.data.local.entity.SavingGoalEntity
import com.example.data.local.entity.ScheduleEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.TransferPresetEntity

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        PulsaTransactionEntity::class,
        DebtEntity::class,
        DebtPaymentEntity::class,
        InvestmentEntity::class,
        MoodLogEntity::class,
        ActivityLogEntity::class,
        ScheduleEntity::class,
        HabitEntity::class,
        HabitLogEntity::class,
        JournalEntryEntity::class,
        CustomerNoteEntity::class,
        SavingGoalEntity::class,
        CategoryBudgetEntity::class,
        RecurringBillEntity::class,
        PulsaCostHistoryEntity::class,
        NotificationTxDraftEntity::class,
        TransferPresetEntity::class,
        GamificationProfileEntity::class,
        GamificationEventEntity::class
    ],
    version = 11,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun pulsaTransactionDao(): PulsaTransactionDao
    abstract fun debtDao(): DebtDao
    abstract fun debtPaymentDao(): DebtPaymentDao
    abstract fun investmentDao(): InvestmentDao
    abstract fun moodLogDao(): MoodLogDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun habitDao(): HabitDao
    abstract fun journalDao(): JournalDao
    abstract fun customerNoteDao(): CustomerNoteDao
    abstract fun savingGoalDao(): SavingGoalDao
    abstract fun categoryBudgetDao(): CategoryBudgetDao
    abstract fun recurringBillDao(): RecurringBillDao
    abstract fun pulsaCostHistoryDao(): PulsaCostHistoryDao
    abstract fun notificationTxDraftDao(): NotificationTxDraftDao
    abstract fun transferPresetDao(): TransferPresetDao
    abstract fun gamificationDao(): GamificationDao

    companion object {
        const val DB_NAME = "lifeledger.db"

        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN freezeCount INTEGER NOT NULL DEFAULT 2")
                db.execSQL("ALTER TABLE habits ADD COLUMN freezeUsedCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habit_logs ADD COLUMN isFrozen INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pulsa_transactions ADD COLUMN isPricePending INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE pulsa_transactions ADD COLUMN isRefunded INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE pulsa_transactions ADD COLUMN refundTransactionId INTEGER")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `debt_payments` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `debtId` INTEGER NOT NULL,
                        `entryType` TEXT NOT NULL,
                        `amount` INTEGER NOT NULL,
                        `accountId` INTEGER,
                        `linkedTransactionId` INTEGER,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`debtId`) REFERENCES `debts`(`id`) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_payments_debtId` ON `debt_payments` (`debtId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_payments_createdAt` ON `debt_payments` (`createdAt`)")
                // Remove Phase 1 dummy sample investments only if they match exact seed note
                db.execSQL("DELETE FROM investments WHERE (assetName = 'Reksadana Pasar Uang' AND note = 'Dana darurat jangka pendek') OR (assetName = 'Emas Antam Digital' AND note = 'Tabungan emas rutin')")
            }
        }

        val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                // Keep only the latest mood entry per date before enforcing uniqueness
                db.execSQL(
                    """
                    DELETE FROM mood_logs
                    WHERE id NOT IN (
                        SELECT MAX(id) FROM mood_logs GROUP BY logDate
                    )
                    """.trimIndent()
                )
                db.execSQL("DROP INDEX IF EXISTS `index_mood_logs_logDate`")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_mood_logs_logDate` ON `mood_logs` (`logDate`)")

                db.execSQL("ALTER TABLE habits ADD COLUMN alarmEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habits ADD COLUMN alarmRepeatDays TEXT NOT NULL DEFAULT '1,2,3,4,5,6,7'")
                db.execSQL("ALTER TABLE habits ADD COLUMN alarmSoundEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE habits ADD COLUMN alarmVibrateEnabled INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN adminFeeAmount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE transactions ADD COLUMN adminFeeType TEXT NOT NULL DEFAULT 'FIXED'")
                db.execSQL("ALTER TABLE transactions ADD COLUMN adminFeeRate REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE debts ADD COLUMN phoneNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE habits ADD COLUMN targetPeriod TEXT NOT NULL DEFAULT 'DAILY'")
                db.execSQL("ALTER TABLE habits ADD COLUMN targetCount INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE habit_logs ADD COLUMN progressCount INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `customer_notes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `customerKey` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `phoneNumber` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_notes_customerKey` ON `customer_notes` (`customerKey`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saving_goals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `targetAmount` INTEGER NOT NULL,
                        `currentAmount` INTEGER NOT NULL,
                        `targetDate` INTEGER,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saving_goals_targetDate` ON `saving_goals` (`targetDate`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `category_budgets` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `categoryId` INTEGER NOT NULL,
                        `monthKey` TEXT NOT NULL,
                        `limitAmount` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_category_budgets_categoryId_monthKey` ON `category_budgets` (`categoryId`, `monthKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_category_budgets_monthKey` ON `category_budgets` (`monthKey`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recurring_bills` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `amount` INTEGER NOT NULL,
                        `dueDayOfMonth` INTEGER NOT NULL,
                        `categoryId` INTEGER,
                        `lastPaidMonthKey` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_bills_dueDayOfMonth` ON `recurring_bills` (`dueDayOfMonth`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_bills_isActive` ON `recurring_bills` (`isActive`)")
            }
        }

        val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN receiptPath TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_7_8 = object : androidx.room.migration.Migration(7, 8) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habit_logs ADD COLUMN freezeReason TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pulsa_cost_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `productKey` TEXT NOT NULL,
                        `product` TEXT NOT NULL,
                        `provider` TEXT NOT NULL,
                        `nominal` TEXT NOT NULL,
                        `oldCost` INTEGER NOT NULL,
                        `newCost` INTEGER NOT NULL,
                        `diffAmount` INTEGER NOT NULL,
                        `source` TEXT NOT NULL,
                        `recordedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pulsa_cost_history_productKey` ON `pulsa_cost_history` (`productKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pulsa_cost_history_recordedAt` ON `pulsa_cost_history` (`recordedAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notification_tx_drafts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sourcePackage` TEXT NOT NULL,
                        `sourceAppName` TEXT NOT NULL,
                        `rawTitle` TEXT NOT NULL,
                        `rawText` TEXT NOT NULL,
                        `suggestedType` TEXT NOT NULL,
                        `amount` INTEGER NOT NULL,
                        `suggestedTitle` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `detectedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_tx_drafts_status` ON `notification_tx_drafts` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_tx_drafts_detectedAt` ON `notification_tx_drafts` (`detectedAt`)")
            }
        }

        val MIGRATION_8_9 = object : androidx.room.migration.Migration(8, 9) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pulsa_transactions ADD COLUMN buyerName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE pulsa_transactions ADD COLUMN paymentStatus TEXT NOT NULL DEFAULT 'LUNAS'")
                db.execSQL("ALTER TABLE pulsa_transactions ADD COLUMN receiveAccountId INTEGER")
                db.execSQL("ALTER TABLE pulsa_transactions ADD COLUMN modalTransactionId INTEGER")
                db.execSQL("ALTER TABLE pulsa_transactions ADD COLUMN incomeTransactionId INTEGER")
                db.execSQL("ALTER TABLE pulsa_transactions ADD COLUMN linkedDebtId INTEGER")
                db.execSQL("ALTER TABLE debts ADD COLUMN linkedPulsaId INTEGER")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `transfer_presets` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `transferLabel` TEXT NOT NULL,
                        `fromAccountId` INTEGER,
                        `toAccountId` INTEGER,
                        `adminFeeType` TEXT NOT NULL,
                        `adminFeeValue` REAL NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_9_10 = object : androidx.room.migration.Migration(9, 10) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gamification_profile` (
                        `id` INTEGER PRIMARY KEY NOT NULL,
                        `totalXp` INTEGER NOT NULL,
                        `coins` INTEGER NOT NULL,
                        `streakFreezes` INTEGER NOT NULL,
                        `freezeChestProgress` INTEGER NOT NULL,
                        `currentAppStreak` INTEGER NOT NULL,
                        `bestAppStreak` INTEGER NOT NULL,
                        `lastActiveDate` TEXT NOT NULL,
                        `bestMonthlyXp` INTEGER NOT NULL,
                        `bestMonthlyKey` TEXT NOT NULL,
                        `unlockedCosmeticsCsv` TEXT NOT NULL,
                        `equippedFrame` TEXT NOT NULL,
                        `lastChestOpenedDate` TEXT NOT NULL,
                        `lastFreezeUsedDate` TEXT NOT NULL,
                        `lastFreezeBannerDismissedDate` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gamification_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `eventDate` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `xpAwarded` INTEGER NOT NULL,
                        `coinsAwarded` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gamification_events_eventDate` ON `gamification_events` (`eventDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gamification_events_eventType` ON `gamification_events` (`eventType`)")
            }
        }

        val MIGRATION_10_11 = object : androidx.room.migration.Migration(10, 11) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE debts ADD COLUMN linkedSplitBillId TEXT")
                db.execSQL("ALTER TABLE debts ADD COLUMN linkedSplitParticipantUid TEXT")
            }
        }

        fun build(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DB_NAME
            )
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    MIGRATION_9_10,
                    MIGRATION_10_11
                )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
        }
    }
}
