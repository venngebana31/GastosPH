package com.gastosph.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Classifies income or expense transactions (spec §21.2, OD-007).
 * Uniqueness is enforced on `(normalized_name, transaction_type)`.
 */
@Entity(
    tableName = "categories",
    indices = [
        Index(value = ["transaction_type"]),
        Index(value = ["is_archived"]),
        Index(value = ["normalized_name", "transaction_type"], unique = true),
    ],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "name")
    val name: String,

    /** Lowercased, trimmed [name] used to prevent case-insensitive duplicate categories. */
    @ColumnInfo(name = "normalized_name")
    val normalizedName: String,

    @ColumnInfo(name = "transaction_type")
    val transactionType: CategoryTransactionType,

    @ColumnInfo(name = "icon_key")
    val iconKey: String? = null,

    @ColumnInfo(name = "color_key")
    val colorKey: String? = null,

    @ColumnInfo(name = "is_default")
    val isDefault: Boolean = false,

    @ColumnInfo(name = "is_archived")
    val isArchived: Boolean = false,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
