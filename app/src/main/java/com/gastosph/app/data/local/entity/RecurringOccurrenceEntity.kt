package com.gastosph.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One due instance generated from a [RecurringScheduleEntity] (spec §21.8).
 *
 * Unique index on `(schedule_id, due_at)` prevents duplicate occurrence generation.
 * [transactionId] is populated atomically only when the user explicitly confirms the
 * occurrence (FR-REC-005, FR-REC-006).
 */
@Entity(
    tableName = "recurring_occurrences",
    foreignKeys = [
        ForeignKey(
            entity = RecurringScheduleEntity::class,
            parentColumns = ["id"],
            childColumns = ["schedule_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transaction_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["schedule_id", "due_at"], unique = true),
        Index(value = ["status"]),
        Index(value = ["due_at"]),
        Index(value = ["transaction_id"]),
    ],
)
data class RecurringOccurrenceEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "schedule_id")
    val scheduleId: Long,

    @ColumnInfo(name = "due_at")
    val dueAt: Long,

    @ColumnInfo(name = "status")
    val status: RecurringOccurrenceStatus = RecurringOccurrenceStatus.PENDING,

    @ColumnInfo(name = "transaction_id")
    val transactionId: Long? = null,

    @ColumnInfo(name = "confirmed_at")
    val confirmedAt: Long? = null,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
