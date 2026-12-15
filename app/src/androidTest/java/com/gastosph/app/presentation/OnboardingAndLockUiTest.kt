package com.gastosph.app.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.security.BiometricAvailability
import com.gastosph.app.presentation.authentication.LockContent
import com.gastosph.app.presentation.authentication.LockUiState
import com.gastosph.app.presentation.onboarding.OnboardingContent
import com.gastosph.app.presentation.onboarding.OnboardingUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingAndLockUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun onboardingDisplaysOfflineSetupAndBiometricOptionWhenAvailable() {
        var submitted = false
        composeRule.setContent {
            GastosTheme {
                OnboardingContent(
                    state = OnboardingUiState(
                        preferredCurrencyCode = "PHP",
                        biometricAvailability = BiometricAvailability.AVAILABLE,
                    ),
                    onFullNameChange = {},
                    onCurrencySelect = {},
                    onMonthlyIncomeChange = {},
                    onPinChange = {},
                    onConfirmPinChange = {},
                    onBiometricToggle = {},
                    onSubmitClick = { submitted = true },
                )
            }
        }

        composeRule.onNodeWithText("Welcome to GastosPH").assertIsDisplayed()
        composeRule.onNodeWithText("Preferred currency (required)").assertIsDisplayed()
        composeRule.onNodeWithText("Fingerprint / biometric unlock").assertIsDisplayed()
        composeRule.onNodeWithText("Finish setup").performClick()
        assertTrue(submitted)
    }

    @Test
    fun lockScreenShowsLockoutCountdownAndBiometricFallback() {
        var biometricRequested = false
        var forgotClicked = false

        composeRule.setContent {
            GastosTheme {
                LockContent(
                    fullName = "Juan",
                    canUseBiometric = true,
                    state = LockUiState(lockoutRemainingSeconds = 25L),
                    onPinChange = {},
                    onSubmitPin = {},
                    onBiometricClick = { biometricRequested = true },
                    onForgotPinClick = { forgotClicked = true },
                    onDismissForgotPin = {},
                )
            }
        }

        composeRule.onNodeWithText("Welcome back, Juan").assertIsDisplayed()
        composeRule.onNodeWithText("Wait 25s").assertIsDisplayed()
        composeRule.onNodeWithText("Unlock with Fingerprint").performClick()
        assertTrue(biometricRequested)

        composeRule.onNodeWithText("Forgot PIN?").performClick()
        assertTrue(forgotClicked)
    }
}
