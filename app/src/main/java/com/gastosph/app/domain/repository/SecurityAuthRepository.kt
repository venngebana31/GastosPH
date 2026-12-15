package com.gastosph.app.domain.repository

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.security.PinAttemptState
import com.gastosph.app.core.security.PinHashRecord
import com.gastosph.app.data.datastore.LocalProfilePreferences
import kotlinx.coroutines.flow.Flow

interface SecurityAuthRepository {
    val profileFlow: Flow<LocalProfilePreferences>
    val hasPinConfiguredFlow: Flow<Boolean>
    val attemptStateFlow: Flow<PinAttemptState>

    suspend fun readPinHashRecord(): PinHashRecord?
    suspend fun savePinHashRecord(record: PinHashRecord)
    suspend fun saveAttemptState(state: PinAttemptState)

    suspend fun completeInitialSetup(
        fullName: String?,
        preferredCurrency: CurrencyCode,
        monthlyIncomeMinor: Long?,
        biometricEnabled: Boolean,
    )

    suspend fun setBiometricEnabled(enabled: Boolean)

    suspend fun updateReminderPreferences(
        recurringRemindersEnabled: Boolean,
        budgetWarningsEnabled: Boolean,
        budgetWarningThresholdPercent: Int,
        backupReminderEnabled: Boolean,
        backupReminderIntervalDays: Int,
    )
}
