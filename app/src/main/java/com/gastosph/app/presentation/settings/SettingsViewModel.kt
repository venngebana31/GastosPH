package com.gastosph.app.presentation.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gastosph.app.core.notifications.LocalNotificationHelper
import com.gastosph.app.core.notifications.ReminderScheduler
import com.gastosph.app.core.security.BiometricAuthHelper
import com.gastosph.app.core.security.BiometricAvailability
import com.gastosph.app.core.security.SessionLockManager
import com.gastosph.app.core.update.AppUpdateManager
import com.gastosph.app.core.update.AppUpdateState
import com.gastosph.app.data.datastore.LocalProfilePreferences
import com.gastosph.app.domain.repository.SecurityAuthRepository
import com.gastosph.app.domain.usecase.ChangePinUseCase
import com.gastosph.app.domain.usecase.DomainResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class ChangePinFormState(
    val currentPin: String = "",
    val newPin: String = "",
    val confirmNewPin: String = "",
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
)

data class SettingsUiState(
    val profile: LocalProfilePreferences = LocalProfilePreferences(),
    val biometricAvailability: BiometricAvailability = BiometricAvailability.UNAVAILABLE,
    val hasNotificationPermission: Boolean = true,
    val changePinForm: ChangePinFormState? = null,
    val feedbackMessage: String? = null,
    val currentVersionName: String = "",
    val githubRepoDisplay: String = "",
    val updateState: AppUpdateState = AppUpdateState.Idle,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val securityAuthRepository: SecurityAuthRepository,
    private val changePinUseCase: ChangePinUseCase,
    private val biometricAuthHelper: BiometricAuthHelper,
    private val sessionLockManager: SessionLockManager,
    private val reminderScheduler: ReminderScheduler,
    private val notificationHelper: LocalNotificationHelper,
    private val appUpdateManager: AppUpdateManager,
) : ViewModel() {

    private val localState = MutableStateFlow(
        LocalState(
            hasNotificationPermission = notificationHelper.hasNotificationPermission(),
        ),
    )

    val uiState: StateFlow<SettingsUiState> = combine(
        securityAuthRepository.profileFlow,
        localState,
        appUpdateManager.state,
    ) { profile, local, updateState ->
        SettingsUiState(
            profile = profile,
            biometricAvailability = biometricAuthHelper.checkAvailability(),
            hasNotificationPermission = local.hasNotificationPermission,
            changePinForm = local.changePinForm,
            feedbackMessage = local.feedbackMessage,
            currentVersionName = appUpdateManager.currentVersionName,
            githubRepoDisplay = appUpdateManager.githubRepoDisplay,
            updateState = updateState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(
            currentVersionName = appUpdateManager.currentVersionName,
            githubRepoDisplay = appUpdateManager.githubRepoDisplay,
        ),
    )

    fun refreshNotificationPermission() {
        localState.update {
            it.copy(hasNotificationPermission = notificationHelper.hasNotificationPermission())
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            securityAuthRepository.setBiometricEnabled(enabled)
            localState.update {
                it.copy(feedbackMessage = if (enabled) "Biometric unlock enabled." else "Biometric unlock disabled.")
            }
        }
    }

    fun updateReminders(
        recurringEnabled: Boolean = uiState.value.profile.isRecurringRemindersEnabled,
        budgetWarningsEnabled: Boolean = uiState.value.profile.isBudgetWarningsEnabled,
        budgetThreshold: Int = uiState.value.profile.budgetWarningThresholdPercent,
        backupReminderEnabled: Boolean = uiState.value.profile.isBackupReminderEnabled,
        backupIntervalDays: Int = uiState.value.profile.backupReminderIntervalDays,
    ) {
        viewModelScope.launch {
            securityAuthRepository.updateReminderPreferences(
                recurringRemindersEnabled = recurringEnabled,
                budgetWarningsEnabled = budgetWarningsEnabled,
                budgetWarningThresholdPercent = budgetThreshold,
                backupReminderEnabled = backupReminderEnabled,
                backupReminderIntervalDays = backupIntervalDays,
            )
            reminderScheduler.updateBackupReminderSchedule(
                enabled = backupReminderEnabled,
                intervalDays = backupIntervalDays.toLong(),
            )
            localState.update { it.copy(feedbackMessage = "Reminder preferences updated.") }
        }
    }

    fun openChangePin() {
        localState.update { it.copy(changePinForm = ChangePinFormState(), feedbackMessage = null) }
    }

    fun updateChangePinForm(transform: (ChangePinFormState) -> ChangePinFormState) {
        localState.update { state ->
            val current = state.changePinForm ?: return@update state
            state.copy(changePinForm = transform(current).copy(errorMessage = null))
        }
    }

    fun dismissChangePin() {
        localState.update { it.copy(changePinForm = null) }
    }

    fun submitChangePin() {
        val form = localState.value.changePinForm ?: return
        viewModelScope.launch {
            localState.update { it.copy(changePinForm = form.copy(isSaving = true, errorMessage = null)) }
            when (
                val result = changePinUseCase(
                    currentPin = form.currentPin,
                    newPin = form.newPin,
                    confirmNewPin = form.confirmNewPin,
                )
            ) {
                is DomainResult.Success -> localState.update {
                    it.copy(
                        changePinForm = null,
                        feedbackMessage = "App PIN changed successfully.",
                    )
                }
                is DomainResult.Failure -> localState.update {
                    it.copy(changePinForm = form.copy(isSaving = false, errorMessage = result.message))
                }
            }
        }
    }

    fun lockNow() {
        sessionLockManager.lockNow()
    }

    fun checkForAppUpdates() {
        appUpdateManager.checkForUpdatesManually()
    }

    fun downloadAppUpdate() {
        appUpdateManager.downloadUpdate()
    }

    fun installDownloadedApk(context: Context, apkFile: File) {
        val launched = appUpdateManager.launchInstallerOrPermissionSettings(context, apkFile)
        if (!launched) {
            localState.update {
                it.copy(
                    feedbackMessage = "Enable 'Allow from this source' for GastosPH, then return and tap Install update.",
                )
            }
        }
    }

    fun showBackupComingSoon() {
        localState.update {
            it.copy(feedbackMessage = "Encrypted local backup & restore will be implemented in Phase 10.")
        }
    }

    fun clearFeedback() {
        localState.update { it.copy(feedbackMessage = null) }
    }

    private data class LocalState(
        val hasNotificationPermission: Boolean = true,
        val changePinForm: ChangePinFormState? = null,
        val feedbackMessage: String? = null,
    )
}
