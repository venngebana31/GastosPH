package com.gastosph.app.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosCard
import com.gastosph.app.core.designsystem.component.GastosConfirmDialog
import com.gastosph.app.core.designsystem.component.GastosDestructiveButton
import com.gastosph.app.core.designsystem.component.GastosDivider
import com.gastosph.app.core.designsystem.component.GastosErrorState
import com.gastosph.app.core.designsystem.component.GastosLoadingState
import com.gastosph.app.core.designsystem.component.GastosMoneyText
import com.gastosph.app.core.designsystem.component.GastosPrimaryButton
import com.gastosph.app.core.designsystem.component.GastosTopBar
import com.gastosph.app.core.designsystem.component.MoneyTone
import com.gastosph.app.core.designsystem.icon.GastosIcons
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.money.MoneyFormatter
import com.gastosph.app.core.time.DateTimeStrategy
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.presentation.receipts.ReceiptImageThumbnail
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DetailDateFormatter = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US)

@Composable
fun TransactionDetailScreen(
    onNavigateBack: () -> Unit,
    onEditClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TransactionDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.movedToTrash) {
        if (state.movedToTrash) {
            onNavigateBack()
        }
    }

    val spacing = GastosTheme.spacing

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            GastosTopBar(
                title = "Transaction details",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        when {
            state.isLoading -> GastosLoadingState(modifier = Modifier.padding(innerPadding))
            state.transaction == null -> GastosErrorState(
                title = "Transaction not found",
                message = "This transaction may have been permanently deleted.",
                retryLabel = "Go back",
                onRetry = onNavigateBack,
                modifier = Modifier.padding(innerPadding),
            )
            else -> {
                val txn = state.transaction!!
                val dateLabel = DateTimeStrategy
                    .epochMillisToLocalDate(txn.occurredAtEpochMillis, ZoneId.systemDefault())
                    .format(DetailDateFormatter)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    GastosCard {
                        Text(
                            text = txn.kind.displayLabel.uppercase(Locale.US),
                            style = GastosTheme.textStyles.eyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(spacing.xs))
                        GastosMoneyText(
                            money = txn.amount,
                            tone = if (txn.kind == TransactionKind.INCOME) MoneyTone.INCOME else MoneyTone.EXPENSE,
                            showExplicitSign = true,
                            style = GastosTheme.textStyles.amountHero,
                        )
                        Spacer(modifier = Modifier.height(spacing.md))
                        GastosDivider()
                        Spacer(modifier = Modifier.height(spacing.md))

                        DetailRow(label = "Wallet", value = "${txn.walletName} (${txn.amount.currency.code})")
                        DetailRow(label = "Category", value = txn.categoryName ?: "Uncategorized")
                        DetailRow(label = "Date", value = dateLabel)
                        if (!txn.description.isNullOrBlank()) {
                            DetailRow(label = "Description", value = txn.description)
                        }
                        if (txn.hasReceipt) {
                            DetailRow(label = "Receipt", value = "Attached")
                        }
                    }

                    // Linked receipt details & descriptive line items (FR-RCP-009..012)
                    state.receipt?.let { receipt ->
                        GastosCard {
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                Text(
                                    text = "Receipt",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                state.receiptImageAbsolutePath?.let { path ->
                                    ReceiptImageThumbnail(filePath = path)
                                }
                                receipt.storeName?.let { store ->
                                    DetailRow(label = "Store", value = store)
                                }
                                receipt.purchaseDate?.let { date ->
                                    DetailRow(label = "Purchase date", value = date.format(DetailDateFormatter))
                                }
                                DetailRow(
                                    label = "Receipt total",
                                    value = MoneyFormatter.formatWithCode(receipt.totalAmount),
                                )

                                if (receipt.items.isNotEmpty()) {
                                    GastosDivider()
                                    Text(
                                        text = "Items (${receipt.items.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    receipt.items.forEach { item ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.itemName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                Text(
                                                    text = "${item.quantity.storageText} × ${MoneyFormatter.formatWithCode(item.unitPrice)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            GastosMoneyText(
                                                money = item.lineTotal,
                                                style = GastosTheme.textStyles.amountRow,
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Items are descriptive details only and do not add separate wallet expenses.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        GastosPrimaryButton(
                            text = "Edit",
                            leadingIcon = GastosIcons.Edit,
                            onClick = { onEditClick(txn.id) },
                            modifier = Modifier.weight(1f),
                        )
                        GastosDestructiveButton(
                            text = "Move to Trash",
                            leadingIcon = GastosIcons.Delete,
                            onClick = viewModel::requestMoveToTrash,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    if (state.showTrashConfirm) {
        GastosConfirmDialog(
            title = "Move to trash?",
            message = "This transaction will be excluded from your wallet balance and reports. You can restore it anytime from Trash.",
            confirmLabel = "Move to Trash",
            isDestructive = true,
            onConfirm = viewModel::confirmMoveToTrash,
            onDismiss = viewModel::dismissTrashConfirm,
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = GastosTheme.spacing.xs),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
