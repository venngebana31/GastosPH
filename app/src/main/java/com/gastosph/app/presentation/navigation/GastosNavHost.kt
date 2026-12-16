package com.gastosph.app.presentation.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.gastosph.app.presentation.budgets.BudgetsScreen
import com.gastosph.app.presentation.categories.CategoriesScreen
import com.gastosph.app.presentation.dashboard.DashboardScreen
import com.gastosph.app.presentation.receipts.ReceiptScannerScreen
import com.gastosph.app.presentation.recurring.RecurringScreen
import com.gastosph.app.presentation.reports.ReportsScreen
import com.gastosph.app.presentation.savings.SavingsGoalDetailScreen
import com.gastosph.app.presentation.savings.SavingsScreen
import com.gastosph.app.presentation.settings.BackupScreen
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
    pagerState: PagerState,
    onSelectTab: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = MainTabsRoute,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
        modifier = modifier,
    ) {
        composable<MainTabsRoute> {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                when (TopLevelDestination.entries[page]) {
                    TopLevelDestination.DASHBOARD -> DashboardScreen(
                        onAddTransactionClick = { navController.navigate(TransactionEditorRoute()) },
                        onScanReceiptClick = { navController.navigate(ReceiptScannerRoute) },
                        onOpenWalletsClick = { navController.navigate(WalletsRoute) },
                        onOpenCategoriesClick = { navController.navigate(CategoriesRoute) },
                        onOpenSavingsClick = { navController.navigate(SavingsRoute) },
                        onOpenRecurringClick = { navController.navigate(RecurringRoute) },
                        onOpenBudgetsClick = { onSelectTab(TopLevelDestination.BUDGETS) },
                        onOpenTrashClick = { navController.navigate(TrashRoute) },
                        onSeeAllTransactionsClick = { onSelectTab(TopLevelDestination.TRANSACTIONS) },
                        onTransactionClick = { id -> navController.navigate(TransactionDetailRoute(id)) },
                        onSavingsGoalClick = { id -> navController.navigate(SavingsGoalDetailRoute(id)) },
                    )

                    TopLevelDestination.TRANSACTIONS -> TransactionsScreen(
                        onAddTransactionClick = { navController.navigate(TransactionEditorRoute()) },
                        onScanReceiptClick = { navController.navigate(ReceiptScannerRoute) },
                        onTransactionClick = { id -> navController.navigate(TransactionDetailRoute(id)) },
                        onOpenTrashClick = { navController.navigate(TrashRoute) },
                    )

                    TopLevelDestination.REPORTS -> ReportsScreen()

                    TopLevelDestination.BUDGETS -> BudgetsScreen(
                        onOpenSavingsClick = { navController.navigate(SavingsRoute) },
                    )

                    TopLevelDestination.SETTINGS -> SettingsScreen(
                        onOpenBackupClick = { navController.navigate(BackupRoute) },
                    )
                }
            }
        }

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
        composable<SavingsRoute> {
            SavingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onGoalClick = { id -> navController.navigate(SavingsGoalDetailRoute(id)) },
            )
        }
        composable<SavingsGoalDetailRoute> {
            SavingsGoalDetailScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable<ReceiptScannerRoute> {
            ReceiptScannerScreen(
                onNavigateBack = { navController.popBackStack() },
                onCreateWalletClick = { navController.navigate(WalletsRoute) },
                onSavedTransaction = { txnId ->
                    navController.popBackStack()
                    navController.navigate(TransactionDetailRoute(txnId))
                },
            )
        }
        composable<RecurringRoute> {
            RecurringScreen(
                onNavigateBack = { navController.popBackStack() },
                onCreateWalletClick = { navController.navigate(WalletsRoute) },
            )
        }
        composable<BackupRoute> {
            BackupScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }
    }
}
