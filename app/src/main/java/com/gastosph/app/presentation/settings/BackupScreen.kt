package com.gastosph.app.presentation.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.backup.BackupCryptoContainer
import com.gastosph.app.core.designsystem.component.GastosCard
import com.gastosph.app.core.designsystem.component.GastosConfirmDialog
import com.gastosph.app.core.designsystem.component.GastosPrimaryButton
import com.gastosph.app.core.designsystem.component.GastosSecondaryButton
import com.gastosph.app.core.designsystem.component.GastosSectionHeader
import com.gastosph.app.core.designsystem.component.GastosTextField
import com.gastosph.app.core.designsystem.component.GastosTopBar
import com.gastosph.app.core.designsystem.icon.GastosIcons
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.time.DateTimeStrategy
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FileStampFormatter = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.US)
private val DisplayDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

@Composable
fun BackupScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BackupViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onExportDestinationSelected(uri)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onRestoreFileSelected(uri)
        }
    }

    BackupContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onExportPasswordChange = viewModel::updateExportPassword,
        onExportConfirmPasswordChange = viewModel::updateExportConfirmPassword,
        onExportClick = {
            if (viewModel.validateExportPasswordsBeforePicker()) {
                val stamp = LocalDate.now().format(FileStampFormatter)
                exportLauncher.launch("gastosph_backup_$stamp.${BackupCryptoContainer.FILE_EXTENSION}")
            }
        },
        onPickRestoreFileClick = {
            importLauncher.launch(arrayOf("*/*"))
        },
        onRestorePasswordChange = viewModel::updateRestorePassword,
        onVerifyRestoreClick = viewModel::verifySelectedBackup,
        onConfirmReplaceRestore = viewModel::confirmReplaceAndRestore,
        onDismissRestoreConfirm = viewModel::dismissRestoreConfirmDialog,
        modifier = modifier,
    )
}

@Composable
fun BackupContent(
    state: BackupUiState,
    onNavigateBack: () -> Unit,
    onExportPasswordChange: (String) -> Unit,
    onExportConfirmPasswordChange: (String) -> Unit,
    onExportClick: () -> Unit,
    onPickRestoreFileClick: () -> Unit,
    onRestorePasswordChange: (String) -> Unit,
    onVerifyRestoreClick: () -> Unit,
    onConfirmReplaceRestore: () -> Unit,
    onDismissRestoreConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GastosTheme.spacing

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            GastosTopBar(
                title = "Backup & Restore",
                subtitle = "Encrypted local .gastosph archives",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            // Export Encrypted Backup (FR-BKP-001..005, FR-BKP-010, FR-BKP-011)
            GastosSectionHeader(title = "Export encrypted backup")
            GastosCard {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                    Text(
                        text = "Creates an AES-256-GCM encrypted file containing all wallets, transactions, categories, budgets, savings goals, recurring schedules, preferences, and receipt images. Choose a backup password separate from your app PIN (at least 8 characters).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    GastosTextField(
                        value = state.exportPassword,
                        onValueChange = onExportPasswordChange,
                        label = "Backup password (min 8 characters)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    GastosTextField(
                        value = state.exportConfirmPassword,
                        onValueChange = onExportConfirmPasswordChange,
                        label = "Confirm backup password",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = PasswordVisualTransformation(),
                    )

                    if (state.exportError != null) {
                        Text(
                            text = state.exportError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    state.lastExportSummary?.let { summary ->
                        Text(
                            text = "Backup exported: ${summary.walletCount} wallet(s), ${summary.transactionCount} transaction(s), ${summary.receiptImageCount} receipt image(s).",
                            style = MaterialTheme.typography.bodySmall,
                            color = GastosTheme.colors.income,
                        )
                    }

                    GastosPrimaryButton(
                        text = "Choose location & export",
                        leadingIcon = GastosIcons.Backup,
                        onClick = onExportClick,
                        isLoading = state.isExporting,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Restore Encrypted Backup (FR-BKP-006..009, OD-018)
            GastosSectionHeader(title = "Restore from backup")
            GastosCard {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                    Text(
                        text = "Restoring replaces all existing local financial records atomically. Your backup is decrypted and verified first — wrong passwords or corrupted files leave current data untouched.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    GastosSecondaryButton(
                        text = state.selectedRestoreLabel?.let { "Selected: $it" } ?: "Select .gastosph backup file",
                        onClick = onPickRestoreFileClick,
                        enabled = !state.isVerifyingRestore && !state.isRestoring,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (state.selectedRestoreUri != null) {
                        GastosTextField(
                            value = state.restorePassword,
                            onValueChange = onRestorePasswordChange,
                            label = "Backup password",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            visualTransformation = PasswordVisualTransformation(),
                        )
                        GastosPrimaryButton(
                            text = "Verify & preview backup",
                            onClick = onVerifyRestoreClick,
                            enabled = state.canVerifyRestore,
                            isLoading = state.isVerifyingRestore || state.isRestoring,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (state.restoreError != null) {
                        Text(
                            text = state.restoreError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    state.lastRestoreSummary?.let { summary ->
                        Text(
                            text = "Restore completed: ${summary.walletCount} wallet(s), ${summary.transactionCount} transaction(s), ${summary.receiptImageCount} receipt image(s) restored.",
                            style = MaterialTheme.typography.bodySmall,
                            color = GastosTheme.colors.income,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(spacing.lg))
        }
    }

    // Explicit replace confirmation dialog (FR-BKP-008, OD-018)
    state.pendingVerifiedBackup?.let { verified ->
        val s = verified.summary
        val dateText = DateTimeStrategy
            .epochMillisToLocalDate(s.createdAtEpochMillis, ZoneId.systemDefault())
            .format(DisplayDateFormatter)
        GastosConfirmDialog(
            title = "Replace all local data?",
            message = "Backup verified (created $dateText):\n" +
                "• ${s.walletCount} wallet(s), ${s.transactionCount} transaction(s)\n" +
                "• ${s.budgetCount} budget(s), ${s.savingsGoalCount} savings goal(s)\n" +
                "• ${s.recurringScheduleCount} recurring schedule(s), ${s.receiptImageCount} receipt image(s)\n\n" +
                "Continuing will atomically replace all existing local financial records with this backup.",
            confirmLabel = "Replace & Restore",
            isDestructive = true,
            onConfirm = onConfirmReplaceRestore,
            onDismiss = onDismissRestoreConfirm,
        )
    }
}
