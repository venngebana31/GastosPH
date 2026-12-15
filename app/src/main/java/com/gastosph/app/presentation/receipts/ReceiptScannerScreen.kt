package com.gastosph.app.presentation.receipts

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosAmountField
import com.gastosph.app.core.designsystem.component.GastosCard
import com.gastosph.app.core.designsystem.component.GastosDivider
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
import com.gastosph.app.core.money.MoneyFormatter
import com.gastosph.app.domain.model.ReceiptField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ReceiptDateFormatter = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US)

@Composable
fun ReceiptScannerScreen(
    onNavigateBack: () -> Unit,
    onCreateWalletClick: () -> Unit,
    onSavedTransaction: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReceiptScannerViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.savedTransactionId) {
        val txnId = state.savedTransactionId ?: return@LaunchedEffect
        onSavedTransaction(txnId)
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            GastosTopBar(
                title = when (state.step) {
                    ReceiptScannerStep.CAPTURE -> "Scan Receipt"
                    ReceiptScannerStep.PROCESSING_OCR -> "Reading Receipt"
                    ReceiptScannerStep.REVIEW -> "Review Receipt"
                },
                subtitle = if (state.step == ReceiptScannerStep.REVIEW) {
                    "Verify and edit before saving"
                } else {
                    "Offline on-device OCR"
                },
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        when {
            state.wallets.isEmpty() -> GastosEmptyState(
                title = "Create a wallet first",
                description = "A scanned receipt creates one expense transaction in a wallet. Add a wallet before scanning.",
                icon = GastosIcons.Wallet,
                actionLabel = "Go to Wallets",
                onActionClick = onCreateWalletClick,
                modifier = Modifier.padding(innerPadding),
            )
            state.step == ReceiptScannerStep.CAPTURE -> CameraXReceiptCapture(
                allocateStagingFile = viewModel::allocateStagingFile,
                onImageCaptured = viewModel::onPhotoCaptured,
                onGalleryImageSelected = viewModel::onGalleryImageSelected,
                errorMessage = state.errorMessage,
                modifier = Modifier.padding(innerPadding),
            )
            state.step == ReceiptScannerStep.PROCESSING_OCR -> GastosLoadingState(
                message = "Extracting store, date, items, and total on-device...",
                modifier = Modifier.padding(innerPadding),
            )
            state.step == ReceiptScannerStep.REVIEW -> ReceiptReviewContent(
                state = state,
                onRetakeClick = viewModel::retakePhoto,
                onSelectWallet = viewModel::selectWallet,
                onSelectCategory = viewModel::selectCategory,
                onStoreNameChange = viewModel::updateStoreName,
                onPurchaseDateChange = viewModel::updatePurchaseDate,
                onTotalAmountChange = viewModel::updateTotalAmount,
                onDescriptionChange = viewModel::updateDescription,
                onAddItemClick = viewModel::addItem,
                onUpdateItem = viewModel::updateItem,
                onRemoveItem = viewModel::removeItem,
                onSaveClick = viewModel::saveReceipt,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

/**
 * Stateless editable review UI for OCR-extracted receipt fields (FR-RCP-005..008, FR-RCP-014,
 * NFR-UX-003). Exposed cleanly for direct Compose UI testing.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReceiptReviewContent(
    state: ReceiptScannerUiState,
    onRetakeClick: () -> Unit,
    onSelectWallet: (Long) -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onStoreNameChange: (String) -> Unit,
    onPurchaseDateChange: (LocalDate) -> Unit,
    onTotalAmountChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onAddItemClick: () -> Unit,
    onUpdateItem: (Long, (EditableReceiptItem) -> EditableReceiptItem) -> Unit,
    onRemoveItem: (Long) -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GastosTheme.spacing
    val extended = GastosTheme.colors
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        // Optional receipt thumbnail preview loaded from private staging file
        state.stagingImagePath?.let { path ->
            ReceiptImageThumbnail(filePath = path)
        }

        // Explicit OCR uncertainty banner (FR-RCP-014)
        if (state.ocrWarnings.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(extended.warningContainer)
                    .padding(spacing.md),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Icon(
                            imageVector = GastosIcons.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(GastosTheme.iconSize.sm),
                            tint = extended.warning,
                        )
                        Text(
                            text = "Please verify extracted values",
                            style = MaterialTheme.typography.titleSmall,
                            color = extended.warning,
                        )
                    }
                    state.ocrWarnings.forEach { warning ->
                        Text(
                            text = "• $warning",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Approved receipt metadata (store name, purchase date, total amount)
        GastosCard {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.smd)) {
                Text(
                    text = "Receipt details",
                    style = MaterialTheme.typography.titleMedium,
                )

                GastosTextField(
                    value = state.storeName,
                    onValueChange = onStoreNameChange,
                    label = "Store name",
                    placeholder = "e.g. Local Grocer",
                    supportingText = if (ReceiptField.STORE_NAME in state.uncertainFields) {
                        "Uncertain OCR result — please confirm"
                    } else {
                        null
                    },
                )

                GastosAmountField(
                    value = state.totalAmountInput,
                    onValueChange = onTotalAmountChange,
                    currencyCode = state.activeCurrency.code,
                    label = "Receipt total (expense amount)",
                    supportingText = if (ReceiptField.TOTAL_AMOUNT in state.uncertainFields) {
                        "Uncertain OCR result — please confirm"
                    } else {
                        "Creates 1 expense transaction in the selected wallet"
                    },
                )

                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = if (ReceiptField.PURCHASE_DATE in state.uncertainFields) {
                            "Purchase date (please verify)"
                        } else {
                            "Purchase date"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (ReceiptField.PURCHASE_DATE in state.uncertainFields) {
                            extended.warning
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    GastosSecondaryButton(
                        text = state.purchaseDate.format(ReceiptDateFormatter),
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                GastosTextField(
                    value = state.description,
                    onValueChange = onDescriptionChange,
                    label = "Note / description (optional)",
                    placeholder = "Defaults to store name",
                )
            }
        }

        // Wallet & Expense Category selectors
        GastosCard {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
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
                            selected = state.selectedWalletId == wallet.id,
                            onClick = { onSelectWallet(wallet.id) },
                            label = { Text("${wallet.name} (${wallet.currency.code})") },
                        )
                    }
                }

                GastosDivider()

                Text(
                    text = "Expense category",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    FilterChip(
                        selected = state.selectedCategoryId == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("Uncategorized") },
                    )
                    state.expenseCategories.forEach { cat ->
                        FilterChip(
                            selected = state.selectedCategoryId == cat.id,
                            onClick = { onSelectCategory(cat.id) },
                            label = { Text(cat.name) },
                        )
                    }
                }
            }
        }

        // Editable receipt line items (FR-RCP-006..008, FR-RCP-010, FR-RCP-011)
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            GastosSectionHeader(
                title = "Receipt items (${state.items.size})",
                actionLabel = "Add item",
                onActionClick = onAddItemClick,
            )
            Text(
                text = "Items are descriptive details only and do not add separate wallet expenses.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            state.items.forEachIndexed { index, item ->
                GastosCard {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (item.isUncertain) "Item #${index + 1} (verify)" else "Item #${index + 1}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (item.isUncertain) extended.warning else MaterialTheme.colorScheme.onSurface,
                            )
                            IconButton(onClick = { onRemoveItem(item.uid) }) {
                                Icon(
                                    imageVector = GastosIcons.Delete,
                                    contentDescription = "Remove item ${index + 1}",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }

                        GastosTextField(
                            value = item.itemName,
                            onValueChange = { v -> onUpdateItem(item.uid) { it.copy(itemName = v) } },
                            label = "Item name",
                            placeholder = "e.g. Milk 1L",
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            GastosTextField(
                                value = item.quantityText,
                                onValueChange = { v -> onUpdateItem(item.uid) { it.copy(quantityText = v) } },
                                label = "Qty",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(0.8f),
                            )
                            GastosAmountField(
                                value = item.unitPriceText,
                                onValueChange = { v -> onUpdateItem(item.uid) { it.copy(unitPriceText = v) } },
                                currencyCode = state.activeCurrency.code,
                                label = "Unit price",
                                modifier = Modifier.weight(1.4f),
                            )
                        }
                    }
                }
            }

            state.itemsSumMoney?.let { itemsTotal ->
                Text(
                    text = "Descriptive items sum: ${MoneyFormatter.formatWithCode(itemsTotal)}",
                    style = GastosTheme.textStyles.amountCaption,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (state.errorMessage != null) {
            Text(
                text = state.errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            GastosTextButton(
                text = "Retake",
                onClick = onRetakeClick,
                modifier = Modifier.weight(0.7f),
            )
            GastosPrimaryButton(
                text = "Save expense & receipt",
                onClick = onSaveClick,
                isLoading = state.isSaving,
                modifier = Modifier.weight(1.5f),
            )
        }

        Spacer(modifier = Modifier.height(spacing.lg))
    }

    if (showDatePicker) {
        val initialMillis = state.purchaseDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            onPurchaseDateChange(picked)
                        }
                        showDatePicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) { DatePicker(state = pickerState) }
    }
}

/** Decodes a downsampled local private receipt image off the main thread for preview. */
@Composable
fun ReceiptImageThumbnail(
    filePath: String,
    modifier: Modifier = Modifier,
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = filePath) {
        value = withContext(Dispatchers.IO) {
            val file = File(filePath)
            if (!file.exists()) return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            val sampleSize = (maxDim / 800).coerceAtLeast(1)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(file.absolutePath, decodeOpts)?.asImageBitmap()
        }
    }

    bitmap?.let { img ->
        Image(
            bitmap = img,
            contentDescription = "Captured receipt image",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(MaterialTheme.shapes.large),
        )
    }
}
