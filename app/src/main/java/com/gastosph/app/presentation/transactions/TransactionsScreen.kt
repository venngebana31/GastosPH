package com.gastosph.app.presentation.transactions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosBottomSheet
import com.gastosph.app.core.designsystem.component.GastosCard
import com.gastosph.app.core.designsystem.component.GastosDivider
import com.gastosph.app.core.designsystem.component.GastosEmptyState
import com.gastosph.app.core.designsystem.component.GastosFloatingActionButton
import com.gastosph.app.core.designsystem.component.GastosLoadingState
import com.gastosph.app.core.designsystem.component.GastosPrimaryButton
import com.gastosph.app.core.designsystem.component.GastosSearchBar
import com.gastosph.app.core.designsystem.component.GastosSecondaryButton
import com.gastosph.app.core.designsystem.component.GastosTopBar
import com.gastosph.app.core.designsystem.component.GastosTransactionRow
import com.gastosph.app.core.designsystem.icon.GastosIcons
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.time.DateTimeStrategy
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.model.TransactionSortOrder
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val RowDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

@Composable
fun TransactionsScreen(
    onAddTransactionClick: () -> Unit = {},
    onScanReceiptClick: () -> Unit = {},
    onTransactionClick: (Long) -> Unit = {},
    onOpenTrashClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: TransactionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    TransactionsContent(
        state = state,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onSelectKind = viewModel::selectKind,
        onSelectWallet = viewModel::selectWallet,
        onSelectCategory = viewModel::selectCategory,
        onSelectSortOrder = viewModel::selectSortOrder,
        onClearFilters = viewModel::clearFilters,
        onAddTransactionClick = onAddTransactionClick,
        onScanReceiptClick = onScanReceiptClick,
        onTransactionClick = onTransactionClick,
        onOpenTrashClick = onOpenTrashClick,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsContent(
    state: TransactionsUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectKind: (TransactionKind?) -> Unit,
    onSelectWallet: (Long?) -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onSelectSortOrder: (TransactionSortOrder) -> Unit,
    onClearFilters: () -> Unit,
    onAddTransactionClick: () -> Unit,
    onScanReceiptClick: () -> Unit = {},
    onTransactionClick: (Long) -> Unit,
    onOpenTrashClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GastosTheme.spacing
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.testTag("screen_transactions"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            GastosTopBar(
                title = "Transactions",
                actions = {
                    IconButton(onClick = onScanReceiptClick) {
                        Icon(
                            imageVector = GastosIcons.Camera,
                            contentDescription = "Scan receipt",
                        )
                    }
                    IconButton(onClick = { showFilterSheet = true }) {
                        Icon(
                            imageVector = GastosIcons.Filter,
                            contentDescription = "Filter and sort",
                        )
                    }
                    IconButton(onClick = onOpenTrashClick) {
                        Icon(
                            imageVector = GastosIcons.Delete,
                            contentDescription = "Open trash",
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            GastosFloatingActionButton(
                icon = GastosIcons.Add,
                contentDescription = "Add transaction",
                onClick = onAddTransactionClick,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            GastosSearchBar(
                query = state.filter.searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = "Search description, category, wallet...",
                modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                FilterChip(
                    selected = state.filter.kind == null,
                    onClick = { onSelectKind(null) },
                    label = { Text("All") },
                )
                FilterChip(
                    selected = state.filter.kind == TransactionKind.EXPENSE,
                    onClick = { onSelectKind(TransactionKind.EXPENSE) },
                    label = { Text("Expenses") },
                )
                FilterChip(
                    selected = state.filter.kind == TransactionKind.INCOME,
                    onClick = { onSelectKind(TransactionKind.INCOME) },
                    label = { Text("Income") },
                )
                if (state.hasActiveFilters) {
                    FilterChip(
                        selected = false,
                        onClick = onClearFilters,
                        label = { Text("Reset") },
                    )
                }
            }

            when {
                state.isLoading -> GastosLoadingState()
                state.transactions.isEmpty() -> GastosEmptyState(
                    title = if (state.hasActiveFilters) "No matching transactions" else "No transactions yet",
                    description = if (state.hasActiveFilters) {
                        "Try adjusting your search or filter criteria."
                    } else {
                        "Record your income and expenses to see your history and wallet balances."
                    },
                    icon = GastosIcons.Transactions,
                    actionLabel = if (state.hasActiveFilters) "Clear filters" else "Add transaction",
                    onActionClick = if (state.hasActiveFilters) onClearFilters else onAddTransactionClick,
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(spacing.md),
                ) {
                    item(key = "list_card") {
                        GastosCard {
                            state.transactions.forEachIndexed { index, txn ->
                                val dateLabel = DateTimeStrategy
                                    .epochMillisToLocalDate(txn.occurredAtEpochMillis, ZoneId.systemDefault())
                                    .format(RowDateFormatter)
                                val categoryPart = txn.categoryName?.let { "$it • " } ?: ""
                                GastosTransactionRow(
                                    title = txn.description ?: txn.categoryName ?: txn.kind.displayLabel,
                                    subtitle = "$categoryPart${txn.walletName} • $dateLabel",
                                    amount = txn.amount,
                                    isIncome = txn.kind == TransactionKind.INCOME,
                                    hasReceipt = txn.hasReceipt,
                                    onClick = { onTransactionClick(txn.id) },
                                )
                                if (index < state.transactions.lastIndex) {
                                    GastosDivider()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        GastosBottomSheet(
            title = "Filter & Sort",
            onDismiss = { showFilterSheet = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                Text(
                    text = "Sort order",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    TransactionSortOrder.entries.forEach { order ->
                        FilterChip(
                            selected = state.filter.sortOrder == order,
                            onClick = { onSelectSortOrder(order) },
                            label = { Text(order.displayLabel) },
                        )
                    }
                }

                if (state.wallets.isNotEmpty()) {
                    Text(
                        text = "Wallet",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        FilterChip(
                            selected = state.filter.walletId == null,
                            onClick = { onSelectWallet(null) },
                            label = { Text("All wallets") },
                        )
                        state.wallets.forEach { wallet ->
                            FilterChip(
                                selected = state.filter.walletId == wallet.id,
                                onClick = { onSelectWallet(wallet.id) },
                                label = { Text("${wallet.name} (${wallet.currency.code})") },
                            )
                        }
                    }
                }

                if (state.categories.isNotEmpty()) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        FilterChip(
                            selected = state.filter.categoryId == null,
                            onClick = { onSelectCategory(null) },
                            label = { Text("All categories") },
                        )
                        state.categories.forEach { category ->
                            FilterChip(
                                selected = state.filter.categoryId == category.id,
                                onClick = { onSelectCategory(category.id) },
                                label = { Text(category.name) },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    GastosSecondaryButton(
                        text = "Reset",
                        onClick = {
                            onClearFilters()
                            showFilterSheet = false
                        },
                        modifier = Modifier.weight(1f),
                    )
                    GastosPrimaryButton(
                        text = "Apply",
                        onClick = { showFilterSheet = false },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
