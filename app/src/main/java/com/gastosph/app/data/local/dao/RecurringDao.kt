package com.gastosph.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.gastosph.app.data.local.entity.RecurringOccurrenceEntity
import com.gastosph.app.data.local.entity.RecurringOccurrenceStatus
import com.gastosph.app.data.local.entity.RecurringScheduleEntity
import com.gastosph.app.data.local.entity.TransactionEntity
import com.gastosph.app.data.local.relation.RecurringScheduleWithOccurrences
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSchedule(schedule: RecurringScheduleEntity): Long

    @Update
    suspend fun updateSchedule(schedule: RecurringScheduleEntity)

    @Query("SELECT * FROM recurring_schedules WHERE id = :scheduleId")
    suspend fun getScheduleById(scheduleId: Long): RecurringScheduleEntity?

    @Query("SELECT * FROM recurring_schedules WHERE is_enabled = 1 ORDER BY next_due_at ASC")
    fun observeEnabledSchedules(): Flow<List<RecurringScheduleEntity>>

    @Query("SELECT * FROM recurring_schedules ORDER BY is_enabled DESC, next_due_at ASC")
    fun observeAllSchedules(): Flow<List<RecurringScheduleEntity>>

    @Transaction
    @Query("SELECT * FROM recurring_schedules WHERE id = :scheduleId")
    fun observeScheduleWithOccurrences(scheduleId: Long): Flow<RecurringScheduleWithOccurrences?>

    /**
     * Ignores duplicates colliding with the unique `(schedule_id, due_at)` index (§21.8).
     * Returns `-1L` if the occurrence already exists.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOccurrenceIgnore(occurrence: RecurringOccurrenceEntity): Long

    @Query("SELECT * FROM recurring_occurrences WHERE id = :occurrenceId")
    suspend fun getOccurrenceById(occurrenceId: Long): RecurringOccurrenceEntity?

    @Query("SELECT * FROM recurring_occurrences WHERE status IN ('PENDING', 'POSTPONED') ORDER BY due_at ASC")
    fun observeActionableOccurrences(): Flow<List<RecurringOccurrenceEntity>>

    @Query("SELECT * FROM recurring_schedules WHERE is_enabled = 1 ORDER BY next_due_at ASC")
    suspend fun getEnabledSchedulesSnapshot(): List<RecurringScheduleEntity>

    @Query(
        """
        UPDATE recurring_schedules
        SET is_enabled = :isEnabled, updated_at = :updatedAt
        WHERE id = :scheduleId
        """,
    )
    suspend fun setScheduleEnabled(scheduleId: Long, isEnabled: Boolean, updatedAt: Long)

    @Query(
        """
        UPDATE recurring_schedules
        SET next_due_at = :nextDueAt, is_enabled = :stillEnabled, updated_at = :updatedAt
        WHERE id = :scheduleId
        """,
    )
    suspend fun advanceScheduleNextDue(
        scheduleId: Long,
        nextDueAt: Long,
        stillEnabled: Boolean,
        updatedAt: Long,
    )

    @Query(
        """
        UPDATE recurring_occurrences
        SET status = 'POSTPONED', due_at = :newDueAt, updated_at = :updatedAt
        WHERE id = :occurrenceId AND status != 'CONFIRMED'
        """,
    )
    suspend fun postponeOccurrence(occurrenceId: Long, newDueAt: Long, updatedAt: Long): Int

    @Query("SELECT * FROM recurring_occurrences WHERE status = 'PENDING' ORDER BY due_at ASC")
    fun observePendingOccurrences(): Flow<List<RecurringOccurrenceEntity>>

    @Query(
        """
        UPDATE recurring_occurrences
        SET status = :status, updated_at = :updatedAt
        WHERE id = :occurrenceId AND status != 'CONFIRMED'
        """,
    )
    suspend fun updateNonConfirmedStatus(
        occurrenceId: Long,
        status: RecurringOccurrenceStatus,
        updatedAt: Long,
    ): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Query(
        """
        UPDATE recurring_occurrences
        SET status = 'CONFIRMED',
            transaction_id = :transactionId,
            confirmed_at = :confirmedAt,
            updated_at = :confirmedAt
        WHERE id = :occurrenceId AND status != 'CONFIRMED'
        """,
    )
    suspend fun markOccurrenceConfirmed(
        occurrenceId: Long,
        transactionId: Long,
        confirmedAt: Long,
    ): Int

    /**
     * Atomically creates the financial transaction and marks the occurrence CONFIRMED
     * (spec §21.8, §23, FR-REC-005).
     *
     * Idempotent guard: if the occurrence is already CONFIRMED, returns its existing
     * `transaction_id` without creating a duplicate transaction.
     */
    @Transaction
    suspend fun confirmOccurrenceAtomically(
        occurrenceId: Long,
        transaction: TransactionEntity,
        confirmedAt: Long,
    ): Long {
        val existing = getOccurrenceById(occurrenceId)
            ?: throw IllegalArgumentException("Recurring occurrence not found: $occurrenceId")
        if (existing.status == RecurringOccurrenceStatus.CONFIRMED && existing.transactionId != null) {
            return existing.transactionId
        }
        val transactionId = insertTransaction(transaction)
        val updatedRows = markOccurrenceConfirmed(occurrenceId, transactionId, confirmedAt)
        check(updatedRows == 1) { "Failed to confirm recurring occurrence $occurrenceId" }
        return transactionId
    }
}
