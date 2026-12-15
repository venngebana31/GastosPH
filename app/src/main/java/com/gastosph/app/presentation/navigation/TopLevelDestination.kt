package com.gastosph.app.presentation.navigation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.gastosph.app.R
import com.gastosph.app.core.designsystem.icon.GastosIcons
import kotlin.reflect.KClass

/**
 * Destinations shown in the compact bottom navigation bar, in the order proposed by
 * spec §13.3: Dashboard, Transactions, Analytics/Reports, Budgets, Settings.
 */
enum class TopLevelDestination(
    val route: Any,
    val routeClass: KClass<*>,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val testTag: String,
) {
    DASHBOARD(DashboardRoute, DashboardRoute::class, R.string.nav_dashboard, GastosIcons.Dashboard, "nav_dashboard"),
    TRANSACTIONS(TransactionsRoute, TransactionsRoute::class, R.string.nav_transactions, GastosIcons.Transactions, "nav_transactions"),
    REPORTS(ReportsRoute, ReportsRoute::class, R.string.nav_reports, GastosIcons.Reports, "nav_reports"),
    BUDGETS(BudgetsRoute, BudgetsRoute::class, R.string.nav_budgets, GastosIcons.Budgets, "nav_budgets"),
    SETTINGS(SettingsRoute, SettingsRoute::class, R.string.nav_settings, GastosIcons.Settings, "nav_settings"),
    ;

    companion object {
        val startDestination: TopLevelDestination = DASHBOARD
    }
}
