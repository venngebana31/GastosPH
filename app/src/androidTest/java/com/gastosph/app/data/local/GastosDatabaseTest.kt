package com.gastosph.app.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gastosph.app.core.time.DateTimeStrategy
import com.gastosph.app.data.local.database.DefaultCategories
import com.gastosph.app.data.local.database.DefaultCategorySeederCallback
import com.gastosph.app.data.local.database.GastosDatabase
import com.gastosph.app.data.local.entity.BudgetEntity
import com.gastosph.app.data.local.entity.CategoryTransactionType
import com.gastosph.app.data.local.entity.ReceiptEntity
import com.gastosph.app.data.local.entity.ReceiptItemEntity
import com.gastosph.app.data.local.entity.RecurringOccurrenceEntity
import com.gastosph.app.data.local.entity.RecurringOccurrenceStatus
import com.gastosph.app.data.local.entity.RecurringScheduleEntity
import com.gastosph.app.data.local.entity.SavingsContributionEntity
import com.gastosph.app.data.local.entity.SavingsGoalEntity
import com.gastosph.app.data.local.entity.TransactionEntity
import com.gastosph.app.data.local.entity.TransactionType
import com.gastosph.app.data.local.entity.WalletEntity
import com.gastosph.app.data.local.entity.WalletType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
class GastosDatabaseTest {

