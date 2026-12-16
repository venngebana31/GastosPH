package com.gastosph.app.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.gastosph.app.core.designsystem.component.GastosDivider
import com.gastosph.app.core.designsystem.theme.GastosTheme
import kotlinx.coroutines.launch

/**
 * Root UI: scaffold with the compact bottom navigation bar (shown on top-level tabs)
 * synced with a swipeable [androidx.compose.foundation.pager.HorizontalPager].
 */
@Composable
fun GastosPhRoot(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = currentDestination == null ||
        currentDestination.hierarchy.any { it.hasRoute<MainTabsRoute>() }

    val pagerState = rememberPagerState(
        initialPage = TopLevelDestination.startDestination.ordinal,
        pageCount = { TopLevelDestination.entries.size },
    )
    val coroutineScope = rememberCoroutineScope()

    val selectTab: (TopLevelDestination) -> Unit = { destination ->
        coroutineScope.launch {
            pagerState.animateScrollToPage(destination.ordinal)
        }
    }

    // Pressing Back on tabs other than Dashboard returns smoothly to Dashboard first.
    BackHandler(enabled = showBottomBar && pagerState.currentPage != TopLevelDestination.startDestination.ordinal) {
        selectTab(TopLevelDestination.startDestination)
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                GastosBottomBar(
                    selectedDestination = TopLevelDestination.entries[pagerState.currentPage],
                    onNavigate = selectTab,
                )
            }
        },
    ) { innerPadding ->
        GastosNavHost(
            navController = navController,
            pagerState = pagerState,
            onSelectTab = selectTab,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Composable
internal fun GastosBottomBar(
    selectedDestination: TopLevelDestination,
    onNavigate: (TopLevelDestination) -> Unit,
) {
    Column {
        GastosDivider()
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = GastosTheme.elevation.none,
        ) {
            TopLevelDestination.entries.forEach { destination ->
                val selected = destination == selectedDestination
                NavigationBarItem(
                    selected = selected,
                    onClick = { onNavigate(destination) },
                    icon = { Icon(imageVector = destination.icon, contentDescription = null) },
                    label = { Text(stringResource(destination.labelRes), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag(destination.testTag),
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}
