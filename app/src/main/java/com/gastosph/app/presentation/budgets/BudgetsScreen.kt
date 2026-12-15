package com.gastosph.app.presentation.budgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosAmountField
import com.gastosph.app.core.designsystem.component.GastosBottomSheet
import com.gastosph.app.core.designsystem.component.GastosBudgetProgressCard
import com.gastosph.app.core.designsystem.component.GastosConfirmDialog
import com.gastosph.app.core.designsystem.component.GastosEmptyState
import com.gastosph.app.core.designsystem.component.GastosLoadingState
import com.gastosph.app.core.designsystem.component.GastosPrimaryButton
import com.gastosph.app.core.designsystem.component.GastosSecondaryButton
import com.gastosph.app.core.designsystem.component.GastosSectionHeader
import com.gastosph.app.core.designsystem.component.GastosTextButton
import com.gastosph.app.core.designsystem.component.GastosTextField
import com.gastosph.app.core.designsystem.component.GastosTopBar
import com.gastosph.app.core.designsystem.icon.GastosIcons
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.domain.model.Budget
import com.gastosph.app.domain.model.BudgetProgress
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val BudgetDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
private val BudgetCurrencies = listOf("PHP", "USD", "EUR", "JPY", "SGD")

@Composable
fun BudgetsScreen(
    onOpenSavingsClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: BudgetsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    BudgetsContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onOpenSavingsClick = onOpenSavingsClick,
        onCreateClick = viewModel::openCreateDialog,
        onEditClick = viewModel::openEditDialog,
        onArchiveToggle = viewModel::archiveBudget,
        onDeleteRequest = viewModel::requestDeleteBudget,
        onToggleShowArchived = viewModel::toggleShowArchived,
        onEditorChange = viewModel::updateEditor,
        onEditorSubmit = viewModel::submitEditor,
        onEditorDismiss = viewModel::dismissEditor,
        onDeleteConfirm = viewModel::confirmDeleteBudget,
        onDeleteDismiss = viewModel::dismissDeleteDialog,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BudgetsContent(
    state: BudgetsUiState,
    snackbarHostState: SnackbarHostState,
    onOpenSavingsClick: () -> Unit,
    onCreateClick: () -> Unit,
    onEditClick: (Budget) -> Unit,
    onArchiveToggle: (Budget, Boolean) -> Unit,
    onDeleteRequest: (Budget) -> Unit,
    onToggleShowArchived: () -> Unit,
    onEditorChange: ((BudgetEditorState) -> BudgetEditorState) -> Unit,
    onEditorSubmit: () -> Unit,
    onEditorDismiss: () -> Unit,
    onDeleteConfirm: () -> Unit,
    onDeleteDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GastosTheme.spacing
    var pickingStartDate by rememberSaveable { mutableStateOf<Boolean?>(null) }

    Scaffold(
        modifier = modifier.testTag("screen_budgets"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            GastosTopBar(
                title = "Budgets",
                subtitle = "Custom-period spending limits",
                actions = {
                    IconButton(onClick = onOpenSavingsClick) {
                        Icon(
                            imageVector = GastosIcons.Savings,
                            contentDescription = "Savings goals",
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        when {
            state.isLoading -> GastosLoadingState(modifier = Modifier.padding(innerPadding))
            state.activeBudgets.isEmpty() && state.archivedBudgets.isEmpty() -> GastosEmptyState(
                title = "No budgets yet",
                description = "Create custom-period budgets by category or wallet to track spending against your limit.",
                icon = GastosIcons.Budgets,
                actionLabel = "Create budget",
                onActionClick = onCreateClick,
                modifier = Modifier.padding(innerPadding),
            )
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                item(key = "savings_banner") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        GastosPrimaryButton(
                            text = "New budget",
                            onClick = onCreateClick,
                            modifier = Modifier.weight(1f),
                        )
                        GastosSecondaryButton(
                            text = "Savings Goals",
                            leadingIcon = GastosIcons.Savings,
                            onClick = onOpenSavingsClick,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (state.activeBudgets.isNotEmpty()) {
                    item(key = "active_budgets_header") {
                        GastosSectionHeader(title = "Active budgets")
                    }
                    items(state.activeBudgets, key = { it.budget.id }) { progress ->
                        BudgetListRow(
                            progress = progress,
                            onEdit = { onEditClick(progress.budget) },
                            onArchiveToggle = { onArchiveToggle(progress.budget, true) },
                            onDelete = { onDeleteRequest(progress.budget) },
                        )
                    }
                }

                if (state.archivedBudgets.isNotEmpty()) {
                    item(key = "archived_budgets_header") {
                        Spacer(modifier = Modifier.height(spacing.sm))
                        GastosSectionHeader(
                            title = "Archived (${state.archivedBudgets.size})",
                            actionLabel = if (state.showArchived) "Hide" else "Show",
                            onActionClick = onToggleShowArchived,
                        )
                    }
                    if (state.showArchived) {
                        items(state.archivedBudgets, key = { it.budget.id }) { progress ->
                            BudgetListRow(
                                progress = progress,
                                onEdit = { onEditClick(progress.budget) },
                                onArchiveToggle = { onArchiveToggle(progress.budget, false) },
                                onDelete = { onDeleteRequest(progress.budget) },
                            )
                        }
                    }
                }

                item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(spacing.lg)) }
            }
        }
    }

    state.editor?.let { form ->
        GastosBottomSheet(
            title = if (form.editingBudgetId == null) "New budget" else "Edit budget",
            onDismiss = onEditorDismiss,
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                GastosTextField(
                    value = form.name,
                    onValueChange = { value -> onEditorChange { it.copy(name = value) } },
                    label = "Budget name",
                    placeholder = "e.g. December Groceries",
                )

                GastosAmountField(
                    value = form.limitInput,
                    onValueChange = { value -> onEditorChange { it.copy(limitInput = value) } },
                    currencyCode = form.currencyCode,
                    label = "Spending limit",
                )

                // Period start & end dates
                Text(
                    text = "Budget period",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    GastosSecondaryButton(
                        text = form.startDate.format(BudgetDateFormatter),
                        onClick = { pickingStartDate = true },
                        modifier = Modifier.weight(1f),
                    )
                    GastosSecondaryButton(
                        text = form.endDate.format(BudgetDateFormatter),
                        onClick = { pickingStartDate = false },
                        modifier = Modifier.weight(1f),
                    )
                }

                // Optional expense category scope
                Text(
                    text = "Category scope",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    FilterChip(
                        selected = form.categoryId == null,
                        onClick = { onEditorChange { it.copy(categoryId = null) } },
                        label = { Text("All expenses") },
                    )
                    state.expenseCategories.forEach { cat ->
                        FilterChip(
                            selected = form.categoryId == cat.id,
                            onClick = { onEditorChange { it.copy(categoryId = cat.id) } },
                            label = { Text(cat.name) },
                        )
                    }
                }

                // Optional wallet scope
                if (state.wallets.isNotEmpty()) {
                    Text(
                        text = "Wallet scope",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        FilterChip(
                            selected = form.walletId == null,
                            onClick = { onEditorChange { it.copy(walletId = null) } },
                            label = { Text("All ${form.currencyCode} wallets") },
                        )
                        state.wallets.forEach { wallet ->
                            FilterChip(
                                selected = form.walletId == wallet.id,
                                onClick = {
                                    onEditorChange {
                                        it.copy(walletId = wallet.id, currencyCode = wallet.currency.code)
                                    }
                                },
                                label = { Text("${wallet.name} (${wallet.currency.code})") },
                            )
                        }
                    }
                }

                // Currency selector when not wallet-scoped
                if (form.walletId == null) {
                    Text(
                        text = "Currency",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        BudgetCurrencies.forEach { code ->
                            FilterChip(
                                selected = form.currencyCode == code,
                                onClick = { onEditorChange { it.copy(currencyCode = code) } },
                                label = { Text(code) },
                            )
                        }
                    }
                }

                if (form.errorMessage != null) {
                    Text(
                        text = form.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                GastosPrimaryButton(
                    text = if (form.editingBudgetId == null) "Create budget" else "Save changes",
                    onClick = onEditorSubmit,
                    isLoading = form.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    val pickerMode = pickingStartDate
    val activeEditor = state.editor
    if (pickerMode != null && activeEditor != null) {
        val current = if (pickerMode) activeEditor.startDate else activeEditor.endDate
        val initialMillis = current.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { pickingStartDate = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            onEditorChange {
                                if (pickerMode) it.copy(startDate = picked) else it.copy(endDate = picked)
                            }
                        }
                        pickingStartDate = null
                    },
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartDate = null }) { Text("Cancel") }
            },
        ) { DatePicker(state = pickerState) }
    }

    state.pendingDeleteBudget?.let { budget ->
        GastosConfirmDialog(
            title = "Delete budget?",
            message = "Delete \"${budget.name}\"? Your transactions will not be affected.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = onDeleteConfirm,
            onDismiss = onDeleteDismiss,
        )
    }
}

@Composable
private fun BudgetListRow(
    progress: BudgetProgress,
    onEdit: () -> Unit,
    onArchiveToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val budget = progress.budget
    val scopeParts = buildList {
        add("${budget.startDate.format(BudgetDateFormatter)} – ${budget.endDate.format(BudgetDateFormatter)}")
        budget.categoryName?.let { add(it) }
        budget.walletName?.let { add(it) }
    }

    Column {
        GastosBudgetProgressCard(
            name = budget.name,
            periodLabel = scopeParts.joinToString(" • "),
            spent = progress.spent,
            limit = budget.limit,
            warningThresholdPercent = progress.warningThresholdPercent,
            onClick = onEdit,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            GastosTextButton(text = "Edit", onClick = onEdit)
            GastosTextButton(
                text = if (budget.isArchived) "Restore" else "Archive",
                onClick = onArchiveToggle,
            )
            GastosTextButton(text = "Delete", onClick = onDelete)
        }
    }
}
