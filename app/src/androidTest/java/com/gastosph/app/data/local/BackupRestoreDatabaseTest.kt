package com.gastosph.app.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gastosph.app.data.local.dao.RawDatabaseSnapshot
import com.gastosph.app.data.local.database.GastosDatabase
import com.gastosph.app.data.local.entity.TransactionEntity
import com.gastosph.app.data.local.entity.TransactionType
import com.gastosph.app.data.local.entity.WalletEntity
import com.gastosph.app.data.local.entity.WalletType
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verifies atomic full-database snapshot & restore rollback guarantees (FR-BKP-009, NFR-REL-002).
 */
@RunWith(AndroidJUnit4::class)
class BackupRestoreDatabaseTest {

    private lateinit var db: GastosDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GastosDatabase::class.java).build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun failedAtomicReplaceRollsBackCompletelyWithoutChangingExistingData() = runTest {
        val walletId = db.walletDao().insert(
            WalletEntity(name = "Original Wallet", type = WalletType.CASH, currencyCode = "PHP", openingBalanceMinor = 50_000L, createdAt = 1L, updatedAt = 1L),
        )
        db.transactionDao().insert(
            TransactionEntity(walletId = walletId, type = TransactionType.INCOME, amountMinor = 25_000L, currencyCode = "PHP", occurredAt = 10L, createdAt = 10L, updatedAt = 10L),
        )

        // Craft an invalid snapshot whose transaction violates FK (walletId = 999 does not exist)
        val corruptSnapshot = RawDatabaseSnapshot(
            wallets = listOf(WalletEntity(id = 10L, name = "New Wallet", type = WalletType.BANK, currencyCode = "PHP", openingBalanceMinor = 0L, createdAt = 2L, updatedAt = 2L)),
            categories = emptyList(),
            transactions = listOf(
                TransactionEntity(id = 10L, walletId = 999L, type = TransactionType.EXPENSE, amountMinor = 1_000L, currencyCode = "PHP", occurredAt = 20L, createdAt = 20L, updatedAt = 20L),
            ),
            receipts = emptyList(),
            receiptItems = emptyList(),
            budgets = emptyList(),
            savingsGoals = emptyList(),
            savingsContributions = emptyList(),
            recurringSchedules = emptyList(),
            recurringOccurrences = emptyList(),
        )

        var threw = false
        try {
            db.backupDao().replaceAllTablesAtomically(corruptSnapshot)
        } catch (_: SQLiteConstraintException) {
            threw = true
        }
        assertTrue("Invalid restore snapshot must throw constraint error", threw)

        // Verify original wallet & balance are 100% intact after rollback!
        val restoredWallets = db.backupDao().getAllWallets()
        assertEquals(1, restoredWallets.size)
        assertEquals("Original Wallet", restoredWallets.single().name)
        assertEquals(75_000L, db.walletDao().getWalletWithBalance(walletId)?.balanceMinor)
    }
}
