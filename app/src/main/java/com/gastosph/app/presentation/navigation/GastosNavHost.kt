package com.gastosph.app.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.gastosph.app.presentation.budgets.BudgetsScreen
import com.gastosph.app.presentation.dashboard.DashboardScreen
import com.gastosph.app.presentation.reports.ReportsScreen
import com.gastosph.app.presentation.settings.SettingsScreen
import com.gastosph.app.presentation.transactions.TransactionsScreen

/** Navigation graph. Screens receive only state/callbacks, never DAOs (spec §7.3). */
@Composable
fun GastosNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = TopLevelDestination.startDestination.route,
        modifier = modifier,
    ) {
        composable<DashboardRoute> { DashboardScreen() }
        composable<TransactionsRoute> { TransactionsScreen() }
        composable<ReportsRoute> { ReportsScreen() }
        composable<BudgetsRoute> { BudgetsScreen() }
        composable<SettingsRoute> { SettingsScreen() }
    }
}
