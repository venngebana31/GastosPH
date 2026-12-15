package com.gastosph.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Cash, bank, or e-wallet container with a single ISO 4217 currency (spec §21.1, OD-006).
 */
@Entity(
    tableName = "wallets",
    indices = [
        Index(value = ["currency_code"]),
        Index(value = ["is_archived"]),
    ],
)
data class WalletEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "type")
    val type: WalletType,

    @ColumnInfo(name = "currency_code")
    val currencyCode: String,

    @ColumnInfo(name = "opening_balance_minor")
    val openingBalanceMinor: Long,

    @ColumnInfo(name = "description")
    val description: String? = null,

    @ColumnInfo(name = "is_archived")
    val isArchived: Boolean = false,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
