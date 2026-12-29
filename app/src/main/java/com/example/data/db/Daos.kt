package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE isDeleted = 0 ORDER BY transactionAt DESC")
    fun observeActive(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE isDeleted = 1 ORDER BY deletedAt DESC")
    fun observeDeleted(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE isDeleted = 0")
    suspend fun getAllActive(): List<TransactionEntity>

    @Query("SELECT * FROM transactions")
    suspend fun getAllIncludingDeleted(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<TransactionEntity?>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<TransactionEntity>)

    @Update
    suspend fun update(entity: TransactionEntity)

    @Query("UPDATE transactions SET isDeleted = 1, deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE transactions SET isDeleted = 0, deletedAt = NULL, updatedAt = :now WHERE id = :id")
    suspend fun restore(id: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun hardDelete(id: String)

    @Query("DELETE FROM transactions WHERE isSampleData = 1")
    suspend fun deleteSampleData()

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    @Query("UPDATE transactions SET categoryId = :targetCategoryId, subcategoryId = NULL, updatedAt = :now WHERE categoryId = :fromCategoryId")
    suspend fun reassignCategory(fromCategoryId: String, targetCategoryId: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE transactions SET subcategoryId = NULL, updatedAt = :now WHERE subcategoryId = :fromSubcategoryId")
    suspend fun clearSubcategory(fromSubcategoryId: String, now: Long = System.currentTimeMillis())
}

@Dao
interface TransactionSourceDao {
    @Query("SELECT * FROM transaction_sources WHERE transactionId = :transactionId ORDER BY sourceTimestamp ASC")
    fun observeForTransaction(transactionId: String): Flow<List<TransactionSourceEntity>>

    @Query("SELECT * FROM transaction_sources")
    suspend fun getAll(): List<TransactionSourceEntity>

    @Query("SELECT * FROM transaction_sources WHERE sourceType = :sourceType AND sourceItemId = :sourceItemId LIMIT 1")
    suspend fun findBySource(sourceType: String, sourceItemId: String): TransactionSourceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TransactionSourceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<TransactionSourceEntity>)

    @Query("DELETE FROM transaction_sources WHERE transactionId = :transactionId")
    suspend fun deleteForTransaction(transactionId: String)

    @Query("DELETE FROM transaction_sources")
    suspend fun deleteAll()
}

@Dao
interface FieldOverrideDao {
    @Query("SELECT * FROM field_overrides WHERE transactionId = :transactionId")
    fun observeForTransaction(transactionId: String): Flow<List<FieldOverrideEntity>>

    @Query("SELECT * FROM field_overrides WHERE transactionId = :transactionId")
    suspend fun getForTransaction(transactionId: String): List<FieldOverrideEntity>

    @Query("SELECT * FROM field_overrides")
    suspend fun getAll(): List<FieldOverrideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FieldOverrideEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<FieldOverrideEntity>)

    @Query("DELETE FROM field_overrides WHERE transactionId = :transactionId AND fieldName = :fieldName")
    suspend fun deleteField(transactionId: String, fieldName: String)

    @Query("DELETE FROM field_overrides WHERE transactionId = :transactionId")
    suspend fun deleteForTransaction(transactionId: String)

    @Query("DELETE FROM field_overrides")
    suspend fun deleteAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE categories SET parentCategoryId = :newParentId WHERE parentCategoryId = :oldParentId")
    suspend fun reparentChildren(oldParentId: String, newParentId: String?)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface MerchantRuleDao {
    @Query("SELECT * FROM merchant_rules ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MerchantRuleEntity>>

    @Query("SELECT * FROM merchant_rules WHERE enabled = 1")
    suspend fun getEnabled(): List<MerchantRuleEntity>

    @Query("SELECT * FROM merchant_rules")
    suspend fun getAll(): List<MerchantRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MerchantRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<MerchantRuleEntity>)

    @Query("DELETE FROM merchant_rules WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM merchant_rules")
    suspend fun deleteAll()
}

@Dao
interface SyncDao {
    @Query("SELECT * FROM sync_state ORDER BY sourceType ASC")
    fun observeStates(): Flow<List<SyncStateEntity>>

    @Query("SELECT * FROM sync_state WHERE sourceType = :sourceType LIMIT 1")
    suspend fun getState(sourceType: String): SyncStateEntity?

    @Query("SELECT * FROM sync_state")
    suspend fun getAllStates(): List<SyncStateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertState(entity: SyncStateEntity)

    @Query("SELECT * FROM sync_logs ORDER BY startedAt DESC LIMIT 100")
    fun observeLogs(): Flow<List<SyncLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(entity: SyncLogEntity)

    @Query("DELETE FROM sync_logs")
    suspend fun clearLogs()

    @Query("DELETE FROM sync_state")
    suspend fun deleteAllStates()
}

@Dao
interface EditHistoryDao {
    @Query("SELECT * FROM transaction_edit_history WHERE transactionId = :transactionId ORDER BY changedAt DESC")
    fun observeForTransaction(transactionId: String): Flow<List<TransactionEditHistoryEntity>>

    @Query("SELECT * FROM transaction_edit_history")
    suspend fun getAll(): List<TransactionEditHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: TransactionEditHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<TransactionEditHistoryEntity>)

    @Query("DELETE FROM transaction_edit_history WHERE transactionId = :transactionId")
    suspend fun deleteForTransaction(transactionId: String)

    @Query("DELETE FROM transaction_edit_history")
    suspend fun deleteAll()
}

@Dao
interface SplitAllocationDao {
    @Query("SELECT * FROM split_allocations ORDER BY id ASC")
    fun observeAll(): Flow<List<SplitAllocationEntity>>

    @Query("SELECT * FROM split_allocations WHERE transactionId = :transactionId ORDER BY id ASC")
    fun observeForTransaction(transactionId: String): Flow<List<SplitAllocationEntity>>

    @Query("SELECT * FROM split_allocations WHERE transactionId = :transactionId")
    suspend fun getForTransaction(transactionId: String): List<SplitAllocationEntity>

    @Query("SELECT * FROM split_allocations")
    suspend fun getAll(): List<SplitAllocationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<SplitAllocationEntity>)

    @Query("DELETE FROM split_allocations WHERE transactionId = :transactionId")
    suspend fun deleteForTransaction(transactionId: String)

    @Query("UPDATE split_allocations SET categoryId = :targetId, subcategoryId = NULL WHERE categoryId = :fromId")
    suspend fun reassignCategory(fromId: String, targetId: String)

    @Query("DELETE FROM split_allocations")
    suspend fun deleteAll()
}

