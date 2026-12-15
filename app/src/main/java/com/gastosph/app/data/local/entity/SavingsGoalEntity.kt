package com.gastosph.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Savings goal target tracked via explicit manual contributions (spec §21.5).
 *
 * Current saved amount and completion status are derived from [SavingsContributionEntity]
 * rows rather than duplicated as mutable columns (spec §24.3).
 */
@Entity(
    tableName = "savings_goals",
    indices = [
        Index(value = ["is_archived"]),
        Index(value = ["target_date"]),
    ],
)
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "description")
    val description: String? = null,

    @ColumnInfo(name = "target_amount_minor")
    val targetAmountMinor: Long,

    @ColumnInfo(name = "currency_code")
    val currencyCode: String,

    @ColumnInfo(name = "target_date")
    val targetDate: LocalDate? = null,

    @ColumnInfo(name = "is_archived")
    val isArchived: Boolean = false,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
