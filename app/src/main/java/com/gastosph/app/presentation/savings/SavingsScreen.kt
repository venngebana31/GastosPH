package com.gastosph.app.presentation.savings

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
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosAmountField
import com.gastosph.app.core.designsystem.component.GastosBottomSheet
import com.gastosph.app.core.designsystem.component.GastosEmptyState
import com.gastosph.app.core.designsystem.component.GastosFloatingActionButton
import com.gastosph.app.core.designsystem.component.GastosLoadingState
import com.gastosph.app.core.designsystem.component.GastosPrimaryButton
import com.gastosph.app.core.designsystem.component.GastosSavingsGoalCard
import com.gastosph.app.core.designsystem.component.GastosSecondaryButton
import com.gastosph.app.core.designsystem.component.GastosSectionHeader
import com.gastosph.app.core.designsystem.component.GastosTextButton
import com.gastosph.app.core.designsystem.component.GastosTextField
import com.gastosph.app.core.designsystem.component.GastosTopBar
import com.gastosph.app.core.designsystem.icon.GastosIcons
import com.gastosph.app.core.designsystem.theme.GastosTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val GoalDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
private val GoalCurrencies = listOf("PHP", "USD", "EUR", "JPY", "SGD")

@Composable
fun SavingsScreen(
    onNavigateBack: () -> Unit,
    onGoalClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SavingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    SavingsContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onGoalClick = onGoalClick,
        onCreateClick = viewModel::openCreateDialog,
        onToggleShowArchived = viewModel::toggleShowArchived,
        onEditorChange = viewModel::updateEditor,
        onEditorSubmit = viewModel::submitEditor,
        onEditorDismiss = viewModel::dismissEditor,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SavingsContent(
    state: SavingsUiState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onGoalClick: (Long) -> Unit,
    onCreateClick: () -> Unit,
    onToggleShowArchived: () -> Unit,
    onEditorChange: ((SavingsGoalEditorState) -> SavingsGoalEditorState) -> Unit,
    onEditorSubmit: () -> Unit,
    onEditorDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GastosTheme.spacing
    var showTargetDatePicker by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            GastosTopBar(
                title = "Savings Goals",
                subtitle = "Tracked via manual contributions",
                onNavigateBack = onNavigateBack,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            GastosFloatingActionButton(
                icon = GastosIcons.Add,
                contentDescription = "Add savings goal",
                onClick = onCreateClick,
            )
        },
    ) { innerPadding ->
        when {
            state.isLoading -> GastosLoadingState(modifier = Modifier.padding(innerPadding))
            state.activeGoals.isEmpty() && state.archivedGoals.isEmpty() -> GastosEmptyState(
                title = "No savings goals yet",
                description = "Set a target amount and record manual contributions anytime without affecting your wallet balances.",
                icon = GastosIcons.Savings,
                actionLabel = "Create savings goal",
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
                if (state.activeGoals.isNotEmpty()) {
                    item(key = "active_goals_header") {
                        GastosSectionHeader(title = "Active goals")
                    }
                    items(state.activeGoals, key = { it.id }) { goal ->
                        val dateLabel = when {
                            goal.isCompleted -> "Goal reached!"
                            goal.targetDate != null -> "Target: ${goal.targetDate.format(GoalDateFormatter)}"
                            else -> null
                        }
                        GastosSavingsGoalCard(
                            name = goal.name,
                            saved = goal.saved,
                            target = goal.target,
                            targetDateLabel = dateLabel,
                            onClick = { onGoalClick(goal.id) },
                        )
                    }
                }

                if (state.archivedGoals.isNotEmpty()) {
                    item(key = "archived_goals_header") {
                        Spacer(modifier = Modifier.height(spacing.sm))
                        GastosSectionHeader(
                            title = "Archived (${state.archivedGoals.size})",
                            actionLabel = if (state.showArchived) "Hide" else "Show",
                            onActionClick = onToggleShowArchived,
                        )
                    }
                    if (state.showArchived) {
                        items(state.archivedGoals, key = { it.id }) { goal ->
                            GastosSavingsGoalCard(
                                name = goal.name,
                                saved = goal.saved,
                                target = goal.target,
                                targetDateLabel = "Archived",
                                onClick = { onGoalClick(goal.id) },
                            )
                        }
                    }
                }

                item(key = "fab_spacer") { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }

    state.editor?.let { form ->
        GastosBottomSheet(
            title = if (form.editingGoalId == null) "New savings goal" else "Edit savings goal",
            onDismiss = onEditorDismiss,
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                GastosTextField(
                    value = form.name,
                    onValueChange = { value -> onEditorChange { it.copy(name = value) } },
                    label = "Goal name",
                    placeholder = "e.g. Emergency Fund, Laptop",
                )

                Text(
                    text = "Currency",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    GoalCurrencies.forEach { code ->
                        FilterChip(
                            selected = form.currencyCode == code,
                            onClick = { onEditorChange { it.copy(currencyCode = code) } },
                            label = { Text(code) },
                        )
                    }
                }

                GastosAmountField(
                    value = form.targetInput,
                    onValueChange = { value -> onEditorChange { it.copy(targetInput = value) } },
                    currencyCode = form.currencyCode,
                    label = "Target amount",
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    GastosSecondaryButton(
                        text = form.targetDate?.let { "Target: ${it.format(GoalDateFormatter)}" }
                            ?: "Set target date (optional)",
                        onClick = { showTargetDatePicker = true },
                        modifier = Modifier.weight(1f),
                    )
                    if (form.targetDate != null) {
                        GastosTextButton(
                            text = "Clear",
                            onClick = { onEditorChange { it.copy(targetDate = null) } },
                        )
                    }
                }

                GastosTextField(
                    value = form.description,
                    onValueChange = { value -> onEditorChange { it.copy(description = value) } },
                    label = "Description (optional)",
                )

                if (form.errorMessage != null) {
                    Text(
                        text = form.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                GastosPrimaryButton(
                    text = if (form.editingGoalId == null) "Create goal" else "Save changes",
                    onClick = onEditorSubmit,
                    isLoading = form.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showTargetDatePicker && state.editor != null) {
        val initialDate = state.editor.targetDate ?: LocalDate.now().plusMonths(6)
        val initialMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showTargetDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            onEditorChange { it.copy(targetDate = picked) }
                        }
                        showTargetDatePicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTargetDatePicker = false }) { Text("Cancel") }
            },
        ) { DatePicker(state = pickerState) }
    }
}
