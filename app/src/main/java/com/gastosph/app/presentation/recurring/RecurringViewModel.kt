package com.gastosph.app.presentation.recurring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gastosph.app.core.money.MoneyFormatter
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.model.Category
import com.gastosph.app.domain.model.RecurrenceFrequency
import com.gastosph.app.domain.model.RecurringOccurrence
import com.gastosph.app.domain.model.RecurringSchedule
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.model.toCategoryKind
import com.gastosph.app.domain.usecase.ConfirmRecurringOccurrenceUseCase
import com.gastosph.app.domain.usecase.DomainResult
import com.gastosph.app.domain.usecase.GenerateDueRecurringOccurrencesUseCase
import com.gastosph.app.domain.usecase.ObserveActionableOccurrencesUseCase
import com.gastosph.app.domain.usecase.ObserveCategoriesUseCase
import com.gastosph.app.domain.usecase.ObserveRecurringSchedulesUseCase
import com.gastosph.app.domain.usecase.ObserveWalletsUseCase
import com.gastosph.app.domain.usecase.PostponeRecurringOccurrenceUseCase
import com.gastosph.app.domain.usecase.SaveRecurringScheduleUseCase
import com.gastosph.app.domain.usecase.SkipRecurringOccurrenceUseCase
import com.gastosph.app.domain.usecase.ToggleRecurringScheduleUseCase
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

data class RecurringEditorState(
    val editingScheduleId: Long? = null,
    val name: String = "",
    val kind: TransactionKind = TransactionKind.EXPENSE,
    val walletId: Long? = null,
    val categoryId: Long? = null,
    val amountInput: String = "",
    val frequency: RecurrenceFrequency = RecurrenceFrequency.MONTHLY,
    val intervalInput: String = "1",
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate? = null,
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
)

data class RecurringUiState(
    val isLoading: Boolean = true,
    val pendingOccurrences: List<RecurringOccurrence> = emptyList(),
    val schedules: List<RecurringSchedule> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val categories: List<Category> = emptyList(),
    val editor: RecurringEditorState? = null,
    val feedbackMessage: String? = null,
) {
    fun categoriesForEditor(): List<Category> {
        val kind = editor?.kind?.toCategoryKind() ?: return emptyList()
        return categories.filter { it.kind == kind }
    }

    fun selectedEditorWallet(): Wallet? =
        wallets.firstOrNull { it.id == editor?.walletId } ?: wallets.firstOrNull()
}

