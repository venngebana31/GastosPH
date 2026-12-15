package com.gastosph.app.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gastosph.app.core.backup.BackupCryptoContainer
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.data.backup.BackupDataSnapshot
import com.gastosph.app.data.backup.BackupEntityCounts
import com.gastosph.app.data.backup.BackupManifest
import com.gastosph.app.data.backup.BackupPreferencesDto
import com.gastosph.app.data.backup.DecodedBackupArchive
import com.gastosph.app.domain.repository.BackupSummary
import com.gastosph.app.domain.repository.VerifiedBackupPackage
import com.gastosph.app.presentation.settings.BackupContent
import com.gastosph.app.presentation.settings.BackupUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun backupScreenShowsExplicitReplaceWarningBeforeRestoring() {
        var confirmedRestore = false
        val summary = BackupSummary(
            createdAtEpochMillis = 1_765_800_000_000L,
            walletCount = 2,
            categoryCount = 19,
            transactionCount = 42,
            receiptImageCount = 3,
            budgetCount = 1,
            savingsGoalCount = 1,
            recurringScheduleCount = 2,
        )
        val dummyArchive = DecodedBackupArchive(
            manifest = BackupManifest(
                formatVersion = BackupCryptoContainer.FORMAT_VERSION,
                schemaVersion = 1,
                createdAtEpochMillis = 1_765_800_000_000L,
                currencyFractionDigits = mapOf("PHP" to 2),
                entityCounts = BackupEntityCounts(2, 19, 42, 3, 5, 1, 1, 2, 2, 2),
                receiptFiles = emptyList(),
            ),
            data = BackupDataSnapshot(
                preferences = BackupPreferencesDto(),
                wallets = emptyList(),
                categories = emptyList(),
                transactions = emptyList(),
                receipts = emptyList(),
                receiptItems = emptyList(),
                budgets = emptyList(),
                savingsGoals = emptyList(),
                savingsContributions = emptyList(),
                recurringSchedules = emptyList(),
                recurringOccurrences = emptyList(),
            ),
            receiptImages = emptyMap(),
        )

        composeRule.setContent {
            GastosTheme {
                BackupContent(
                    state = BackupUiState(
                        pendingVerifiedBackup = VerifiedBackupPackage(summary, dummyArchive),
                    ),
                    onNavigateBack = {},
                    onExportPasswordChange = {},
                    onExportConfirmPasswordChange = {},
                    onExportClick = {},
                    onPickRestoreFileClick = {},
                    onRestorePasswordChange = {},
                    onVerifyRestoreClick = {},
                    onConfirmReplaceRestore = { confirmedRestore = true },
                    onDismissRestoreConfirm = {},
                )
            }
        }

        composeRule.onNodeWithText("Replace all local data?").assertIsDisplayed()
        composeRule.onNodeWithText("Replace & Restore").performClick()
        assertTrue(confirmedRestore)
    }
}
