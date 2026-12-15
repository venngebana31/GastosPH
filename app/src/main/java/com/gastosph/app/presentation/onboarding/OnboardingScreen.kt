package com.gastosph.app.presentation.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosAmountField
import com.gastosph.app.core.designsystem.component.GastosCard
import com.gastosph.app.core.designsystem.component.GastosPrimaryButton
import com.gastosph.app.core.designsystem.component.GastosTextField
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.security.BiometricAvailability

private val OnboardingCurrencies = listOf("PHP", "USD", "EUR", "JPY", "SGD", "AUD", "GBP")

@Composable
fun OnboardingScreen(
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    OnboardingContent(
        state = state,
        onFullNameChange = viewModel::updateFullName,
        onCurrencySelect = viewModel::selectCurrency,
        onMonthlyIncomeChange = viewModel::updateMonthlyIncome,
        onPinChange = viewModel::updatePin,
        onConfirmPinChange = viewModel::updateConfirmPin,
        onBiometricToggle = viewModel::setBiometricEnabled,
        onSubmitClick = viewModel::submit,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingContent(
    state: OnboardingUiState,
    onFullNameChange: (String) -> Unit,
    onCurrencySelect: (String) -> Unit,
    onMonthlyIncomeChange: (String) -> Unit,
    onPinChange: (String) -> Unit,
    onConfirmPinChange: (String) -> Unit,
    onBiometricToggle: (Boolean) -> Unit,
    onSubmitClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GastosTheme.spacing
    val extended = GastosTheme.colors

    Scaffold(
        modifier = modifier.testTag("screen_onboarding"),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = extended.heroSurface,
                contentColor = extended.onHeroSurface,
            ) {
                Column(
                    modifier = Modifier.padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Text(
                        text = "Welcome to GastosPH",
                        style = MaterialTheme.typography.headlineMedium,
                        color = extended.onHeroSurface,
                    )
                    Text(
                        text = "100% offline personal finance. No account, no email, and no cloud sync — your records stay encrypted on this device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extended.onHeroMuted,
                    )
                }
            }

            // Local profile (FR-SET-002..004, FR-SET-007)
            GastosCard {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                    Text(
                        text = "Local profile",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    GastosTextField(
                        value = state.fullName,
                        onValueChange = onFullNameChange,
                        label = "Full name (optional)",
                        placeholder = "e.g. Juan Dela Cruz",
                    )

                    Text(
                        text = "Preferred currency (required)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        OnboardingCurrencies.forEach { code ->
                            FilterChip(
                                selected = state.preferredCurrencyCode == code,
                                onClick = { onCurrencySelect(code) },
                                label = { Text(code) },
                            )
                        }
                    }

                    GastosAmountField(
                        value = state.monthlyIncomeInput,
                        onValueChange = onMonthlyIncomeChange,
                        currencyCode = state.preferredCurrencyCode,
                        label = "Monthly income (optional)",
                    )
                }
            }

            // App PIN & optional Biometrics (FR-SET-005, FR-SET-006)
            GastosCard {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                    Text(
                        text = "App security",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Create a 4 to 6 digit app PIN. Your PIN is hashed locally and never stored in plaintext.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    GastosTextField(
                        value = state.pinInput,
                        onValueChange = onPinChange,
                        label = "Create PIN (4–6 digits)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    GastosTextField(
                        value = state.confirmPinInput,
                        onValueChange = onConfirmPinChange,
                        label = "Confirm PIN",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                    )

                    if (state.biometricAvailability == BiometricAvailability.AVAILABLE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Fingerprint / biometric unlock",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "Optional convenience; PIN always remains available.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = state.biometricEnabled,
                                onCheckedChange = onBiometricToggle,
                            )
                        }
                    }

                    Text(
                        text = "Remember your PIN and export encrypted backups periodically. Because there is no cloud account, a forgotten PIN cannot be reset without reinstalling and restoring from a backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.errorMessage != null) {
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            GastosPrimaryButton(
                text = "Finish setup",
                onClick = onSubmitClick,
                isLoading = state.isSubmitting,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(spacing.md))
        }
    }
}
