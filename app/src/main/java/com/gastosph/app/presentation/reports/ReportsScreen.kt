package com.gastosph.app.presentation.reports

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosCard
import com.gastosph.app.core.designsystem.component.GastosHeroSummaryCard
import com.gastosph.app.core.designsystem.component.GastosLoadingState
import com.gastosph.app.core.designsystem.component.GastosSecondaryButton
import com.gastosph.app.core.designsystem.component.GastosSectionHeader
import com.gastosph.app.core.designsystem.component.GastosTextButton
import com.gastosph.app.core.designsystem.component.GastosTopBar
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.domain.model.ReportPeriodType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CustomRangeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

@Composable
fun ReportsScreen(
    modifier: Modifier = Modifier,
    viewModel: ReportsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ReportsContent(
        state = state,
        onSelectPeriodType = viewModel::selectPeriodType,
        onSelectCurrency = viewModel::selectCurrency,
        onStepPeriod = viewModel::stepPeriod,
        onCustomStartChange = viewModel::updateCustomStart,
        onCustomEndChange = viewModel::updateCustomEnd,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsContent(
    state: ReportsUiState,
    onSelectPeriodType: (ReportPeriodType) -> Unit,
    onSelectCurrency: (CurrencyCode) -> Unit,
    onStepPeriod: (Long) -> Unit,
    onCustomStartChange: (LocalDate) -> Unit,
    onCustomEndChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GastosTheme.spacing
    var pickingStart by rememberSaveable { mutableStateOf<Boolean?>(null) }

    Scaffold(
        modifier = modifier.testTag("screen_reports"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            GastosTopBar(
                title = "Reports",
                subtitle = state.report?.let { "${it.currency.code} • ${it.periodLabel}" } ?: "Offline analytics",
            )
        },
    ) { innerPadding ->
        if (state.isLoading || state.report == null) {
            GastosLoadingState(modifier = Modifier.padding(innerPadding))
            return@Scaffold
        }

        val report = state.report

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            // Period type selector (Daily, Weekly, Monthly, Yearly, Custom)
            item(key = "period_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    ReportPeriodType.entries.forEach { period ->
                        FilterChip(
                            selected = state.periodType == period,
                            onClick = { onSelectPeriodType(period) },
                            label = { Text(period.displayLabel) },
                        )
                    }
                }
            }

            // Period navigator or custom date pickers
            item(key = "period_controls") {
                if (state.periodType == ReportPeriodType.CUSTOM) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        GastosSecondaryButton(
                            text = state.customStart.format(CustomRangeFormatter),
                            onClick = { pickingStart = true },
                            modifier = Modifier.weight(1f),
                        )
                        GastosSecondaryButton(
                            text = state.customEnd.format(CustomRangeFormatter),
                            onClick = { pickingStart = false },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GastosTextButton(text = "← Previous", onClick = { onStepPeriod(-1L) })
                        Text(
                            text = report.periodLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        GastosTextButton(text = "Next →", onClick = { onStepPeriod(1L) })
                    }
                }
            }

            // Currency selector when user has multiple currencies (FR-REP-008)
            if (report.availableCurrencies.size > 1) {
                item(key = "currency_chips") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        report.availableCurrencies.forEach { code ->
                            FilterChip(
                                selected = report.currency == code,
                                onClick = { onSelectCurrency(code) },
                                label = { Text(code.code) },
                            )
                        }
                    }
                }
            }

            // Income vs Expense Hero Summary (FR-REP-007, FR-REP-008)
            item(key = "summary_hero") {
                GastosHeroSummaryCard(
                    title = "Net Cash Flow (${report.currency.code})",
                    periodLabel = report.periodLabel,
                    primaryAmount = report.netCashFlow,
                    incomeTotal = report.totalIncome,
                    expenseTotal = report.totalExpense,
                )
            }

            // Income vs Expense trend chart
            item(key = "trend_chart") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    GastosSectionHeader(title = "Income vs Expenses")
                    GastosCard {
                        IncomeVsExpenseBarChart(buckets = report.buckets)
                    }
                }
            }

            // Category expense breakdown chart & ranked list (FR-REP-006)
            item(key = "category_breakdown") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    GastosSectionHeader(title = "Expenses by Category")
                    GastosCard {
                        CategoryExpenseBreakdownChart(slices = report.expenseBreakdown)
                    }
                }
            }

            item(key = "bottom_space") { Spacer(modifier = Modifier.height(spacing.lg)) }
        }
    }

    val mode = pickingStart
    if (mode != null) {
        val initial = if (mode) state.customStart else state.customEnd
        val initialMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { pickingStart = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            if (mode) onCustomStartChange(picked) else onCustomEndChange(picked)
                        }
                        pickingStart = null
                    },
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStart = null }) { Text("Cancel") }
            },
        ) { DatePicker(state = pickerState) }
    }
}
