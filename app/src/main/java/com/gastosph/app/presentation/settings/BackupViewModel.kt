package com.gastosph.app.presentation.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gastosph.app.core.backup.BackupCryptoContainer
import com.gastosph.app.domain.repository.BackupSummary
import com.gastosph.app.domain.repository.VerifiedBackupPackage
import com.gastosph.app.domain.usecase.DomainResult
import com.gastosph.app.domain.usecase.ExportEncryptedBackupUseCase
import com.gastosph.app.domain.usecase.RestoreEncryptedBackupUseCase
import com.gastosph.app.domain.usecase.ValidateBackupFileHeaderUseCase
import com.gastosph.app.domain.usecase.VerifyEncryptedBackupUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BackupUiState(
    val exportPassword: String = "",
    val exportConfirmPassword: String = "",
    val isExporting: Boolean = false,
    val exportError: String? = null,
    val lastExportSummary: BackupSummary? = null,
    val selectedRestoreUri: Uri? = null,
    val selectedRestoreLabel: String? = null,
    val restorePassword: String = "",
    val isVerifyingRestore: Boolean = false,
    val isRestoring: Boolean = false,
    val restoreError: String? = null,
    val pendingVerifiedBackup: VerifiedBackupPackage? = null,
    val lastRestoreSummary: BackupSummary? = null,
) {
    val canStartExport: Boolean
        get() = !isExporting &&
            exportPassword.length >= BackupCryptoContainer.MIN_PASSWORD_LENGTH &&
            exportPassword == exportConfirmPassword

    val canVerifyRestore: Boolean
        get() = selectedRestoreUri != null &&
            restorePassword.isNotEmpty() &&
            !isVerifyingRestore &&
            !isRestoring
}

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val exportEncryptedBackup: ExportEncryptedBackupUseCase,
    private val validateBackupFileHeader: ValidateBackupFileHeaderUseCase,
    private val verifyEncryptedBackup: VerifyEncryptedBackupUseCase,
    private val restoreEncryptedBackup: RestoreEncryptedBackupUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    fun updateExportPassword(value: String) {
        _uiState.update { it.copy(exportPassword = value, exportError = null) }
    }

    fun updateExportConfirmPassword(value: String) {
        _uiState.update { it.copy(exportConfirmPassword = value, exportError = null) }
    }

    fun validateExportPasswordsBeforePicker(): Boolean {
        val state = _uiState.value
        if (state.exportPassword.length < BackupCryptoContainer.MIN_PASSWORD_LENGTH) {
            _uiState.update {
                it.copy(
                    exportError = "Backup password must be at least ${BackupCryptoContainer.MIN_PASSWORD_LENGTH} characters.",
                )
            }
            return false
        }
        if (state.exportPassword != state.exportConfirmPassword) {
            _uiState.update { it.copy(exportError = "Backup passwords do not match.") }
            return false
        }
        return true
    }

    fun onExportDestinationSelected(uri: Uri) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportError = null, lastExportSummary = null) }
            when (
                val result = exportEncryptedBackup(
                    destinationUri = uri,
                    password = state.exportPassword,
                    confirmPassword = state.exportConfirmPassword,
                )
            ) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportPassword = "",
                        exportConfirmPassword = "",
                        lastExportSummary = result.value,
                    )
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(isExporting = false, exportError = result.message)
                }
            }
        }
    }

    fun onRestoreFileSelected(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedRestoreUri = null,
                    selectedRestoreLabel = null,
                    restoreError = null,
                    pendingVerifiedBackup = null,
                    lastRestoreSummary = null,
                )
            }
            when (val headerCheck = validateBackupFileHeader(uri)) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(
                        selectedRestoreUri = uri,
                        selectedRestoreLabel = uri.lastPathSegment ?: "Selected backup file",
                    )
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(restoreError = headerCheck.message)
                }
            }
        }
    }

    fun updateRestorePassword(value: String) {
        _uiState.update { it.copy(restorePassword = value, restoreError = null) }
    }

    fun verifySelectedBackup() {
        val state = _uiState.value
        val uri = state.selectedRestoreUri ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isVerifyingRestore = true, restoreError = null) }
            when (val result = verifyEncryptedBackup(uri, state.restorePassword)) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(
                        isVerifyingRestore = false,
                        restorePassword = "",
                        pendingVerifiedBackup = result.value,
                    )
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(
                        isVerifyingRestore = false,
                        restorePassword = "",
                        restoreError = result.message,
                    )
                }
            }
        }
    }

    fun dismissRestoreConfirmDialog() {
        _uiState.update { it.copy(pendingVerifiedBackup = null) }
    }

    fun confirmReplaceAndRestore() {
        val verified = _uiState.value.pendingVerifiedBackup ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    pendingVerifiedBackup = null,
                    isRestoring = true,
                    restoreError = null,
                )
            }
            when (val result = restoreEncryptedBackup(verified)) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(
                        isRestoring = false,
                        selectedRestoreUri = null,
                        selectedRestoreLabel = null,
                        lastRestoreSummary = result.value,
                    )
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(isRestoring = false, restoreError = result.message)
                }
            }
        }
    }
}
