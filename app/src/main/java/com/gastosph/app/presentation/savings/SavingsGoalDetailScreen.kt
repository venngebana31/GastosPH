package com.gastosph.app.presentation.savings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosAmountField
import com.gastosph.app.core.designsystem.component.GastosBottomSheet
import com.gastosph.app.core.designsystem.component.GastosCard
import com.gastosph.app.core.designsystem.component.GastosConfirmDialog
import com.gastosph.app.core.designsystem.component.GastosDestructiveButton
import com.gastosph.app.core.designsystem.component.GastosDivider
import com.gastosph.app.core.designsystem.component.GastosErrorState
import com.gastosph.app.core.designsystem.component.GastosLoadingState
import com.gastosph.app.core.designsystem.component.GastosMoneyText
import com.gastosph.app.core.designsystem.component.GastosPrimaryButton
import com.gastosph.app.core.designsystem.component.GastosSavingsGoalCard
import com.gastosph.app.core.designsystem.component.GastosSecondaryButton
import com.gastosph.app.core.designsystem.component.GastosSectionHeader
import com.gastosph.app.core.designsystem.component.GastosTextButton
import com.gastosph.app.core.designsystem.component.GastosTextField
import com.gastosph.app.core.designsystem.component.GastosTopBar
import com.gastosph.app.core.designsystem.component.MoneyTone
import com.gastosph.app.core.designsystem.icon.GastosIcons
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.money.MoneyFormatter
import com.gastosph.app.core.time.DateTimeStrategy
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ContributionDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsGoalDetailScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SavingsGoalDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val spacing = GastosTheme.spacing

    LaunchedEffect(state.goalDeleted) {
        if (state.goalDeleted) onNavigateBack()
    }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            GastosTopBar(
                title = state.goal?.name ?: "Savings Goal",
                onNavigateBack = onNavigateBack,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        when {
            state.isLoading -> GastosLoadingState(modifier = Modifier.padding(innerPadding))
            state.goal == null -> GastosErrorState(
                title = "Goal not found",
                message = "This savings goal may have been deleted.",
                retryLabel = "Go back",
                onRetry = onNavigateBack,
                modifier = Modifier.padding(innerPadding),
            )
            else -> {
                val goal = state.goal!!
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    item(key = "goal_summary") {
                        GastosSavingsGoalCard(
                            name = goal.name,
                            saved = goal.saved,
                            target = goal.target,
                            targetDateLabel = when {
                                goal.isCompleted -> "Goal reached!"
                                goal.targetDate != null -> "Target: ${goal.targetDate.format(ContributionDateFormatter)}"
                                else -> "Remaining: ${MoneyFormatter.formatWithCode(goal.remaining)}"
                            },
                        )
                    }

                    if (!goal.description.isNullOrBlank()) {
                        item(key = "goal_desc") {
                            GastosCard {
                                Text(
                                    text = goal.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    item(key = "add_contribution_cta") {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            GastosPrimaryButton(
                                text = "Add contribution",
                                leadingIcon = GastosIcons.Add,
                                onClick = viewModel::openAddContribution,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = "Contributions track your savings progress without modifying wallet balances.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    item(key = "history_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            GastosSectionHeader(title = "Contribution history (${state.contributions.size})")
                            if (state.contributions.isEmpty()) {
                                GastosCard {
                                    Text(
                                        text = "No contributions recorded yet.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                GastosCard {
                                    state.contributions.forEachIndexed { index, item ->
                                        val dateLabel = DateTimeStrategy
                                            .epochMillisToLocalDate(item.contributedAtEpochMillis, ZoneId.systemDefault())
                                            .format(ContributionDateFormatter)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = spacing.sm),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                GastosMoneyText(
                                                    money = item.amount,
                                                    tone = MoneyTone.INCOME,
                                                    showExplicitSign = true,
                                                )
                                                Text(
                                                    text = listOfNotNull(dateLabel, item.note).joinToString(" • "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            GastosTextButton(
                                                text = "Remove",
                                                onClick = { viewModel.requestDeleteContribution(item) },
                                            )
                                        }
                                        if (index < state.contributions.lastIndex) {
                                            GastosDivider()
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "goal_actions") {
                        Spacer(modifier = Modifier.height(spacing.xs))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            GastosSecondaryButton(
                                text = if (goal.isArchived) "Unarchive goal" else "Archive goal",
                                onClick = viewModel::toggleArchiveGoal,
                                modifier = Modifier.weight(1f),
                            )
                            GastosDestructiveButton(
                                text = "Delete goal",
                                onClick = viewModel::requestDeleteGoal,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }

    val form = state.contributionForm
    val activeGoal = state.goal
    if (form != null && activeGoal != null) {
        GastosBottomSheet(
            title = "Add contribution",
            onDismiss = viewModel::dismissContributionForm,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                GastosAmountField(
                    value = form.amountInput,
                    onValueChange = { value -> viewModel.updateContributionForm { it.copy(amountInput = value) } },
                    currencyCode = activeGoal.target.currency.code,
                    label = "Contribution amount",
                )
                GastosTextField(
                    value = form.note,
                    onValueChange = { value -> viewModel.updateContributionForm { it.copy(note = value) } },
                    label = "Note (optional)",
                    placeholder = "e.g. Bonus allocation",
                )
                if (form.errorMessage != null) {
                    Text(
                        text = form.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                GastosPrimaryButton(
                    text = "Save contribution",
                    onClick = viewModel::submitContribution,
                    isLoading = form.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    state.pendingDeleteContribution?.let { item ->
        GastosConfirmDialog(
            title = "Remove contribution?",
            message = "Remove the ${MoneyFormatter.formatWithCode(item.amount)} contribution from this goal's history?",
            confirmLabel = "Remove",
            isDestructive = true,
            onConfirm = viewModel::confirmDeleteContribution,
            onDismiss = viewModel::dismissDeleteContribution,
        )
    }

    if (state.showDeleteGoalConfirm && state.goal != null) {
        GastosConfirmDialog(
            title = "Delete savings goal?",
            message = "Permanently delete \"${state.goal!!.name}\" and its ${state.contributions.size} contribution record(s)? This cannot be undone.",
            confirmLabel = "Delete goal",
            isDestructive = true,
            onConfirm = viewModel::confirmDeleteGoal,
            onDismiss = viewModel::dismissDeleteGoal,
        )
    }
}
