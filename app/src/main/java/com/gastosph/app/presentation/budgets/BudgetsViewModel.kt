package com.gastosph.app.presentation.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gastosph.app.core.money.MoneyFormatter
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.data.datastore.ProfilePreferencesDataSource
import com.gastosph.app.domain.model.Budget
import com.gastosph.app.domain.model.BudgetProgress
import com.gastosph.app.domain.model.Category
import com.gastosph.app.domain.model.CategoryKind
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.usecase.DeleteBudgetUseCase
import com.gastosph.app.domain.usecase.DomainResult
import com.gastosph.app.domain.usecase.ObserveBudgetsWithProgressUseCase
import com.gastosph.app.domain.usecase.ObserveCategoriesUseCase
import com.gastosph.app.domain.usecase.ObserveWalletsUseCase
import com.gastosph.app.domain.usecase.SaveBudgetUseCase
import com.gastosph.app.domain.usecase.SetBudgetArchivedUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class BudgetEditorState(
    val editingBudgetId: Long? = null,
    val name: String = "",
    val limitInput: String = "",
    val currencyCode: String = "PHP",
    val categoryId: Long? = null,
    val walletId: Long? = null,
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate = LocalDate.now(),
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
)

data class BudgetsUiState(
    val isLoading: Boolean = true,
    val activeBudgets: List<BudgetProgress> = emptyList(),
    val archivedBudgets: List<BudgetProgress> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val showArchived: Boolean = false,
    val editor: BudgetEditorState? = null,
    val pendingDeleteBudget: Budget? = null,
    val feedbackMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BudgetsViewModel @Inject constructor(
    private val observeBudgetsWithProgress: ObserveBudgetsWithProgressUseCase,
    observeCategories: ObserveCategoriesUseCase,
    observeWallets: ObserveWalletsUseCase,
    profilePreferences: ProfilePreferencesDataSource,
    private val saveBudget: SaveBudgetUseCase,
    private val setBudgetArchived: SetBudgetArchivedUseCase,
    private val deleteBudget: DeleteBudgetUseCase,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private val localState = MutableStateFlow(LocalState())

    private val budgetsFlow = profilePreferences.profileFlow.flatMapLatest { prefs ->
        observeBudgetsWithProgress(
            includeArchived = true,
            warningThresholdPercent = prefs.budgetWarningThresholdPercent,
        )
    }

    val uiState: StateFlow<BudgetsUiState> = combine(
        budgetsFlow,
        observeCategories.byKind(CategoryKind.EXPENSE),
        observeWallets(includeArchived = false),
        localState,
    ) { allBudgets, expenseCategories, wallets, local ->
        BudgetsUiState(
            isLoading = false,
            activeBudgets = allBudgets.filterNot { it.budget.isArchived },
            archivedBudgets = allBudgets.filter { it.budget.isArchived },
            expenseCategories = expenseCategories,
            wallets = wallets,
            showArchived = local.showArchived,
            editor = local.editor,
            pendingDeleteBudget = local.pendingDeleteBudget,
            feedbackMessage = local.feedbackMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = BudgetsUiState(),
    )

    fun openCreateDialog() {
        val currentMonth = YearMonth.from(clockProvider.today())
        val defaultCurrency = uiState.value.wallets.firstOrNull()?.currency?.code ?: "PHP"
        localState.update {
            it.copy(
                editor = BudgetEditorState(
                    currencyCode = defaultCurrency,
                    startDate = currentMonth.atDay(1),
                    endDate = currentMonth.atEndOfMonth(),
                ),
                feedbackMessage = null,
            )
        }
    }

    fun openEditDialog(budget: Budget) {
        localState.update {
            it.copy(
                editor = BudgetEditorState(
                    editingBudgetId = budget.id,
                    name = budget.name,
                    limitInput = MoneyFormatter.formatPlainNumber(budget.limit),
                    currencyCode = budget.limit.currency.code,
                    categoryId = budget.categoryId,
                    walletId = budget.walletId,
                    startDate = budget.startDate,
                    endDate = budget.endDate,
                ),
                feedbackMessage = null,
            )
        }
    }

    fun updateEditor(transform: (BudgetEditorState) -> BudgetEditorState) {
        localState.update { state ->
            val current = state.editor ?: return@update state
            val updated = transform(current).copy(errorMessage = null)
            // Keep currency synced to selected wallet whenever wallet-scoped (FR-BUD-007).
            val syncedCurrency = updated.walletId?.let { id ->
                uiState.value.wallets.firstOrNull { it.id == id }?.currency?.code
            } ?: updated.currencyCode
            state.copy(editor = updated.copy(currencyCode = syncedCurrency))
        }
    }

    fun dismissEditor() {
        localState.update { it.copy(editor = null) }
    }

    fun submitEditor() {
        val form = localState.value.editor ?: return
        viewModelScope.launch {
            localState.update { it.copy(editor = form.copy(isSaving = true, errorMessage = null)) }
            when (
                val result = saveBudget(
                    budgetId = form.editingBudgetId,
                    name = form.name,
                    categoryId = form.categoryId,
                    walletId = form.walletId,
                    limitInput = form.limitInput,
                    currencyCodeRaw = form.currencyCode,
                    startDate = form.startDate,
                    endDate = form.endDate,
                )
            ) {
                is DomainResult.Success -> localState.update {
                    it.copy(
                        editor = null,
                        feedbackMessage = if (form.editingBudgetId == null) "Budget created." else "Budget updated.",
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

    fun archiveBudget(budget: Budget, archive: Boolean) {
        viewModelScope.launch {
            setBudgetArchived(budget.id, archive)
            localState.update {
                it.copy(feedbackMessage = if (archive) "Budget archived." else "Budget restored.")
            }
        }
    }

    fun requestDeleteBudget(budget: Budget) {
        localState.update { it.copy(pendingDeleteBudget = budget) }
    }

    fun dismissDeleteDialog() {
        localState.update { it.copy(pendingDeleteBudget = null) }
    }

    fun confirmDeleteBudget() {
        val target = localState.value.pendingDeleteBudget ?: return
        viewModelScope.launch {
            localState.update { it.copy(pendingDeleteBudget = null) }
            deleteBudget(target.id)
            localState.update { it.copy(feedbackMessage = "Budget deleted.") }
        }
    }

    fun clearFeedback() {
        localState.update { it.copy(feedbackMessage = null) }
    }

    private data class LocalState(
        val showArchived: Boolean = false,
        val editor: BudgetEditorState? = null,
        val pendingDeleteBudget: Budget? = null,
        val feedbackMessage: String? = null,
    )
}
