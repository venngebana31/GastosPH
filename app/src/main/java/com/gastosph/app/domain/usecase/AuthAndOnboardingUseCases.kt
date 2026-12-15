package com.gastosph.app.domain.usecase

import com.gastosph.app.core.common.DefaultDispatcher
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.MoneyParseError
import com.gastosph.app.core.money.MoneyParseResult
import com.gastosph.app.core.money.MoneyParser
import com.gastosph.app.core.security.PinAttemptPolicy
import com.gastosph.app.core.security.PinHasher
import com.gastosph.app.core.security.SessionLockManager
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.repository.SecurityAuthRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Completes the mandatory first-launch local setup flow (FR-SET-001..009):
 * - Optional full name
 * - Required preferred currency (default PHP)
 * - Optional monthly income in exact minor units
 * - Required 4–6 digit PIN creation & confirmation (stored only as salted PBKDF2 hash)
 * - Optional biometric unlock preference
 */
class CompleteInitialSetupUseCase @Inject constructor(
    private val securityAuthRepository: SecurityAuthRepository,
    private val pinHasher: PinHasher,
    private val sessionLockManager: SessionLockManager,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(
        fullName: String,
        preferredCurrencyRaw: String,
        monthlyIncomeInput: String,
        pin: String,
        confirmPin: String,
        biometricEnabled: Boolean,
    ): DomainResult<Unit> {
        val currency = CurrencyCode.ofOrNull(preferredCurrencyRaw)
            ?: return DomainResult.Failure("Select a valid 3-letter ISO currency code (e.g. PHP).")

        val incomeMinor: Long? = if (monthlyIncomeInput.trim().isEmpty()) {
            null
        } else {
            when (val parsed = MoneyParser.parse(monthlyIncomeInput, currency, requirePositive = false)) {
                is MoneyParseResult.Success -> {
                    if (parsed.money.isNegative) {
                        return DomainResult.Failure("Monthly income cannot be negative.")
                    }
                    parsed.money.amountMinor
                }
                is MoneyParseResult.Failure -> return DomainResult.Failure(
                    when (parsed.reason) {
                        MoneyParseError.TOO_MANY_DECIMALS ->
                            "Monthly income allows at most ${currency.fractionDigits} decimal places for ${currency.code}."
                        MoneyParseError.OUT_OF_RANGE -> "Monthly income is out of supported range."
                        else -> "Enter a valid monthly income or leave it blank."
                    },
                )
            }
        }

        val pinChars = pin.toCharArray()
        val confirmChars = confirmPin.toCharArray()
        return try {
            if (!pinHasher.isValidPinFormat(pinChars)) {
                return DomainResult.Failure("PIN must be 4 to 6 digits (0–9).")
            }
            if (!pinChars.contentEquals(confirmChars)) {
                return DomainResult.Failure("PIN confirmation does not match.")
            }

            // Hash off the main thread (NFR-PERF-001).
            val record = withContext(defaultDispatcher) {
                pinHasher.hash(pinChars)
            }
            securityAuthRepository.savePinHashRecord(record)
            securityAuthRepository.completeInitialSetup(
                fullName = fullName.trim().takeIf { it.isNotEmpty() },
                preferredCurrency = currency,
                monthlyIncomeMinor = incomeMinor,
                biometricEnabled = biometricEnabled,
            )
            sessionLockManager.unlock()
            DomainResult.Success(Unit)
        } finally {
            pinChars.fill('\u0000')
            confirmChars.fill('\u0000')
        }
    }
}

sealed interface PinVerificationResult {
    data object Unlocked : PinVerificationResult
    data class Incorrect(val failedAttempts: Int) : PinVerificationResult
    data class LockedOut(val remainingSeconds: Long, val failedAttempts: Int) : PinVerificationResult
    data class InvalidInput(val message: String) : PinVerificationResult
}

/**
 * Verifies the user's app PIN with escalating lockout rate-limiting (FR-AUTH-001, FR-AUTH-008,
 * FR-AUTH-009, OD-014). Never destroys user data on failed attempts.
 */
class VerifyPinUseCase @Inject constructor(
    private val securityAuthRepository: SecurityAuthRepository,
    private val pinHasher: PinHasher,
    private val attemptPolicy: PinAttemptPolicy,
    private val sessionLockManager: SessionLockManager,
    private val clockProvider: ClockProvider,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(candidatePin: String): PinVerificationResult {
        val now = clockProvider.nowEpochMillis()
        val attemptState = securityAuthRepository.attemptStateFlow.first()
        if (attemptState.isLockedOut(now)) {
            val remainingSec = ((attemptState.remainingLockoutMillis(now) + 999L) / 1000L).coerceAtLeast(1L)
            return PinVerificationResult.LockedOut(remainingSec, attemptState.failedAttempts)
        }

        val pinChars = candidatePin.toCharArray()
        return try {
            if (!pinHasher.isValidPinFormat(pinChars)) {
                return PinVerificationResult.InvalidInput("Enter your 4 to 6 digit PIN.")
            }
            val stored = securityAuthRepository.readPinHashRecord()
                ?: return PinVerificationResult.InvalidInput("App PIN is not configured.")

            val matches = withContext(defaultDispatcher) {
                pinHasher.verify(pinChars, stored)
            }
            if (matches) {
                securityAuthRepository.saveAttemptState(attemptPolicy.recordSuccess())
                sessionLockManager.unlock()
                PinVerificationResult.Unlocked
            } else {
                val updated = attemptPolicy.recordFailure(attemptState, now)
                securityAuthRepository.saveAttemptState(updated)
                if (updated.isLockedOut(now)) {
                    val remainingSec = ((updated.remainingLockoutMillis(now) + 999L) / 1000L).coerceAtLeast(1L)
                    PinVerificationResult.LockedOut(remainingSec, updated.failedAttempts)
                } else {
                    PinVerificationResult.Incorrect(updated.failedAttempts)
                }
            }
        } finally {
            pinChars.fill('\u0000')
        }
    }
}

/**
 * Changes the app PIN only after verifying the current PIN (FR-SET-008, FR-SETTINGS-003).
 */
class ChangePinUseCase @Inject constructor(
    private val securityAuthRepository: SecurityAuthRepository,
    private val pinHasher: PinHasher,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(
        currentPin: String,
        newPin: String,
        confirmNewPin: String,
    ): DomainResult<Unit> {
        val currentChars = currentPin.toCharArray()
        val newChars = newPin.toCharArray()
        val confirmChars = confirmNewPin.toCharArray()
        return try {
            val stored = securityAuthRepository.readPinHashRecord()
                ?: return DomainResult.Failure("No existing PIN found.")

            val currentValid = withContext(defaultDispatcher) {
                pinHasher.verify(currentChars, stored)
            }
            if (!currentValid) {
                return DomainResult.Failure("Current PIN is incorrect.")
            }
            if (!pinHasher.isValidPinFormat(newChars)) {
                return DomainResult.Failure("New PIN must be 4 to 6 digits (0–9).")
            }
            if (!newChars.contentEquals(confirmChars)) {
                return DomainResult.Failure("New PIN confirmation does not match.")
            }

            val updatedHash = withContext(defaultDispatcher) {
                pinHasher.hash(newChars)
            }
            securityAuthRepository.savePinHashRecord(updatedHash)
            DomainResult.Success(Unit)
        } finally {
            currentChars.fill('\u0000')
            newChars.fill('\u0000')
            confirmChars.fill('\u0000')
        }
    }
}
