package com.gastosph.app.data.mapper

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.data.local.entity.CategoryEntity
import com.gastosph.app.data.local.entity.CategoryTransactionType
import com.gastosph.app.data.local.entity.TransactionEntity
import com.gastosph.app.data.local.entity.TransactionType
import com.gastosph.app.data.local.entity.WalletEntity
import com.gastosph.app.data.local.entity.WalletType
import com.gastosph.app.data.local.relation.WalletWithBalance
import com.gastosph.app.domain.model.Category
import com.gastosph.app.domain.model.CategoryKind
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.model.WalletKind

fun WalletType.toDomain(): WalletKind = when (this) {
    WalletType.CASH -> WalletKind.CASH
    WalletType.BANK -> WalletKind.BANK
    WalletType.EWALLET -> WalletKind.EWALLET
    WalletType.OTHER -> WalletKind.OTHER
}

fun WalletKind.toEntity(): WalletType = when (this) {
    WalletKind.CASH -> WalletType.CASH
    WalletKind.BANK -> WalletType.BANK
    WalletKind.EWALLET -> WalletType.EWALLET
    WalletKind.OTHER -> WalletType.OTHER
}

fun CategoryTransactionType.toDomain(): CategoryKind = when (this) {
    CategoryTransactionType.INCOME -> CategoryKind.INCOME
    CategoryTransactionType.EXPENSE -> CategoryKind.EXPENSE
}

fun CategoryKind.toEntity(): CategoryTransactionType = when (this) {
    CategoryKind.INCOME -> CategoryTransactionType.INCOME
    CategoryKind.EXPENSE -> CategoryTransactionType.EXPENSE
}

fun TransactionType.toDomain(): TransactionKind = when (this) {
    TransactionType.INCOME -> TransactionKind.INCOME
    TransactionType.EXPENSE -> TransactionKind.EXPENSE
}

fun TransactionKind.toEntity(): TransactionType = when (this) {
    TransactionKind.INCOME -> TransactionType.INCOME
    TransactionKind.EXPENSE -> TransactionType.EXPENSE
}

fun WalletWithBalance.toDomain(): Wallet {
    val currency = CurrencyCode.of(wallet.currencyCode)
    return Wallet(
        id = wallet.id,
        name = wallet.name,
        kind = wallet.type.toDomain(),
        currency = currency,
        openingBalance = Money(wallet.openingBalanceMinor, currency),
        currentBalance = Money(balanceMinor, currency),
        description = wallet.description,
        isArchived = wallet.isArchived,
        createdAtEpochMillis = wallet.createdAt,
        updatedAtEpochMillis = wallet.updatedAt,
    )
}

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    kind = transactionType.toDomain(),
    iconKey = iconKey,
    colorKey = colorKey,
    isDefault = isDefault,
    isArchived = isArchived,
)

fun TransactionEntity.toDomain(
    walletName: String,
    categoryName: String?,
    hasReceipt: Boolean,
): Transaction {
    val currency = CurrencyCode.of(currencyCode)
    return Transaction(
        id = id,
        walletId = walletId,
        walletName = walletName,
        categoryId = categoryId,
        categoryName = categoryName,
        kind = type.toDomain(),
        amount = Money(amountMinor, currency),
        description = description,
        occurredAtEpochMillis = occurredAt,
        isTrashed = isTrashed,
        trashedAtEpochMillis = trashedAt,
        hasReceipt = hasReceipt,
    )
}
