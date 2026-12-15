package com.gastosph.app.presentation.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gastosph.app.domain.model.Category
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.model.TransactionFilter
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.model.TransactionSortOrder
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.usecase.ObserveCategoriesUseCase
import com.gastosph.app.domain.usecase.ObserveFilteredTransactionsUseCase
import com.gastosph.app.domain.usecase.ObserveWalletsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class TransactionsUiState(
    val isLoading: Boolean = true,
    val transactions: List<Transaction> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val categories: List<Category> = emptyList(),
    val filter: TransactionFilter = TransactionFilter(),
) {
    val hasActiveFilters: Boolean
        get() = filter.searchQuery.isNotBlank() ||
            filter.kind != null ||
            filter.walletId != null ||
            filter.categoryId != null ||
            filter.sortOrder != TransactionSortOrder.NEWEST_FIRST
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val observeFilteredTransactions: ObserveFilteredTransactionsUseCase,
    observeWallets: ObserveWalletsUseCase,
    observeCategories: ObserveCategoriesUseCase,
) : ViewModel() {

    private val filterFlow = MutableStateFlow(TransactionFilter())

    private val filteredTransactionsFlow = filterFlow.flatMapLatest { filter ->
        observeFilteredTransactions(filter)
    }

    val uiState: StateFlow<TransactionsUiState> = combine(
        filteredTransactionsFlow,
        observeWallets(includeArchived = false),
        observeCategories(includeArchived = false),
        filterFlow,
    ) { transactions, wallets, categories, filter ->
        TransactionsUiState(
            isLoading = false,
            transactions = transactions,
            wallets = wallets,
            categories = categories,
            filter = filter,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TransactionsUiState(),
    )

    fun updateSearchQuery(query: String) {
        filterFlow.update { it.copy(searchQuery = query) }
    }

    fun selectKind(kind: TransactionKind?) {
        filterFlow.update { it.copy(kind = kind) }
    }

    fun selectWallet(walletId: Long?) {
        filterFlow.update { it.copy(walletId = walletId) }
    }

    fun selectCategory(categoryId: Long?) {
        filterFlow.update { it.copy(categoryId = categoryId) }
    }

    fun selectSortOrder(sortOrder: TransactionSortOrder) {
        filterFlow.update { it.copy(sortOrder = sortOrder) }
    }

    fun clearFilters() {
        filterFlow.value = TransactionFilter()
    }
}
