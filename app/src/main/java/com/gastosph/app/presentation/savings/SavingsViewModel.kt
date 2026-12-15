package com.gastosph.app.presentation.savings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gastosph.app.core.money.MoneyFormatter
import com.gastosph.app.domain.model.SavingsGoal
import com.gastosph.app.domain.usecase.DomainResult
import com.gastosph.app.domain.usecase.ObserveSavingsGoalsUseCase
import com.gastosph.app.domain.usecase.SaveSavingsGoalUseCase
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

data class SavingsGoalEditorState(
    val editingGoalId: Long? = null,
    val name: String = "",
    val targetInput: String = "",
    val currencyCode: String = "PHP",
    val targetDate: LocalDate? = null,
    val description: String = "",
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
)

data class SavingsUiState(
    val isLoading: Boolean = true,
    val activeGoals: List<SavingsGoal> = emptyList(),
    val archivedGoals: List<SavingsGoal> = emptyList(),
    val showArchived: Boolean = false,
    val editor: SavingsGoalEditorState? = null,
    val feedbackMessage: String? = null,
)

@HiltViewModel
class SavingsViewModel @Inject constructor(
    observeSavingsGoals: ObserveSavingsGoalsUseCase,
    private val saveSavingsGoal: SaveSavingsGoalUseCase,
) : ViewModel() {

    private val localState = MutableStateFlow(LocalState())

    val uiState: StateFlow<SavingsUiState> = combine(
        observeSavingsGoals(includeArchived = true),
        localState,
    ) { allGoals, local ->
        SavingsUiState(
            isLoading = false,
            activeGoals = allGoals.filterNot { it.isArchived },
            archivedGoals = allGoals.filter { it.isArchived },
            showArchived = local.showArchived,
            editor = local.editor,
            feedbackMessage = local.feedbackMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SavingsUiState(),
    )

    fun openCreateDialog() {
        localState.update { it.copy(editor = SavingsGoalEditorState(), feedbackMessage = null) }
    }

    fun openEditDialog(goal: SavingsGoal) {
        localState.update {
            it.copy(
                editor = SavingsGoalEditorState(
                    editingGoalId = goal.id,
                    name = goal.name,
                    targetInput = MoneyFormatter.formatPlainNumber(goal.target),
                    currencyCode = goal.target.currency.code,
                    targetDate = goal.targetDate,
                    description = goal.description.orEmpty(),
                ),
                feedbackMessage = null,
            )
        }
    }

    fun updateEditor(transform: (SavingsGoalEditorState) -> SavingsGoalEditorState) {
        localState.update { state ->
            val current = state.editor ?: return@update state
            state.copy(editor = transform(current).copy(errorMessage = null))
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
                val result = saveSavingsGoal(
                    goalId = form.editingGoalId,
                    name = form.name,
                    description = form.description,
                    targetInput = form.targetInput,
                    currencyCodeRaw = form.currencyCode,
                    targetDate = form.targetDate,
                )
            ) {
                is DomainResult.Success -> localState.update {
                    it.copy(
                        editor = null,
                        feedbackMessage = if (form.editingGoalId == null) "Savings goal created." else "Savings goal updated.",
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

    fun clearFeedback() {
        localState.update { it.copy(feedbackMessage = null) }
    }

    private data class LocalState(
        val showArchived: Boolean = false,
        val editor: SavingsGoalEditorState? = null,
        val feedbackMessage: String? = null,
    )
}
