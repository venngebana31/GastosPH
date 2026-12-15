package com.gastosph.app.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosAmountField
import com.gastosph.app.core.designsystem.component.GastosCard
import com.gastosph.app.core.designsystem.component.GastosEmptyState
import com.gastosph.app.core.designsystem.component.GastosLoadingState
import com.gastosph.app.core.designsystem.component.GastosPrimaryButton
import com.gastosph.app.core.designsystem.component.GastosSecondaryButton
import com.gastosph.app.core.designsystem.component.GastosTextField
import com.gastosph.app.core.designsystem.component.GastosTopBar
import com.gastosph.app.core.designsystem.icon.GastosIcons
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.domain.model.TransactionKind
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FullDateFormatter = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US)

@Composable
fun TransactionEditorScreen(
    onNavigateBack: () -> Unit,
    onCreateWalletClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TransactionEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.savedSuccessfully) {
        if (state.savedSuccessfully) {
            onNavigateBack()
        }
    }

    TransactionEditorContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onCreateWalletClick = onCreateWalletClick,
        onSelectKind = viewModel::selectKind,
        onSelectWallet = viewModel::selectWallet,
        onSelectCategory = viewModel::selectCategory,
        onAmountChange = viewModel::updateAmount,
        onDescriptionChange = viewModel::updateDescription,
        onDateChange = viewModel::selectDate,
        onSaveClick = viewModel::save,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionEditorContent(
    state: TransactionEditorUiState,
    onNavigateBack: () -> Unit,
    onCreateWalletClick: () -> Unit,
    onSelectKind: (TransactionKind) -> Unit,
    onSelectWallet: (Long) -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onAmountChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GastosTheme.spacing
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            GastosTopBar(
                title = if (state.isEditing) "Edit transaction" else "New transaction",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        when {
            state.isLoading -> GastosLoadingState(modifier = Modifier.padding(innerPadding))
            state.wallets.isEmpty() -> GastosEmptyState(
                title = "Create a wallet first",
                description = "Every transaction belongs to a wallet with its own currency. Add a wallet before recording transactions.",
                icon = GastosIcons.Wallet,
                actionLabel = "Go to Wallets",
                onActionClick = onCreateWalletClick,
                modifier = Modifier.padding(innerPadding),
            )
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                // Transaction direction (Expense vs Income)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    TransactionKind.entries.forEach { kind ->
                        FilterChip(
                            selected = state.kind == kind,
                            onClick = { onSelectKind(kind) },
                            label = { Text(kind.displayLabel) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Exact amount field prefixed with selected wallet's ISO currency
                GastosAmountField(
                    value = state.amountInput,
                    onValueChange = onAmountChange,
                    currencyCode = state.selectedWallet?.currency?.code ?: "PHP",
                    label = "Amount",
                    imeAction = ImeAction.Next,
                )

                // Wallet selector
                GastosCard {
                    Text(
                        text = "Wallet",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(spacing.sm))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        state.wallets.forEach { wallet ->
                            FilterChip(
                                selected = state.selectedWalletId == wallet.id,
                                onClick = { onSelectWallet(wallet.id) },
                                label = { Text("${wallet.name} (${wallet.currency.code})") },
                            )
                        }
                    }
                }

                // Category selector (filtered to matching INCOME/EXPENSE type)
                GastosCard {
                    Text(
                        text = "Category (${state.kind.displayLabel})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(spacing.sm))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        FilterChip(
                            selected = state.selectedCategoryId == null,
                            onClick = { onSelectCategory(null) },
                            label = { Text("Uncategorized") },
                        )
                        state.categoriesForKind.forEach { category ->
                            FilterChip(
                                selected = state.selectedCategoryId == category.id,
                                onClick = { onSelectCategory(category.id) },
                                label = { Text(category.name) },
                            )
                        }
                    }
                }

                // Date selector
                GastosCard {
                    Text(
                        text = "Date",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(spacing.sm))
                    GastosSecondaryButton(
                        text = state.selectedDate.format(FullDateFormatter),
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Description
                GastosTextField(
                    value = state.description,
                    onValueChange = onDescriptionChange,
                    label = "Description (optional)",
                    placeholder = "e.g. Lunch, Jeepney fare, Salary",
                    singleLine = false,
                    maxLines = 3,
                )

                if (state.errorMessage != null) {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                GastosPrimaryButton(
                    text = if (state.isEditing) "Save changes" else "Save transaction",
                    onClick = onSaveClick,
                    isLoading = state.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = state.selectedDate
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            onDateChange(picked)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}
