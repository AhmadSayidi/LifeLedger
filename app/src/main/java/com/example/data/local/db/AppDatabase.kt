package com.example.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.local.dao.AccountDao
import com.example.data.local.dao.ActivityLogDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.DebtDao
import com.example.data.local.dao.DebtPaymentDao
import com.example.data.local.dao.HabitDao
import com.example.data.local.dao.InvestmentDao
import com.example.data.local.dao.JournalDao
import com.example.data.local.dao.MoodLogDao
import com.example.data.local.dao.PulsaTransactionDao
import com.example.data.local.dao.ScheduleDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.ActivityLogEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.DebtPaymentEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.InvestmentEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.MoodLogEntity
import com.example.data.local.entity.PulsaTransactionEntity
import com.example.data.local.entity.ScheduleEntity
import com.example.data.local.entity.TransactionEntity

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
        JournalEntryEntity::class
    ],
    version = 3,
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

        fun build(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DB_NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
        }
    }
}
