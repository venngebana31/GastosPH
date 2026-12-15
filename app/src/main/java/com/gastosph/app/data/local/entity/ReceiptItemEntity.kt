package com.gastosph.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Descriptive line item belonging to a [ReceiptEntity] (spec §21.10, FR-RCP-010, FR-RCP-011).
 *
 * Receipt items are never counted as independent wallet transactions or additional expenses.
 * [quantity] is stored as an exact decimal string (never Float/Double).
 */
@Entity(
    tableName = "receipt_items",
    foreignKeys = [
        ForeignKey(
            entity = ReceiptEntity::class,
            parentColumns = ["id"],
            childColumns = ["receipt_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["receipt_id"]),
    ],
)
data class ReceiptItemEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "receipt_id")
    val receiptId: Long,

    @ColumnInfo(name = "item_name")
    val itemName: String,

    @ColumnInfo(name = "quantity")
    val quantity: String,

    @ColumnInfo(name = "unit_price_minor")
    val unitPriceMinor: Long,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
