package com.gastosph.app.presentation.trash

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosCard
import com.gastosph.app.core.designsystem.component.GastosConfirmDialog
import com.gastosph.app.core.designsystem.component.GastosDivider
import com.gastosph.app.core.designsystem.component.GastosEmptyState
import com.gastosph.app.core.designsystem.component.GastosLoadingState
import com.gastosph.app.core.designsystem.component.GastosTextButton
import com.gastosph.app.core.designsystem.component.GastosTopBar
import com.gastosph.app.core.designsystem.component.GastosTransactionRow
import com.gastosph.app.core.designsystem.icon.GastosIcons
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.time.DateTimeStrategy
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.model.TransactionKind
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ShortDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

@Composable
fun TrashScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TrashViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    TrashContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onRestore = viewModel::restore,
        onDeleteRequest = viewModel::requestPermanentDelete,
        onDeleteConfirm = viewModel::confirmPermanentDelete,
        onDeleteDismiss = viewModel::dismissDeleteDialog,
        modifier = modifier,
    )
}

@Composable
fun TrashContent(
    state: TrashUiState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onRestore: (Transaction) -> Unit,
    onDeleteRequest: (Transaction) -> Unit,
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
                title = "Trash",
                subtitle = "Items stay here until restored or deleted permanently",
                onNavigateBack = onNavigateBack,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        when {
            state.isLoading -> GastosLoadingState(modifier = Modifier.padding(innerPadding))
            state.trashedTransactions.isEmpty() -> GastosEmptyState(
                title = "Trash is empty",
                description = "Deleted transactions appear here so you can restore them anytime. They are excluded from balances and reports while in trash.",
                icon = GastosIcons.Delete,
                modifier = Modifier.padding(innerPadding),
            )
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.smd),
            ) {
                items(state.trashedTransactions, key = { it.id }) { txn ->
                    val dateLabel = DateTimeStrategy
                        .epochMillisToLocalDate(txn.occurredAtEpochMillis, ZoneId.systemDefault())
                        .format(ShortDateFormatter)
                    GastosCard {
                        GastosTransactionRow(
                            title = txn.description ?: txn.categoryName ?: txn.kind.displayLabel,
                            subtitle = "${txn.walletName} • $dateLabel",
                            amount = txn.amount,
                            isIncome = txn.kind == TransactionKind.INCOME,
                            hasReceipt = txn.hasReceipt,
                        )
                        GastosDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            GastosTextButton(
                                text = "Restore",
                                onClick = { onRestore(txn) },
                            )
                            GastosTextButton(
                                text = "Delete permanently",
                                onClick = { onDeleteRequest(txn) },
                            )
                        }
                    }
                }
            }
        }
    }

    state.pendingPermanentDelete?.let { txn ->
        GastosConfirmDialog(
            title = "Delete permanently?",
            message = "Permanently delete \"${txn.description ?: txn.categoryName ?: "this transaction"}\"? This cannot be undone and also removes any attached receipt metadata.",
            confirmLabel = "Delete permanently",
            isDestructive = true,
            onConfirm = onDeleteConfirm,
            onDismiss = onDeleteDismiss,
        )
    }
}
