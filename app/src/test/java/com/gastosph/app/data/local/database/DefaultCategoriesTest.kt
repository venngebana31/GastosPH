package com.gastosph.app.data.local.database

import com.gastosph.app.data.local.entity.CategoryTransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultCategoriesTest {

    @Test
    fun `default categories cover all 12 expense and 7 income categories with unique keys`() {
        assertEquals(12, DefaultCategories.expenseDefaults.size)
        assertEquals(7, DefaultCategories.incomeDefaults.size)
        assertEquals(19, DefaultCategories.allDefaults.size)

        assertTrue(DefaultCategories.expenseDefaults.all { it.transactionType == CategoryTransactionType.EXPENSE })
        assertTrue(DefaultCategories.incomeDefaults.all { it.transactionType == CategoryTransactionType.INCOME })

        val uniqueKeys = DefaultCategories.allDefaults.map { it.normalizedName to it.transactionType }.toSet()
        assertEquals(DefaultCategories.allDefaults.size, uniqueKeys.size)
    }

    @Test
    fun `normalizeCategoryName trims, lowercases, and collapses whitespace`() {
        assertEquals("food & dining", normalizeCategoryName("  Food   &   Dining "))
    }
}
