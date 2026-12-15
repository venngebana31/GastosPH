package com.gastosph.app.presentation.navigation

import kotlinx.serialization.Serializable

// Type-safe Navigation Compose routes for the top-level destinations (spec §13.3).
// Secondary destinations (wallets, savings, recurring, receipts, trash, onboarding,
// lock screen, ...) will be added by the phases that implement them.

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
