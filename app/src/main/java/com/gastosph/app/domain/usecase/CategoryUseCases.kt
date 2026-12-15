package com.gastosph.app.domain.usecase

import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.model.Category
import com.gastosph.app.domain.model.CategoryKind
import com.gastosph.app.domain.repository.CategoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.Locale
import javax.inject.Inject

class ObserveCategoriesUseCase @Inject constructor(
    private val categoryRepository: CategoryRepository,
) {
    operator fun invoke(includeArchived: Boolean = false): Flow<List<Category>> =
        categoryRepository.observeCategories(includeArchived = includeArchived)

    fun byKind(kind: CategoryKind): Flow<List<Category>> =
        categoryRepository.observeActiveCategoriesByKind(kind)
}

class SaveCategoryUseCase @Inject constructor(
    private val categoryRepository: CategoryRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(
        categoryId: Long? = null,
        name: String,
        kind: CategoryKind,
        iconKey: String? = null,
        colorKey: String? = null,
    ): DomainResult<Long> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return DomainResult.Failure("Category name is required.")
        }

        val normalized = trimmed.replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)
        val existingAll = categoryRepository.observeCategories(includeArchived = true).first()
        val duplicate = existingAll.any { existing ->
            existing.kind == kind &&
                existing.id != categoryId &&
                existing.name.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT) == normalized
        }
        if (duplicate) {
            return DomainResult.Failure("A ${kind.displayLabel.lowercase(Locale.ROOT)} category named \"$trimmed\" already exists.")
        }

        val now = clockProvider.nowEpochMillis()
        return if (categoryId == null) {
            val id = categoryRepository.createCategory(
                name = trimmed,
                kind = kind,
                iconKey = iconKey,
                colorKey = colorKey,
                timestampMillis = now,
            )
            DomainResult.Success(id)
        } else {
            categoryRepository.updateCategory(
                categoryId = categoryId,
                name = trimmed,
                iconKey = iconKey,
                colorKey = colorKey,
                timestampMillis = now,
            )
            DomainResult.Success(categoryId)
        }
    }
}

class SetCategoryArchivedUseCase @Inject constructor(
    private val categoryRepository: CategoryRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(categoryId: Long, isArchived: Boolean) {
        categoryRepository.setArchived(categoryId, isArchived, clockProvider.nowEpochMillis())
    }
}

/**
 * Prevents deleting categories that still classify historical transactions (FR-CAT-004, §22).
 */
class DeleteCategoryUseCase @Inject constructor(
    private val categoryRepository: CategoryRepository,
) {
    suspend operator fun invoke(categoryId: Long): DomainResult<Unit> {
        val count = categoryRepository.countTransactions(categoryId)
        if (count > 0) {
            return DomainResult.Failure(
                "This category is used by $count transaction(s) and cannot be deleted. Archive it instead to preserve history.",
            )
        }
        return runCatching { categoryRepository.deleteCategory(categoryId) }.fold(
            onSuccess = { DomainResult.Success(Unit) },
            onFailure = {
                DomainResult.Failure(
                    "This category is referenced by existing records and cannot be deleted. Archive it instead.",
                )
            },
        )
    }
}
