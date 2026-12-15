package com.gastosph.app.presentation.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.update.AppUpdateManager
import com.gastosph.app.core.update.AppUpdateState
import com.gastosph.app.domain.model.BudgetProgress
import com.gastosph.app.domain.model.DashboardCurrencySummary
import com.gastosph.app.domain.model.SavingsGoal
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.usecase.ObserveDashboardSnapshotUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.io.File
import javax.inject.Inject

data class DashboardUiState(
    val isLoading: Boolean = true,
    val periodLabel: String = "",
    val currencySummaries: List<DashboardCurrencySummary> = emptyList(),
    val selectedCurrency: CurrencyCode? = null,
    val activeWallets: List<Wallet> = emptyList(),
    val recentTransactions: List<Transaction> = emptyList(),
    val activeBudgetProgresses: List<BudgetProgress> = emptyList(),
    val activeSavingsGoals: List<SavingsGoal> = emptyList(),
    val trashedCount: Int = 0,
    val updateState: AppUpdateState = AppUpdateState.Idle,
) {
    val activeSummary: DashboardCurrencySummary?
        get() = currencySummaries.firstOrNull { it.currency == selectedCurrency }
            ?: currencySummaries.firstOrNull()
}

@HiltViewModel
class DashboardViewModel @Inject constructor(
    observeDashboardSnapshot: ObserveDashboardSnapshotUseCase,
    private val appUpdateManager: AppUpdateManager,
) : ViewModel() {

    private val selectedCurrencyFlow = MutableStateFlow<CurrencyCode?>(null)

    init {
        appUpdateManager.checkForUpdatesOnLaunch()
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        observeDashboardSnapshot(),
        selectedCurrencyFlow,
        appUpdateManager.state,
    ) { snapshot, chosenCurrency, updateState ->
        val effectiveCurrency = chosenCurrency
            ?.takeIf { code -> snapshot.currencySummaries.any { it.currency == code } }
            ?: snapshot.currencySummaries.firstOrNull()?.currency

        DashboardUiState(
            isLoading = false,
            periodLabel = snapshot.periodLabel,
            currencySummaries = snapshot.currencySummaries,
            selectedCurrency = effectiveCurrency,
            activeWallets = snapshot.activeWallets,
            recentTransactions = snapshot.recentTransactions,
            activeBudgetProgresses = snapshot.activeBudgetProgresses,
            activeSavingsGoals = snapshot.activeSavingsGoals,
            trashedCount = snapshot.trashedCount,
            updateState = updateState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DashboardUiState(),
    )

    fun selectCurrency(currency: CurrencyCode) {
        selectedCurrencyFlow.value = currency
    }

    fun downloadUpdate() {
        appUpdateManager.downloadUpdate()
    }

    fun dismissUpdateBanner() {
        appUpdateManager.dismissBanner()
    }

    fun installDownloadedApk(context: Context, apkFile: File): Boolean =
        appUpdateManager.launchInstallerOrPermissionSettings(context, apkFile)
}
