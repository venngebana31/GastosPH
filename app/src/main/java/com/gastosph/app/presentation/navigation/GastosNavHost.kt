package com.gastosph.app.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.gastosph.app.presentation.budgets.BudgetsScreen
import com.gastosph.app.presentation.categories.CategoriesScreen
import com.gastosph.app.presentation.dashboard.DashboardScreen
import com.gastosph.app.presentation.reports.ReportsScreen
import com.gastosph.app.presentation.settings.SettingsScreen
import com.gastosph.app.presentation.transactions.TransactionDetailScreen
import com.gastosph.app.presentation.transactions.TransactionEditorScreen
import com.gastosph.app.presentation.transactions.TransactionsScreen
import com.gastosph.app.presentation.trash.TrashScreen
import com.gastosph.app.presentation.wallets.WalletsScreen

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
        composable<DashboardRoute> {
            DashboardScreen(
                onAddTransactionClick = { navController.navigate(TransactionEditorRoute()) },
                onOpenWalletsClick = { navController.navigate(WalletsRoute) },
                onOpenCategoriesClick = { navController.navigate(CategoriesRoute) },
                onOpenTrashClick = { navController.navigate(TrashRoute) },
                onSeeAllTransactionsClick = { navController.navigateToTopLevel(TopLevelDestination.TRANSACTIONS) },
                onTransactionClick = { id -> navController.navigate(TransactionDetailRoute(id)) },
            )
        }
        composable<TransactionsRoute> {
            TransactionsScreen(
                onAddTransactionClick = { navController.navigate(TransactionEditorRoute()) },
                onTransactionClick = { id -> navController.navigate(TransactionDetailRoute(id)) },
                onOpenTrashClick = { navController.navigate(TrashRoute) },
            )
        }
        composable<ReportsRoute> { ReportsScreen() }
        composable<BudgetsRoute> { BudgetsScreen() }
        composable<SettingsRoute> { SettingsScreen() }

        composable<WalletsRoute> {
            WalletsScreen(onNavigateBack = { navController.popBackStack() })
        }
        composable<CategoriesRoute> {
            CategoriesScreen(onNavigateBack = { navController.popBackStack() })
        }
        composable<TrashRoute> {
            TrashScreen(onNavigateBack = { navController.popBackStack() })
        }
        composable<TransactionEditorRoute> {
            TransactionEditorScreen(
                onNavigateBack = { navController.popBackStack() },
                onCreateWalletClick = { navController.navigate(WalletsRoute) },
            )
        }
        composable<TransactionDetailRoute> {
            TransactionDetailScreen(
                onNavigateBack = { navController.popBackStack() },
                onEditClick = { id -> navController.navigate(TransactionEditorRoute(transactionId = id)) },
            )
        }
    }
}
