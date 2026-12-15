package com.gastosph.app.presentation.transactions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.gastosph.app.core.files.ReceiptImageStorage
import com.gastosph.app.domain.model.Receipt
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.repository.TransactionRepository
import com.gastosph.app.domain.usecase.MoveTransactionToTrashUseCase
import com.gastosph.app.domain.usecase.ObserveReceiptForTransactionUseCase
import com.gastosph.app.presentation.navigation.TransactionDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TransactionDetailUiState(
    val isLoading: Boolean = true,
    val transaction: Transaction? = null,
    val receipt: Receipt? = null,
    val receiptImageAbsolutePath: String? = null,
    val showTrashConfirm: Boolean = false,
    val movedToTrash: Boolean = false,
)

@HiltViewModel
class TransactionDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    transactionRepository: TransactionRepository,
    observeReceiptForTransaction: ObserveReceiptForTransactionUseCase,
    private val receiptImageStorage: ReceiptImageStorage,
    private val moveTransactionToTrash: MoveTransactionToTrashUseCase,
) : ViewModel() {

    private val transactionId: Long = savedStateHandle.toRoute<TransactionDetailRoute>().transactionId
    private val localState = MutableStateFlow(LocalState())

    val uiState: StateFlow<TransactionDetailUiState> = combine(
        transactionRepository.observeTransactionById(transactionId),
        observeReceiptForTransaction(transactionId),
        localState,
    ) { transaction, receipt, local ->
        val resolvedPath = receipt?.imageRelativePath?.let { rel ->
            receiptImageStorage.resolvePermanentFile(rel)?.takeIf { it.exists() }?.absolutePath
        }
        TransactionDetailUiState(
            isLoading = false,
            transaction = transaction,
            receipt = receipt,
            receiptImageAbsolutePath = resolvedPath,
            showTrashConfirm = local.showTrashConfirm,
            movedToTrash = local.movedToTrash,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TransactionDetailUiState(),
    )

    fun requestMoveToTrash() {
        localState.update { it.copy(showTrashConfirm = true) }
    }

    fun dismissTrashConfirm() {
        localState.update { it.copy(showTrashConfirm = false) }
    }

    fun confirmMoveToTrash() {
        viewModelScope.launch {
            localState.update { it.copy(showTrashConfirm = false) }
            if (moveTransactionToTrash(transactionId)) {
                localState.update { it.copy(movedToTrash = true) }
            }
        }
    }

    private data class LocalState(
        val showTrashConfirm: Boolean = false,
        val movedToTrash: Boolean = false,
    )
}
