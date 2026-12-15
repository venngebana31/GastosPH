package com.gastosph.app.presentation.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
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
    fun bottomBarNavigatesBetweenAllTopLevelDestinations() {
        composeRule.setContent {
            GastosTheme {
                val navController = rememberNavController()
                val backStack by navController.currentBackStackEntryAsState()
                Scaffold(
                    bottomBar = {
                        GastosBottomBar(
                            currentDestination = backStack?.destination,
                            onNavigate = { navController.navigateToTopLevel(it) },
                        )
                    },
                ) { padding ->
                    NavHost(
                        navController = navController,
                        startDestination = TopLevelDestination.startDestination.route,
                        modifier = Modifier.padding(padding),
                    ) {
                        composable<DashboardRoute> { Box(Modifier.testTag("screen_dashboard")) }
                        composable<TransactionsRoute> { Box(Modifier.testTag("screen_transactions")) }
                        composable<ReportsRoute> { Box(Modifier.testTag("screen_reports")) }
                        composable<BudgetsRoute> { Box(Modifier.testTag("screen_budgets")) }
                        composable<SettingsRoute> { Box(Modifier.testTag("screen_settings")) }
                    }
                }
            }
        }

        composeRule.onNodeWithTag("screen_dashboard").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_dashboard").assertIsSelected()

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
