package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.security.PinAttemptPolicy
import com.gastosph.app.core.security.PinAttemptState
import com.gastosph.app.core.security.PinHashRecord
import com.gastosph.app.core.security.PinHasher
import com.gastosph.app.core.security.SessionLockManager
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.data.datastore.LocalProfilePreferences
import com.gastosph.app.domain.repository.SecurityAuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class AuthAndOnboardingUseCasesTest {

    private class FakeSecurityAuthRepository : SecurityAuthRepository {
        val profile = MutableStateFlow(LocalProfilePreferences())
        val pinRecord = MutableStateFlow<PinHashRecord?>(null)
        val attempts = MutableStateFlow(PinAttemptState())

        override val profileFlow: Flow<LocalProfilePreferences> = profile
        override val hasPinConfiguredFlow: Flow<Boolean> = MutableStateFlow(false)
        override val attemptStateFlow: Flow<PinAttemptState> = attempts

        override suspend fun readPinHashRecord(): PinHashRecord? = pinRecord.value
        override suspend fun savePinHashRecord(record: PinHashRecord) {
            pinRecord.value = record
            attempts.value = PinAttemptState()
        }

        override suspend fun saveAttemptState(state: PinAttemptState) {
            attempts.value = state
        }

        override suspend fun completeInitialSetup(
            fullName: String?,
            preferredCurrency: CurrencyCode,
            monthlyIncomeMinor: Long?,
            biometricEnabled: Boolean,
        ) {
            profile.value = profile.value.copy(
                isSetupCompleted = true,
                fullName = fullName,
                preferredCurrencyCode = preferredCurrency.code,
                monthlyIncomeMinor = monthlyIncomeMinor,
                isBiometricEnabled = biometricEnabled,
            )
        }

        override suspend fun setBiometricEnabled(enabled: Boolean) {
            profile.value = profile.value.copy(isBiometricEnabled = enabled)
        }

        override suspend fun updateReminderPreferences(
            recurringRemindersEnabled: Boolean,
            budgetWarningsEnabled: Boolean,
            budgetWarningThresholdPercent: Int,
            backupReminderEnabled: Boolean,
            backupReminderIntervalDays: Int,
        ) {
            profile.value = profile.value.copy(
                isRecurringRemindersEnabled = recurringRemindersEnabled,
                isBudgetWarningsEnabled = budgetWarningsEnabled,
                budgetWarningThresholdPercent = budgetWarningThresholdPercent,
                isBackupReminderEnabled = backupReminderEnabled,
                backupReminderIntervalDays = backupReminderIntervalDays,
            )
        }
    }

    private val fixedClock = object : ClockProvider {
        override val zoneId: ZoneId = ZoneId.of("Asia/Manila")
        override val clock: Clock = Clock.fixed(Instant.ofEpochMilli(5_000_000L), zoneId)
    }

    @Test
    fun `completeInitialSetup validates fields, hashes PIN, and unlocks session`() = runTest {
        val repo = FakeSecurityAuthRepository()
        val hasher = PinHasher()
        val lockManager = SessionLockManager(fixedClock)
        val setup = CompleteInitialSetupUseCase(repo, hasher, lockManager, Dispatchers.Unconfined)

        // Mismatched PIN rejected
        val mismatch = setup("", "PHP", "", "1234", "1235", false)
        assertTrue(mismatch is DomainResult.Failure)
        assertFalse(lockManager.isUnlocked.value)

        // Valid setup with optional fields omitted succeeds
        val ok = setup("", "PHP", "25,000.50", "4829", "4829", false)
        assertEquals(DomainResult.Success(Unit), ok)
        assertTrue(repo.profile.value.isSetupCompleted)
        assertEquals(2_500_050L, repo.profile.value.monthlyIncomeMinor)
        assertNotNull(repo.pinRecord.value)
        assertTrue(lockManager.isUnlocked.value)
    }

    @Test
    fun `verifyPin enforces escalating lockout on 5th failure and unlocks on correct PIN`() = runTest {
        val repo = FakeSecurityAuthRepository()
        val hasher = PinHasher()
        // Pre-populate fast test-iteration PBKDF2 hash
        repo.savePinHashRecord(hasher.hash("2468".toCharArray(), iterations = PinHasher.MIN_ALLOWED_ITERATIONS))

        val lockManager = SessionLockManager(fixedClock)
        val verify = VerifyPinUseCase(repo, hasher, PinAttemptPolicy(), lockManager, fixedClock, Dispatchers.Unconfined)

        repeat(4) { attempt ->
            val res = verify("0000")
            assertEquals(PinVerificationResult.Incorrect(attempt + 1), res)
            assertFalse(lockManager.isUnlocked.value)
        }

        // 5th wrong attempt triggers 30s lockout
        val fifth = verify("0000")
        assertTrue(fifth is PinVerificationResult.LockedOut)
        assertEquals(30L, (fifth as PinVerificationResult.LockedOut).remainingSeconds)

        // Even correct PIN is rejected while locked out
        assertTrue(verify("2468") is PinVerificationResult.LockedOut)
        assertFalse(lockManager.isUnlocked.value)

        // Once lockout expires, correct PIN unlocks and resets counter
        repo.saveAttemptState(PinAttemptState(failedAttempts = 5, lockoutUntilEpochMillis = fixedClock.nowEpochMillis() - 1L))
        assertEquals(PinVerificationResult.Unlocked, verify("2468"))
        assertTrue(lockManager.isUnlocked.value)
        assertEquals(0, repo.attempts.value.failedAttempts)
    }

    @Test
    fun `changePin requires valid current PIN before updating hash`() = runTest {
        val repo = FakeSecurityAuthRepository()
        val hasher = PinHasher()
        repo.savePinHashRecord(hasher.hash("1111".toCharArray(), iterations = PinHasher.MIN_ALLOWED_ITERATIONS))

        val changePin = ChangePinUseCase(repo, hasher, Dispatchers.Unconfined)

        val wrongCurrent = changePin("9999", "2222", "2222")
        assertTrue(wrongCurrent is DomainResult.Failure)

        val ok = changePin("1111", "222255", "222255")
        assertEquals(DomainResult.Success(Unit), ok)
        assertTrue(hasher.verify("222255".toCharArray(), repo.pinRecord.value!!))
        assertFalse(hasher.verify("1111".toCharArray(), repo.pinRecord.value!!))
    }
}
