package com.gastosph.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.gastosph.app.data.local.entity.WalletEntity
import com.gastosph.app.data.local.relation.WalletWithBalance
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(wallet: WalletEntity): Long

    @Update
    suspend fun update(wallet: WalletEntity)

    /**
     * Physical deletion is restricted by foreign keys while dependent transactions,
     * budgets, or recurring schedules exist (FR-WAL-006, §22). Prefer [setArchived].
     */
    @Delete
    suspend fun delete(wallet: WalletEntity)

    @Query("SELECT * FROM wallets WHERE id = :walletId")
    suspend fun getById(walletId: Long): WalletEntity?

    @Query("SELECT * FROM wallets WHERE is_archived = 0 ORDER BY name ASC")
    fun observeActiveWallets(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets ORDER BY is_archived ASC, name ASC")
    fun observeAllWallets(): Flow<List<WalletEntity>>

    @Query("UPDATE wallets SET is_archived = :isArchived, updated_at = :updatedAt WHERE id = :walletId")
    suspend fun setArchived(walletId: Long, isArchived: Boolean, updatedAt: Long)

    @Query("SELECT COUNT(*) FROM transactions WHERE wallet_id = :walletId")
    suspend fun countTransactionsForWallet(walletId: Long): Int

    /**
     * Computes each active wallet's balance using exact integer minor units (§24.1):
     * `opening_balance_minor + active INCOME - active EXPENSE`, excluding trashed
     * transactions and enforcing currency match.
     */
    @Query(
        """
        SELECT w.*,
               w.opening_balance_minor + COALESCE(
                   SUM(
                       CASE
                           WHEN t.id IS NOT NULL AND t.is_trashed = 0 AND t.currency_code = w.currency_code THEN
                               CASE t.type
                                   WHEN 'INCOME' THEN t.amount_minor
                                   WHEN 'EXPENSE' THEN -t.amount_minor
                                   ELSE 0
                               END
                           ELSE 0
                       END
                   ),
                   0
               ) AS balanceMinor
        FROM wallets w
        LEFT JOIN transactions t ON t.wallet_id = w.id
        WHERE (:includeArchived = 1 OR w.is_archived = 0)
        GROUP BY w.id
        ORDER BY w.is_archived ASC, w.name ASC
        """,
    )
    fun observeWalletsWithBalance(includeArchived: Boolean = false): Flow<List<WalletWithBalance>>

    @Query(
        """
        SELECT w.*,
               w.opening_balance_minor + COALESCE(
                   SUM(
                       CASE
                           WHEN t.id IS NOT NULL AND t.is_trashed = 0 AND t.currency_code = w.currency_code THEN
                               CASE t.type
                                   WHEN 'INCOME' THEN t.amount_minor
                                   WHEN 'EXPENSE' THEN -t.amount_minor
                                   ELSE 0
                               END
                           ELSE 0
                       END
                   ),
                   0
               ) AS balanceMinor
        FROM wallets w
        LEFT JOIN transactions t ON t.wallet_id = w.id
        WHERE w.id = :walletId
        GROUP BY w.id
        """,
    )
    suspend fun getWalletWithBalance(walletId: Long): WalletWithBalance?
}
