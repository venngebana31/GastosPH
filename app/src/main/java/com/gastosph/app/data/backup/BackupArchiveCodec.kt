package com.gastosph.app.data.backup

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Encodes and decodes the inner ZIP archive (`manifest.json`, `data.json`, and
 * receipt image entries under `receipts/`) with Zip Slip path-traversal protection
 * and SHA-256 checksums.
 */
@Singleton
class BackupArchiveCodec @Inject constructor() {

    fun encodeZip(
        manifest: BackupManifest,
        data: BackupDataSnapshot,
        receiptImages: Map<String, ByteArray>,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            writeEntry(zip, MANIFEST_ENTRY, BackupJsonCodec.encodeManifest(manifest).toByteArray(Charsets.UTF_8))
            writeEntry(zip, DATA_ENTRY, BackupJsonCodec.encodeData(data).toByteArray(Charsets.UTF_8))
            receiptImages.toSortedMap().forEach { (relativePath, bytes) ->
                require(isSafeReceiptRelativePath(relativePath)) {
                    "Invalid receipt path in backup: '$relativePath'"
                }
                writeEntry(zip, relativePath, bytes)
            }
        }
        return out.toByteArray()
    }

    fun decodeZip(zipBytes: ByteArray): DecodedBackupArchive {
        var manifestJson: String? = null
        var dataJson: String? = null
        val receiptImages = linkedMapOf<String, ByteArray>()

        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                require(!entry.isDirectory) { "Unexpected directory entry in backup archive: '$name'" }
                val bytes = readBoundedBytes(zip, MAX_ENTRY_BYTES)
                when {
                    name == MANIFEST_ENTRY -> manifestJson = bytes.toString(Charsets.UTF_8)
                    name == DATA_ENTRY -> dataJson = bytes.toString(Charsets.UTF_8)
                    isSafeReceiptRelativePath(name) -> receiptImages[name] = bytes
                    else -> throw IllegalArgumentException("Unexpected or unsafe entry in backup archive: '$name'")
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val manifestText = manifestJson ?: throw IllegalArgumentException("Backup archive is missing $MANIFEST_ENTRY.")
        val dataText = dataJson ?: throw IllegalArgumentException("Backup archive is missing $DATA_ENTRY.")

        val manifest = BackupJsonCodec.decodeManifest(manifestText)
        val data = BackupJsonCodec.decodeData(dataText)
        return DecodedBackupArchive(
            manifest = manifest,
            data = data,
            receiptImages = receiptImages,
        )
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun readBoundedBytes(input: ZipInputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("Backup archive entry exceeds safety size limit.")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    companion object {
        const val MANIFEST_ENTRY = "manifest.json"
        const val DATA_ENTRY = "data.json"
        private const val MAX_ENTRY_BYTES = 50 * 1024 * 1024 // 50 MB safety bound per entry
        private val SAFE_RECEIPT_PATH_REGEX = Regex("^receipts/[A-Za-z0-9._-]+$")

        fun isSafeReceiptRelativePath(path: String): Boolean =
            SAFE_RECEIPT_PATH_REGEX.matches(path) && !path.contains("..")

        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString(separator = "") { b -> "%02x".format(b.toInt() and 0xFF) }
        }
    }
}
