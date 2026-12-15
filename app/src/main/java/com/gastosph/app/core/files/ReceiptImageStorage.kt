package com.gastosph.app.core.files

import android.content.Context
import android.net.Uri
import com.gastosph.app.core.common.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages private app-storage files for captured and saved receipt images
 * (spec FR-RCP-012, NFR-SEC-004, NFR-REL-001, OD-012).
 *
 * - Temporary pre-review images live in `cacheDir/receipt_staging/`.
 * - Saved receipt images live in `filesDir/receipts/` and are referenced in Room
 *   strictly by relative path (e.g. `receipts/<uuid>.jpg`), never as database BLOBs.
 * - Permanent images are retained during soft-delete (trash) and removed only when
 *   the linked transaction is permanently deleted (OD-012).
 */
interface ReceiptImageStorage {
    suspend fun createStagingFile(): File
    suspend fun copyUriToStagingFile(sourceUri: Uri): File
    suspend fun promoteStagingToPermanent(stagingFile: File): String
    fun resolvePermanentFile(relativePath: String): File?
    suspend fun deletePermanentImage(relativePath: String?)
    suspend fun deleteStagingFile(file: File?)
}

@Singleton
class AppPrivateReceiptImageStorage @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ReceiptImageStorage {

    private val stagingDir: File
        get() = File(context.cacheDir, STAGING_DIR).apply { mkdirs() }

    private val permanentDir: File
        get() = File(context.filesDir, RECEIPTS_DIR).apply { mkdirs() }

    override suspend fun createStagingFile(): File = withContext(ioDispatcher) {
        File(stagingDir, "stage_${UUID.randomUUID()}.jpg")
    }

    override suspend fun copyUriToStagingFile(sourceUri: Uri): File = withContext(ioDispatcher) {
        val target = File(stagingDir, "stage_${UUID.randomUUID()}.jpg")
        val input = context.contentResolver.openInputStream(sourceUri)
            ?: throw IllegalStateException("Could not open selected image.")
        input.use { src ->
            target.outputStream().use { dst ->
                src.copyTo(dst)
            }
        }
        target
    }

    override suspend fun promoteStagingToPermanent(stagingFile: File): String =
        withContext(ioDispatcher) {
            require(stagingFile.exists()) { "Staging receipt image no longer exists." }
            val fileName = "receipt_${UUID.randomUUID()}.jpg"
            val destination = File(permanentDir, fileName)
            val moved = stagingFile.renameTo(destination)
            if (!moved) {
                stagingFile.copyTo(destination, overwrite = true)
                stagingFile.delete()
            }
            "$RECEIPTS_DIR/$fileName"
        }

    override fun resolvePermanentFile(relativePath: String): File? {
        if (relativePath.isBlank()) return null
        val rootCanonical = context.filesDir.canonicalFile
        val candidate = File(rootCanonical, relativePath).canonicalFile
        // Guard against path traversal outside app-private filesDir.
        if (!candidate.path.startsWith(rootCanonical.path + File.separator)) {
            return null
        }
        return candidate
    }

    override suspend fun deletePermanentImage(relativePath: String?) = withContext(ioDispatcher) {
        if (relativePath.isNullOrBlank()) return@withContext
        val file = resolvePermanentFile(relativePath) ?: return@withContext
        if (file.exists()) {
            file.delete()
        }
    }

    override suspend fun deleteStagingFile(file: File?) = withContext(ioDispatcher) {
        if (file != null && file.exists()) {
            file.delete()
        }
    }

    companion object {
        const val RECEIPTS_DIR = "receipts"
        private const val STAGING_DIR = "receipt_staging"
    }
}
