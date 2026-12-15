package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.MoneyParseError
import com.gastosph.app.core.money.MoneyParseResult
import com.gastosph.app.core.money.MoneyParser
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.core.time.DateTimeStrategy
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.model.TransactionFilter
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.model.TransactionSortOrder
import com.gastosph.app.domain.model.toCategoryKind
import com.gastosph.app.domain.repository.CategoryRepository
import com.gastosph.app.domain.repository.TransactionRepository
import com.gastosph.app.domain.repository.WalletRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale
import javax.inject.Inject

/**
 * Observes active transactions filtered by search query, type, wallet, category, date range,
 * and sort order (spec FR-TXN-004).
 */
class ObserveFilteredTransactionsUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val clockProvider: ClockProvider,
) {
    operator fun invoke(filter: TransactionFilter): Flow<List<Transaction>> =
        transactionRepository.observeActiveTransactions().map { transactions ->
            applyFilter(transactions, filter)
        }

    internal fun applyFilter(
        transactions: List<Transaction>,
        filter: TransactionFilter,
    ): List<Transaction> {
        val query = filter.searchQuery.trim().lowercase(Locale.ROOT)
        val zoneId = clockProvider.zoneId

        val filtered = transactions.filter { txn ->
            if (filter.kind != null && txn.kind != filter.kind) return@filter false
            if (filter.walletId != null && txn.walletId != filter.walletId) return@filter false
            if (filter.categoryId != null && txn.categoryId != filter.categoryId) return@filter false

            if (filter.startDate != null || filter.endDate != null) {
                val localDate = DateTimeStrategy.epochMillisToLocalDate(txn.occurredAtEpochMillis, zoneId)
                if (filter.startDate != null && localDate.isBefore(filter.startDate)) return@filter false
                if (filter.endDate != null && localDate.isAfter(filter.endDate)) return@filter false
            }

            if (query.isNotEmpty()) {
                val matchesDescription = txn.description?.lowercase(Locale.ROOT)?.contains(query) == true
                val matchesCategory = txn.categoryName?.lowercase(Locale.ROOT)?.contains(query) == true
                val matchesWallet = txn.walletName.lowercase(Locale.ROOT).contains(query)
                val matchesCurrency = txn.amount.currency.code.lowercase(Locale.ROOT).contains(query)
                if (!matchesDescription && !matchesCategory && !matchesWallet && !matchesCurrency) {
                    return@filter false
                }
            }
            true
        }

        return when (filter.sortOrder) {
            TransactionSortOrder.NEWEST_FIRST ->
                filtered.sortedWith(compareByDescending<Transaction> { it.occurredAtEpochMillis }.thenByDescending { it.id })
            TransactionSortOrder.OLDEST_FIRST ->
                filtered.sortedWith(compareBy<Transaction> { it.occurredAtEpochMillis }.thenBy { it.id })
            TransactionSortOrder.AMOUNT_HIGH_TO_LOW ->
                filtered.sortedWith(compareByDescending<Transaction> { it.amount.amountMinor }.thenByDescending { it.occurredAtEpochMillis })
            TransactionSortOrder.AMOUNT_LOW_TO_HIGH ->
                filtered.sortedWith(compareBy<Transaction> { it.amount.amountMinor }.thenByDescending { it.occurredAtEpochMillis })
        }
    }
}

/**
 * Creates or updates an income/expense transaction while enforcing all financial invariants
 * (FR-TXN-001, FR-TXN-002, FR-TXN-005..008, §19.2, §19.3):
 * - Positive exact amount only.
 * - Transaction currency is derived strictly from its wallet.
 * - Selected category must match transaction type (`INCOME` vs `EXPENSE`, OD-007).
 */
class SaveTransactionUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val walletRepository: WalletRepository,
    private val categoryRepository: CategoryRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(
        transactionId: Long? = null,
        walletId: Long?,
        categoryId: Long?,
        kind: TransactionKind,
        amountInput: String,
        description: String?,
        occurredAtEpochMillis: Long,
    ): DomainResult<Long> {
        if (walletId == null) {
            return DomainResult.Failure("Select a wallet first.")
        }
        val wallet = walletRepository.getWalletById(walletId)
            ?: return DomainResult.Failure("Selected wallet was not found.")
        if (wallet.isArchived && transactionId == null) {
            return DomainResult.Failure("Cannot add new transactions to an archived wallet.")
        }

        val parsedAmount = when (
            val parsed = MoneyParser.parse(amountInput, wallet.currency, requirePositive = true)
        ) {
            is MoneyParseResult.Success -> parsed.money
            is MoneyParseResult.Failure -> return DomainResult.Failure(
                when (parsed.reason) {
                    MoneyParseError.BLANK -> "Amount is required."
                    MoneyParseError.MUST_BE_POSITIVE -> "Amount must be greater than zero."
                    MoneyParseError.TOO_MANY_DECIMALS ->
                        "At most ${wallet.currency.fractionDigits} decimal places allowed for ${wallet.currency.code}."
                    MoneyParseError.OUT_OF_RANGE -> "Amount is out of supported range."
                    MoneyParseError.INVALID_FORMAT -> "Enter a valid numeric amount."
                },
            )
        }

        if (categoryId != null) {
            val category = categoryRepository.getCategoryById(categoryId)
                ?: return DomainResult.Failure("Selected category was not found.")
            if (category.kind != kind.toCategoryKind()) {
                return DomainResult.Failure(
                    "Category \"${category.name}\" applies to ${category.kind.displayLabel} transactions only.",
                )
            }
        }

        val cleanDescription = description?.trim()?.takeIf { it.isNotEmpty() }
        val now = clockProvider.nowEpochMillis()

        return if (transactionId == null) {
            val id = transactionRepository.createTransaction(
                walletId = wallet.id,
                categoryId = categoryId,
                kind = kind,
                amountMinor = parsedAmount.amountMinor,
                currency = wallet.currency,
                description = cleanDescription,
                occurredAtEpochMillis = occurredAtEpochMillis,
                timestampMillis = now,
            )
            DomainResult.Success(id)
        } else {
            transactionRepository.updateTransaction(
                transactionId = transactionId,
                walletId = wallet.id,
                categoryId = categoryId,
                kind = kind,
                amountMinor = parsedAmount.amountMinor,
                currency = wallet.currency,
                description = cleanDescription,
                occurredAtEpochMillis = occurredAtEpochMillis,
                timestampMillis = now,
            )
            DomainResult.Success(transactionId)
        }
    }
}

class MoveTransactionToTrashUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(transactionId: Long): Boolean =
        transactionRepository.moveToTrash(transactionId, clockProvider.nowEpochMillis())
}

class RestoreTransactionUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(transactionId: Long): Boolean =
        transactionRepository.restoreFromTrash(transactionId, clockProvider.nowEpochMillis())
}

class DeleteTransactionPermanentlyUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
) {
    suspend operator fun invoke(transactionId: Long): Boolean =
        transactionRepository.deletePermanently(transactionId)
}
