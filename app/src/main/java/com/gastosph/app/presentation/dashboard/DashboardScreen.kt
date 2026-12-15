package com.gastosph.app.presentation.dashboard

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosBudgetProgressCard
import com.gastosph.app.core.designsystem.component.GastosCard
import com.gastosph.app.core.designsystem.component.GastosDivider
import com.gastosph.app.core.designsystem.component.GastosEmptyState
import com.gastosph.app.core.designsystem.component.GastosHeroSummaryCard
import com.gastosph.app.core.designsystem.component.GastosLoadingState
import com.gastosph.app.core.designsystem.component.GastosMoneyText
import com.gastosph.app.core.designsystem.component.GastosSavingsGoalCard
import com.gastosph.app.core.designsystem.component.GastosSectionHeader
import com.gastosph.app.core.designsystem.component.GastosTopBar
import com.gastosph.app.core.designsystem.component.GastosTransactionRow
import com.gastosph.app.core.designsystem.icon.GastosIcons
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.time.DateTimeStrategy
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.presentation.common.AppUpdateBanner
import kotlinx.coroutines.launch
import java.io.File
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DashboardDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

@Composable
fun DashboardScreen(
    onAddTransactionClick: () -> Unit = {},
    onScanReceiptClick: () -> Unit = {},
    onOpenWalletsClick: () -> Unit = {},
    onOpenCategoriesClick: () -> Unit = {},
    onOpenSavingsClick: () -> Unit = {},
    onOpenRecurringClick: () -> Unit = {},
    onOpenBudgetsClick: () -> Unit = {},
    onOpenTrashClick: () -> Unit = {},
    onSeeAllTransactionsClick: () -> Unit = {},
    onTransactionClick: (Long) -> Unit = {},
    onSavingsGoalClick: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    DashboardContent(
        state = state,
        onSelectCurrency = viewModel::selectCurrency,
        onAddTransactionClick = onAddTransactionClick,
        onScanReceiptClick = onScanReceiptClick,
        onOpenWalletsClick = onOpenWalletsClick,
        onOpenCategoriesClick = onOpenCategoriesClick,
        onOpenSavingsClick = onOpenSavingsClick,
        onOpenRecurringClick = onOpenRecurringClick,
        onOpenBudgetsClick = onOpenBudgetsClick,
        onOpenTrashClick = onOpenTrashClick,
        onSeeAllTransactionsClick = onSeeAllTransactionsClick,
        onTransactionClick = onTransactionClick,
        onSavingsGoalClick = onSavingsGoalClick,
        onDownloadUpdateClick = viewModel::downloadUpdate,
        onInstallUpdateClick = { apkFile ->
            val launched = viewModel.installDownloadedApk(context, apkFile)
            if (!launched) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        "Enable 'Allow from this source' for GastosPH, then tap Install update.",
                    )
                }
            }
        },
        onDismissUpdateBanner = viewModel::dismissUpdateBanner,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

