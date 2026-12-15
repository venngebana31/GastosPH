package com.gastosph.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.gastosph.app.data.local.entity.CategoryEntity
import com.gastosph.app.data.local.entity.CategoryTransactionType
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(categories: List<CategoryEntity>): List<Long>

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)

    @Query("SELECT * FROM categories WHERE id = :categoryId")
    suspend fun getById(categoryId: Long): CategoryEntity?

    @Query(
        """
        SELECT * FROM categories
        WHERE transaction_type = :type AND is_archived = 0
        ORDER BY is_default DESC, name ASC
        """,
    )
    fun observeActiveByType(type: CategoryTransactionType): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE is_archived = 0 ORDER BY transaction_type ASC, is_default DESC, name ASC")
    fun observeAllActive(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY transaction_type ASC, is_archived ASC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun countAll(): Int

    @Query("UPDATE categories SET is_archived = :isArchived, updated_at = :updatedAt WHERE id = :categoryId")
    suspend fun setArchived(categoryId: Long, isArchived: Boolean, updatedAt: Long)

    @Query("SELECT COUNT(*) FROM transactions WHERE category_id = :categoryId")
    suspend fun countTransactionsForCategory(categoryId: Long): Int
}
