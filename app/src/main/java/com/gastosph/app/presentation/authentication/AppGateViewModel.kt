package com.gastosph.app.presentation.authentication

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gastosph.app.core.security.BiometricAuthHelper
import com.gastosph.app.core.security.BiometricAvailability
import com.gastosph.app.core.security.SessionLockManager
import com.gastosph.app.domain.repository.SecurityAuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Top-level authentication gate governing [com.gastosph.app.MainActivity] (spec §11.1). */
sealed interface AppGateState {
    data object Loading : AppGateState
    data object NeedsOnboarding : AppGateState
    data class Locked(
        val fullName: String?,
        val biometricEnabled: Boolean,
        val biometricAvailable: Boolean,
    ) : AppGateState
    data object Unlocked : AppGateState
}

@HiltViewModel
class AppGateViewModel @Inject constructor(
    securityAuthRepository: SecurityAuthRepository,
    sessionLockManager: SessionLockManager,
    biometricAuthHelper: BiometricAuthHelper,
) : ViewModel() {

    val gateState: StateFlow<AppGateState> = combine(
        securityAuthRepository.profileFlow,
        securityAuthRepository.hasPinConfiguredFlow,
        sessionLockManager.isUnlocked,
    ) { profile, hasPin, isUnlocked ->
        when {
            !profile.isSetupCompleted || !hasPin -> AppGateState.NeedsOnboarding
            !isUnlocked -> AppGateState.Locked(
                fullName = profile.fullName,
                biometricEnabled = profile.isBiometricEnabled,
                biometricAvailable = biometricAuthHelper.checkAvailability() == BiometricAvailability.AVAILABLE,
            )
            else -> AppGateState.Unlocked
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppGateState.Loading,
    )
}