@Composable
fun DashboardContent(
    state: DashboardUiState,
    onSelectCurrency: (CurrencyCode) -> Unit,
    onAddTransactionClick: () -> Unit,
    onScanReceiptClick: () -> Unit = {},
    onOpenWalletsClick: () -> Unit,
    onOpenCategoriesClick: () -> Unit,
    onOpenSavingsClick: () -> Unit = {},
    onOpenRecurringClick: () -> Unit = {},
    onOpenBudgetsClick: () -> Unit = {},
    onOpenTrashClick: () -> Unit,
    onSeeAllTransactionsClick: () -> Unit,
    onTransactionClick: (Long) -> Unit,
    onSavingsGoalClick: (Long) -> Unit = {},
    onDownloadUpdateClick: () -> Unit = {},
    onInstallUpdateClick: (File) -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    modifier: Modifier = Modifier,
) {
    val spacing = GastosTheme.spacing

    Scaffold(
        modifier = modifier.testTag("screen_dashboard"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            GastosTopBar(
                title = "GastosPH",
                subtitle = state.periodLabel.ifBlank { null },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        when {
            state.isLoading -> GastosLoadingState(modifier = Modifier.padding(innerPadding))
            state.activeWallets.isEmpty() -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                AppUpdateBanner(
                    updateState = state.updateState,
                    onDownloadClick = onDownloadUpdateClick,
                    onInstallClick = onInstallUpdateClick,
                    onDismissClick = onDismissUpdateBanner,
                    modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                )
                GastosEmptyState(
                    title = "Welcome to GastosPH",
                    description = "All records stay offline on your device. Create your first wallet to start tracking income and expenses.",
                    icon = GastosIcons.Wallet,
                    actionLabel = "Create first wallet",
                    onActionClick = onOpenWalletsClick,
                )
            }
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                item(key = "app_update_banner") {
                    AppUpdateBanner(
                        updateState = state.updateState,
                        onDownloadClick = onDownloadUpdateClick,
                        onInstallClick = onInstallUpdateClick,
                        onDismissClick = onDismissUpdateBanner,
                    )
                }
                // Currency selector when user holds multiple currencies (FR-DASH-007)
                if (state.currencySummaries.size > 1) {
                    item(key = "currency_switcher") {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            state.currencySummaries.forEach { summary ->
                                FilterChip(
                                    selected = summary.currency == state.activeSummary?.currency,
                                    onClick = { onSelectCurrency(summary.currency) },
                                    label = { Text("${summary.currency.code} (${summary.walletCount})") },
                                )
                            }
                        }
                    }
                }

                // Editorial deep forest-green overview card (FR-DASH-001, FR-DASH-002)
                state.activeSummary?.let { summary ->
                    item(key = "hero_summary") {
                        GastosHeroSummaryCard(
                            title = "Total Balance (${summary.currency.code})",
                            periodLabel = summary.periodLabel,
                            primaryAmount = summary.totalBalance,
                            incomeTotal = summary.periodIncome,
                            expenseTotal = summary.periodExpense,
                        )
                    }
                }

                // Quick navigation chips (FR-DASH-006)
                item(key = "quick_actions") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        AssistChip(
                            onClick = onAddTransactionClick,
                            label = { Text("Add transaction") },
                            leadingIcon = {
                                Icon(
                                    imageVector = GastosIcons.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(GastosTheme.iconSize.xs),
                                )
                            },
                        )
                        AssistChip(
                            onClick = onScanReceiptClick,
                            label = { Text("Scan receipt") },
                            leadingIcon = {
                                Icon(
                                    imageVector = GastosIcons.Camera,
                                    contentDescription = null,
                                    modifier = Modifier.size(GastosTheme.iconSize.xs),
                                )
                            },
                        )
                        AssistChip(
                            onClick = onOpenWalletsClick,
                            label = { Text("Wallets") },
                            leadingIcon = {
                                Icon(
                                    imageVector = GastosIcons.Wallet,
                                    contentDescription = null,
                                    modifier = Modifier.size(GastosTheme.iconSize.xs),
                                )
                            },
                        )
                        AssistChip(
                            onClick = onOpenCategoriesClick,
                            label = { Text("Categories") },
                            leadingIcon = {
                                Icon(
                                    imageVector = GastosIcons.CategoryTag,
                                    contentDescription = null,
                                    modifier = Modifier.size(GastosTheme.iconSize.xs),
                                )
                            },
                        )
                        AssistChip(
                            onClick = onOpenSavingsClick,
                            label = { Text("Savings") },
                            leadingIcon = {
                                Icon(
                                    imageVector = GastosIcons.Savings,
                                    contentDescription = null,
                                    modifier = Modifier.size(GastosTheme.iconSize.xs),
                                )
                            },
                        )
                        AssistChip(
                            onClick = onOpenRecurringClick,
                            label = { Text("Recurring") },
                            leadingIcon = {
                                Icon(
                                    imageVector = GastosIcons.Recurring,
                                    contentDescription = null,
                                    modifier = Modifier.size(GastosTheme.iconSize.xs),
                                )
                            },
                        )
                        AssistChip(
                            onClick = onOpenTrashClick,
                            label = {
                                Text(
                                    if (state.trashedCount > 0) "Trash (${state.trashedCount})" else "Trash",
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = GastosIcons.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(GastosTheme.iconSize.xs),
                                )
                            },
                        )
                    }
                }

                // Wallets overview with per-wallet currency context (FR-DASH-003)
                item(key = "wallets_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        GastosSectionHeader(
                            title = "Wallets",
                            actionLabel = "Manage",
                            onActionClick = onOpenWalletsClick,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing.smd),
                        ) {
                            state.activeWallets.forEach { wallet ->
                                DashboardWalletMiniCard(
                                    wallet = wallet,
                                    onClick = onOpenWalletsClick,
                                )
                            }
                        }
                    }
                }

                // Budget progress preview where data exists (FR-DASH-005)
                if (state.activeBudgetProgresses.isNotEmpty()) {
                    item(key = "budgets_preview") {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            GastosSectionHeader(
                                title = "Budgets",
                                actionLabel = "See all",
                                onActionClick = onOpenBudgetsClick,
                            )
                            state.activeBudgetProgresses.forEach { progress ->
                                GastosBudgetProgressCard(
                                    name = progress.budget.name,
                                    periodLabel = "${progress.budget.startDate.format(DashboardDateFormatter)} – ${progress.budget.endDate.format(DashboardDateFormatter)}",
                                    spent = progress.spent,
                                    limit = progress.budget.limit,
                                    warningThresholdPercent = progress.warningThresholdPercent,
                                    onClick = onOpenBudgetsClick,
                                )
                            }
                        }
                    }
                }

                // Savings goals preview where data exists (FR-DASH-005)
                if (state.activeSavingsGoals.isNotEmpty()) {
                    item(key = "savings_preview") {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            GastosSectionHeader(
                                title = "Savings goals",
                                actionLabel = "See all",
                                onActionClick = onOpenSavingsClick,
                            )
                            state.activeSavingsGoals.forEach { goal ->
                                GastosSavingsGoalCard(
                                    name = goal.name,
                                    saved = goal.saved,
                                    target = goal.target,
                                    targetDateLabel = goal.targetDate?.let { "Target: ${it.format(DashboardDateFormatter)}" },
                                    onClick = { onSavingsGoalClick(goal.id) },
                                )
                            }
                        }
                    }
                }

                // Recent transactions (FR-DASH-004)
                item(key = "recent_transactions") {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        GastosSectionHeader(
                            title = "Recent transactions",
                            actionLabel = "See all",
                            onActionClick = onSeeAllTransactionsClick,
                        )
                        if (state.recentTransactions.isEmpty()) {
                            GastosCard {
                                Text(
                                    text = "No transactions recorded yet. Tap + to add your first income or expense.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            GastosCard {
                                state.recentTransactions.forEachIndexed { index, txn ->
                                    val dateLabel = DateTimeStrategy
                                        .epochMillisToLocalDate(txn.occurredAtEpochMillis, ZoneId.systemDefault())
                                        .format(DashboardDateFormatter)
                                    val cat = txn.categoryName?.let { "$it • " } ?: ""
                                    GastosTransactionRow(
                                        title = txn.description ?: txn.categoryName ?: txn.kind.displayLabel,
                                        subtitle = "$cat${txn.walletName} • $dateLabel",
                                        amount = txn.amount,
                                        isIncome = txn.kind == TransactionKind.INCOME,
                                        hasReceipt = txn.hasReceipt,
                                        onClick = { onTransactionClick(txn.id) },
                                    )
                                    if (index < state.recentTransactions.lastIndex) {
                                        GastosDivider()
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(72.dp))
                }
            }
        }
    }
}

@Composable
private fun DashboardWalletMiniCard(
    wallet: Wallet,
    onClick: () -> Unit,
) {
    GastosCard(
        modifier = Modifier.width(190.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = wallet.kind.displayLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = wallet.currency.code,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(modifier = Modifier.height(GastosTheme.spacing.xs))
        Text(
            text = wallet.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(GastosTheme.spacing.sm))
        GastosMoneyText(
            money = wallet.currentBalance,
            style = GastosTheme.textStyles.amountRow,
        )
    }
}
