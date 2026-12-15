package com.gastosph.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Manual contribution recorded toward a [SavingsGoalEntity] (spec §21.6, FR-SAV-006).
 *
 * Contributions are manual tracking records and do NOT silently create or deduct wallet
 * expenses. [sourceWalletId] is nullable until wallet-linking behavior (OD-009) is approved.
 */
@Entity(
    tableName = "savings_contributions",
    foreignKeys = [
        ForeignKey(
            entity = SavingsGoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goal_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["source_wallet_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["goal_id"]),
        Index(value = ["contributed_at"]),
        Index(value = ["goal_id", "contributed_at"]),
        Index(value = ["source_wallet_id"]),
    ],
)
data class SavingsContributionEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "goal_id")
    val goalId: Long,

    @ColumnInfo(name = "source_wallet_id")
    val sourceWalletId: Long? = null,

    @ColumnInfo(name = "amount_minor")
    val amountMinor: Long,

    @ColumnInfo(name = "currency_code")
    val currencyCode: String,

    @ColumnInfo(name = "contributed_at")
    val contributedAt: Long,

    @ColumnInfo(name = "note")
    val note: String? = null,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)
