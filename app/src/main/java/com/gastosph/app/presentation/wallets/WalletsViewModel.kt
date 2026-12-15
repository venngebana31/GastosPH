package com.gastosph.app.presentation.wallets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gastosph.app.core.money.MoneyFormatter
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.model.WalletKind
import com.gastosph.app.domain.usecase.DeleteWalletUseCase
import com.gastosph.app.domain.usecase.DomainResult
import com.gastosph.app.domain.usecase.ObserveWalletsUseCase
import com.gastosph.app.domain.usecase.SaveWalletUseCase
import com.gastosph.app.domain.usecase.SetWalletArchivedUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WalletEditorState(
    val editingWalletId: Long? = null,
    val name: String = "",
    val kind: WalletKind = WalletKind.CASH,
    val currencyCode: String = "PHP",
    val openingBalanceInput: String = "0",
    val description: String = "",
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
)

data class WalletsUiState(
    val isLoading: Boolean = true,
    val activeWallets: List<Wallet> = emptyList(),
    val archivedWallets: List<Wallet> = emptyList(),
    val showArchived: Boolean = false,
    val editor: WalletEditorState? = null,
    val pendingDeleteWallet: Wallet? = null,
    val feedbackMessage: String? = null,
)

@HiltViewModel
class WalletsViewModel @Inject constructor(
    observeWallets: ObserveWalletsUseCase,
    private val saveWallet: SaveWalletUseCase,
    private val setWalletArchived: SetWalletArchivedUseCase,
    private val deleteWallet: DeleteWalletUseCase,
) : ViewModel() {

    private val localState = MutableStateFlow(LocalState())

    val uiState: StateFlow<WalletsUiState> = combine(
        observeWallets(includeArchived = true),
        localState,
    ) { allWallets, local ->
        WalletsUiState(
            isLoading = false,
            activeWallets = allWallets.filterNot { it.isArchived },
            archivedWallets = allWallets.filter { it.isArchived },
            showArchived = local.showArchived,
            editor = local.editor,
            pendingDeleteWallet = local.pendingDeleteWallet,
            feedbackMessage = local.feedbackMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = WalletsUiState(),
    )

    fun openCreateDialog() {
        localState.update { it.copy(editor = WalletEditorState(), feedbackMessage = null) }
    }

    fun openEditDialog(wallet: Wallet) {
        localState.update {
            it.copy(
                editor = WalletEditorState(
                    editingWalletId = wallet.id,
                    name = wallet.name,
                    kind = wallet.kind,
                    currencyCode = wallet.currency.code,
                    openingBalanceInput = MoneyFormatter.formatPlainNumber(wallet.openingBalance),
                    description = wallet.description.orEmpty(),
                ),
                feedbackMessage = null,
            )
        }
    }

    fun dismissEditor() {
        localState.update { it.copy(editor = null) }
    }

    fun updateEditor(transform: (WalletEditorState) -> WalletEditorState) {
        localState.update { state ->
            val current = state.editor ?: return@update state
            state.copy(editor = transform(current).copy(errorMessage = null))
        }
    }

    fun submitEditor() {
        val form = localState.value.editor ?: return
        viewModelScope.launch {
            localState.update { it.copy(editor = form.copy(isSaving = true, errorMessage = null)) }
            when (
                val result = saveWallet(
                    walletId = form.editingWalletId,
                    name = form.name,
                    kind = form.kind,
                    currencyCodeRaw = form.currencyCode,
                    openingBalanceInput = form.openingBalanceInput,
                    description = form.description,
                )
            ) {
                is DomainResult.Success -> localState.update {
                    it.copy(
                        editor = null,
                        feedbackMessage = if (form.editingWalletId == null) "Wallet created." else "Wallet updated.",
                    )
                }
                is DomainResult.Failure -> localState.update {
                    it.copy(editor = form.copy(isSaving = false, errorMessage = result.message))
                }
            }
        }
    }

    fun toggleShowArchived() {
        localState.update { it.copy(showArchived = !it.showArchived) }
    }

    fun archiveWallet(wallet: Wallet, archive: Boolean) {
        viewModelScope.launch {
            setWalletArchived(wallet.id, archive)
            localState.update {
                it.copy(feedbackMessage = if (archive) "Wallet archived." else "Wallet restored.")
            }
        }
    }

    fun requestDeleteWallet(wallet: Wallet) {
        localState.update { it.copy(pendingDeleteWallet = wallet) }
    }

    fun dismissDeleteDialog() {
        localState.update { it.copy(pendingDeleteWallet = null) }
    }

    fun confirmDeleteWallet() {
        val target = localState.value.pendingDeleteWallet ?: return
        viewModelScope.launch {
            localState.update { it.copy(pendingDeleteWallet = null) }
            when (val result = deleteWallet(target.id)) {
                is DomainResult.Success -> localState.update {
                    it.copy(feedbackMessage = "Wallet deleted.")
                }
                is DomainResult.Failure -> localState.update {
                    it.copy(feedbackMessage = result.message)
                }
            }
        }
    }

    fun clearFeedback() {
        localState.update { it.copy(feedbackMessage = null) }
    }

    private data class LocalState(
        val showArchived: Boolean = false,
        val editor: WalletEditorState? = null,
        val pendingDeleteWallet: Wallet? = null,
        val feedbackMessage: String? = null,
    )
}
