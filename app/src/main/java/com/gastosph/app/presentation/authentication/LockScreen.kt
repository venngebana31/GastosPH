package com.gastosph.app.presentation.authentication

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosCard
import com.gastosph.app.core.designsystem.component.GastosConfirmDialog
import com.gastosph.app.core.designsystem.component.GastosPrimaryButton
import com.gastosph.app.core.designsystem.component.GastosSecondaryButton
import com.gastosph.app.core.designsystem.component.GastosTextButton
import com.gastosph.app.core.designsystem.component.GastosTextField
import com.gastosph.app.core.designsystem.icon.GastosIcons
import com.gastosph.app.core.designsystem.theme.GastosTheme

@Composable
fun LockScreen(
    fullName: String?,
    canUseBiometric: Boolean,
    onRequestBiometric: (onSuccess: () -> Unit, onFallback: (String?) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LockViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(canUseBiometric) {
        if (canUseBiometric) {
            onRequestBiometric(viewModel::onBiometricSuccess, viewModel::onBiometricFallback)
        }
    }

    LockContent(
        fullName = fullName,
        canUseBiometric = canUseBiometric,
        state = state,
        onPinChange = viewModel::updatePin,
        onSubmitPin = viewModel::submitPin,
        onBiometricClick = {
            onRequestBiometric(viewModel::onBiometricSuccess, viewModel::onBiometricFallback)
        },
        onForgotPinClick = viewModel::showForgotPinInfo,
        onDismissForgotPin = viewModel::dismissForgotPinInfo,
        modifier = modifier,
    )
}

@Composable
fun LockContent(
    fullName: String?,
    canUseBiometric: Boolean,
    state: LockUiState,
    onPinChange: (String) -> Unit,
    onSubmitPin: () -> Unit,
    onBiometricClick: () -> Unit,
    onForgotPinClick: () -> Unit,
    onDismissForgotPin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GastosTheme.spacing

    Scaffold(
        modifier = modifier.testTag("screen_lock"),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = GastosIcons.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(GastosTheme.iconSize.lg),
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }

            Spacer(modifier = Modifier.height(spacing.md))

            Text(
                text = if (!fullName.isNullOrBlank()) "Welcome back, $fullName" else "Unlock GastosPH",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(spacing.xs))
            Text(
                text = "Enter your 4–6 digit PIN to access your offline records.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(spacing.lg))

            GastosCard {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                    GastosTextField(
                        value = state.pinInput,
                        onValueChange = onPinChange,
                        label = "App PIN",
                        enabled = !state.isLockedOut && !state.isVerifying,
                        errorText = if (state.isLockedOut) {
                            "Locked out for ${state.lockoutRemainingSeconds}s after repeated failed attempts."
                        } else {
                            state.errorMessage
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { onSubmitPin() }),
                        visualTransformation = PasswordVisualTransformation(),
                    )

                    GastosPrimaryButton(
                        text = if (state.isLockedOut) {
                            "Wait ${state.lockoutRemainingSeconds}s"
                        } else {
                            "Unlock"
                        },
                        onClick = onSubmitPin,
                        enabled = !state.isLockedOut && state.pinInput.length >= 4,
                        isLoading = state.isVerifying,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (canUseBiometric) {
                        GastosSecondaryButton(
                            text = "Unlock with Fingerprint",
                            onClick = onBiometricClick,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(spacing.md))

            GastosTextButton(
                text = "Forgot PIN?",
                onClick = onForgotPinClick,
            )
        }
    }

    if (state.showForgotPinDialog) {
        GastosConfirmDialog(
            title = "Forgotten PIN",
            message = "GastosPH is fully offline and stores your PIN as a one-way cryptographic hash. There is no backdoor or cloud reset that can bypass your PIN.\n\nYour data is never wiped on failed attempts. If you cannot remember your PIN, you must reinstall the app and restore your data from a previously exported encrypted backup.",
            confirmLabel = "Understood",
            onConfirm = onDismissForgotPin,
            onDismiss = onDismissForgotPin,
            dismissLabel = "Close",
        )
    }
}
