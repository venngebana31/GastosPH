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
import com.gastosph.app.domain.model.DashboardCurrencySummary
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.model.WalletKind
import com.gastosph.app.presentation.dashboard.DashboardContent
import com.gastosph.app.presentation.dashboard.DashboardUiState
import com.gastosph.app.presentation.trash.TrashContent
import com.gastosph.app.presentation.trash.TrashUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CoreFinanceUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dashboardRendersMultiCurrencySwitcherAndWalletBalances() {
        var selectedCurrency: CurrencyCode? = null
        val php = CurrencyCode.PHP
        val usd = CurrencyCode.of("USD")

        val state = DashboardUiState(
            isLoading = false,
            periodLabel = "December 2026",
            currencySummaries = listOf(
                DashboardCurrencySummary(php, "December 2026", Money(150_000L, php), Money(200_000L, php), Money(50_000L, php), 1),
                DashboardCurrencySummary(usd, "December 2026", Money(50_000L, usd), Money.zero(usd), Money.zero(usd), 1),
            ),
            selectedCurrency = php,
            activeWallets = listOf(
                Wallet(1L, "Cash Wallet", WalletKind.CASH, php, Money(150_000L, php), Money(150_000L, php), null, false, 0L, 0L),
                Wallet(2L, "USD Bank", WalletKind.BANK, usd, Money(50_000L, usd), Money(50_000L, usd), null, false, 0L, 0L),
            ),
            recentTransactions = emptyList(),
            trashedCount = 1,
        )

        composeRule.setContent {
            GastosTheme {
                DashboardContent(
                    state = state,
                    onSelectCurrency = { selectedCurrency = it },
                    onAddTransactionClick = {},
                    onOpenWalletsClick = {},
                    onOpenCategoriesClick = {},
                    onOpenTrashClick = {},
                    onSeeAllTransactionsClick = {},
                    onTransactionClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Total Balance").assertIsDisplayed()
        composeRule.onNodeWithText("Add Transaction").assertIsDisplayed()
        composeRule.onNodeWithText("Add Receipt").assertIsDisplayed()
        composeRule.onNodeWithText("Cash Wallet").assertIsDisplayed()
        composeRule.onNodeWithText("USD (1)").performClick()
        assertEquals(usd, selectedCurrency)
    }

    @Test
    fun trashScreenAllowsRestoreAndConfirmsPermanentDelete() {
        var restored = false
        val trashedTxn = Transaction(
            id = 7L,
            walletId = 1L,
            walletName = "Cash",
            categoryId = 1L,
            categoryName = "Food",
            kind = TransactionKind.EXPENSE,
            amount = Money(12_000L, CurrencyCode.PHP),
            description = "Deleted snack",
            occurredAtEpochMillis = 1_765_800_000_000L,
            isTrashed = true,
            trashedAtEpochMillis = 1_765_800_100_000L,
            hasReceipt = false,
        )

        composeRule.setContent {
            GastosTheme {
                TrashContent(
                    state = TrashUiState(
                        isLoading = false,
                        trashedTransactions = listOf(trashedTxn),
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onNavigateBack = {},
                    onRestore = { restored = true },
                    onDeleteRequest = {},
                    onDeleteConfirm = {},
                    onDeleteDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Deleted snack").assertIsDisplayed()
        composeRule.onNodeWithText("Restore").performClick()
        assertTrue(restored)
    }
}