@Dao
interface IgnoredSourceDao {
    @Query("SELECT * FROM ignored_sources ORDER BY ignoredAt DESC")
    fun observeAll(): Flow<List<IgnoredSourceEntity>>

    @Query("SELECT * FROM ignored_sources")
    suspend fun getAll(): List<IgnoredSourceEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM ignored_sources WHERE sourceType = :sourceType AND sourceItemId = :sourceItemId)")
    suspend fun isIgnored(sourceType: String, sourceItemId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: IgnoredSourceEntity)

    @Query("DELETE FROM ignored_sources WHERE sourceType = :sourceType AND sourceItemId = :sourceItemId")
    suspend fun remove(sourceType: String, sourceItemId: String)

    @Query("DELETE FROM ignored_sources")
    suspend fun deleteAll()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM category_budgets")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM category_budgets")
    suspend fun getAll(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BudgetEntity)

    @Query("DELETE FROM category_budgets WHERE categoryId = :categoryId")
    suspend fun deleteByCategory(categoryId: String)

    @Query("DELETE FROM category_budgets")
    suspend fun deleteAll()
}

@Dao
interface BillReminderDao {
    @Query("SELECT * FROM bill_reminders ORDER BY isPaidThisCycle ASC, nextDueAt ASC")
    fun observeAll(): Flow<List<BillReminderEntity>>

    @Query("SELECT * FROM bill_reminders ORDER BY isPaidThisCycle ASC, nextDueAt ASC")
    suspend fun getAll(): List<BillReminderEntity>

    @Query("SELECT * FROM bill_reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): BillReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BillReminderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<BillReminderEntity>)

    @Query("DELETE FROM bill_reminders WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM bill_reminders")
    suspend fun deleteAll()
}
