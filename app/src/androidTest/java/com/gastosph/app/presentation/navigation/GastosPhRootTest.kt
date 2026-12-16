package com.gastosph.app.presentation.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gastosph.app.core.designsystem.theme.GastosTheme
import kotlinx.coroutines.launch
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GastosPhRootTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bottomBarAndHorizontalSwipeNavigateBetweenAllTopLevelDestinations() {
        composeRule.setContent {
            GastosTheme {
                val pagerState = rememberPagerState(
                    initialPage = TopLevelDestination.startDestination.ordinal,
                    pageCount = { TopLevelDestination.entries.size },
                )
                val scope = rememberCoroutineScope()

                Scaffold(
                    bottomBar = {
                        GastosBottomBar(
                            selectedDestination = TopLevelDestination.entries[pagerState.currentPage],
                            onNavigate = { destination ->
                                scope.launch { pagerState.animateScrollToPage(destination.ordinal) }
                            },
                        )
                    },
                ) { padding ->
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .testTag("main_tabs_pager"),
                    ) { page ->
                        val screenTag = when (TopLevelDestination.entries[page]) {
                            TopLevelDestination.DASHBOARD -> "screen_dashboard"
                            TopLevelDestination.TRANSACTIONS -> "screen_transactions"
                            TopLevelDestination.REPORTS -> "screen_reports"
                            TopLevelDestination.BUDGETS -> "screen_budgets"
                            TopLevelDestination.SETTINGS -> "screen_settings"
                        }
                        Box(Modifier.fillMaxSize().testTag(screenTag))
                    }
                }
            }
        }

        composeRule.onNodeWithTag("screen_dashboard").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_dashboard").assertIsSelected()

        // Swipe left moves Dashboard -> Transactions -> Reports
        composeRule.onNodeWithTag("main_tabs_pager").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("screen_transactions").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_transactions").assertIsSelected()

        // Swipe right moves Transactions -> Dashboard
        composeRule.onNodeWithTag("main_tabs_pager").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("screen_dashboard").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_dashboard").assertIsSelected()

        // Bottom bar clicks still jump directly to any destination
        val screens = mapOf(
            "nav_transactions" to "screen_transactions",
            "nav_reports" to "screen_reports",
            "nav_budgets" to "screen_budgets",
            "nav_settings" to "screen_settings",
            "nav_dashboard" to "screen_dashboard",
        )
        screens.forEach { (navTag, screenTag) ->
            composeRule.onNodeWithTag(navTag).performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(screenTag).assertIsDisplayed()
            composeRule.onNodeWithTag(navTag).assertIsSelected()
        }
    }
}
