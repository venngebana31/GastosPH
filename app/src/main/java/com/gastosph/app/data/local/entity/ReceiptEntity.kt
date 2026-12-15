package com.gastosph.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Receipt metadata linked 1-to-1 with a single expense [TransactionEntity] (spec §21.9).
 *
 * Intentionally restricted to approved receipt fields only (FR-RCP-003): store name,
 * purchase date, total amount (plus line items in [ReceiptItemEntity]). Image bytes are
 * stored in private app storage and referenced via [imageRelativePath], never as a BLOB
 * (FR-RCP-012).
 */
@Entity(
    tableName = "receipts",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transaction_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["transaction_id"], unique = true),
    ],
)
data class ReceiptEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "transaction_id")
    val transactionId: Long,

    @ColumnInfo(name = "store_name")
    val storeName: String? = null,

    @ColumnInfo(name = "purchase_date")
    val purchaseDate: LocalDate? = null,

    @ColumnInfo(name = "total_amount_minor")
    val totalAmountMinor: Long,

    @ColumnInfo(name = "currency_code")
    val currencyCode: String,

    @ColumnInfo(name = "image_relative_path")
    val imageRelativePath: String? = null,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
