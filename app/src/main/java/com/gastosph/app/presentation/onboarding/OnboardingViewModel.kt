package com.gastosph.app.presentation.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gastosph.app.core.security.BiometricAuthHelper
import com.gastosph.app.core.security.BiometricAvailability
import com.gastosph.app.domain.usecase.CompleteInitialSetupUseCase
import com.gastosph.app.domain.usecase.DomainResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val fullName: String = "",
    val preferredCurrencyCode: String = "PHP",
    val monthlyIncomeInput: String = "",
    val pinInput: String = "",
    val confirmPinInput: String = "",
    val biometricAvailability: BiometricAvailability = BiometricAvailability.UNAVAILABLE,
    val biometricEnabled: Boolean = false,
    val errorMessage: String? = null,
    val isSubmitting: Boolean = false,
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val completeInitialSetup: CompleteInitialSetupUseCase,
    biometricAuthHelper: BiometricAuthHelper,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnboardingUiState(
            biometricAvailability = biometricAuthHelper.checkAvailability(),
        ),
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun updateFullName(value: String) {
        _uiState.update { it.copy(fullName = value, errorMessage = null) }
    }

    fun selectCurrency(code: String) {
        _uiState.update { it.copy(preferredCurrencyCode = code.uppercase().take(3), errorMessage = null) }
    }

    fun updateMonthlyIncome(value: String) {
        _uiState.update { it.copy(monthlyIncomeInput = value, errorMessage = null) }
    }

    fun updatePin(value: String) {
        val digits = value.filter { it in '0'..'9' }.take(6)
        _uiState.update { it.copy(pinInput = digits, errorMessage = null) }
    }

    fun updateConfirmPin(value: String) {
        val digits = value.filter { it in '0'..'9' }.take(6)
        _uiState.update { it.copy(confirmPinInput = digits, errorMessage = null) }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        _uiState.update { it.copy(biometricEnabled = enabled, errorMessage = null) }
    }

    fun submit() {
        val current = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (
                val result = completeInitialSetup(
                    fullName = current.fullName,
                    preferredCurrencyRaw = current.preferredCurrencyCode,
                    monthlyIncomeInput = current.monthlyIncomeInput,
                    pin = current.pinInput,
                    confirmPin = current.confirmPinInput,
                    biometricEnabled = current.biometricEnabled &&
                        current.biometricAvailability == BiometricAvailability.AVAILABLE,
                )
            ) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(isSubmitting = false, pinInput = "", confirmPinInput = "")
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = result.message)
                }
            }
        }
    }
}
