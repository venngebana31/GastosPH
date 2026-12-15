package com.gastosph.app.presentation.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosBottomSheet
import com.gastosph.app.core.designsystem.component.GastosCard
import com.gastosph.app.core.designsystem.component.GastosDivider
import com.gastosph.app.core.designsystem.component.GastosPrimaryButton
import com.gastosph.app.core.designsystem.component.GastosSecondaryButton
import com.gastosph.app.core.designsystem.component.GastosSectionHeader
import com.gastosph.app.core.designsystem.component.GastosTextField
import com.gastosph.app.core.designsystem.component.GastosTopBar
import com.gastosph.app.core.designsystem.icon.GastosIcons
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.core.money.MoneyFormatter
import com.gastosph.app.core.security.BiometricAvailability
import com.gastosph.app.core.update.AppUpdateState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenBackupClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val spacing = GastosTheme.spacing

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshNotificationPermission()
    }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    Scaffold(
        modifier = modifier.testTag("screen_settings"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            GastosTopBar(
                title = "Settings",
                subtitle = "Security, local reminders & backups",
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            // Local profile summary
            item(key = "profile_section") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    GastosSectionHeader(title = "Local profile")
                    GastosCard {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            ProfileRow(
                                label = "Name",
                                value = state.profile.fullName ?: "Not set",
                            )
                            ProfileRow(
                                label = "Preferred currency",
                                value = state.profile.preferredCurrencyCode,
                            )
                            state.profile.monthlyIncomeMinor?.let { incomeMinor ->
                                val currency = CurrencyCode.ofOrNull(state.profile.preferredCurrencyCode)
                                    ?: CurrencyCode.PHP
                                ProfileRow(
                                    label = "Monthly income",
                                    value = MoneyFormatter.formatWithCode(Money(incomeMinor, currency)),
                                )
                            }
                            ProfileRow(label = "Storage mode", value = "100% Offline (SQLCipher)")
                        }
                    }
                }
            }

            // Security controls (FR-SETTINGS-002, FR-SETTINGS-003)
            item(key = "security_section") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    GastosSectionHeader(title = "Security")
                    GastosCard {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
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
                                        text = when (state.biometricAvailability) {
                                            BiometricAvailability.AVAILABLE ->
                                                "Optional quick unlock; PIN always remains available."
                                            BiometricAvailability.NONE_ENROLLED ->
                                                "Enroll a fingerprint in Android Settings to enable."
                                            BiometricAvailability.UNAVAILABLE ->
                                                "Biometric hardware is not available on this device."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = state.profile.isBiometricEnabled &&
                                        state.biometricAvailability == BiometricAvailability.AVAILABLE,
                                    onCheckedChange = viewModel::setBiometricEnabled,
                                    enabled = state.biometricAvailability == BiometricAvailability.AVAILABLE,
                                )
                            }

                            GastosDivider()

                            Text(
                                text = "App lock: requires your PIN or biometric on fresh app launch, or anytime you tap Lock now.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                GastosSecondaryButton(
                                    text = "Change PIN",
                                    leadingIcon = GastosIcons.Lock,
                                    onClick = viewModel::openChangePin,
                                    modifier = Modifier.weight(1f),
                                )
                                GastosPrimaryButton(
                                    text = "Lock now",
                                    onClick = viewModel::lockNow,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // Local reminder preferences (FR-SETTINGS-004)
            item(key = "reminders_section") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    GastosSectionHeader(title = "Local reminders")
                    GastosCard {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                            if (!state.hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                GastosSecondaryButton(
                                    text = "Allow local notifications",
                                    leadingIcon = GastosIcons.Notifications,
                                    onClick = {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                GastosDivider()
                            }

                            ToggleRow(
                                title = "Recurring transaction reminders",
                                subtitle = "Notify when repeating bills or income are due for confirmation",
                                checked = state.profile.isRecurringRemindersEnabled,
                                onCheckedChange = { viewModel.updateReminders(recurringEnabled = it) },
                            )

                            GastosDivider()

                            ToggleRow(
                                title = "Budget warnings",
                                subtitle = "Highlight budgets reaching your warning threshold",
                                checked = state.profile.isBudgetWarningsEnabled,
                                onCheckedChange = { viewModel.updateReminders(budgetWarningsEnabled = it) },
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                listOf(70, 80, 90).forEach { pct ->
                                    FilterChip(
                                        selected = state.profile.budgetWarningThresholdPercent == pct,
                                        onClick = { viewModel.updateReminders(budgetThreshold = pct) },
                                        label = { Text("$pct%") },
                                    )
                                }
                            }

                            GastosDivider()

                            ToggleRow(
                                title = "Periodic backup reminders",
                                subtitle = "Remind you to export an encrypted local backup",
                                checked = state.profile.isBackupReminderEnabled,
                                onCheckedChange = { viewModel.updateReminders(backupReminderEnabled = it) },
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                listOf(7, 14, 30).forEach { days ->
                                    FilterChip(
                                        selected = state.profile.backupReminderIntervalDays == days,
                                        onClick = { viewModel.updateReminders(backupIntervalDays = days) },
                                        label = { Text("Every ${days}d") },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Encrypted local backup & restore entry point (FR-SETTINGS-005)
            item(key = "backup_section") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    GastosSectionHeader(title = "Encrypted local backup")
                    GastosCard {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            Text(
                                text = "Export or restore an encrypted local backup file using a backup password separate from your app PIN. No cloud upload is ever performed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            GastosSecondaryButton(
                                text = "Backup & Restore",
                                leadingIcon = GastosIcons.Backup,
                                onClick = {
                                    if (onOpenBackupClick != null) {
                                        onOpenBackupClick()
                                    } else {
                                        viewModel.showBackupComingSoon()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // App updates via GitHub Releases (owner decision ID-010)
            item(key = "updates_section") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    GastosSectionHeader(title = "App updates (GitHub)")
                    GastosCard {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            ProfileRow(
                                label = "Installed version",
                                value = "v${state.currentVersionName}",
                            )
                            ProfileRow(
                                label = "GitHub repository",
                                value = state.githubRepoDisplay,
                            )
                            Text(
                                text = "Read-only check against GitHub Releases. Financial data never leaves your device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            when (val update = state.updateState) {
                                AppUpdateState.Idle -> {
                                    GastosSecondaryButton(
                                        text = "Check for updates",
                                        onClick = viewModel::checkForAppUpdates,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                AppUpdateState.Checking -> {
                                    GastosSecondaryButton(
                                        text = "Checking GitHub...",
                                        onClick = {},
                                        enabled = false,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                is AppUpdateState.UpToDate -> {
                                    Text(
                                        text = "You're up to date (v${update.currentVersion}).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GastosTheme.colors.income,
                                    )
                                    GastosSecondaryButton(
                                        text = "Check again",
                                        onClick = viewModel::checkForAppUpdates,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                is AppUpdateState.UpdateAvailable -> {
                                    Text(
                                        text = "New version available: v${update.update.versionName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (update.update.releaseNotes.isNotBlank()) {
                                        Text(
                                            text = update.update.releaseNotes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    GastosPrimaryButton(
                                        text = "Download & update to v${update.update.versionName}",
                                        onClick = viewModel::downloadAppUpdate,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                is AppUpdateState.Downloading -> {
                                    val pct = (update.progressFraction * 100f).toInt().coerceIn(0, 100)
                                    Text(
                                        text = "Downloading v${update.update.versionName} ($pct%)...",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    LinearProgressIndicator(
                                        progress = { update.progressFraction.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                is AppUpdateState.ReadyToInstall -> {
                                    Text(
                                        text = "v${update.update.versionName} downloaded and verified.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GastosTheme.colors.income,
                                    )
                                    GastosPrimaryButton(
                                        text = "Install update",
                                        onClick = { viewModel.installDownloadedApk(context, update.apkFile) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                is AppUpdateState.Error -> {
                                    Text(
                                        text = update.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                    if (update.update != null) {
                                        GastosPrimaryButton(
                                            text = "Retry download",
                                            onClick = viewModel::downloadAppUpdate,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    } else {
                                        GastosSecondaryButton(
                                            text = "Check again",
                                            onClick = viewModel::checkForAppUpdates,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "bottom_space") { Spacer(modifier = Modifier.height(spacing.lg)) }
        }
    }

    state.changePinForm?.let { form ->
        GastosBottomSheet(
            title = "Change app PIN",
            onDismiss = viewModel::dismissChangePin,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                GastosTextField(
                    value = form.currentPin,
                    onValueChange = { v ->
                        val digits = v.filter { it in '0'..'9' }.take(6)
                        viewModel.updateChangePinForm { it.copy(currentPin = digits) }
                    },
                    label = "Current PIN",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                )
                GastosTextField(
                    value = form.newPin,
                    onValueChange = { v ->
                        val digits = v.filter { it in '0'..'9' }.take(6)
                        viewModel.updateChangePinForm { it.copy(newPin = digits) }
                    },
                    label = "New PIN (4–6 digits)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                )
                GastosTextField(
                    value = form.confirmNewPin,
                    onValueChange = { v ->
                        val digits = v.filter { it in '0'..'9' }.take(6)
                        viewModel.updateChangePinForm { it.copy(confirmNewPin = digits) }
                    },
                    label = "Confirm new PIN",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                )
                if (form.errorMessage != null) {
                    Text(
                        text = form.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                GastosPrimaryButton(
                    text = "Update PIN",
                    onClick = viewModel::submitChangePin,
                    isLoading = form.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = GastosTheme.spacing.xxs),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