@HiltViewModel
class RecurringViewModel @Inject constructor(
    observeSchedules: ObserveRecurringSchedulesUseCase,
    observeActionableOccurrences: ObserveActionableOccurrencesUseCase,
    observeWallets: ObserveWalletsUseCase,
    observeCategories: ObserveCategoriesUseCase,
    private val generateDueOccurrences: GenerateDueRecurringOccurrencesUseCase,
    private val saveRecurringSchedule: SaveRecurringScheduleUseCase,
    private val toggleRecurringSchedule: ToggleRecurringScheduleUseCase,
    private val confirmOccurrence: ConfirmRecurringOccurrenceUseCase,
    private val skipOccurrence: SkipRecurringOccurrenceUseCase,
    private val postponeOccurrence: PostponeRecurringOccurrenceUseCase,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private val localState = MutableStateFlow(LocalState())

    val uiState: StateFlow<RecurringUiState> = combine(
        observeActionableOccurrences(),
        observeSchedules(),
        observeWallets(includeArchived = false),
        observeCategories(includeArchived = false),
        localState,
    ) { occurrences, schedules, wallets, categories, local ->
        RecurringUiState(
            isLoading = false,
            pendingOccurrences = occurrences,
            schedules = schedules,
            wallets = wallets,
            categories = categories,
            editor = local.editor,
            feedbackMessage = local.feedbackMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = RecurringUiState(),
    )

    init {
        refreshDueOccurrences()
    }

    fun refreshDueOccurrences() {
        viewModelScope.launch {
            runCatching { generateDueOccurrences() }
        }
    }

    fun openCreateDialog() {
        val defaultWalletId = uiState.value.wallets.firstOrNull()?.id
        localState.update {
            it.copy(
                editor = RecurringEditorState(
                    walletId = defaultWalletId,
                    startDate = clockProvider.today(),
                ),
                feedbackMessage = null,
            )
        }
    }

    fun openEditDialog(schedule: RecurringSchedule) {
        localState.update {
            it.copy(
                editor = RecurringEditorState(
                    editingScheduleId = schedule.id,
                    name = schedule.name,
                    kind = schedule.kind,
                    walletId = schedule.walletId,
                    categoryId = schedule.categoryId,
                    amountInput = MoneyFormatter.formatPlainNumber(schedule.amount),
                    frequency = schedule.rule.frequency,
                    intervalInput = schedule.rule.interval.toString(),
                    startDate = schedule.startDate,
                    endDate = schedule.endDate,
                ),
                feedbackMessage = null,
            )
        }
    }

    fun updateEditor(transform: (RecurringEditorState) -> RecurringEditorState) {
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
        val interval = form.intervalInput.trim().toIntOrNull()
        if (interval == null || interval < 1) {
            localState.update {
                it.copy(editor = form.copy(errorMessage = "Enter a valid positive repeat interval (e.g. 1)."))
            }
            return
        }

        val resolvedWalletId = form.walletId ?: uiState.value.wallets.firstOrNull()?.id
        viewModelScope.launch {
            localState.update { it.copy(editor = form.copy(isSaving = true, errorMessage = null)) }
            when (
                val result = saveRecurringSchedule(
                    scheduleId = form.editingScheduleId,
                    name = form.name,
                    kind = form.kind,
                    walletId = resolvedWalletId,
                    categoryId = form.categoryId,
                    amountInput = form.amountInput,
                    frequency = form.frequency,
                    interval = interval,
                    startDate = form.startDate,
                    endDate = form.endDate,
                )
            ) {
                is DomainResult.Success -> {
                    runCatching { generateDueOccurrences() }
                    localState.update {
                        it.copy(
                            editor = null,
                            feedbackMessage = if (form.editingScheduleId == null) {
                                "Recurring schedule created."
                            } else {
                                "Recurring schedule updated."
                            },
                        )
                    }
                }
                is DomainResult.Failure -> localState.update {
                    it.copy(editor = form.copy(isSaving = false, errorMessage = result.message))
                }
            }
        }
    }

    fun toggleEnabled(schedule: RecurringSchedule, enabled: Boolean) {
        viewModelScope.launch {
            toggleRecurringSchedule(schedule.id, enabled)
            localState.update {
                it.copy(feedbackMessage = if (enabled) "Reminder enabled." else "Reminder paused.")
            }
        }
    }

    fun onConfirmOccurrence(occurrence: RecurringOccurrence) {
        viewModelScope.launch {
            when (val result = confirmOccurrence(occurrence.id)) {
                is DomainResult.Success -> localState.update {
                    it.copy(feedbackMessage = "Confirmed — transaction recorded.")
                }
                is DomainResult.Failure -> localState.update {
                    it.copy(feedbackMessage = result.message)
                }
            }
        }
    }

    fun onSkipOccurrence(occurrence: RecurringOccurrence) {
        viewModelScope.launch {
            skipOccurrence(occurrence.id)
            localState.update {
                it.copy(feedbackMessage = "Skipped — no transaction created.")
            }
        }
    }

    fun onPostponeOccurrence(occurrence: RecurringOccurrence) {
        viewModelScope.launch {
            postponeOccurrence(occurrence.id, days = PostponeRecurringOccurrenceUseCase.DEFAULT_POSTPONE_DAYS)
            localState.update {
                it.copy(feedbackMessage = "Postponed by 3 days — no transaction created.")
            }
        }
    }

    fun clearFeedback() {
        localState.update { it.copy(feedbackMessage = null) }
    }

    private data class LocalState(
        val editor: RecurringEditorState? = null,
        val feedbackMessage: String? = null,
    )
}
