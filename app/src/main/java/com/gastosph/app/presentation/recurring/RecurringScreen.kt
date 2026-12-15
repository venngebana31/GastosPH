package com.gastosph.app.presentation.recurring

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosAmountField
import com.gastosph.app.core.designsystem.component.GastosBottomSheet
import com.gastosph.app.core.designsystem.component.GastosCard
import com.gastosph.app.core.designsystem.component.GastosDivider
import com.gastosph.app.core.designsystem.component.GastosEmptyState
import com.gastosph.app.core.designsystem.component.GastosFloatingActionButton
import com.gastosph.app.core.designsystem.component.GastosLoadingState
import com.gastosph.app.core.designsystem.component.GastosMoneyText
import com.gastosph.app.core.designsystem.component.GastosPrimaryButton
import com.gastosph.app.core.designsystem.component.GastosSecondaryButton
import com.gastosph.app.core.designsystem.component.GastosSectionHeader
import com.gastosph.app.core.designsystem.component.GastosTextButton
import com.gastosph.app.core.designsystem.component.GastosTextField
import com.gastosph.app.core.designsystem.component.GastosTopBar
import com.gastosph.app.core.designsystem.component.MoneyTone
import com.gastosph.app.core.designsystem.icon.GastosIcons
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.time.DateTimeStrategy
import com.gastosph.app.domain.model.OccurrenceStatus
import com.gastosph.app.domain.model.RecurrenceFrequency
import com.gastosph.app.domain.model.RecurringOccurrence
import com.gastosph.app.domain.model.RecurringSchedule
import com.gastosph.app.domain.model.TransactionKind
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val RecurringDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