    private lateinit var db: GastosDatabase
    private val now = 1_765_800_000_000L
    private val manila = ZoneId.of("Asia/Manila")

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GastosDatabase::class.java)
            .addCallback(DefaultCategorySeederCallback { now })
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun seedsDefaultExpenseAndIncomeCategoriesOnCreate() = runTest {
        val expense = db.categoryDao().observeActiveByType(CategoryTransactionType.EXPENSE).first()
        val income = db.categoryDao().observeActiveByType(CategoryTransactionType.INCOME).first()
        assertEquals(DefaultCategories.expenseDefaults.size, expense.size)
        assertEquals(DefaultCategories.incomeDefaults.size, income.size)
    }

    @Test
    fun walletBalanceComputesOpeningPlusIncomeMinusExpenseExcludingTrash() = runTest {
        val walletId = db.walletDao().insert(
            WalletEntity(
                name = "Cash",
                type = WalletType.CASH,
                currencyCode = "PHP",
                openingBalanceMinor = 100_000L, // PHP 1,000.00
                createdAt = now,
                updatedAt = now,
            ),
        )
        val txnDao = db.transactionDao()
        txnDao.insert(
            TransactionEntity(
                walletId = walletId,
                type = TransactionType.INCOME,
                amountMinor = 50_000L, // +500.00
                currencyCode = "PHP",
                occurredAt = now,
                createdAt = now,
                updatedAt = now,
            ),
        )
        val expenseId = txnDao.insert(
            TransactionEntity(
                walletId = walletId,
                type = TransactionType.EXPENSE,
                amountMinor = 25_050L, // -250.50
                currencyCode = "PHP",
                occurredAt = now,
                createdAt = now,
                updatedAt = now,
            ),
        )
        assertEquals(124_950L, db.walletDao().getWalletWithBalance(walletId)?.balanceMinor)

        // Move expense to trash -> balance restores to 150,000 minor units
        txnDao.moveToTrash(expenseId, trashedAt = now + 1000L)
        assertEquals(150_000L, db.walletDao().getWalletWithBalance(walletId)?.balanceMinor)

        // Restore expense -> balance returns to 124,950 minor units
        txnDao.restoreFromTrash(expenseId, restoredAt = now + 2000L)
        assertEquals(124_950L, db.walletDao().getWalletWithBalance(walletId)?.balanceMinor)
    }

    @Test(expected = SQLiteConstraintException::class)
    fun deletingWalletWithTransactionsIsRestrictedByForeignKey() = runTest {
        val walletId = db.walletDao().insert(
            WalletEntity(
                name = "Bank",
                type = WalletType.BANK,
                currencyCode = "PHP",
                openingBalanceMinor = 0L,
                createdAt = now,
                updatedAt = now,
            ),
        )
        db.transactionDao().insert(
            TransactionEntity(
                walletId = walletId,
                type = TransactionType.EXPENSE,
                amountMinor = 10_000L,
                currencyCode = "PHP",
                occurredAt = now,
                createdAt = now,
                updatedAt = now,
            ),
        )
        val wallet = db.walletDao().getById(walletId)!!
        db.walletDao().delete(wallet)
    }

    @Test
    fun receiptAndItemsAttachToOneExpenseAndItemsNeverDoubleCountInWalletBalance() = runTest {
        val walletId = db.walletDao().insert(
            WalletEntity(
                name = "E-Wallet",
                type = WalletType.EWALLET,
                currencyCode = "PHP",
                openingBalanceMinor = 200_000L,
                createdAt = now,
                updatedAt = now,
            ),
        )
        val expense = TransactionEntity(
            walletId = walletId,
            type = TransactionType.EXPENSE,
            amountMinor = 35_000L, // PHP 350.00
            currencyCode = "PHP",
            description = "Grocery run",
            occurredAt = now,
            createdAt = now,
            updatedAt = now,
        )
        val receipt = ReceiptEntity(
            transactionId = 0L,
            storeName = "Local Market",
            purchaseDate = LocalDate.of(2026, 12, 15),
            totalAmountMinor = 35_000L,
            currencyCode = "PHP",
            imageRelativePath = "receipts/r1.jpg",
            createdAt = now,
            updatedAt = now,
        )
        val items = listOf(
            ReceiptItemEntity(
                receiptId = 0L,
                itemName = "Rice",
                quantity = "2",
                unitPriceMinor = 10_000L,
                createdAt = now,
                updatedAt = now,
            ),
            ReceiptItemEntity(
                receiptId = 0L,
                itemName = "Milk",
                quantity = "1",
                unitPriceMinor = 15_000L,
                createdAt = now,
                updatedAt = now,
            ),
        )

        val txnId = db.transactionDao().insertExpenseWithReceiptAndItems(expense, receipt, items)

        // Wallet deducted ONLY once by 35,000, NOT additionally by receipt items (FR-RCP-011)
        assertEquals(165_000L, db.walletDao().getWalletWithBalance(walletId)?.balanceMinor)

        val loaded = db.transactionDao().getWithReceiptById(txnId)
        assertNotNull(loaded?.receiptWithItems)
        assertEquals("Local Market", loaded?.receiptWithItems?.receipt?.storeName)
        assertEquals(2, loaded?.receiptWithItems?.items?.size)

        // Trash + restore keeps receipt and items intact (FR-TRASH-004)
        db.transactionDao().moveToTrash(txnId, now + 1000L)
        db.transactionDao().restoreFromTrash(txnId, now + 2000L)
        val restored = db.transactionDao().getWithReceiptById(txnId)
        assertEquals(2, restored?.receiptWithItems?.items?.size)
        assertEquals(165_000L, db.walletDao().getWalletWithBalance(walletId)?.balanceMinor)
    }

    @Test
    fun budgetSpentCalculationRespectsDateBoundsCurrencyCategoryAndTrash() = runTest {
        val foodCategory = db.categoryDao()
            .observeActiveByType(CategoryTransactionType.EXPENSE)
            .first()
            .first { it.name == "Food" }

        val phpWalletId = db.walletDao().insert(
            WalletEntity(name = "PHP Cash", type = WalletType.CASH, currencyCode = "PHP", openingBalanceMinor = 0L, createdAt = now, updatedAt = now),
        )
        val usdWalletId = db.walletDao().insert(
            WalletEntity(name = "USD Bank", type = WalletType.BANK, currencyCode = "USD", openingBalanceMinor = 0L, createdAt = now, updatedAt = now),
        )

        val dec10 = ZonedDateTime.of(2026, 12, 10, 12, 0, 0, 0, manila).toInstant().toEpochMilli()
        val nov30 = ZonedDateTime.of(2026, 11, 30, 23, 59, 0, 0, manila).toInstant().toEpochMilli()

        // Eligible PHP Food expense inside range
        db.transactionDao().insert(
            TransactionEntity(walletId = phpWalletId, categoryId = foodCategory.id, type = TransactionType.EXPENSE, amountMinor = 12_500L, currencyCode = "PHP", occurredAt = dec10, createdAt = now, updatedAt = now),
        )
        // Trashed PHP Food expense -> excluded
        db.transactionDao().insert(
            TransactionEntity(walletId = phpWalletId, categoryId = foodCategory.id, type = TransactionType.EXPENSE, amountMinor = 5_000L, currencyCode = "PHP", occurredAt = dec10, createdAt = now, updatedAt = now, isTrashed = true, trashedAt = now),
        )
        // Out-of-range expense -> excluded
        db.transactionDao().insert(
            TransactionEntity(walletId = phpWalletId, categoryId = foodCategory.id, type = TransactionType.EXPENSE, amountMinor = 8_000L, currencyCode = "PHP", occurredAt = nov30, createdAt = now, updatedAt = now),
        )
        // USD expense in range -> excluded because currency != PHP
        db.transactionDao().insert(
            TransactionEntity(walletId = usdWalletId, categoryId = foodCategory.id, type = TransactionType.EXPENSE, amountMinor = 3_000L, currencyCode = "USD", occurredAt = dec10, createdAt = now, updatedAt = now),
        )

        val budget = BudgetEntity(
            name = "Dec Food",
            categoryId = foodCategory.id,
            walletId = null,
            amountLimitMinor = 50_000L,
            currencyCode = "PHP",
            startDate = LocalDate.of(2026, 12, 1),
            endDate = LocalDate.of(2026, 12, 31),
            createdAt = now,
            updatedAt = now,
        )
        db.budgetDao().insert(budget)

        val bounds = DateTimeStrategy.localDateRangeToEpochBounds(budget.startDate, budget.endDate, manila)
        val spent = db.budgetDao().getSpentMinor(
            currencyCode = budget.currencyCode,
            startInclusiveMillis = bounds.startInclusiveMillis,
            endExclusiveMillis = bounds.endExclusiveMillis,
            categoryId = budget.categoryId,
            walletId = budget.walletId,
        )
        assertEquals(12_500L, spent)
    }

    @Test
    fun savingsContributionsSumWithoutAffectingWalletBalance() = runTest {
        val walletId = db.walletDao().insert(
            WalletEntity(name = "Main", type = WalletType.BANK, currencyCode = "PHP", openingBalanceMinor = 500_000L, createdAt = now, updatedAt = now),
        )
        val goalId = db.savingsGoalDao().insertGoal(
            SavingsGoalEntity(name = "Emergency Fund", targetAmountMinor = 1_000_000L, currencyCode = "PHP", createdAt = now, updatedAt = now),
        )
        db.savingsGoalDao().insertContribution(
            SavingsContributionEntity(goalId = goalId, sourceWalletId = null, amountMinor = 100_000L, currencyCode = "PHP", contributedAt = now, createdAt = now),
        )
        db.savingsGoalDao().insertContribution(
            SavingsContributionEntity(goalId = goalId, sourceWalletId = null, amountMinor = 50_000L, currencyCode = "PHP", contributedAt = now + 1000L, createdAt = now),
        )

        val goals = db.savingsGoalDao().observeGoalsWithTotal().first()
        assertEquals(150_000L, goals.single().savedAmountMinor)
        // Wallet balance untouched (FR-SAV-006)
        assertEquals(500_000L, db.walletDao().getWalletWithBalance(walletId)?.balanceMinor)
    }

    @Test
    fun recurringOccurrenceConfirmationIsAtomicAndIdempotent() = runTest {
        val walletId = db.walletDao().insert(
            WalletEntity(name = "Bank", type = WalletType.BANK, currencyCode = "PHP", openingBalanceMinor = 100_000L, createdAt = now, updatedAt = now),
        )
        val scheduleId = db.recurringDao().insertSchedule(
            RecurringScheduleEntity(
                name = "Internet Bill",
                type = TransactionType.EXPENSE,
                walletId = walletId,
                amountMinor = 15_000L,
                currencyCode = "PHP",
                recurrenceRule = "MONTHLY:1",
                startDate = LocalDate.of(2026, 12, 15),
                nextDueAt = now,
                createdAt = now,
                updatedAt = now,
            ),
        )
        val occId = db.recurringDao().insertOccurrenceIgnore(
            RecurringOccurrenceEntity(scheduleId = scheduleId, dueAt = now, createdAt = now, updatedAt = now),
        )
        // Duplicate (schedule_id, due_at) ignored
        val dupId = db.recurringDao().insertOccurrenceIgnore(
            RecurringOccurrenceEntity(scheduleId = scheduleId, dueAt = now, createdAt = now, updatedAt = now),
        )
        assertEquals(-1L, dupId)

        // Pending occurrence does NOT alter balance
        assertEquals(100_000L, db.walletDao().getWalletWithBalance(walletId)?.balanceMinor)

        val txn = TransactionEntity(
            walletId = walletId,
            type = TransactionType.EXPENSE,
            amountMinor = 15_000L,
            currencyCode = "PHP",
            description = "Internet Bill",
            occurredAt = now,
            createdAt = now,
            updatedAt = now,
        )
        val firstTxnId = db.recurringDao().confirmOccurrenceAtomically(occId, txn, confirmedAt = now + 500L)
        val retryTxnId = db.recurringDao().confirmOccurrenceAtomically(occId, txn, confirmedAt = now + 900L)

        assertEquals(firstTxnId, retryTxnId)
        assertEquals(RecurringOccurrenceStatus.CONFIRMED, db.recurringDao().getOccurrenceById(occId)?.status)
        assertEquals(85_000L, db.walletDao().getWalletWithBalance(walletId)?.balanceMinor)
        assertTrue(db.transactionDao().observeActiveTransactions().first().size == 1)
    }
}
