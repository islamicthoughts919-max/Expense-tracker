package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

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
        BudgetEntity::class
    ],
    version = 1,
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

    companion object {
        @Volatile
        private var INSTANCE: ExpenseDatabase? = null

        fun getInstance(context: Context): ExpenseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ExpenseDatabase::class.java,
                    "expenselens_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
