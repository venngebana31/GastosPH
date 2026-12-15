package com.gastosph.app.domain.usecase

import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.model.Category
import com.gastosph.app.domain.model.CategoryKind
import com.gastosph.app.domain.repository.CategoryRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class CategoryUseCasesTest {

    private val repo: CategoryRepository = mockk(relaxed = true)
    private val fixedClock = object : ClockProvider {
        override val zoneId: ZoneId = ZoneId.of("Asia/Manila")
        override val clock: Clock = Clock.fixed(Instant.ofEpochMilli(1_000L), zoneId)
    }

    @Test
    fun `saveCategory rejects duplicate name within same kind but allows same name in opposite kind`() = runTest {
        val existing = listOf(
            Category(1L, "Others", CategoryKind.EXPENSE, null, null, isDefault = true, isArchived = false),
        )
        every { repo.observeCategories(includeArchived = true) } returns flowOf(existing)
        coEvery { repo.createCategory(any(), any(), any(), any(), any()) } returns 9L

        val useCase = SaveCategoryUseCase(repo, fixedClock)

        val duplicate = useCase(name = "  others ", kind = CategoryKind.EXPENSE)
        assertTrue(duplicate is DomainResult.Failure)

        val oppositeKind = useCase(name = "Others", kind = CategoryKind.INCOME)
        assertEquals(DomainResult.Success(9L), oppositeKind)
    }

    @Test
    fun `deleteCategory blocks deletion when transactions reference it`() = runTest {
        coEvery { repo.countTransactions(3L) } returns 4
        val useCase = DeleteCategoryUseCase(repo)

        val result = useCase(3L)
        assertTrue(result is DomainResult.Failure)
        coVerify(exactly = 0) { repo.deleteCategory(any()) }
    }
}