@Composable
fun RecurringScreen(
    onNavigateBack: () -> Unit,
    onCreateWalletClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecurringViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    RecurringContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onCreateWalletClick = onCreateWalletClick,
        onCreateScheduleClick = viewModel::openCreateDialog,
        onEditScheduleClick = viewModel::openEditDialog,
        onToggleEnabled = viewModel::toggleEnabled,
        onConfirmOccurrence = viewModel::onConfirmOccurrence,
        onPostponeOccurrence = viewModel::onPostponeOccurrence,
        onSkipOccurrence = viewModel::onSkipOccurrence,
        onEditorChange = viewModel::updateEditor,
        onEditorSubmit = viewModel::submitEditor,
        onEditorDismiss = viewModel::dismissEditor,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecurringContent(
    state: RecurringUiState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onCreateWalletClick: () -> Unit,
    onCreateScheduleClick: () -> Unit,
    onEditScheduleClick: (RecurringSchedule) -> Unit,
    onToggleEnabled: (RecurringSchedule, Boolean) -> Unit,
    onConfirmOccurrence: (RecurringOccurrence) -> Unit,
    onPostponeOccurrence: (RecurringOccurrence) -> Unit,
    onSkipOccurrence: (RecurringOccurrence) -> Unit,
    onEditorChange: ((RecurringEditorState) -> RecurringEditorState) -> Unit,
    onEditorSubmit: () -> Unit,
    onEditorDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GastosTheme.spacing
    var pickingStart by rememberSaveable { mutableStateOf<Boolean?>(null) }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            GastosTopBar(
                title = "Recurring Reminders",
                subtitle = "Requires confirmation before recording",
                onNavigateBack = onNavigateBack,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (state.wallets.isNotEmpty()) {
                GastosFloatingActionButton(
                    icon = GastosIcons.Add,
                    contentDescription = "Add recurring schedule",
                    onClick = onCreateScheduleClick,
                )
            }
        },
    ) { innerPadding ->
        when {
            state.isLoading -> GastosLoadingState(modifier = Modifier.padding(innerPadding))
            state.wallets.isEmpty() -> GastosEmptyState(
                title = "Create a wallet first",
                description = "Recurring schedules reference a wallet. Add a wallet before creating reminders.",
                icon = GastosIcons.Wallet,
                actionLabel = "Go to Wallets",
                onActionClick = onCreateWalletClick,
                modifier = Modifier.padding(innerPadding),
            )
            state.schedules.isEmpty() && state.pendingOccurrences.isEmpty() -> GastosEmptyState(
                title = "No recurring reminders yet",
                description = "Set up repeating bills, rent, or salary reminders. Nothing changes your wallet balance until you confirm.",
                icon = GastosIcons.Recurring,
                actionLabel = "Create recurring schedule",
                onActionClick = onCreateScheduleClick,
                modifier = Modifier.padding(innerPadding),
            )
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                if (state.pendingOccurrences.isNotEmpty()) {
                    item(key = "pending_header") {
                        GastosSectionHeader(title = "Awaiting confirmation (${state.pendingOccurrences.size})")
                    }
                    items(state.pendingOccurrences, key = { "occ_${it.id}" }) { occurrence ->
                        PendingOccurrenceCard(
                            occurrence = occurrence,
                            onConfirm = { onConfirmOccurrence(occurrence) },
                            onPostpone = { onPostponeOccurrence(occurrence) },
                            onSkip = { onSkipOccurrence(occurrence) },
                        )
                    }
                }

                item(key = "schedules_header") {
                    Spacer(modifier = Modifier.height(spacing.xs))
                    GastosSectionHeader(title = "Schedules (${state.schedules.size})")
                }
                items(state.schedules, key = { "sched_${it.id}" }) { schedule ->
                    RecurringScheduleCard(
                        schedule = schedule,
                        onEdit = { onEditScheduleClick(schedule) },
                        onToggleEnabled = { enabled -> onToggleEnabled(schedule, enabled) },
                    )
                }

                item(key = "fab_spacer") { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }

    state.editor?.let { form ->
        val selectedWallet = state.selectedEditorWallet()
        GastosBottomSheet(
            title = if (form.editingScheduleId == null) "New recurring schedule" else "Edit schedule",
            onDismiss = onEditorDismiss,
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    TransactionKind.entries.forEach { kind ->
                        FilterChip(
                            selected = form.kind == kind,
                            onClick = { onEditorChange { it.copy(kind = kind, categoryId = null) } },
                            label = { Text(kind.displayLabel) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                GastosTextField(
                    value = form.name,
                    onValueChange = { v -> onEditorChange { it.copy(name = v) } },
                    label = "Schedule name",
                    placeholder = "e.g. Internet Bill, Monthly Rent, Salary",
                )

                GastosAmountField(
                    value = form.amountInput,
                    onValueChange = { v -> onEditorChange { it.copy(amountInput = v) } },
                    currencyCode = selectedWallet?.currency?.code ?: "PHP",
                    label = "Expected amount",
                )

                Text(
                    text = "Wallet",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    state.wallets.forEach { wallet ->
                        FilterChip(
                            selected = (form.walletId ?: selectedWallet?.id) == wallet.id,
                            onClick = { onEditorChange { it.copy(walletId = wallet.id) } },
                            label = { Text("${wallet.name} (${wallet.currency.code})") },
                        )
                    }
                }

                Text(
                    text = "Category (${form.kind.displayLabel})",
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
                        label = { Text("Uncategorized") },
                    )
                    state.categoriesForEditor().forEach { cat ->
                        FilterChip(
                            selected = form.categoryId == cat.id,
                            onClick = { onEditorChange { it.copy(categoryId = cat.id) } },
                            label = { Text(cat.name) },
                        )
                    }
                }

                Text(
                    text = "Repeat frequency",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    RecurrenceFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = form.frequency == freq,
                            onClick = { onEditorChange { it.copy(frequency = freq) } },
                            label = { Text(freq.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }

                GastosTextField(
                    value = form.intervalInput,
                    onValueChange = { v -> onEditorChange { it.copy(intervalInput = v.filter { it.isDigit() }) } },
                    label = "Repeat every (${form.frequency.pluralLabel})",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    GastosSecondaryButton(
                        text = "Start: ${form.startDate.format(RecurringDateFormatter)}",
                        onClick = { pickingStart = true },
                        modifier = Modifier.weight(1f),
                    )
                    GastosSecondaryButton(
                        text = form.endDate?.let { "End: ${it.format(RecurringDateFormatter)}" } ?: "No end date",
                        onClick = { pickingStart = false },
                        modifier = Modifier.weight(1f),
                    )
                }

                if (form.errorMessage != null) {
                    Text(
                        text = form.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                GastosPrimaryButton(
                    text = if (form.editingScheduleId == null) "Save schedule" else "Save changes",
                    onClick = onEditorSubmit,
                    isLoading = form.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    val mode = pickingStart
    val activeEditor = state.editor
    if (mode != null && activeEditor != null) {
        val current = if (mode) activeEditor.startDate else (activeEditor.endDate ?: activeEditor.startDate.plusMonths(6))
        val initialMillis = current.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { pickingStart = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            onEditorChange {
                                if (mode) it.copy(startDate = picked) else it.copy(endDate = picked)
                            }
                        }
                        pickingStart = null
                    },
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStart = null }) { Text("Cancel") }
            },
        ) { DatePicker(state = pickerState) }
    }
}

@Composable
private fun PendingOccurrenceCard(
    occurrence: RecurringOccurrence,
    onConfirm: () -> Unit,
    onPostpone: () -> Unit,
    onSkip: () -> Unit,
) {
    val spacing = GastosTheme.spacing
    val dueLabel = DateTimeStrategy
        .epochMillisToLocalDate(occurrence.dueAtEpochMillis, ZoneId.systemDefault())
        .format(RecurringDateFormatter)
    val statusSuffix = if (occurrence.status == OccurrenceStatus.POSTPONED) " • Postponed" else ""

    GastosCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = occurrence.scheduleName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Due $dueLabel$statusSuffix • ${occurrence.walletName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            GastosMoneyText(
                money = occurrence.amount,
                tone = if (occurrence.kind == TransactionKind.INCOME) MoneyTone.INCOME else MoneyTone.EXPENSE,
                showExplicitSign = true,
            )
        }
        Spacer(modifier = Modifier.height(spacing.sm))
        GastosDivider()
        Spacer(modifier = Modifier.height(spacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GastosPrimaryButton(
                text = "Confirm",
                onClick = onConfirm,
                modifier = Modifier.weight(1.2f),
            )
            GastosSecondaryButton(
                text = "+3 days",
                onClick = onPostpone,
                modifier = Modifier.weight(1f),
            )
            GastosTextButton(
                text = "Skip",
                onClick = onSkip,
            )
        }
    }
}

@Composable
private fun RecurringScheduleCard(
    schedule: RecurringSchedule,
    onEdit: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
) {
    val nextDueLabel = DateTimeStrategy
        .epochMillisToLocalDate(schedule.nextDueAtEpochMillis, ZoneId.systemDefault())
        .format(RecurringDateFormatter)

    GastosCard(onClick = onEdit) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = schedule.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${schedule.rule.displayLabel()} • Next: $nextDueLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = listOfNotNull(schedule.walletName, schedule.categoryName).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                GastosMoneyText(
                    money = schedule.amount,
                    tone = if (schedule.kind == TransactionKind.INCOME) MoneyTone.INCOME else MoneyTone.EXPENSE,
                    showExplicitSign = true,
                )
                Switch(
                    checked = schedule.isEnabled,
                    onCheckedChange = onToggleEnabled,
                )
            }
        }
    }
}
