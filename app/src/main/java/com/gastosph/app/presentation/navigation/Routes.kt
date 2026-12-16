package com.gastosph.app.presentation.navigation

import kotlinx.serialization.Serializable

// Type-safe Navigation Compose routes for top-level destinations (spec §13.3).

/** Container route hosting the swipeable HorizontalPager of all 5 top-level tabs. */
@Serializable
data object MainTabsRoute

@Serializable
data object DashboardRoute

@Serializable
data object TransactionsRoute

@Serializable
data object ReportsRoute

@Serializable
data object BudgetsRoute

@Serializable
data object SettingsRoute

// Secondary core-finance destinations (Phase 5).

@Serializable
data object WalletsRoute

@Serializable
data object CategoriesRoute

@Serializable
data object TrashRoute

@Serializable
data class TransactionEditorRoute(val transactionId: Long? = null)

@Serializable
data class TransactionDetailRoute(val transactionId: Long)

// Phase 6 destinations (Savings Goals).

@Serializable
data object SavingsRoute

@Serializable
data class SavingsGoalDetailRoute(val goalId: Long)

// Phase 7 destination (Offline Receipt Scanner).

@Serializable
data object ReceiptScannerRoute

// Phase 8 destination (Recurring Reminders).

@Serializable
data object RecurringRoute

// Phase 10 destination (Encrypted Local Backup & Restore).

@Serializable
data object BackupRoute
