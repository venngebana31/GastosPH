package com.gastosph.app.presentation.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.model.FinancialReport
import com.gastosph.app.domain.model.ReportPeriodType
import com.gastosph.app.domain.usecase.GenerateReportUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import javax.inject.Inject

data class ReportsUiState(
    val isLoading: Boolean = true,
    val periodType: ReportPeriodType = ReportPeriodType.MONTHLY,
    val anchorDate: LocalDate = LocalDate.now(),
    val customStart: LocalDate = LocalDate.now().withDayOfMonth(1),
    val customEnd: LocalDate = LocalDate.now(),
    val report: FinancialReport? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val generateReport: GenerateReportUseCase,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private val selectionFlow = MutableStateFlow(
        ReportSelection(
            periodType = ReportPeriodType.MONTHLY,
            anchorDate = clockProvider.today(),
            customStart = clockProvider.today().withDayOfMonth(1),
            customEnd = clockProvider.today(),
            selectedCurrency = null,
        ),
    )

    val uiState: StateFlow<ReportsUiState> = selectionFlow
        .flatMapLatest { sel ->
            generateReport(
                periodType = sel.periodType,
                anchorDate = sel.anchorDate,
                customStart = sel.customStart,
                customEnd = sel.customEnd,
                selectedCurrency = sel.selectedCurrency,
            ).map { report ->
                ReportsUiState(
                    isLoading = false,
                    periodType = sel.periodType,
                    anchorDate = sel.anchorDate,
                    customStart = sel.customStart,
                    customEnd = sel.customEnd,
                    report = report,
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = ReportsUiState(
                anchorDate = clockProvider.today(),
                customStart = clockProvider.today().withDayOfMonth(1),
                customEnd = clockProvider.today(),
            ),
        )

    fun selectPeriodType(periodType: ReportPeriodType) {
        selectionFlow.update { it.copy(periodType = periodType) }
    }

    fun selectCurrency(currency: CurrencyCode) {
        selectionFlow.update { it.copy(selectedCurrency = currency) }
    }

    fun stepPeriod(direction: Long) {
        selectionFlow.update { sel ->
            val shifted = when (sel.periodType) {
                ReportPeriodType.DAILY -> sel.anchorDate.plusDays(direction)
                ReportPeriodType.WEEKLY -> sel.anchorDate.plusWeeks(direction)
                ReportPeriodType.MONTHLY -> sel.anchorDate.plusMonths(direction)
                ReportPeriodType.YEARLY -> sel.anchorDate.plusYears(direction)
                ReportPeriodType.CUSTOM -> sel.anchorDate
            }
            sel.copy(anchorDate = shifted)
        }
    }

    fun updateCustomStart(date: LocalDate) {
        selectionFlow.update { sel ->
            val end = if (sel.customEnd.isBefore(date)) date else sel.customEnd
            sel.copy(customStart = date, customEnd = end)
        }
    }

    fun updateCustomEnd(date: LocalDate) {
        selectionFlow.update { sel ->
            val start = if (date.isBefore(sel.customStart)) date else sel.customStart
            sel.copy(customStart = start, customEnd = date)
        }
    }

    private data class ReportSelection(
        val periodType: ReportPeriodType,
        val anchorDate: LocalDate,
        val customStart: LocalDate,
        val customEnd: LocalDate,
        val selectedCurrency: CurrencyCode?,
    )
}
