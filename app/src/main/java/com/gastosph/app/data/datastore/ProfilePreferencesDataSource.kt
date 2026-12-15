package com.gastosph.app.data.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.gastosph.app.core.money.CurrencyCode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Local non-financial profile and preference snapshot (spec §21.11). */
data class LocalProfilePreferences(
    val isSetupCompleted: Boolean = false,
    val fullName: String? = null,
    val preferredCurrencyCode: String = CurrencyCode.PHP.code,
    val monthlyIncomeMinor: Long? = null,
    val isBiometricEnabled: Boolean = false,
    val isRecurringRemindersEnabled: Boolean = true,
    val isBudgetWarningsEnabled: Boolean = true,
    val budgetWarningThresholdPercent: Int = DEFAULT_BUDGET_WARNING_PERCENT,
    val isBackupReminderEnabled: Boolean = true,
    val backupReminderIntervalDays: Int = DEFAULT_BACKUP_REMINDER_DAYS,
) {
    companion object {
        const val DEFAULT_BUDGET_WARNING_PERCENT = 80
        const val DEFAULT_BACKUP_REMINDER_DAYS = 14
    }
}

/**
 * Persists local profile and non-financial preferences in DataStore (spec §10.3, §21.11).
 *
 * Never stores ledger balances, plaintext PINs, backup passwords, or encryption keys.
 */
@Singleton
class ProfilePreferencesDataSource @Inject constructor(
    @ProfileDataStore private val dataStore: DataStore<Preferences>,
) {
    val profileFlow: Flow<LocalProfilePreferences> = dataStore.data.map { prefs ->
        LocalProfilePreferences(
            isSetupCompleted = prefs[KEY_SETUP_COMPLETED] ?: false,
            fullName = prefs[KEY_FULL_NAME],
            preferredCurrencyCode = prefs[KEY_PREFERRED_CURRENCY] ?: CurrencyCode.PHP.code,
            monthlyIncomeMinor = prefs[KEY_MONTHLY_INCOME_MINOR],
            isBiometricEnabled = prefs[KEY_BIOMETRIC_ENABLED] ?: false,
            isRecurringRemindersEnabled = prefs[KEY_RECURRING_REMINDERS_ENABLED] ?: true,
            isBudgetWarningsEnabled = prefs[KEY_BUDGET_WARNINGS_ENABLED] ?: true,
            budgetWarningThresholdPercent = prefs[KEY_BUDGET_WARNING_PERCENT]
                ?: LocalProfilePreferences.DEFAULT_BUDGET_WARNING_PERCENT,
            isBackupReminderEnabled = prefs[KEY_BACKUP_REMINDER_ENABLED] ?: true,
            backupReminderIntervalDays = prefs[KEY_BACKUP_REMINDER_INTERVAL_DAYS]
                ?: LocalProfilePreferences.DEFAULT_BACKUP_REMINDER_DAYS,
        )
    }

    suspend fun completeInitialSetup(
        fullName: String?,
        preferredCurrency: CurrencyCode,
        monthlyIncomeMinor: Long?,
        biometricEnabled: Boolean,
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_SETUP_COMPLETED] = true
            val trimmedName = fullName?.trim()?.takeIf { it.isNotEmpty() }
            if (trimmedName != null) {
                prefs[KEY_FULL_NAME] = trimmedName
            } else {
                prefs.remove(KEY_FULL_NAME)
            }
            prefs[KEY_PREFERRED_CURRENCY] = preferredCurrency.code
            if (monthlyIncomeMinor != null) {
                require(monthlyIncomeMinor >= 0L) { "Monthly income must not be negative" }
                prefs[KEY_MONTHLY_INCOME_MINOR] = monthlyIncomeMinor
            } else {
                prefs.remove(KEY_MONTHLY_INCOME_MINOR)
            }
            prefs[KEY_BIOMETRIC_ENABLED] = biometricEnabled
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun updateReminderPreferences(
        recurringRemindersEnabled: Boolean,
        budgetWarningsEnabled: Boolean,
        budgetWarningThresholdPercent: Int,
        backupReminderEnabled: Boolean,
        backupReminderIntervalDays: Int,
    ) {
        require(budgetWarningThresholdPercent in 1..100) {
            "Budget warning threshold must be 1..100"
        }
        require(backupReminderIntervalDays >= 1) {
            "Backup reminder interval must be at least 1 day"
        }
        dataStore.edit { prefs ->
            prefs[KEY_RECURRING_REMINDERS_ENABLED] = recurringRemindersEnabled
            prefs[KEY_BUDGET_WARNINGS_ENABLED] = budgetWarningsEnabled
            prefs[KEY_BUDGET_WARNING_PERCENT] = budgetWarningThresholdPercent
            prefs[KEY_BACKUP_REMINDER_ENABLED] = backupReminderEnabled
            prefs[KEY_BACKUP_REMINDER_INTERVAL_DAYS] = backupReminderIntervalDays
        }
    }

    private companion object {
        val KEY_SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
        val KEY_FULL_NAME = stringPreferencesKey("full_name")
        val KEY_PREFERRED_CURRENCY = stringPreferencesKey("preferred_currency_code")
        val KEY_MONTHLY_INCOME_MINOR = longPreferencesKey("monthly_income_minor")
        val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val KEY_RECURRING_REMINDERS_ENABLED = booleanPreferencesKey("recurring_reminders_enabled")
        val KEY_BUDGET_WARNINGS_ENABLED = booleanPreferencesKey("budget_warnings_enabled")
        val KEY_BUDGET_WARNING_PERCENT = intPreferencesKey("budget_warning_threshold_percent")
        val KEY_BACKUP_REMINDER_ENABLED = booleanPreferencesKey("backup_reminder_enabled")
        val KEY_BACKUP_REMINDER_INTERVAL_DAYS = intPreferencesKey("backup_reminder_interval_days")
    }
}
