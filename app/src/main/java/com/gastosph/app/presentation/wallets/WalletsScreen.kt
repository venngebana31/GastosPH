package com.gastosph.app.presentation.wallets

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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosAmountField
import com.gastosph.app.core.designsystem.component.GastosBottomSheet
import com.gastosph.app.core.designsystem.component.GastosCard
import com.gastosph.app.core.designsystem.component.GastosConfirmDialog
import com.gastosph.app.core.designsystem.component.GastosDivider
import com.gastosph.app.core.designsystem.component.GastosEmptyState
import com.gastosph.app.core.designsystem.component.GastosFloatingActionButton
import com.gastosph.app.core.designsystem.component.GastosLoadingState
import com.gastosph.app.core.designsystem.component.GastosMoneyText
import com.gastosph.app.core.designsystem.component.GastosPrimaryButton
import com.gastosph.app.core.designsystem.component.GastosSectionHeader
import com.gastosph.app.core.designsystem.component.GastosTextButton
import com.gastosph.app.core.designsystem.component.GastosTextField
import com.gastosph.app.core.designsystem.component.GastosTopBar
import com.gastosph.app.core.designsystem.icon.GastosIcons
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.model.WalletKind

private val CommonCurrencies = listOf("PHP", "USD", "EUR", "JPY", "SGD", "AUD", "GBP", "CAD")

@Composable
fun WalletsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WalletsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    WalletsContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onCreateClick = viewModel::openCreateDialog,
        onEditClick = viewModel::openEditDialog,
        onArchiveToggle = viewModel::archiveWallet,
        onDeleteRequest = viewModel::requestDeleteWallet,
        onToggleShowArchived = viewModel::toggleShowArchived,
        onEditorChange = viewModel::updateEditor,
        onEditorSubmit = viewModel::submitEditor,
        onEditorDismiss = viewModel::dismissEditor,
        onDeleteConfirm = viewModel::confirmDeleteWallet,
        onDeleteDismiss = viewModel::dismissDeleteDialog,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WalletsContent(
    state: WalletsUiState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onCreateClick: () -> Unit,
    onEditClick: (Wallet) -> Unit,
    onArchiveToggle: (Wallet, Boolean) -> Unit,
    onDeleteRequest: (Wallet) -> Unit,
    onToggleShowArchived: () -> Unit,
    onEditorChange: ((WalletEditorState) -> WalletEditorState) -> Unit,
    onEditorSubmit: () -> Unit,
    onEditorDismiss: () -> Unit,
    onDeleteConfirm: () -> Unit,
    onDeleteDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GastosTheme.spacing

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            GastosTopBar(
                title = "Wallets",
                subtitle = "Each wallet tracks its own currency",
                onNavigateBack = onNavigateBack,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            GastosFloatingActionButton(
                icon = GastosIcons.Add,
                contentDescription = "Add wallet",
                onClick = onCreateClick,
            )
        },
    ) { innerPadding ->
        when {
            state.isLoading -> GastosLoadingState(modifier = Modifier.padding(innerPadding))
            state.activeWallets.isEmpty() && state.archivedWallets.isEmpty() -> GastosEmptyState(
                title = "No wallets yet",
                description = "Add your first cash, bank, or e-wallet container to start recording income and expenses.",
                icon = GastosIcons.Wallet,
                actionLabel = "Add wallet",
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
                if (state.activeWallets.isNotEmpty()) {
                    item(key = "active_header") {
                        GastosSectionHeader(title = "Active wallets")
                    }
                    items(state.activeWallets, key = { it.id }) { wallet ->
                        WalletItemCard(
                            wallet = wallet,
                            onEdit = { onEditClick(wallet) },
                            onArchiveToggle = { onArchiveToggle(wallet, true) },
                            onDelete = { onDeleteRequest(wallet) },
                        )
                    }
                }

                if (state.archivedWallets.isNotEmpty()) {
                    item(key = "archived_header") {
                        Spacer(modifier = Modifier.height(spacing.sm))
                        GastosSectionHeader(
                            title = "Archived (${state.archivedWallets.size})",
                            actionLabel = if (state.showArchived) "Hide" else "Show",
                            onActionClick = onToggleShowArchived,
                        )
                    }
                    if (state.showArchived) {
                        items(state.archivedWallets, key = { it.id }) { wallet ->
                            WalletItemCard(
                                wallet = wallet,
                                onEdit = { onEditClick(wallet) },
                                onArchiveToggle = { onArchiveToggle(wallet, false) },
                                onDelete = { onDeleteRequest(wallet) },
                            )
                        }
                    }
                }
            }
        }
    }

    state.editor?.let { form ->
        GastosBottomSheet(
            title = if (form.editingWalletId == null) "New wallet" else "Edit wallet",
            onDismiss = onEditorDismiss,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                GastosTextField(
                    value = form.name,
                    onValueChange = { value -> onEditorChange { it.copy(name = value) } },
                    label = "Wallet name",
                    placeholder = "e.g. Cash, BPI Savings, GCash",
                )

                Text(
                    text = "Wallet type",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    WalletKind.entries.forEach { kind ->
                        FilterChip(
                            selected = form.kind == kind,
                            onClick = { onEditorChange { it.copy(kind = kind) } },
                            label = { Text(kind.displayLabel) },
                        )
                    }
                }

                Text(
                    text = "Currency (ISO 4217)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    CommonCurrencies.forEach { code ->
                        FilterChip(
                            selected = form.currencyCode.equals(code, ignoreCase = true),
                            onClick = { onEditorChange { it.copy(currencyCode = code) } },
                            label = { Text(code) },
                        )
                    }
                }
                GastosTextField(
                    value = form.currencyCode,
                    onValueChange = { value -> onEditorChange { it.copy(currencyCode = value.uppercase().take(3)) } },
                    label = "Currency code",
                    placeholder = "PHP",
                )

                GastosAmountField(
                    value = form.openingBalanceInput,
                    onValueChange = { value -> onEditorChange { it.copy(openingBalanceInput = value) } },
                    currencyCode = form.currencyCode.ifBlank { "PHP" },
                    label = "Opening balance",
                    imeAction = ImeAction.Next,
                )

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
                    text = if (form.editingWalletId == null) "Create wallet" else "Save changes",
                    onClick = onEditorSubmit,
                    isLoading = form.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    state.pendingDeleteWallet?.let { wallet ->
        GastosConfirmDialog(
            title = "Delete wallet?",
            message = "Delete \"${wallet.name}\"? Wallets with existing transactions cannot be deleted — archive them instead to keep your history intact.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = onDeleteConfirm,
            onDismiss = onDeleteDismiss,
        )
    }
}

@Composable
private fun WalletItemCard(
    wallet: Wallet,
    onEdit: () -> Unit,
    onArchiveToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val spacing = GastosTheme.spacing
    GastosCard(onClick = onEdit) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = wallet.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${wallet.kind.displayLabel} • ${wallet.currency.code}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!wallet.description.isNullOrBlank()) {
                    Text(
                        text = wallet.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            GastosMoneyText(
                money = wallet.currentBalance,
                style = GastosTheme.textStyles.amountCard,
            )
        }

        Spacer(modifier = Modifier.height(spacing.smd))
        GastosDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            GastosTextButton(text = "Edit", onClick = onEdit)
            GastosTextButton(
                text = if (wallet.isArchived) "Unarchive" else "Archive",
                onClick = onArchiveToggle,
            )
            GastosTextButton(text = "Delete", onClick = onDelete)
        }
    }
}
