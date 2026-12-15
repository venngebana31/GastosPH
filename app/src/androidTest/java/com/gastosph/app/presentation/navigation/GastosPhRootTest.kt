package com.gastosph.app.presentation.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gastosph.app.core.designsystem.theme.GastosTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GastosPhRootTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun startsOnDashboard() {
        composeRule.setContent { GastosTheme { GastosPhRoot() } }

        composeRule.onNodeWithTag("screen_dashboard").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_dashboard").assertIsSelected()
    }

    @Test
    fun bottomBarNavigatesToEveryTopLevelDestination() {
        composeRule.setContent { GastosTheme { GastosPhRoot() } }

        val screens = mapOf(
            "nav_transactions" to "screen_transactions",
            "nav_reports" to "screen_reports",
            "nav_budgets" to "screen_budgets",
            "nav_settings" to "screen_settings",
            "nav_dashboard" to "screen_dashboard",
        )
        screens.forEach { (navTag, screenTag) ->
            composeRule.onNodeWithTag(navTag).performClick()
            composeRule.onNodeWithTag(screenTag).assertIsDisplayed()
            composeRule.onNodeWithTag(navTag).assertIsSelected()
        }
    }
}
