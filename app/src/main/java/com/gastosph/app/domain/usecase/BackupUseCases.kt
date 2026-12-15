package com.gastosph.app.domain.usecase

import android.net.Uri
import com.gastosph.app.core.backup.BackupCryptoContainer
import com.gastosph.app.core.backup.BackupCryptoException
import com.gastosph.app.core.common.DefaultDispatcher
import com.gastosph.app.core.security.PinHasher
import com.gastosph.app.domain.repository.BackupRepository
import com.gastosph.app.domain.repository.BackupSummary
import com.gastosph.app.domain.repository.SecurityAuthRepository
import com.gastosph.app.domain.repository.VerifiedBackupPackage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Exports an encrypted `.gastosph` local backup to a user-selected SAF destination
 * (spec FR-BKP-001..005, FR-BKP-010, FR-BKP-011).
 *
 * Enforces a backup password >= 8 characters that is separate from the app PIN (FR-BKP-004).
 */
class ExportEncryptedBackupUseCase @Inject constructor(
    private val backupRepository: BackupRepository,
    private val securityAuthRepository: SecurityAuthRepository,
    private val pinHasher: PinHasher,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(
        destinationUri: Uri,
        password: String,
        confirmPassword: String,
    ): DomainResult<BackupSummary> {
        val passwordChars = password.toCharArray()
        val confirmChars = confirmPassword.toCharArray()
        return try {
            if (passwordChars.size < BackupCryptoContainer.MIN_PASSWORD_LENGTH) {
                return DomainResult.Failure(
                    "Backup password must be at least ${BackupCryptoContainer.MIN_PASSWORD_LENGTH} characters and separate from your app PIN.",
                )
            }
            if (!passwordChars.contentEquals(confirmChars)) {
                return DomainResult.Failure("Backup password confirmation does not match.")
            }

            // Defensively check that backup password is not equal to the app PIN if formatted like one.
            val storedPin = securityAuthRepository.readPinHashRecord()
            if (storedPin != null && pinHasher.isValidPinFormat(passwordChars)) {
                val matchesPin = withContext(defaultDispatcher) {
                    pinHasher.verify(passwordChars, storedPin)
                }
                if (matchesPin) {
                    return DomainResult.Failure("Backup password must be separate from your app PIN.")
                }
            }

            runCatching {
                backupRepository.exportEncryptedBackup(destinationUri, passwordChars)
            }.fold(
                onSuccess = { DomainResult.Success(it) },
                onFailure = { err ->
                    DomainResult.Failure("Export failed: ${err.message ?: "unexpected error"}")
                },
            )
        } finally {
            passwordChars.fill('\u0000')
            confirmChars.fill('\u0000')
        }
    }
}

/**
 * Validates container header format before asking for the backup password (FR-BKP-007).
 */
class ValidateBackupFileHeaderUseCase @Inject constructor(
    private val backupRepository: BackupRepository,
) {
    suspend operator fun invoke(sourceUri: Uri): DomainResult<Unit> = runCatching {
        backupRepository.validateContainerHeader(sourceUri)
    }.fold(
        onSuccess = { DomainResult.Success(Unit) },
        onFailure = { err ->
            DomainResult.Failure(err.message ?: "Selected file is not a valid GastosPH backup.")
        },
    )
}

/**
 * Decrypts and validates backup integrity WITHOUT modifying any existing local data
 * (spec FR-BKP-007, §11.5).
 */
class VerifyEncryptedBackupUseCase @Inject constructor(
    private val backupRepository: BackupRepository,
) {
    suspend operator fun invoke(
        sourceUri: Uri,
        password: String,
    ): DomainResult<VerifiedBackupPackage> {
        val passwordChars = password.toCharArray()
        return try {
            if (passwordChars.isEmpty()) {
                return DomainResult.Failure("Enter the backup password.")
            }
            runCatching {
                backupRepository.decryptAndVerifyBackup(sourceUri, passwordChars)
            }.fold(
                onSuccess = { DomainResult.Success(it) },
                onFailure = { err ->
                    val message = when (err) {
                        is BackupCryptoException.AuthenticationFailed ->
                            "Wrong backup password or corrupted backup file. Your existing data was not changed."
                        is BackupCryptoException.UnsupportedVersion ->
                            err.message ?: "Unsupported backup format version."
                        is BackupCryptoException.InvalidFormat ->
                            err.message ?: "Invalid backup file format."
                        else ->
                            "Backup validation failed: ${err.message ?: "corrupted payload"}. Existing data was not changed."
                    }
                    DomainResult.Failure(message)
                },
            )
        } finally {
            passwordChars.fill('\u0000')
        }
    }
}

/**
 * Applies a previously verified backup via atomic full replacement (FR-BKP-009, OD-018).
 */
class RestoreEncryptedBackupUseCase @Inject constructor(
    private val backupRepository: BackupRepository,
) {
    suspend operator fun invoke(
        verifiedPackage: VerifiedBackupPackage,
    ): DomainResult<BackupSummary> = runCatching {
        backupRepository.restoreVerifiedBackupAtomically(verifiedPackage)
    }.fold(
        onSuccess = { DomainResult.Success(it) },
        onFailure = { err ->
            DomainResult.Failure(
                "Restore failed and was rolled back cleanly: ${err.message ?: "unexpected error"}",
            )
        },
    )
}
