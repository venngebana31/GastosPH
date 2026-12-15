package com.gastosph.app.presentation.navigation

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
                onScanReceiptClick = { navController.navigate(ReceiptScannerRoute) },
                onOpenWalletsClick = { navController.navigate(WalletsRoute) },
                onOpenCategoriesClick = { navController.navigate(CategoriesRoute) },
                onOpenSavingsClick = { navController.navigate(SavingsRoute) },
                onOpenRecurringClick = { navController.navigate(RecurringRoute) },
                onOpenBudgetsClick = { navController.navigateToTopLevel(TopLevelDestination.BUDGETS) },
                onOpenTrashClick = { navController.navigate(TrashRoute) },
                onSeeAllTransactionsClick = { navController.navigateToTopLevel(TopLevelDestination.TRANSACTIONS) },
                onTransactionClick = { id -> navController.navigate(TransactionDetailRoute(id)) },
                onSavingsGoalClick = { id -> navController.navigate(SavingsGoalDetailRoute(id)) },
            )
        }
        composable<TransactionsRoute> {
            TransactionsScreen(
                onAddTransactionClick = { navController.navigate(TransactionEditorRoute()) },
                onScanReceiptClick = { navController.navigate(ReceiptScannerRoute) },
                onTransactionClick = { id -> navController.navigate(TransactionDetailRoute(id)) },
                onOpenTrashClick = { navController.navigate(TrashRoute) },
            )
        }
        composable<ReportsRoute> { ReportsScreen() }
        composable<BudgetsRoute> {
            BudgetsScreen(
                onOpenSavingsClick = { navController.navigate(SavingsRoute) },
            )
        }
        composable<SettingsRoute> {
            SettingsScreen(
                onOpenBackupClick = { navController.navigate(BackupRoute) },
            )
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
