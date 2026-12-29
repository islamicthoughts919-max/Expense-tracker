package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TransactionEntity::class,
        TransactionSourceEntity::class,
        FieldOverrideEntity::class,
        CategoryEntity::class,
        MerchantRuleEntity::class,
        SyncStateEntity::class,
        SyncLogEntity::class,
        TransactionEditHistoryEntity::class,
        SplitAllocationEntity::class,
        IgnoredSourceEntity::class,
        BudgetEntity::class,
        BillReminderEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun sourceDao(): TransactionSourceDao
    abstract fun fieldOverrideDao(): FieldOverrideDao
    abstract fun categoryDao(): CategoryDao
    abstract fun merchantRuleDao(): MerchantRuleDao
    abstract fun syncDao(): SyncDao
    abstract fun editHistoryDao(): EditHistoryDao
    abstract fun splitDao(): SplitAllocationDao
    abstract fun ignoredSourceDao(): IgnoredSourceDao
    abstract fun budgetDao(): BudgetDao
    abstract fun billReminderDao(): BillReminderDao

    companion object {
        @Volatile
        private var INSTANCE: ExpenseDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN accountType TEXT NOT NULL DEFAULT 'UNKNOWN'")
                db.execSQL("ALTER TABLE transactions ADD COLUMN counterpartyAccount TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE transactions ADD COLUMN linkedTransferTxnId TEXT")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE merchant_rules ADD COLUMN transactionType TEXT")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS bill_reminders (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        kind TEXT NOT NULL,
                        amountMinorUnits INTEGER NOT NULL,
                        frequency TEXT NOT NULL,
                        dueDayOfMonth INTEGER NOT NULL,
                        nextDueAt INTEGER NOT NULL,
                        accountLabel TEXT NOT NULL,
                        categoryId TEXT,
                        remindDaysBefore INTEGER NOT NULL,
                        autoPay INTEGER NOT NULL,
                        totalInstallments INTEGER,
                        remainingInstallments INTEGER,
                        source TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        isPaidThisCycle INTEGER NOT NULL,
                        lastPaidAt INTEGER,
                        lastNotifiedAt INTEGER,
                        enabled INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bill_reminders_nextDueAt ON bill_reminders (nextDueAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bill_reminders_kind ON bill_reminders (kind)")
            }
        }

        fun getInstance(context: Context): ExpenseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ExpenseDatabase::class.java,
                    "expenselens_local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
