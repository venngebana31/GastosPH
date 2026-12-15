package com.gastosph.app.data.backup

import android.content.Context
import android.net.Uri
import com.gastosph.app.core.backup.BackupCryptoContainer
import com.gastosph.app.core.common.IoDispatcher
import com.gastosph.app.core.files.AppPrivateReceiptImageStorage
import com.gastosph.app.core.files.ReceiptImageStorage
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.core.time.DateTimeStrategy
import com.gastosph.app.data.datastore.ProfilePreferencesDataSource
import com.gastosph.app.data.local.dao.BackupDao
import com.gastosph.app.data.local.dao.RawDatabaseSnapshot
import com.gastosph.app.data.local.database.GastosDatabase
import com.gastosph.app.data.local.entity.BudgetEntity
import com.gastosph.app.data.local.entity.CategoryEntity
import com.gastosph.app.data.local.entity.CategoryTransactionType
import com.gastosph.app.data.local.entity.ReceiptEntity
import com.gastosph.app.data.local.entity.ReceiptItemEntity
import com.gastosph.app.data.local.entity.RecurringOccurrenceEntity
import com.gastosph.app.data.local.entity.RecurringOccurrenceStatus
import com.gastosph.app.data.local.entity.RecurringScheduleEntity
import com.gastosph.app.data.local.entity.SavingsContributionEntity
import com.gastosph.app.data.local.entity.SavingsGoalEntity
import com.gastosph.app.data.local.entity.TransactionEntity
import com.gastosph.app.data.local.entity.TransactionType
import com.gastosph.app.data.local.entity.WalletEntity
import com.gastosph.app.data.local.entity.WalletType
import com.gastosph.app.domain.repository.BackupRepository
import com.gastosph.app.domain.repository.BackupSummary
import com.gastosph.app.domain.repository.VerifiedBackupPackage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupDao: BackupDao,
    private val profilePreferences: ProfilePreferencesDataSource,
    private val receiptImageStorage: ReceiptImageStorage,
    private val cryptoContainer: BackupCryptoContainer,
    private val archiveCodec: BackupArchiveCodec,
    private val validator: BackupValidator,
    private val clockProvider: ClockProvider,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : BackupRepository {

    override suspend fun exportEncryptedBackup(
        destinationUri: Uri,
        password: CharArray,
    ): BackupSummary = withContext(ioDispatcher) {
        val now = clockProvider.nowEpochMillis()
        val raw = backupDao.readFullSnapshot()
        val prefs = profilePreferences.profileFlow.first()

        // Collect all referenced private receipt images & compute SHA-256 digests (§11.5).
        val receiptImages = linkedMapOf<String, ByteArray>()
        val manifestFiles = mutableListOf<BackupReceiptFileEntry>()
        raw.receipts.mapNotNull { it.imageRelativePath }.distinct().forEach { relPath ->
            val file = receiptImageStorage.resolvePermanentFile(relPath)
            if (file == null || !file.exists()) {
                throw IllegalStateException("Referenced receipt image '$relPath' is missing from private storage.")
            }
            val bytes = file.readBytes()
            receiptImages[relPath] = bytes
            manifestFiles += BackupReceiptFileEntry(
                relativePath = relPath,
                sizeBytes = bytes.size.toLong(),
                sha256Hex = BackupArchiveCodec.sha256Hex(bytes),
            )
        }

        val dataSnapshot = raw.toDto(
            BackupPreferencesDto(
                fullName = prefs.fullName,
                preferredCurrencyCode = prefs.preferredCurrencyCode,
                monthlyIncomeMinor = prefs.monthlyIncomeMinor,
                isRecurringRemindersEnabled = prefs.isRecurringRemindersEnabled,
                isBudgetWarningsEnabled = prefs.isBudgetWarningsEnabled,
                budgetWarningThresholdPercent = prefs.budgetWarningThresholdPercent,
                isBackupReminderEnabled = prefs.isBackupReminderEnabled,
                backupReminderIntervalDays = prefs.backupReminderIntervalDays,
            ),
        )

        val currencies = (
            raw.wallets.map { it.currencyCode } +
                raw.transactions.map { it.currencyCode } +
                raw.budgets.map { it.currencyCode } +
                raw.savingsGoals.map { it.currencyCode } +
                listOf(prefs.preferredCurrencyCode)
            ).distinct().associateWith { code ->
            CurrencyCode.ofOrNull(code)?.fractionDigits ?: 2
        }

        val manifest = BackupManifest(
            formatVersion = BackupCryptoContainer.FORMAT_VERSION,
            schemaVersion = GastosDatabase.SCHEMA_VERSION,
            createdAtEpochMillis = now,
            currencyFractionDigits = currencies,
            entityCounts = BackupEntityCounts(
                wallets = raw.wallets.size,
                categories = raw.categories.size,
                transactions = raw.transactions.size,
                receipts = raw.receipts.size,
                receiptItems = raw.receiptItems.size,
                budgets = raw.budgets.size,
                savingsGoals = raw.savingsGoals.size,
                savingsContributions = raw.savingsContributions.size,
                recurringSchedules = raw.recurringSchedules.size,
                recurringOccurrences = raw.recurringOccurrences.size,
            ),
            receiptFiles = manifestFiles,
        )

        val zipBytes = archiveCodec.encodeZip(manifest, dataSnapshot, receiptImages)
        val encryptedBytes = try {
            cryptoContainer.encrypt(zipBytes, password)
        } finally {
            zipBytes.fill(0)
        }

        val output = context.contentResolver.openOutputStream(destinationUri, "wt")
            ?: throw IllegalStateException("Could not open selected destination for backup export.")
        output.use { stream ->
            stream.write(encryptedBytes)
            stream.flush()
        }

        manifest.toSummary()
    }

    override suspend fun validateContainerHeader(sourceUri: Uri) = withContext(ioDispatcher) {
        val bytes = readUriBytes(sourceUri)
        cryptoContainer.inspectHeader(bytes)
        Unit
    }

    override suspend fun decryptAndVerifyBackup(
        sourceUri: Uri,
        password: CharArray,
    ): VerifiedBackupPackage = withContext(ioDispatcher) {
        val encryptedBytes = readUriBytes(sourceUri)
        val zipBytes = cryptoContainer.decrypt(encryptedBytes, password)
        val archive = try {
            archiveCodec.decodeZip(zipBytes)
        } finally {
            zipBytes.fill(0)
        }
        validator.validate(archive).getOrThrow()
        VerifiedBackupPackage(
            summary = archive.manifest.toSummary(),
            archive = archive,
        )
    }

    override suspend fun restoreVerifiedBackupAtomically(
        verifiedPackage: VerifiedBackupPackage,
    ): BackupSummary = withContext(ioDispatcher) {
        val archive = verifiedPackage.archive
        validator.validate(archive).getOrThrow()

        val rawSnapshot = archive.data.toEntities()
        val receiptsDir = File(context.filesDir, AppPrivateReceiptImageStorage.RECEIPTS_DIR)
        val stagingDir = File(context.filesDir, "receipts_restore_staging")
        val rollbackDir = File(context.filesDir, "receipts_rollback_backup")

        // 1. Stage all restored receipt images on disk first so I/O errors fail before touching DB.
        stagingDir.deleteRecursively()
        rollbackDir.deleteRecursively()
        stagingDir.mkdirs()

        try {
            archive.receiptImages.forEach { (relPath, bytes) ->
                val fileName = relPath.removePrefix("${AppPrivateReceiptImageStorage.RECEIPTS_DIR}/")
                val stagedFile = File(stagingDir, fileName)
                stagedFile.writeBytes(bytes)
            }

            // 2. Preserve current receipt images for rollback in case Room restore fails.
            val hadExistingReceipts = receiptsDir.exists()
            if (hadExistingReceipts) {
                if (!receiptsDir.renameTo(rollbackDir)) {
                    receiptsDir.copyRecursively(rollbackDir, overwrite = true)
                    receiptsDir.deleteRecursively()
                }
            }

            try {
                // 3. Atomically replace all 10 Room tables inside one SQLite transaction.
                backupDao.replaceAllTablesAtomically(rawSnapshot)

                // 4. Move staged receipt images into live private storage.
                if (!stagingDir.renameTo(receiptsDir)) {
                    stagingDir.copyRecursively(receiptsDir, overwrite = true)
                    stagingDir.deleteRecursively()
                }

                // 5. Restore non-secret preferences (never overwrites local PIN or DB key).
                val p = archive.data.preferences
                val currentProfile = profilePreferences.profileFlow.first()
                profilePreferences.completeInitialSetup(
                    fullName = p.fullName,
                    preferredCurrency = CurrencyCode.ofOrNull(p.preferredCurrencyCode) ?: CurrencyCode.PHP,
                    monthlyIncomeMinor = p.monthlyIncomeMinor,
                    biometricEnabled = currentProfile.isBiometricEnabled,
                )
                profilePreferences.updateReminderPreferences(
                    recurringRemindersEnabled = p.isRecurringRemindersEnabled,
                    budgetWarningsEnabled = p.isBudgetWarningsEnabled,
                    budgetWarningThresholdPercent = p.budgetWarningThresholdPercent.coerceIn(1, 100),
                    backupReminderEnabled = p.isBackupReminderEnabled,
                    backupReminderIntervalDays = p.backupReminderIntervalDays.coerceAtLeast(1),
                )

                // Clean up rollback copy after full commit.
                rollbackDir.deleteRecursively()
                verifiedPackage.summary
            } catch (restoreError: Throwable) {
                // Restore original receipt files if DB replace failed (NFR-REL-002).
                receiptsDir.deleteRecursively()
                if (hadExistingReceipts && rollbackDir.exists()) {
                    if (!rollbackDir.renameTo(receiptsDir)) {
                        rollbackDir.copyRecursively(receiptsDir, overwrite = true)
                        rollbackDir.deleteRecursively()
                    }
                }
                throw restoreError
            }
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    private fun readUriBytes(uri: Uri): ByteArray {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Could not open the selected backup file.")
        return input.use { it.readBytes() }
    }

    private fun BackupManifest.toSummary(): BackupSummary = BackupSummary(
        createdAtEpochMillis = createdAtEpochMillis,
        walletCount = entityCounts.wallets,
        categoryCount = entityCounts.categories,
        transactionCount = entityCounts.transactions,
        receiptImageCount = receiptFiles.size,
        budgetCount = entityCounts.budgets,
        savingsGoalCount = entityCounts.savingsGoals,
        recurringScheduleCount = entityCounts.recurringSchedules,
    )

    private fun RawDatabaseSnapshot.toDto(prefs: BackupPreferencesDto): BackupDataSnapshot =
        BackupDataSnapshot(
            preferences = prefs,
            wallets = wallets.map {
                BackupWalletDto(it.id, it.name, it.type.name, it.currencyCode, it.openingBalanceMinor, it.description, it.isArchived, it.createdAt, it.updatedAt)
            },
            categories = categories.map {
                BackupCategoryDto(it.id, it.name, it.normalizedName, it.transactionType.name, it.iconKey, it.colorKey, it.isDefault, it.isArchived, it.createdAt, it.updatedAt)
            },
            transactions = transactions.map {
                BackupTransactionDto(it.id, it.walletId, it.categoryId, it.type.name, it.amountMinor, it.currencyCode, it.description, it.occurredAt, it.createdAt, it.updatedAt, it.isTrashed, it.trashedAt)
            },
            receipts = receipts.map {
                BackupReceiptDto(it.id, it.transactionId, it.storeName, it.purchaseDate?.let(DateTimeStrategy::formatLocalDate), it.totalAmountMinor, it.currencyCode, it.imageRelativePath, it.createdAt, it.updatedAt)
            },
            receiptItems = receiptItems.map {
                BackupReceiptItemDto(it.id, it.receiptId, it.itemName, it.quantity, it.unitPriceMinor, it.createdAt, it.updatedAt)
            },
            budgets = budgets.map {
                BackupBudgetDto(it.id, it.name, it.categoryId, it.walletId, it.amountLimitMinor, it.currencyCode, DateTimeStrategy.formatLocalDate(it.startDate), DateTimeStrategy.formatLocalDate(it.endDate), it.isArchived, it.createdAt, it.updatedAt)
            },
            savingsGoals = savingsGoals.map {
                BackupSavingsGoalDto(it.id, it.name, it.description, it.targetAmountMinor, it.currencyCode, it.targetDate?.let(DateTimeStrategy::formatLocalDate), it.isArchived, it.createdAt, it.updatedAt)
            },
            savingsContributions = savingsContributions.map {
                BackupSavingsContributionDto(it.id, it.goalId, it.sourceWalletId, it.amountMinor, it.currencyCode, it.contributedAt, it.note, it.createdAt)
            },
            recurringSchedules = recurringSchedules.map {
                BackupRecurringScheduleDto(it.id, it.name, it.type.name, it.walletId, it.categoryId, it.amountMinor, it.currencyCode, it.recurrenceRule, DateTimeStrategy.formatLocalDate(it.startDate), it.nextDueAt, it.endDate?.let(DateTimeStrategy::formatLocalDate), it.isEnabled, it.createdAt, it.updatedAt)
            },
            recurringOccurrences = recurringOccurrences.map {
                BackupRecurringOccurrenceDto(it.id, it.scheduleId, it.dueAt, it.status.name, it.transactionId, it.confirmedAt, it.createdAt, it.updatedAt)
            },
        )

    private fun BackupDataSnapshot.toEntities(): RawDatabaseSnapshot = RawDatabaseSnapshot(
        wallets = wallets.map {
            WalletEntity(it.id, it.name, WalletType.valueOf(it.type), it.currencyCode, it.openingBalanceMinor, it.description, it.isArchived, it.createdAt, it.updatedAt)
        },
        categories = categories.map {
            CategoryEntity(it.id, it.name, it.normalizedName, CategoryTransactionType.valueOf(it.transactionType), it.iconKey, it.colorKey, it.isDefault, it.isArchived, it.createdAt, it.updatedAt)
        },
        transactions = transactions.map {
            TransactionEntity(it.id, it.walletId, it.categoryId, TransactionType.valueOf(it.type), it.amountMinor, it.currencyCode, it.description, it.occurredAt, it.createdAt, it.updatedAt, it.isTrashed, it.trashedAt)
        },
        receipts = receipts.map {
            ReceiptEntity(it.id, it.transactionId, it.storeName, it.purchaseDate?.let(DateTimeStrategy::parseLocalDate), it.totalAmountMinor, it.currencyCode, it.imageRelativePath, it.createdAt, it.updatedAt)
        },
        receiptItems = receiptItems.map {
            ReceiptItemEntity(it.id, it.receiptId, it.itemName, it.quantity, it.unitPriceMinor, it.createdAt, it.updatedAt)
        },
        budgets = budgets.map {
            BudgetEntity(it.id, it.name, it.categoryId, it.walletId, it.amountLimitMinor, it.currencyCode, DateTimeStrategy.parseLocalDate(it.startDate), DateTimeStrategy.parseLocalDate(it.endDate), it.isArchived, it.createdAt, it.updatedAt)
        },
        savingsGoals = savingsGoals.map {
            SavingsGoalEntity(it.id, it.name, it.description, it.targetAmountMinor, it.currencyCode, it.targetDate?.let(DateTimeStrategy::parseLocalDate), it.isArchived, it.createdAt, it.updatedAt)
        },
        savingsContributions = savingsContributions.map {
            SavingsContributionEntity(it.id, it.goalId, it.sourceWalletId, it.amountMinor, it.currencyCode, it.contributedAt, it.note, it.createdAt)
        },
        recurringSchedules = recurringSchedules.map {
            RecurringScheduleEntity(it.id, it.name, TransactionType.valueOf(it.type), it.walletId, it.categoryId, it.amountMinor, it.currencyCode, it.recurrenceRule, DateTimeStrategy.parseLocalDate(it.startDate), it.nextDueAt, it.endDate?.let(DateTimeStrategy::parseLocalDate), it.isEnabled, it.createdAt, it.updatedAt)
        },
        recurringOccurrences = recurringOccurrences.map {
            RecurringOccurrenceEntity(it.id, it.scheduleId, it.dueAt, RecurringOccurrenceStatus.valueOf(it.status), it.transactionId, it.confirmedAt, it.createdAt, it.updatedAt)
        },
    )
}
