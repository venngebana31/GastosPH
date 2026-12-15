package com.gastosph.app.presentation.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.repository.TransactionRepository
import com.gastosph.app.domain.usecase.DeleteTransactionPermanentlyUseCase
import com.gastosph.app.domain.usecase.RestoreTransactionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TrashUiState(
    val isLoading: Boolean = true,
    val trashedTransactions: List<Transaction> = emptyList(),
    val pendingPermanentDelete: Transaction? = null,
    val feedbackMessage: String? = null,
)

@HiltViewModel
class TrashViewModel @Inject constructor(
    transactionRepository: TransactionRepository,
    private val restoreTransaction: RestoreTransactionUseCase,
    private val deleteTransactionPermanently: DeleteTransactionPermanentlyUseCase,
) : ViewModel() {

    private val localState = MutableStateFlow(LocalState())

    val uiState: StateFlow<TrashUiState> = combine(
        transactionRepository.observeTrashedTransactions(),
        localState,
    ) { trashed, local ->
        TrashUiState(
            isLoading = false,
            trashedTransactions = trashed,
            pendingPermanentDelete = local.pendingPermanentDelete,
            feedbackMessage = local.feedbackMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TrashUiState(),
    )

    fun restore(transaction: Transaction) {
        viewModelScope.launch {
            if (restoreTransaction(transaction.id)) {
                localState.update { it.copy(feedbackMessage = "Transaction restored.") }
            }
        }
    }

    fun requestPermanentDelete(transaction: Transaction) {
        localState.update { it.copy(pendingPermanentDelete = transaction) }
    }

    fun dismissDeleteDialog() {
        localState.update { it.copy(pendingPermanentDelete = null) }
    }

    fun confirmPermanentDelete() {
        val target = localState.value.pendingPermanentDelete ?: return
        viewModelScope.launch {
            localState.update { it.copy(pendingPermanentDelete = null) }
            if (deleteTransactionPermanently(target.id)) {
                localState.update { it.copy(feedbackMessage = "Transaction permanently deleted.") }
            }
        }
    }

    fun clearFeedback() {
        localState.update { it.copy(feedbackMessage = null) }
    }

    private data class LocalState(
        val pendingPermanentDelete: Transaction? = null,
        val feedbackMessage: String? = null,
    )
}
