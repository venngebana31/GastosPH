package com.gastosph.app.data.local.entity

/** Wallet categories supported in the baseline (FR-WAL-003, §21.1). */
enum class WalletType {
    CASH,
    BANK,
    EWALLET,
    OTHER,
}

/**
 * Transaction direction in the baseline (FR-TXN-007, §21.3).
 * Amounts are stored as positive minor units; [TransactionType] determines direction.
 * Transfers are intentionally excluded until OD-005 is approved.
 */
enum class TransactionType {
    INCOME,
    EXPENSE,
}

/**
 * Category applicability (OD-007: separate INCOME and EXPENSE categories, no BOTH).
 */
enum class CategoryTransactionType {
    INCOME,
    EXPENSE,
}

/** Lifecycle status of one expected recurring transaction instance (§21.8). */
enum class RecurringOccurrenceStatus {
    PENDING,
    CONFIRMED,
    SKIPPED,
    POSTPONED,
}
