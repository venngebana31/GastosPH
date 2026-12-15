package com.gastosph.app.presentation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.domain.model.CategoryExpenseSlice
import com.gastosph.app.domain.model.FinancialReport
import com.gastosph.app.domain.model.OccurrenceStatus
import com.gastosph.app.domain.model.RecurringOccurrence
import com.gastosph.app.domain.model.ReportPeriodType
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.model.WalletKind
import com.gastosph.app.presentation.recurring.RecurringContent
import com.gastosph.app.presentation.recurring.RecurringUiState
import com.gastosph.app.presentation.reports.ReportsContent
import com.gastosph.app.presentation.reports.ReportsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ReportsAndRecurringUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun reportsScreenDisplaysSummaryAndAllowsPeriodSwitching() {
        var pickedPeriod: ReportPeriodType? = null
        val php = CurrencyCode.PHP
        val report = FinancialReport(
            currency = php,
            availableCurrencies = listOf(php),
            periodType = ReportPeriodType.MONTHLY,
            periodLabel = "December 2026",
            startDate = LocalDate.of(2026, 12, 1),
            endDate = LocalDate.of(2026, 12, 31),
            totalIncome = Money(500_000L, php),
            totalExpense = Money(200_000L, php),
            netCashFlow = Money(300_000L, php),
            transactionCount = 2,
            expenseBreakdown = listOf(
                CategoryExpenseSlice(1L, "Food", Money(200_000L, php), 100, 1),
            ),
            buckets = emptyList(),
        )

        composeRule.setContent {
            GastosTheme {
                ReportsContent(
                    state = ReportsUiState(isLoading = false, report = report),
                    onSelectPeriodType = { pickedPeriod = it },
                    onSelectCurrency = {},
                    onStepPeriod = {},
                    onCustomStartChange = {},
                    onCustomEndChange = {},
                )
            }
        }

        composeRule.onNodeWithText("Net Cash Flow (PHP)").assertIsDisplayed()
        composeRule.onNodeWithText("Weekly").performClick()
        assertEquals(ReportPeriodType.WEEKLY, pickedPeriod)
    }

    @Test
    fun recurringScreenRequiresExplicitConfirmationOnPendingOccurrences() {
        var confirmed = false
        val php = CurrencyCode.PHP
        val occ = RecurringOccurrence(
            id = 3L,
            scheduleId = 1L,
            scheduleName = "Rent Payment",
            kind = TransactionKind.EXPENSE,
            walletId = 1L,
            walletName = "Bank",
            categoryId = null,
            categoryName = "Housing",
            amount = Money(1_200_000L, php),
            dueAtEpochMillis = 1_765_800_000_000L,
            status = OccurrenceStatus.PENDING,
            transactionId = null,
        )

        composeRule.setContent {
            GastosTheme {
                RecurringContent(
                    state = RecurringUiState(
                        isLoading = false,
                        pendingOccurrences = listOf(occ),
                        wallets = listOf(
                            Wallet(1L, "Bank", WalletKind.BANK, php, Money.zero(php), Money.zero(php), null, false, 0L, 0L),
                        ),
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onNavigateBack = {},
                    onCreateWalletClick = {},
                    onCreateScheduleClick = {},
                    onEditScheduleClick = {},
                    onToggleEnabled = { _, _ -> },
                    onConfirmOccurrence = { confirmed = true },
                    onPostponeOccurrence = {},
                    onSkipOccurrence = {},
                    onEditorChange = {},
                    onEditorSubmit = {},
                    onEditorDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Rent Payment").assertIsDisplayed()
        composeRule.onNodeWithText("Confirm").performClick()
        assertTrue(confirmed)
    }
}
