package com.gastosph.app.data.backup

import kotlinx.serialization.Serializable

/**
 * Backup manifest stored as `manifest.json` inside the encrypted ZIP archive (spec §21.13).
 * Never contains plaintext secrets, app PIN verifiers, or database encryption keys.
 */
@Serializable
data class BackupManifest(
    val formatVersion: Int,
    val schemaVersion: Int,
    val createdAtEpochMillis: Long,
    val currencyFractionDigits: Map<String, Int>,
    val entityCounts: BackupEntityCounts,
    val receiptFiles: List<BackupReceiptFileEntry>,
)

@Serializable
data class BackupEntityCounts(
    val wallets: Int,
    val categories: Int,
    val transactions: Int,
    val receipts: Int,
    val receiptItems: Int,
    val budgets: Int,
    val savingsGoals: Int,
    val savingsContributions: Int,
    val recurringSchedules: Int,
    val recurringOccurrences: Int,
)

@Serializable
data class BackupReceiptFileEntry(
    val relativePath: String,
    val sizeBytes: Long,
    val sha256Hex: String,
)

/** Full portable data payload (`data.json`) covering all 10 tables + non-secret preferences (FR-BKP-005). */
@Serializable
data class BackupDataSnapshot(
    val preferences: BackupPreferencesDto,
    val wallets: List<BackupWalletDto>,
    val categories: List<BackupCategoryDto>,
    val transactions: List<BackupTransactionDto>,
    val receipts: List<BackupReceiptDto>,
    val receiptItems: List<BackupReceiptItemDto>,
    val budgets: List<BackupBudgetDto>,
    val savingsGoals: List<BackupSavingsGoalDto>,
    val savingsContributions: List<BackupSavingsContributionDto>,
    val recurringSchedules: List<BackupRecurringScheduleDto>,
    val recurringOccurrences: List<BackupRecurringOccurrenceDto>,
)

@Serializable
data class BackupPreferencesDto(
    val fullName: String? = null,
    val preferredCurrencyCode: String = "PHP",
    val monthlyIncomeMinor: Long? = null,
    val isRecurringRemindersEnabled: Boolean = true,
    val isBudgetWarningsEnabled: Boolean = true,
    val budgetWarningThresholdPercent: Int = 80,
    val isBackupReminderEnabled: Boolean = true,
    val backupReminderIntervalDays: Int = 14,
)

@Serializable
data class BackupWalletDto(
    val id: Long,
    val name: String,
    val type: String,
    val currencyCode: String,
    val openingBalanceMinor: Long,
    val description: String? = null,
    val isArchived: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupCategoryDto(
    val id: Long,
    val name: String,
    val normalizedName: String,
    val transactionType: String,
    val iconKey: String? = null,
    val colorKey: String? = null,
    val isDefault: Boolean,
    val isArchived: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupTransactionDto(
    val id: Long,
    val walletId: Long,
    val categoryId: Long? = null,
    val type: String,
    val amountMinor: Long,
    val currencyCode: String,
    val description: String? = null,
    val occurredAt: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val isTrashed: Boolean,
    val trashedAt: Long? = null,
)

@Serializable
data class BackupReceiptDto(
    val id: Long,
    val transactionId: Long,
    val storeName: String? = null,
    val purchaseDate: String? = null,
    val totalAmountMinor: Long,
    val currencyCode: String,
    val imageRelativePath: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupReceiptItemDto(
    val id: Long,
    val receiptId: Long,
    val itemName: String,
    val quantity: String,
    val unitPriceMinor: Long,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupBudgetDto(
    val id: Long,
    val name: String,
    val categoryId: Long? = null,
    val walletId: Long? = null,
    val amountLimitMinor: Long,
    val currencyCode: String,
    val startDate: String,
    val endDate: String,
    val isArchived: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupSavingsGoalDto(
    val id: Long,
    val name: String,
    val description: String? = null,
    val targetAmountMinor: Long,
    val currencyCode: String,
    val targetDate: String? = null,
    val isArchived: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupSavingsContributionDto(
    val id: Long,
    val goalId: Long,
    val sourceWalletId: Long? = null,
    val amountMinor: Long,
    val currencyCode: String,
    val contributedAt: Long,
    val note: String? = null,
    val createdAt: Long,
)

@Serializable
data class BackupRecurringScheduleDto(
    val id: Long,
    val name: String,
    val type: String,
    val walletId: Long,
    val categoryId: Long? = null,
    val amountMinor: Long,
    val currencyCode: String,
    val recurrenceRule: String,
    val startDate: String,
    val nextDueAt: Long,
    val endDate: String? = null,
    val isEnabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupRecurringOccurrenceDto(
    val id: Long,
    val scheduleId: Long,
    val dueAt: Long,
    val status: String,
    val transactionId: Long? = null,
    val confirmedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Decoded, verified in-memory backup archive ready for preview or atomic restore. */
data class DecodedBackupArchive(
    val manifest: BackupManifest,
    val data: BackupDataSnapshot,
    val receiptImages: Map<String, ByteArray>,
)
