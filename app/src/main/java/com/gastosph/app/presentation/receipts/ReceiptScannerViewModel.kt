package com.gastosph.app.presentation.receipts

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gastosph.app.core.files.ReceiptImageStorage
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.core.money.MoneyParseResult
import com.gastosph.app.core.money.MoneyParser
import com.gastosph.app.core.ocr.ReceiptTextRecognizer
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.model.Category
import com.gastosph.app.domain.model.CategoryKind
import com.gastosph.app.domain.model.ReceiptField
import com.gastosph.app.domain.model.ReceiptQuantity
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.usecase.DomainResult
import com.gastosph.app.domain.usecase.ObserveCategoriesUseCase
import com.gastosph.app.domain.usecase.ObserveWalletsUseCase
import com.gastosph.app.domain.usecase.ReceiptSemanticParser
import com.gastosph.app.domain.usecase.ReviewedReceiptItemInput
import com.gastosph.app.domain.usecase.SaveReviewedReceiptUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

enum class ReceiptScannerStep {
    CAPTURE,
    PROCESSING_OCR,
    REVIEW,
}

data class EditableReceiptItem(
    val uid: Long,
    val itemName: String = "",
    val quantityText: String = "1",
    val unitPriceText: String = "",
    val isUncertain: Boolean = false,
)

data class ReceiptScannerUiState(
    val step: ReceiptScannerStep = ReceiptScannerStep.CAPTURE,
    val wallets: List<Wallet> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val selectedWalletId: Long? = null,
    val selectedCategoryId: Long? = null,
    val stagingImagePath: String? = null,
    val storeName: String = "",
    val purchaseDate: LocalDate = LocalDate.now(),
    val totalAmountInput: String = "",
    val description: String = "",
    val items: List<EditableReceiptItem> = emptyList(),
    val uncertainFields: Set<ReceiptField> = emptySet(),
    val ocrWarnings: List<String> = emptyList(),
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
    val savedTransactionId: Long? = null,
) {
    val selectedWallet: Wallet?
        get() = wallets.firstOrNull { it.id == selectedWalletId }

    val activeCurrency: CurrencyCode
        get() = selectedWallet?.currency ?: CurrencyCode.PHP

    /** Exact descriptive sum of valid reviewed line items (validation aid only, §24.4). */
    val itemsSumMoney: Money?
        get() {
            if (items.isEmpty()) return null
            val currency = activeCurrency
            var sum = 0L
            for (item in items) {
                val qty = ReceiptQuantity.parseOrNull(item.quantityText) ?: return null
                val price = (MoneyParser.parse(item.unitPriceText, currency, requirePositive = true)
                    as? MoneyParseResult.Success)?.money ?: return null
                val line = runCatching { qty.computeLineTotal(price) }.getOrNull() ?: return null
                sum = runCatching { Math.addExact(sum, line.amountMinor) }.getOrNull() ?: return null
            }
            return Money(sum, currency)
        }
}

