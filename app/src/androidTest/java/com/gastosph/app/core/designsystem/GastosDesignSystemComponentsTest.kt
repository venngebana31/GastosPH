package com.gastosph.app.core.designsystem

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gastosph.app.core.designsystem.component.GastosBudgetProgressCard
import com.gastosph.app.core.designsystem.component.GastosConfirmDialog
import com.gastosph.app.core.designsystem.component.GastosEmptyState
import com.gastosph.app.core.designsystem.component.GastosErrorState
import com.gastosph.app.core.designsystem.component.GastosHeroSummaryCard
import com.gastosph.app.core.designsystem.component.GastosTransactionRow
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GastosDesignSystemComponentsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun heroSummaryCardDisplaysCurrencyAndPeriodContext() {
        composeRule.setContent {
            GastosTheme {
                GastosHeroSummaryCard(
                    title = "Net Balance",
                    periodLabel = "Dec 2026",
                    primaryAmount = Money(125_050L, CurrencyCode.PHP),
                    incomeTotal = Money(200_000L, CurrencyCode.PHP),
                    expenseTotal = Money(74_950L, CurrencyCode.PHP),
                )
            }
        }

        composeRule.onNodeWithText("Net Balance").assertIsDisplayed()
        composeRule.onNodeWithText("Dec 2026").assertIsDisplayed()
        composeRule.onNodeWithText("PHP 1,250.50").assertIsDisplayed()
        composeRule.onNodeWithText("PHP 2,000.00").assertIsDisplayed()
        composeRule.onNodeWithText("PHP 749.50").assertIsDisplayed()
    }

    @Test
    fun transactionRowDisplaysFormattedSignedAmountAndHandlesClick() {
        var clicked = false
        composeRule.setContent {
            GastosTheme {
                GastosTransactionRow(
                    title = "Coffee",
                    subtitle = "Cash • Dec 15",
                    amount = Money(18_500L, CurrencyCode.PHP),
                    isIncome = false,
                    hasReceipt = true,
                    onClick = { clicked = true },
                )
            }
        }

        composeRule.onNodeWithText("Coffee").assertIsDisplayed()
        composeRule.onNodeWithText("-PHP 185.00").assertIsDisplayed()
        composeRule.onNodeWithText("Coffee").performClick()
        assertTrue(clicked)
    }

    @Test
    fun budgetProgressCardShowsOverBudgetStatus() {
        composeRule.setContent {
            GastosTheme {
                GastosBudgetProgressCard(
                    name = "Food",
                    periodLabel = "Dec 1 – Dec 31",
                    spent = Money(60_000L, CurrencyCode.PHP),
                    limit = Money(50_000L, CurrencyCode.PHP),
                )
            }
        }

        composeRule.onNodeWithText("120%").assertIsDisplayed()
        composeRule.onNodeWithText("Over PHP 100.00").assertIsDisplayed()
    }

    @Test
    fun confirmDialogInvokesConfirmAction() {
        var confirmed = false
        composeRule.setContent {
            GastosTheme {
                GastosConfirmDialog(
                    title = "Delete permanently?",
                    message = "This cannot be undone.",
                    confirmLabel = "Delete",
                    isDestructive = true,
                    onConfirm = { confirmed = true },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Delete permanently?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()
        assertTrue(confirmed)
    }

    @Test
    fun emptyAndErrorStatesInvokeActions() {
        var retried = false
        composeRule.setContent {
            GastosTheme {
                GastosErrorState(
                    title = "Could not load data",
                    message = "Local database error.",
                    onRetry = { retried = true },
                )
            }
        }
        composeRule.onNodeWithText("Try again").performClick()
        assertTrue(retried)
    }

    @Test
    fun emptyStateActionButtonWorks() {
        var actionClicked = false
        composeRule.setContent {
            GastosTheme {
                GastosEmptyState(
                    title = "No wallets yet",
                    description = "Create a wallet to start tracking.",
                    actionLabel = "Add wallet",
                    onActionClick = { actionClicked = true },
                )
            }
        }
        composeRule.onNodeWithText("Add wallet").performClick()
        assertTrue(actionClicked)
    }
}
