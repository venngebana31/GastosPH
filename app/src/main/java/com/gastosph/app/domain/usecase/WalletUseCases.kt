package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.MoneyParseError
import com.gastosph.app.core.money.MoneyParseResult
import com.gastosph.app.core.money.MoneyParser
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.model.WalletKind
import com.gastosph.app.domain.repository.WalletRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveWalletsUseCase @Inject constructor(
    private val walletRepository: WalletRepository,
) {
    operator fun invoke(includeArchived: Boolean = false): Flow<List<Wallet>> =
        walletRepository.observeWallets(includeArchived = includeArchived)
}

class SaveWalletUseCase @Inject constructor(
    private val walletRepository: WalletRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(
        walletId: Long? = null,
        name: String,
        kind: WalletKind,
        currencyCodeRaw: String,
        openingBalanceInput: String,
        description: String?,
    ): DomainResult<Long> {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            return DomainResult.Failure("Wallet name is required.")
        }

        val currency = CurrencyCode.ofOrNull(currencyCodeRaw)
            ?: return DomainResult.Failure("Select a valid 3-letter ISO currency code (e.g. PHP, USD).")

        val openingText = openingBalanceInput.trim().ifEmpty { "0" }
        val openingMoney = when (val parsed = MoneyParser.parse(openingText, currency, requirePositive = false)) {
            is MoneyParseResult.Success -> parsed.money
            is MoneyParseResult.Failure -> return DomainResult.Failure(
                when (parsed.reason) {
                    MoneyParseError.TOO_MANY_DECIMALS ->
                        "Opening balance allows at most ${currency.fractionDigits} decimal places for ${currency.code}."
                    MoneyParseError.OUT_OF_RANGE -> "Opening balance is out of supported range."
                    else -> "Enter a valid opening balance amount."
                },
            )
        }

        val cleanDescription = description?.trim()?.takeIf { it.isNotEmpty() }
        val now = clockProvider.nowEpochMillis()

        return if (walletId == null) {
            val id = walletRepository.createWallet(
                name = trimmedName,
                kind = kind,
                currency = currency,
                openingBalanceMinor = openingMoney.amountMinor,
                description = cleanDescription,
                timestampMillis = now,
            )
            DomainResult.Success(id)
        } else {
            val existing = walletRepository.getWalletById(walletId)
                ?: return DomainResult.Failure("Wallet no longer exists.")

            // Never silently change a wallet's currency if transactions already reference it (§19.2).
            if (existing.currency != currency && walletRepository.countTransactions(walletId) > 0) {
                return DomainResult.Failure(
                    "Cannot change currency for a wallet that already has transactions. Create a new wallet instead.",
                )
            }

            walletRepository.updateWallet(
                walletId = walletId,
                name = trimmedName,
                kind = kind,
                currency = currency,
                openingBalanceMinor = openingMoney.amountMinor,
                description = cleanDescription,
                timestampMillis = now,
            )
            DomainResult.Success(walletId)
        }
    }
}

class SetWalletArchivedUseCase @Inject constructor(
    private val walletRepository: WalletRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(walletId: Long, isArchived: Boolean) {
        walletRepository.setArchived(walletId, isArchived, clockProvider.nowEpochMillis())
    }
}

/**
 * Prevents physical deletion of a wallet with dependent transactions (FR-WAL-006, §22).
 */
class DeleteWalletUseCase @Inject constructor(
    private val walletRepository: WalletRepository,
) {
    suspend operator fun invoke(walletId: Long): DomainResult<Unit> {
        val dependentCount = walletRepository.countTransactions(walletId)
        if (dependentCount > 0) {
            return DomainResult.Failure(
                "This wallet has $dependentCount transaction(s) and cannot be deleted. Archive it instead to preserve history.",
            )
        }
        return runCatching { walletRepository.deleteWallet(walletId) }.fold(
            onSuccess = { DomainResult.Success(Unit) },
            onFailure = {
                DomainResult.Failure(
                    "This wallet is referenced by existing records and cannot be deleted. Archive it instead.",
                )
            },
        )
    }
}
