package com.gastosph.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.gastosph.app.data.local.entity.SavingsContributionEntity
import com.gastosph.app.data.local.entity.SavingsGoalEntity
import com.gastosph.app.data.local.relation.SavingsGoalWithContributions
import com.gastosph.app.data.local.relation.SavingsGoalWithTotal
import kotlinx.coroutines.flow.Flow

@Dao
interface SavingsGoalDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGoal(goal: SavingsGoalEntity): Long

    @Update
    suspend fun updateGoal(goal: SavingsGoalEntity)

    @Delete
    suspend fun deleteGoal(goal: SavingsGoalEntity)

    @Query("SELECT * FROM savings_goals WHERE id = :goalId")
    suspend fun getGoalById(goalId: Long): SavingsGoalEntity?

    @Query("UPDATE savings_goals SET is_archived = :isArchived, updated_at = :updatedAt WHERE id = :goalId")
    suspend fun setArchived(goalId: Long, isArchived: Boolean, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertContribution(contribution: SavingsContributionEntity): Long

    @Delete
    suspend fun deleteContribution(contribution: SavingsContributionEntity)

    @Query("DELETE FROM savings_contributions WHERE id = :contributionId")
    suspend fun deleteContributionById(contributionId: Long)

    @Query("SELECT COUNT(*) FROM savings_contributions WHERE goal_id = :goalId")
    suspend fun countContributionsForGoal(goalId: Long): Int

    @Query(
        """
        SELECT g.*,
               COALESCE(
                   SUM(
                       CASE
                           WHEN c.id IS NOT NULL AND c.currency_code = g.currency_code THEN c.amount_minor
                           ELSE 0
                       END
                   ),
                   0
               ) AS savedAmountMinor
        FROM savings_goals g
        LEFT JOIN savings_contributions c ON c.goal_id = g.id
        WHERE g.id = :goalId
        GROUP BY g.id
        """,
    )
    fun observeGoalWithTotalById(goalId: Long): Flow<SavingsGoalWithTotal?>

    @Query(
        """
        SELECT g.*,
               COALESCE(
                   SUM(
                       CASE
                           WHEN c.id IS NOT NULL AND c.currency_code = g.currency_code THEN c.amount_minor
                           ELSE 0
                       END
                   ),
                   0
               ) AS savedAmountMinor
        FROM savings_goals g
        LEFT JOIN savings_contributions c ON c.goal_id = g.id
        WHERE g.id = :goalId
        GROUP BY g.id
        """,
    )
    suspend fun getGoalWithTotalById(goalId: Long): SavingsGoalWithTotal?

    /**
     * Derives each goal's saved total from its matching-currency contributions (§24.3).
     */
    @Query(
        """
        SELECT g.*,
               COALESCE(
                   SUM(
                       CASE
                           WHEN c.id IS NOT NULL AND c.currency_code = g.currency_code THEN c.amount_minor
                           ELSE 0
                       END
                   ),
                   0
               ) AS savedAmountMinor
        FROM savings_goals g
        LEFT JOIN savings_contributions c ON c.goal_id = g.id
        WHERE (:includeArchived = 1 OR g.is_archived = 0)
        GROUP BY g.id
        ORDER BY g.is_archived ASC, g.target_date ASC, g.name ASC
        """,
    )
    fun observeGoalsWithTotal(includeArchived: Boolean = false): Flow<List<SavingsGoalWithTotal>>

    @Transaction
    @Query("SELECT * FROM savings_goals WHERE id = :goalId")
    fun observeGoalWithContributions(goalId: Long): Flow<SavingsGoalWithContributions?>

    @Query("SELECT * FROM savings_contributions WHERE goal_id = :goalId ORDER BY contributed_at DESC, id DESC")
    fun observeContributionsForGoal(goalId: Long): Flow<List<SavingsContributionEntity>>
}
