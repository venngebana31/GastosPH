package com.gastosph.app.presentation.authentication

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gastosph.app.core.security.PinAttemptState
import com.gastosph.app.core.security.SessionLockManager
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.repository.SecurityAuthRepository
import com.gastosph.app.domain.usecase.PinVerificationResult
import com.gastosph.app.domain.usecase.VerifyPinUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LockUiState(
    val pinInput: String = "",
    val errorMessage: String? = null,
    val lockoutRemainingSeconds: Long = 0L,
    val isVerifying: Boolean = false,
    val showForgotPinDialog: Boolean = false,
) {
    val isLockedOut: Boolean get() = lockoutRemainingSeconds > 0L
}

@HiltViewModel
class LockViewModel @Inject constructor(
    securityAuthRepository: SecurityAuthRepository,
    private val verifyPinUseCase: VerifyPinUseCase,
    private val sessionLockManager: SessionLockManager,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private val localState = MutableStateFlow(LocalState())
    private val tickerMillis = MutableStateFlow(clockProvider.nowEpochMillis())

    val uiState: StateFlow<LockUiState> = combine(
        securityAuthRepository.attemptStateFlow,
        tickerMillis,
        localState,
    ) { attempts: PinAttemptState, now: Long, local: LocalState ->
        val remainingMillis = attempts.remainingLockoutMillis(now)
        val remainingSec = if (remainingMillis > 0L) (remainingMillis + 999L) / 1000L else 0L
        LockUiState(
            pinInput = local.pinInput,
            errorMessage = local.errorMessage,
            lockoutRemainingSeconds = remainingSec,
            isVerifying = local.isVerifying,
            showForgotPinDialog = local.showForgotPinDialog,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LockUiState(),
    )

    init {
        viewModelScope.launch {
            while (isActive) {
                tickerMillis.value = clockProvider.nowEpochMillis()
                delay(1_000L)
            }
        }
    }

    fun updatePin(value: String) {
        val digits = value.filter { it in '0'..'9' }.take(6)
        localState.update { it.copy(pinInput = digits, errorMessage = null) }
    }

    fun submitPin() {
        val candidate = localState.value.pinInput
        viewModelScope.launch {
            localState.update { it.copy(isVerifying = true, errorMessage = null) }
            when (val result = verifyPinUseCase(candidate)) {
                PinVerificationResult.Unlocked -> localState.update {
                    it.copy(pinInput = "", isVerifying = false, errorMessage = null)
                }
                is PinVerificationResult.Incorrect -> localState.update {
                    it.copy(
                        pinInput = "",
                        isVerifying = false,
                        errorMessage = "Incorrect PIN (attempt ${result.failedAttempts}). Try again.",
                    )
                }
                is PinVerificationResult.LockedOut -> {
                    tickerMillis.value = clockProvider.nowEpochMillis()
                    localState.update {
                        it.copy(
                            pinInput = "",
                            isVerifying = false,
                            errorMessage = "Too many incorrect attempts. Try again in ${result.remainingSeconds}s.",
                        )
                    }
                }
                is PinVerificationResult.InvalidInput -> localState.update {
                    it.copy(isVerifying = false, errorMessage = result.message)
                }
            }
        }
    }

    fun onBiometricSuccess() {
        sessionLockManager.unlock()
        localState.update { it.copy(pinInput = "", errorMessage = null) }
    }

    fun onBiometricFallback(message: String?) {
        if (!message.isNullOrBlank()) {
            localState.update { it.copy(errorMessage = message) }
        }
    }

    fun showForgotPinInfo() {
        localState.update { it.copy(showForgotPinDialog = true) }
    }

    fun dismissForgotPinInfo() {
        localState.update { it.copy(showForgotPinDialog = false) }
    }

    private data class LocalState(
        val pinInput: String = "",
        val errorMessage: String? = null,
        val isVerifying: Boolean = false,
        val showForgotPinDialog: Boolean = false,
    )
}
