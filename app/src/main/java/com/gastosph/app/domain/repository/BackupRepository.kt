package com.gastosph.app.domain.repository

import android.net.Uri
import com.gastosph.app.data.backup.DecodedBackupArchive

data class BackupSummary(
    val createdAtEpochMillis: Long,
    val walletCount: Int,
    val categoryCount: Int,
    val transactionCount: Int,
    val receiptImageCount: Int,
    val budgetCount: Int,
    val savingsGoalCount: Int,
    val recurringScheduleCount: Int,
)

/** Holds a decrypted and integrity-verified backup ready for atomic replacement after confirmation. */
data class VerifiedBackupPackage(
    val summary: BackupSummary,
    internal val archive: DecodedBackupArchive,
)

interface BackupRepository {
    suspend fun exportEncryptedBackup(destinationUri: Uri, password: CharArray): BackupSummary
    suspend fun validateContainerHeader(sourceUri: Uri)
    suspend fun decryptAndVerifyBackup(sourceUri: Uri, password: CharArray): VerifiedBackupPackage
    suspend fun restoreVerifiedBackupAtomically(verifiedPackage: VerifiedBackupPackage): BackupSummary
}
