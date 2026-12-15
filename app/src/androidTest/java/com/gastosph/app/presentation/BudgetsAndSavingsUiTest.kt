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
import com.gastosph.app.domain.model.Budget
import com.gastosph.app.domain.model.BudgetProgress
import com.gastosph.app.domain.model.SavingsGoal
import com.gastosph.app.presentation.budgets.BudgetsContent
import com.gastosph.app.presentation.budgets.BudgetsUiState
import com.gastosph.app.presentation.savings.SavingsContent
import com.gastosph.app.presentation.savings.SavingsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class BudgetsAndSavingsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun budgetsScreenRendersProgressCardsAndSavingsShortcut() {
        var openedSavings = false
        val php = CurrencyCode.PHP
        val budget = Budget(
            id = 1L,
            name = "December Food",
            categoryId = 1L,
            categoryName = "Food",
            walletId = null,
            walletName = null,
            limit = Money(500_000L, php),
            startDate = LocalDate.of(2026, 12, 1),
            endDate = LocalDate.of(2026, 12, 31),
            isArchived = false,
        )
        val state = BudgetsUiState(
            isLoading = false,
            activeBudgets = listOf(
                BudgetProgress(
                    budget = budget,
                    spent = Money(420_000L, php),
                    remaining = Money(80_000L, php),
                    percentWhole = 84,
                    warningThresholdPercent = 80,
                ),
            ),
        )

        composeRule.setContent {
            GastosTheme {
                BudgetsContent(
                    state = state,
                    snackbarHostState = SnackbarHostState(),
                    onOpenSavingsClick = { openedSavings = true },
                    onCreateClick = {},
                    onEditClick = {},
                    onArchiveToggle = { _, _ -> },
                    onDeleteRequest = {},
                    onToggleShowArchived = {},
                    onEditorChange = {},
                    onEditorSubmit = {},
                    onEditorDismiss = {},
                    onDeleteConfirm = {},
                    onDeleteDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("December Food").assertIsDisplayed()
        composeRule.onNodeWithText("84%").assertIsDisplayed()
        composeRule.onNodeWithText("Open Savings Goals").performClick()
        assertTrue(openedSavings)
    }

    @Test
    fun savingsScreenRendersGoalsAndHandlesSelection() {
        var clickedGoalId: Long? = null
        val php = CurrencyCode.PHP
        val goal = SavingsGoal(
            id = 5L,
            name = "Emergency Fund",
            description = null,
            target = Money(1_000_000L, php),
            saved = Money(600_000L, php),
            targetDate = LocalDate.of(2027, 6, 30),
            isArchived = false,
        )

        composeRule.setContent {
            GastosTheme {
                SavingsContent(
                    state = SavingsUiState(isLoading = false, activeGoals = listOf(goal)),
                    snackbarHostState = SnackbarHostState(),
                    onNavigateBack = {},
                    onGoalClick = { clickedGoalId = it },
                    onCreateClick = {},
                    onToggleShowArchived = {},
                    onEditorChange = {},
                    onEditorSubmit = {},
                    onEditorDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Emergency Fund").assertIsDisplayed()
        composeRule.onNodeWithText("60%").assertIsDisplayed()
        composeRule.onNodeWithText("Emergency Fund").performClick()
        assertEquals(5L, clickedGoalId)
    }
}