@HiltViewModel
class ReceiptScannerViewModel @Inject constructor(
    observeWallets: ObserveWalletsUseCase,
    observeCategories: ObserveCategoriesUseCase,
    private val receiptImageStorage: ReceiptImageStorage,
    private val textRecognizer: ReceiptTextRecognizer,
    private val semanticParser: ReceiptSemanticParser,
    private val saveReviewedReceipt: SaveReviewedReceiptUseCase,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private val nextItemUid = AtomicLong(1L)
    private var activeStagingFile: File? = null
    private var promotedSuccessfully: Boolean = false

    private val localState = MutableStateFlow(
        LocalState(purchaseDate = clockProvider.today()),
    )

    val uiState: StateFlow<ReceiptScannerUiState> = combine(
        observeWallets(includeArchived = false),
        observeCategories.byKind(CategoryKind.EXPENSE),
        localState,
    ) { wallets, categories, local ->
        val walletId = local.selectedWalletId ?: wallets.firstOrNull()?.id
        ReceiptScannerUiState(
            step = local.step,
            wallets = wallets,
            expenseCategories = categories,
            selectedWalletId = walletId,
            selectedCategoryId = local.selectedCategoryId,
            stagingImagePath = local.stagingImagePath,
            storeName = local.storeName,
            purchaseDate = local.purchaseDate,
            totalAmountInput = local.totalAmountInput,
            description = local.description,
            items = local.items,
            uncertainFields = local.uncertainFields,
            ocrWarnings = local.ocrWarnings,
            errorMessage = local.errorMessage,
            isSaving = local.isSaving,
            savedTransactionId = local.savedTransactionId,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ReceiptScannerUiState(purchaseDate = clockProvider.today()),
    )

    suspend fun allocateStagingFile(): File = receiptImageStorage.createStagingFile()

    fun onPhotoCaptured(stagingFile: File) {
        replaceStagingFile(stagingFile)
        runOcrOnStagingFile(stagingFile)
    }

    fun onGalleryImageSelected(uri: Uri) {
        viewModelScope.launch {
            localState.update { it.copy(step = ReceiptScannerStep.PROCESSING_OCR, errorMessage = null) }
            try {
                val staging = receiptImageStorage.copyUriToStagingFile(uri)
                replaceStagingFile(staging)
                runOcrOnStagingFile(staging)
            } catch (t: Throwable) {
                localState.update {
                    it.copy(
                        step = ReceiptScannerStep.CAPTURE,
                        errorMessage = "Could not load selected image: ${t.message ?: "unknown error"}",
                    )
                }
            }
        }
    }

    fun retakePhoto() {
        clearStagingFile()
        localState.update {
            LocalState(
                step = ReceiptScannerStep.CAPTURE,
                selectedWalletId = it.selectedWalletId,
                selectedCategoryId = it.selectedCategoryId,
                purchaseDate = clockProvider.today(),
            )
        }
    }

    fun selectWallet(walletId: Long) {
        localState.update { it.copy(selectedWalletId = walletId, errorMessage = null) }
    }

    fun selectCategory(categoryId: Long?) {
        localState.update { it.copy(selectedCategoryId = categoryId, errorMessage = null) }
    }

    fun updateStoreName(value: String) {
        localState.update {
            it.copy(
                storeName = value,
                uncertainFields = it.uncertainFields - ReceiptField.STORE_NAME,
                errorMessage = null,
            )
        }
    }

    fun updatePurchaseDate(date: LocalDate) {
        localState.update {
            it.copy(
                purchaseDate = date,
                uncertainFields = it.uncertainFields - ReceiptField.PURCHASE_DATE,
                errorMessage = null,
            )
        }
    }

    fun updateTotalAmount(value: String) {
        localState.update {
            it.copy(
                totalAmountInput = value,
                uncertainFields = it.uncertainFields - ReceiptField.TOTAL_AMOUNT,
                errorMessage = null,
            )
        }
    }

    fun updateDescription(value: String) {
        localState.update { it.copy(description = value, errorMessage = null) }
    }

    fun addItem() {
        localState.update {
            it.copy(
                items = it.items + EditableReceiptItem(uid = nextItemUid.getAndIncrement()),
                errorMessage = null,
            )
        }
    }

    fun updateItem(uid: Long, transform: (EditableReceiptItem) -> EditableReceiptItem) {
        localState.update { state ->
            state.copy(
                items = state.items.map { item ->
                    if (item.uid == uid) transform(item).copy(isUncertain = false) else item
                },
                errorMessage = null,
            )
        }
    }

    fun removeItem(uid: Long) {
        localState.update { state ->
            state.copy(items = state.items.filterNot { it.uid == uid }, errorMessage = null)
        }
    }

    fun saveReceipt() {
        val current = uiState.value
        viewModelScope.launch {
            localState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                val result = saveReviewedReceipt(
                    walletId = current.selectedWalletId,
                    categoryId = current.selectedCategoryId,
                    storeName = current.storeName,
                    purchaseDate = current.purchaseDate,
                    totalAmountInput = current.totalAmountInput,
                    description = current.description,
                    items = current.items.map { item ->
                        ReviewedReceiptItemInput(
                            itemName = item.itemName,
                            quantityText = item.quantityText,
                            unitPriceText = item.unitPriceText,
                        )
                    },
                    stagingImageFile = activeStagingFile,
                )
                when (result) {
                    is DomainResult.Success -> {
                        promotedSuccessfully = true
                        activeStagingFile = null
                        localState.update {
                            it.copy(isSaving = false, savedTransactionId = result.value)
                        }
                    }
                    is DomainResult.Failure -> localState.update {
                        it.copy(isSaving = false, errorMessage = result.message)
                    }
                }
            } catch (t: Throwable) {
                localState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Could not save receipt: ${t.message ?: "unexpected error"}",
                    )
                }
            }
        }
    }

    private fun runOcrOnStagingFile(file: File) {
        viewModelScope.launch {
            localState.update {
                it.copy(
                    step = ReceiptScannerStep.PROCESSING_OCR,
                    stagingImagePath = file.absolutePath,
                    errorMessage = null,
                )
            }
            val currency = uiState.value.activeCurrency
            try {
                val ocrResult = textRecognizer.recognizeFromFile(file)
                val parsed = semanticParser.parse(ocrResult.lines, currency)
                val editableItems = parsed.items.map { draft ->
                    EditableReceiptItem(
                        uid = nextItemUid.getAndIncrement(),
                        itemName = draft.itemName,
                        quantityText = draft.quantityText,
                        unitPriceText = draft.unitPriceText,
                        isUncertain = draft.isUncertain,
                    )
                }
                localState.update {
                    it.copy(
                        step = ReceiptScannerStep.REVIEW,
                        storeName = parsed.storeName,
                        purchaseDate = parsed.purchaseDate ?: clockProvider.today(),
                        totalAmountInput = parsed.totalAmountText,
                        items = editableItems,
                        uncertainFields = parsed.uncertainFields,
                        ocrWarnings = parsed.warnings,
                    )
                }
            } catch (_: Throwable) {
                // Graceful recovery (NFR-REL-001, FR-RCP-014): still open editable review with image attached.
                localState.update {
                    it.copy(
                        step = ReceiptScannerStep.REVIEW,
                        uncertainFields = setOf(
                            ReceiptField.STORE_NAME,
                            ReceiptField.PURCHASE_DATE,
                            ReceiptField.TOTAL_AMOUNT,
                        ),
                        ocrWarnings = listOf(
                            "On-device text recognition could not read this image. Please enter the receipt details manually.",
                        ),
                    )
                }
            }
        }
    }

    private fun replaceStagingFile(newFile: File) {
        val previous = activeStagingFile
        activeStagingFile = newFile
        if (previous != null && previous != newFile) {
            viewModelScope.launch { receiptImageStorage.deleteStagingFile(previous) }
        }
    }

    private fun clearStagingFile() {
        val current = activeStagingFile
        activeStagingFile = null
        if (current != null) {
            viewModelScope.launch { receiptImageStorage.deleteStagingFile(current) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (!promotedSuccessfully) {
            activeStagingFile?.takeIf { it.exists() }?.delete()
        }
    }

    private data class LocalState(
        val step: ReceiptScannerStep = ReceiptScannerStep.CAPTURE,
        val selectedWalletId: Long? = null,
        val selectedCategoryId: Long? = null,
        val stagingImagePath: String? = null,
        val storeName: String = "",
        val purchaseDate: LocalDate = LocalDate.now(),
        val totalAmountInput: String = "",
        val description: String = "",
        val items: List<EditableReceiptItem> = emptyList(),
        val uncertainFields: Set<ReceiptField> = emptySet(),
        val ocrWarnings: List<String> = emptyList(),
        val errorMessage: String? = null,
        val isSaving: Boolean = false,
        val savedTransactionId: Long? = null,
    )
}
