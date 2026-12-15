package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.MoneyParseError
import com.gastosph.app.core.money.MoneyParseResult
import com.gastosph.app.core.money.MoneyParser
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.model.SavingsContribution
import com.gastosph.app.domain.model.SavingsGoal
import com.gastosph.app.domain.repository.SavingsGoalRepository
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import javax.inject.Inject

class ObserveSavingsGoalsUseCase @Inject constructor(
    private val savingsGoalRepository: SavingsGoalRepository,
) {
    operator fun invoke(includeArchived: Boolean = false): Flow<List<SavingsGoal>> =
        savingsGoalRepository.observeGoals(includeArchived = includeArchived)

    fun byId(goalId: Long): Flow<SavingsGoal?> =
        savingsGoalRepository.observeGoalById(goalId)
}

class ObserveSavingsContributionsUseCase @Inject constructor(
    private val savingsGoalRepository: SavingsGoalRepository,
) {
    operator fun invoke(goalId: Long): Flow<List<SavingsContribution>> =
        savingsGoalRepository.observeContributions(goalId)
}

class SaveSavingsGoalUseCase @Inject constructor(
    private val savingsGoalRepository: SavingsGoalRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(
        goalId: Long? = null,
        name: String,
        description: String?,
        targetInput: String,
        currencyCodeRaw: String,
        targetDate: LocalDate?,
    ): DomainResult<Long> {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            return DomainResult.Failure("Goal name is required.")
        }

        val currency = CurrencyCode.ofOrNull(currencyCodeRaw)
            ?: return DomainResult.Failure("Select a valid 3-letter ISO currency code.")

        val parsedTarget = when (
            val parsed = MoneyParser.parse(targetInput, currency, requirePositive = true)
        ) {
            is MoneyParseResult.Success -> parsed.money
            is MoneyParseResult.Failure -> return DomainResult.Failure(
                when (parsed.reason) {
                    MoneyParseError.BLANK -> "Target amount is required."
                    MoneyParseError.MUST_BE_POSITIVE -> "Target amount must be greater than zero."
                    MoneyParseError.TOO_MANY_DECIMALS ->
                        "At most ${currency.fractionDigits} decimal places allowed for ${currency.code}."
                    MoneyParseError.OUT_OF_RANGE -> "Target amount is out of supported range."
                    MoneyParseError.INVALID_FORMAT -> "Enter a valid numeric target amount."
                },
            )
        }

        val cleanDescription = description?.trim()?.takeIf { it.isNotEmpty() }
        val now = clockProvider.nowEpochMillis()

        return if (goalId == null) {
            val id = savingsGoalRepository.createGoal(
                name = trimmedName,
                description = cleanDescription,
                targetAmountMinor = parsedTarget.amountMinor,
                currency = currency,
                targetDate = targetDate,
                timestampMillis = now,
            )
            DomainResult.Success(id)
        } else {
            val existing = savingsGoalRepository.getGoalById(goalId)
                ?: return DomainResult.Failure("Savings goal no longer exists.")
            if (existing.target.currency != currency && savingsGoalRepository.countContributions(goalId) > 0) {
                return DomainResult.Failure(
                    "Cannot change currency for a goal that already has contributions.",
                )
            }
            savingsGoalRepository.updateGoal(
                goalId = goalId,
                name = trimmedName,
                description = cleanDescription,
                targetAmountMinor = parsedTarget.amountMinor,
                currency = currency,
                targetDate = targetDate,
                timestampMillis = now,
            )
            DomainResult.Success(goalId)
        }
    }
}

/**
 * Records a manual tracking contribution toward a savings goal (FR-SAV-003, FR-SAV-006, OD-009).
 *
 * Strictly tracking-only: never creates or deducts wallet transactions.
 */
class AddSavingsContributionUseCase @Inject constructor(
    private val savingsGoalRepository: SavingsGoalRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(
        goalId: Long,
        amountInput: String,
        note: String?,
        contributedAtEpochMillis: Long? = null,
    ): DomainResult<Long> {
        val goal = savingsGoalRepository.getGoalById(goalId)
            ?: return DomainResult.Failure("Savings goal was not found.")
        val currency = goal.target.currency

        val parsedAmount = when (
            val parsed = MoneyParser.parse(amountInput, currency, requirePositive = true)
        ) {
            is MoneyParseResult.Success -> parsed.money
            is MoneyParseResult.Failure -> return DomainResult.Failure(
                when (parsed.reason) {
                    MoneyParseError.BLANK -> "Contribution amount is required."
                    MoneyParseError.MUST_BE_POSITIVE -> "Contribution amount must be greater than zero."
                    MoneyParseError.TOO_MANY_DECIMALS ->
                        "At most ${currency.fractionDigits} decimal places allowed for ${currency.code}."
                    MoneyParseError.OUT_OF_RANGE -> "Contribution amount is out of supported range."
                    MoneyParseError.INVALID_FORMAT -> "Enter a valid numeric contribution amount."
                },
            )
        }

        val now = clockProvider.nowEpochMillis()
        val id = savingsGoalRepository.addContribution(
            goalId = goalId,
            amountMinor = parsedAmount.amountMinor,
            currency = currency,
            contributedAtEpochMillis = contributedAtEpochMillis ?: now,
            note = note?.trim()?.takeIf { it.isNotEmpty() },
            timestampMillis = now,
        )
        return DomainResult.Success(id)
    }
}

class DeleteSavingsContributionUseCase @Inject constructor(
    private val savingsGoalRepository: SavingsGoalRepository,
) {
    suspend operator fun invoke(contributionId: Long) {
        savingsGoalRepository.deleteContribution(contributionId)
    }
}

class SetSavingsGoalArchivedUseCase @Inject constructor(
    private val savingsGoalRepository: SavingsGoalRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(goalId: Long, isArchived: Boolean) {
        savingsGoalRepository.setArchived(goalId, isArchived, clockProvider.nowEpochMillis())
    }
}

class DeleteSavingsGoalUseCase @Inject constructor(
    private val savingsGoalRepository: SavingsGoalRepository,
) {
    suspend operator fun invoke(goalId: Long) {
        savingsGoalRepository.deleteGoal(goalId)
    }
}
