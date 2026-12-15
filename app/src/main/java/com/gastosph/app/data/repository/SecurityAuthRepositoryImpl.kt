package com.gastosph.app.data.repository

import com.gastosph.app.core.common.IoDispatcher
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.security.PinAttemptState
import com.gastosph.app.core.security.PinHashRecord
import com.gastosph.app.data.datastore.LocalProfilePreferences
import com.gastosph.app.data.datastore.ProfilePreferencesDataSource
import com.gastosph.app.data.datastore.SecurityMetadataDataSource
import com.gastosph.app.domain.repository.SecurityAuthRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SecurityAuthRepositoryImpl @Inject constructor(
    private val profilePreferences: ProfilePreferencesDataSource,
    private val securityMetadata: SecurityMetadataDataSource,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : SecurityAuthRepository {

    override val profileFlow: Flow<LocalProfilePreferences>
        get() = profilePreferences.profileFlow

    override val hasPinConfiguredFlow: Flow<Boolean>
        get() = securityMetadata.hasPinConfiguredFlow

    override val attemptStateFlow: Flow<PinAttemptState>
        get() = securityMetadata.attemptStateFlow

    override suspend fun readPinHashRecord(): PinHashRecord? = withContext(ioDispatcher) {
        securityMetadata.readPinHashRecord()
    }

    override suspend fun savePinHashRecord(record: PinHashRecord) = withContext(ioDispatcher) {
        securityMetadata.savePinHashRecord(record)
    }

    override suspend fun saveAttemptState(state: PinAttemptState) = withContext(ioDispatcher) {
        securityMetadata.saveAttemptState(state)
    }

    override suspend fun completeInitialSetup(
        fullName: String?,
        preferredCurrency: CurrencyCode,
        monthlyIncomeMinor: Long?,
        biometricEnabled: Boolean,
    ) = withContext(ioDispatcher) {
        profilePreferences.completeInitialSetup(
            fullName = fullName,
            preferredCurrency = preferredCurrency,
            monthlyIncomeMinor = monthlyIncomeMinor,
            biometricEnabled = biometricEnabled,
        )
    }

    override suspend fun setBiometricEnabled(enabled: Boolean) = withContext(ioDispatcher) {
        profilePreferences.setBiometricEnabled(enabled)
    }

    override suspend fun updateReminderPreferences(
        recurringRemindersEnabled: Boolean,
        budgetWarningsEnabled: Boolean,
        budgetWarningThresholdPercent: Int,
        backupReminderEnabled: Boolean,
        backupReminderIntervalDays: Int,
    ) = withContext(ioDispatcher) {
        profilePreferences.updateReminderPreferences(
            recurringRemindersEnabled = recurringRemindersEnabled,
            budgetWarningsEnabled = budgetWarningsEnabled,
            budgetWarningThresholdPercent = budgetWarningThresholdPercent,
            backupReminderEnabled = backupReminderEnabled,
            backupReminderIntervalDays = backupReminderIntervalDays,
        )
    }
}
