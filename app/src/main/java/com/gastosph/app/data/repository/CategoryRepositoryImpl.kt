package com.gastosph.app.data.repository

import com.gastosph.app.core.common.IoDispatcher
import com.gastosph.app.data.local.dao.CategoryDao
import com.gastosph.app.data.local.database.normalizeCategoryName
import com.gastosph.app.data.local.entity.CategoryEntity
import com.gastosph.app.data.mapper.toDomain
import com.gastosph.app.data.mapper.toEntity
import com.gastosph.app.domain.model.Category
import com.gastosph.app.domain.model.CategoryKind
import com.gastosph.app.domain.repository.CategoryRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepositoryImpl @Inject constructor(
    private val categoryDao: CategoryDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : CategoryRepository {

    override fun observeCategories(includeArchived: Boolean): Flow<List<Category>> =
        (if (includeArchived) categoryDao.observeAll() else categoryDao.observeAllActive())
            .map { list -> list.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun observeActiveCategoriesByKind(kind: CategoryKind): Flow<List<Category>> =
        categoryDao.observeActiveByType(kind.toEntity())
            .map { list -> list.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override suspend fun getCategoryById(categoryId: Long): Category? = withContext(ioDispatcher) {
        categoryDao.getById(categoryId)?.toDomain()
    }

    override suspend fun countTransactions(categoryId: Long): Int = withContext(ioDispatcher) {
        categoryDao.countTransactionsForCategory(categoryId)
    }

    override suspend fun createCategory(
        name: String,
        kind: CategoryKind,
        iconKey: String?,
        colorKey: String?,
        timestampMillis: Long,
    ): Long = withContext(ioDispatcher) {
        categoryDao.insert(
            CategoryEntity(
                name = name,
                normalizedName = normalizeCategoryName(name),
                transactionType = kind.toEntity(),
                iconKey = iconKey,
                colorKey = colorKey,
                isDefault = false,
                isArchived = false,
                createdAt = timestampMillis,
                updatedAt = timestampMillis,
            ),
        )
    }

    override suspend fun updateCategory(
        categoryId: Long,
        name: String,
        iconKey: String?,
        colorKey: String?,
        timestampMillis: Long,
    ) = withContext(ioDispatcher) {
        val existing = categoryDao.getById(categoryId)
            ?: throw IllegalArgumentException("Category $categoryId not found")
        categoryDao.update(
            existing.copy(
                name = name,
                normalizedName = normalizeCategoryName(name),
                iconKey = iconKey ?: existing.iconKey,
                colorKey = colorKey ?: existing.colorKey,
                updatedAt = timestampMillis,
            ),
        )
    }

    override suspend fun setArchived(
        categoryId: Long,
        isArchived: Boolean,
        timestampMillis: Long,
    ) = withContext(ioDispatcher) {
        categoryDao.setArchived(categoryId, isArchived, timestampMillis)
    }

    override suspend fun deleteCategory(categoryId: Long) = withContext(ioDispatcher) {
        val existing = categoryDao.getById(categoryId) ?: return@withContext
        categoryDao.delete(existing)
    }
}
