package com.gastosph.app.presentation.savings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.gastosph.app.domain.model.SavingsContribution
import com.gastosph.app.domain.model.SavingsGoal
import com.gastosph.app.domain.usecase.AddSavingsContributionUseCase
import com.gastosph.app.domain.usecase.DeleteSavingsContributionUseCase
import com.gastosph.app.domain.usecase.DeleteSavingsGoalUseCase
import com.gastosph.app.domain.usecase.DomainResult
import com.gastosph.app.domain.usecase.ObserveSavingsContributionsUseCase
import com.gastosph.app.domain.usecase.ObserveSavingsGoalsUseCase
import com.gastosph.app.domain.usecase.SetSavingsGoalArchivedUseCase
import com.gastosph.app.presentation.navigation.SavingsGoalDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ContributionFormState(
    val amountInput: String = "",
    val note: String = "",
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
)

data class SavingsGoalDetailUiState(
    val isLoading: Boolean = true,
    val goal: SavingsGoal? = null,
    val contributions: List<SavingsContribution> = emptyList(),
    val contributionForm: ContributionFormState? = null,
    val pendingDeleteContribution: SavingsContribution? = null,
    val showDeleteGoalConfirm: Boolean = false,
    val goalDeleted: Boolean = false,
    val feedbackMessage: String? = null,
)

@HiltViewModel
class SavingsGoalDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeSavingsGoals: ObserveSavingsGoalsUseCase,
    observeSavingsContributions: ObserveSavingsContributionsUseCase,
    private val addSavingsContribution: AddSavingsContributionUseCase,
    private val deleteSavingsContribution: DeleteSavingsContributionUseCase,
    private val setSavingsGoalArchived: SetSavingsGoalArchivedUseCase,
    private val deleteSavingsGoal: DeleteSavingsGoalUseCase,
) : ViewModel() {

    private val goalId: Long = savedStateHandle.toRoute<SavingsGoalDetailRoute>().goalId
    private val localState = MutableStateFlow(LocalState())

    val uiState: StateFlow<SavingsGoalDetailUiState> = combine(
        observeSavingsGoals.byId(goalId),
        observeSavingsContributions(goalId),
        localState,
    ) { goal, contributions, local ->
        SavingsGoalDetailUiState(
            isLoading = false,
            goal = goal,
            contributions = contributions,
            contributionForm = local.contributionForm,
            pendingDeleteContribution = local.pendingDeleteContribution,
            showDeleteGoalConfirm = local.showDeleteGoalConfirm,
            goalDeleted = local.goalDeleted,
            feedbackMessage = local.feedbackMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SavingsGoalDetailUiState(),
    )

    fun openAddContribution() {
        localState.update { it.copy(contributionForm = ContributionFormState(), feedbackMessage = null) }
    }

    fun updateContributionForm(transform: (ContributionFormState) -> ContributionFormState) {
        localState.update { state ->
            val current = state.contributionForm ?: return@update state
            state.copy(contributionForm = transform(current).copy(errorMessage = null))
        }
    }

    fun dismissContributionForm() {
        localState.update { it.copy(contributionForm = null) }
    }

    fun submitContribution() {
        val form = localState.value.contributionForm ?: return
        viewModelScope.launch {
            localState.update { it.copy(contributionForm = form.copy(isSaving = true, errorMessage = null)) }
            when (
                val result = addSavingsContribution(
                    goalId = goalId,
                    amountInput = form.amountInput,
                    note = form.note,
                )
            ) {
                is DomainResult.Success -> localState.update {
                    it.copy(
                        contributionForm = null,
                        feedbackMessage = "Contribution added.",
                    )
                }
                is DomainResult.Failure -> localState.update {
                    it.copy(contributionForm = form.copy(isSaving = false, errorMessage = result.message))
                }
            }
        }
    }

    fun requestDeleteContribution(contribution: SavingsContribution) {
        localState.update { it.copy(pendingDeleteContribution = contribution) }
    }

    fun dismissDeleteContribution() {
        localState.update { it.copy(pendingDeleteContribution = null) }
    }

    fun confirmDeleteContribution() {
        val target = localState.value.pendingDeleteContribution ?: return
        viewModelScope.launch {
            localState.update { it.copy(pendingDeleteContribution = null) }
            deleteSavingsContribution(target.id)
            localState.update { it.copy(feedbackMessage = "Contribution removed.") }
        }
    }

    fun toggleArchiveGoal() {
        val goal = uiState.value.goal ?: return
        viewModelScope.launch {
            val next = !goal.isArchived
            setSavingsGoalArchived(goal.id, next)
            localState.update {
                it.copy(feedbackMessage = if (next) "Goal archived." else "Goal restored.")
            }
        }
    }

    fun requestDeleteGoal() {
        localState.update { it.copy(showDeleteGoalConfirm = true) }
    }

    fun dismissDeleteGoal() {
        localState.update { it.copy(showDeleteGoalConfirm = false) }
    }

    fun confirmDeleteGoal() {
        viewModelScope.launch {
            localState.update { it.copy(showDeleteGoalConfirm = false) }
            deleteSavingsGoal(goalId)
            localState.update { it.copy(goalDeleted = true) }
        }
    }

    fun clearFeedback() {
        localState.update { it.copy(feedbackMessage = null) }
    }

    private data class LocalState(
        val contributionForm: ContributionFormState? = null,
        val pendingDeleteContribution: SavingsContribution? = null,
        val showDeleteGoalConfirm: Boolean = false,
        val goalDeleted: Boolean = false,
        val feedbackMessage: String? = null,
    )
}
