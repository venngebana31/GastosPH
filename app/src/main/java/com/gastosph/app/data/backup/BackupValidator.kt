package com.gastosph.app.data.backup

import com.gastosph.app.core.backup.BackupCryptoContainer
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.data.local.database.GastosDatabase
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Validates decrypted backup integrity, schema compatibility, entity counts,
 * referential integrity, and receipt image checksums BEFORE touching local data
 * (spec FR-BKP-007, §11.5).
 */
@Singleton
class BackupValidator @Inject constructor() {

    fun validate(
        archive: DecodedBackupArchive,
        maxSupportedSchemaVersion: Int = GastosDatabase.SCHEMA_VERSION,
    ): Result<Unit> = runCatching {
        val manifest = archive.manifest
        val data = archive.data

        require(manifest.formatVersion == BackupCryptoContainer.FORMAT_VERSION) {
            "Unsupported backup manifest format version: ${manifest.formatVersion}"
        }
        require(manifest.schemaVersion in 1..maxSupportedSchemaVersion) {
            "Backup schema version ${manifest.schemaVersion} is not compatible with this app (max $maxSupportedSchemaVersion)."
        }

        // Verify manifest counts match actual data rows.
        val counts = manifest.entityCounts
        require(counts.wallets == data.wallets.size) { "Wallet count mismatch in backup." }
        require(counts.categories == data.categories.size) { "Category count mismatch in backup." }
        require(counts.transactions == data.transactions.size) { "Transaction count mismatch in backup." }
        require(counts.receipts == data.receipts.size) { "Receipt count mismatch in backup." }
        require(counts.receiptItems == data.receiptItems.size) { "Receipt item count mismatch in backup." }
        require(counts.budgets == data.budgets.size) { "Budget count mismatch in backup." }
        require(counts.savingsGoals == data.savingsGoals.size) { "Savings goal count mismatch in backup." }
        require(counts.savingsContributions == data.savingsContributions.size) { "Savings contribution count mismatch in backup." }
        require(counts.recurringSchedules == data.recurringSchedules.size) { "Recurring schedule count mismatch in backup." }
        require(counts.recurringOccurrences == data.recurringOccurrences.size) { "Recurring occurrence count mismatch in backup." }

        // Verify all currency codes in wallets/budgets/goals are valid ISO 4217 codes.
        data.wallets.forEach { requireNotNull(CurrencyCode.ofOrNull(it.currencyCode)) { "Invalid wallet currency: ${it.currencyCode}" } }
        data.transactions.forEach { requireNotNull(CurrencyCode.ofOrNull(it.currencyCode)) { "Invalid transaction currency: ${it.currencyCode}" } }
        data.budgets.forEach { requireNotNull(CurrencyCode.ofOrNull(it.currencyCode)) { "Invalid budget currency: ${it.currencyCode}" } }
        data.savingsGoals.forEach { requireNotNull(CurrencyCode.ofOrNull(it.currencyCode)) { "Invalid goal currency: ${it.currencyCode}" } }

        // Referential integrity checks across all 10 tables.
        val walletIds = data.wallets.map { it.id }.toHashSet()
        val categoryIds = data.categories.map { it.id }.toHashSet()
        val txnIds = data.transactions.map { it.id }.toHashSet()
        val receiptIds = data.receipts.map { it.id }.toHashSet()
        val goalIds = data.savingsGoals.map { it.id }.toHashSet()
        val scheduleIds = data.recurringSchedules.map { it.id }.toHashSet()

        require(walletIds.size == data.wallets.size) { "Duplicate wallet IDs in backup." }
        require(categoryIds.size == data.categories.size) { "Duplicate category IDs in backup." }
        require(txnIds.size == data.transactions.size) { "Duplicate transaction IDs in backup." }
        require(receiptIds.size == data.receipts.size) { "Duplicate receipt IDs in backup." }

        data.transactions.forEach { txn ->
            require(txn.walletId in walletIds) { "Transaction ${txn.id} references missing wallet ${txn.walletId}." }
            if (txn.categoryId != null) {
                require(txn.categoryId in categoryIds) { "Transaction ${txn.id} references missing category ${txn.categoryId}." }
            }
            require(txn.amountMinor > 0L) { "Transaction ${txn.id} has non-positive amount." }
        }

        val receiptTxnIds = hashSetOf<Long>()
        data.receipts.forEach { r ->
            require(r.transactionId in txnIds) { "Receipt ${r.id} references missing transaction ${r.transactionId}." }
            require(receiptTxnIds.add(r.transactionId)) { "Multiple receipts reference transaction ${r.transactionId}." }
        }

        data.receiptItems.forEach { item ->
            require(item.receiptId in receiptIds) { "Receipt item ${item.id} references missing receipt ${item.receiptId}." }
        }

        data.budgets.forEach { b ->
            if (b.categoryId != null) require(b.categoryId in categoryIds) { "Budget ${b.id} references missing category." }
            if (b.walletId != null) require(b.walletId in walletIds) { "Budget ${b.id} references missing wallet." }
        }

        data.savingsContributions.forEach { c ->
            require(c.goalId in goalIds) { "Contribution ${c.id} references missing savings goal ${c.goalId}." }
            if (c.sourceWalletId != null) require(c.sourceWalletId in walletIds) { "Contribution ${c.id} references missing wallet." }
        }

        data.recurringSchedules.forEach { s ->
            require(s.walletId in walletIds) { "Schedule ${s.id} references missing wallet ${s.walletId}." }
            if (s.categoryId != null) require(s.categoryId in categoryIds) { "Schedule ${s.id} references missing category." }
        }

        data.recurringOccurrences.forEach { o ->
            require(o.scheduleId in scheduleIds) { "Occurrence ${o.id} references missing schedule ${o.scheduleId}." }
            if (o.transactionId != null) require(o.transactionId in txnIds) { "Occurrence ${o.id} references missing transaction." }
        }

        // Verify every receipt image referenced in DB exists in the archive & passes SHA-256 check (§11.5).
        val manifestFileMap = manifest.receiptFiles.associateBy { it.relativePath }
        val referencedPaths = data.receipts.mapNotNull { it.imageRelativePath }.toSet()

        referencedPaths.forEach { relPath ->
            require(BackupArchiveCodec.isSafeReceiptRelativePath(relPath)) {
                "Unsafe receipt path in backup: '$relPath'"
            }
            val manifestEntry = manifestFileMap[relPath]
                ?: throw IllegalArgumentException("Backup manifest is missing metadata for receipt image '$relPath'.")
            val bytes = archive.receiptImages[relPath]
                ?: throw IllegalArgumentException("Backup archive is missing receipt image file '$relPath'.")
            require(bytes.size.toLong() == manifestEntry.sizeBytes) {
                "Receipt image '$relPath' size does not match manifest."
            }
            val actualHash = BackupArchiveCodec.sha256Hex(bytes)
            require(actualHash == manifestEntry.sha256Hex) {
                "Receipt image '$relPath' failed SHA-256 integrity verification."
            }
        }
    }
}
