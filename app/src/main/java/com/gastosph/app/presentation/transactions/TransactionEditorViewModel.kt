package com.gastosph.app.presentation.transactions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.gastosph.app.core.money.MoneyFormatter
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.core.time.DateTimeStrategy
import com.gastosph.app.domain.model.Category
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.model.toCategoryKind
import com.gastosph.app.domain.repository.TransactionRepository
import com.gastosph.app.domain.usecase.DomainResult
import com.gastosph.app.domain.usecase.ObserveCategoriesUseCase
import com.gastosph.app.domain.usecase.ObserveWalletsUseCase
import com.gastosph.app.domain.usecase.SaveTransactionUseCase
import com.gastosph.app.presentation.navigation.TransactionEditorRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class TransactionEditorUiState(
    val isLoading: Boolean = true,
    val isEditing: Boolean = false,
    val kind: TransactionKind = TransactionKind.EXPENSE,
    val wallets: List<Wallet> = emptyList(),
    val selectedWalletId: Long? = null,
    val categoriesForKind: List<Category> = emptyList(),
    val selectedCategoryId: Long? = null,
    val amountInput: String = "",
    val description: String = "",
    val selectedDate: LocalDate = LocalDate.now(),
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
    val savedSuccessfully: Boolean = false,
) {
    val selectedWallet: Wallet?
        get() = wallets.firstOrNull { it.id == selectedWalletId }
}

@HiltViewModel
class TransactionEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeWallets: ObserveWalletsUseCase,
    observeCategories: ObserveCategoriesUseCase,
    private val transactionRepository: TransactionRepository,
    private val saveTransaction: SaveTransactionUseCase,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<TransactionEditorRoute>()
    private val editingTransactionId: Long? = route.transactionId

    private val formState = MutableStateFlow(
        FormState(
            isInitialized = editingTransactionId == null,
            selectedDate = clockProvider.today(),
        ),
    )

    val uiState: StateFlow<TransactionEditorUiState> = combine(
        observeWallets(includeArchived = false),
        observeCategories(includeArchived = false),
        formState,
    ) { wallets, categories, form ->
        val effectiveWalletId = form.selectedWalletId ?: wallets.firstOrNull()?.id
        val matchingCategories = categories.filter { it.kind == form.kind.toCategoryKind() }
        val effectiveCategoryId = form.selectedCategoryId
            ?.takeIf { id -> matchingCategories.any { it.id == id } }

        TransactionEditorUiState(
            isLoading = !form.isInitialized,
            isEditing = editingTransactionId != null,
            kind = form.kind,
            wallets = wallets,
            selectedWalletId = effectiveWalletId,
            categoriesForKind = matchingCategories,
            selectedCategoryId = effectiveCategoryId,
            amountInput = form.amountInput,
            description = form.description,
            selectedDate = form.selectedDate,
            errorMessage = form.errorMessage,
            isSaving = form.isSaving,
            savedSuccessfully = form.savedSuccessfully,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TransactionEditorUiState(
            isEditing = editingTransactionId != null,
            selectedDate = clockProvider.today(),
        ),
    )

    init {
        if (editingTransactionId != null) {
            viewModelScope.launch {
                val existing = transactionRepository.getTransactionById(editingTransactionId)
                if (existing != null) {
                    formState.update {
                        it.copy(
                            isInitialized = true,
                            kind = existing.kind,
                            selectedWalletId = existing.walletId,
                            selectedCategoryId = existing.categoryId,
                            amountInput = MoneyFormatter.formatPlainNumber(existing.amount),
                            description = existing.description.orEmpty(),
                            selectedDate = DateTimeStrategy.epochMillisToLocalDate(
                                existing.occurredAtEpochMillis,
                                clockProvider.zoneId,
                            ),
                        )
                    }
                } else {
                    formState.update {
                        it.copy(isInitialized = true, errorMessage = "Transaction not found.")
                    }
                }
            }
        }
    }

    fun selectKind(kind: TransactionKind) {
        formState.update {
            it.copy(kind = kind, selectedCategoryId = null, errorMessage = null)
        }
    }

    fun selectWallet(walletId: Long) {
        formState.update { it.copy(selectedWalletId = walletId, errorMessage = null) }
    }

    fun selectCategory(categoryId: Long?) {
        formState.update { it.copy(selectedCategoryId = categoryId, errorMessage = null) }
    }

    fun updateAmount(value: String) {
        formState.update { it.copy(amountInput = value, errorMessage = null) }
    }

    fun updateDescription(value: String) {
        formState.update { it.copy(description = value, errorMessage = null) }
    }

    fun selectDate(date: LocalDate) {
        formState.update { it.copy(selectedDate = date, errorMessage = null) }
    }

    fun save() {
        val current = uiState.value
        val occurredAt = current.selectedDate
            .atTime(12, 0)
            .atZone(clockProvider.zoneId)
            .toInstant()
            .toEpochMilli()

        viewModelScope.launch {
            formState.update { it.copy(isSaving = true, errorMessage = null) }
            when (
                val result = saveTransaction(
                    transactionId = editingTransactionId,
                    walletId = current.selectedWalletId,
                    categoryId = current.selectedCategoryId,
                    kind = current.kind,
                    amountInput = current.amountInput,
                    description = current.description,
                    occurredAtEpochMillis = occurredAt,
                )
            ) {
                is DomainResult.Success -> formState.update {
                    it.copy(isSaving = false, savedSuccessfully = true)
                }
                is DomainResult.Failure -> formState.update {
                    it.copy(isSaving = false, errorMessage = result.message)
                }
            }
        }
    }

    private data class FormState(
        val isInitialized: Boolean = false,
        val kind: TransactionKind = TransactionKind.EXPENSE,
        val selectedWalletId: Long? = null,
        val selectedCategoryId: Long? = null,
        val amountInput: String = "",
        val description: String = "",
        val selectedDate: LocalDate = LocalDate.now(),
        val errorMessage: String? = null,
        val isSaving: Boolean = false,
        val savedSuccessfully: Boolean = false,
    )
}
