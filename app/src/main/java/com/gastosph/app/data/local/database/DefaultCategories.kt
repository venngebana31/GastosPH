package com.gastosph.app.data.local.database

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.gastosph.app.data.local.entity.CategoryEntity
import com.gastosph.app.data.local.entity.CategoryTransactionType
import java.util.Locale

/** Definition of a built-in seeded category (spec §3.6, OD-007). */
data class DefaultCategorySeed(
    val name: String,
    val transactionType: CategoryTransactionType,
    val iconKey: String,
    val colorKey: String,
) {
    val normalizedName: String
        get() = normalizeCategoryName(name)
}

/**
 * Default expense and income categories seeded into a newly created database
 * (spec FR-CAT-001, §3.6, OD-007).
 */
object DefaultCategories {

    val expenseDefaults: List<DefaultCategorySeed> = listOf(
        DefaultCategorySeed("Food", CategoryTransactionType.EXPENSE, "food", "cat_food"),
        DefaultCategorySeed("Transportation", CategoryTransactionType.EXPENSE, "transport", "cat_transport"),
        DefaultCategorySeed("Shopping", CategoryTransactionType.EXPENSE, "shopping", "cat_shopping"),
        DefaultCategorySeed("Housing", CategoryTransactionType.EXPENSE, "housing", "cat_housing"),
        DefaultCategorySeed("Utilities", CategoryTransactionType.EXPENSE, "utilities", "cat_utilities"),
        DefaultCategorySeed("Healthcare", CategoryTransactionType.EXPENSE, "healthcare", "cat_healthcare"),
        DefaultCategorySeed("Entertainment", CategoryTransactionType.EXPENSE, "entertainment", "cat_entertainment"),
        DefaultCategorySeed("Education", CategoryTransactionType.EXPENSE, "education", "cat_education"),
        DefaultCategorySeed("Bills", CategoryTransactionType.EXPENSE, "bills", "cat_bills"),
        DefaultCategorySeed("Travel", CategoryTransactionType.EXPENSE, "travel", "cat_travel"),
        DefaultCategorySeed("Pets", CategoryTransactionType.EXPENSE, "pets", "cat_pets"),
        DefaultCategorySeed("Others", CategoryTransactionType.EXPENSE, "others_expense", "cat_other"),
    )

    val incomeDefaults: List<DefaultCategorySeed> = listOf(
        DefaultCategorySeed("Salary", CategoryTransactionType.INCOME, "salary", "cat_salary"),
        DefaultCategorySeed("Business", CategoryTransactionType.INCOME, "business", "cat_business"),
        DefaultCategorySeed("Freelance", CategoryTransactionType.INCOME, "freelance", "cat_freelance"),
        DefaultCategorySeed("Allowance", CategoryTransactionType.INCOME, "allowance", "cat_allowance"),
        DefaultCategorySeed("Gifts", CategoryTransactionType.INCOME, "gifts", "cat_gifts"),
        DefaultCategorySeed("Interest", CategoryTransactionType.INCOME, "interest", "cat_interest"),
        DefaultCategorySeed("Others", CategoryTransactionType.INCOME, "others_income", "cat_other"),
    )

    val allDefaults: List<DefaultCategorySeed> = expenseDefaults + incomeDefaults

    fun toEntities(timestampMillis: Long): List<CategoryEntity> = allDefaults.map { seed ->
        CategoryEntity(
            name = seed.name,
            normalizedName = seed.normalizedName,
            transactionType = seed.transactionType,
            iconKey = seed.iconKey,
            colorKey = seed.colorKey,
            isDefault = true,
            isArchived = false,
            createdAt = timestampMillis,
            updatedAt = timestampMillis,
        )
    }

    fun seedIntoDatabase(db: SupportSQLiteDatabase, timestampMillis: Long) {
        db.beginTransaction()
        try {
            allDefaults.forEach { seed ->
                val values = ContentValues().apply {
                    put("name", seed.name)
                    put("normalized_name", seed.normalizedName)
                    put("transaction_type", seed.transactionType.name)
                    put("icon_key", seed.iconKey)
                    put("color_key", seed.colorKey)
                    put("is_default", 1)
                    put("is_archived", 0)
                    put("created_at", timestampMillis)
                    put("updated_at", timestampMillis)
                }
                db.insert("categories", SQLiteDatabase.CONFLICT_IGNORE, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}

fun normalizeCategoryName(raw: String): String =
    raw.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)

/**
 * Room callback that seeds default expense and income categories once on initial
 * database creation (spec §21.2).
 */
class DefaultCategorySeederCallback(
    private val timestampProvider: () -> Long = System::currentTimeMillis,
) : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        DefaultCategories.seedIntoDatabase(db, timestampProvider())
    }
}
