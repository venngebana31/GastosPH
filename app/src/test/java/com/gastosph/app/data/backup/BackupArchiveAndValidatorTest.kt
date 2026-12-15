package com.gastosph.app.data.backup

import com.gastosph.app.core.backup.BackupCryptoContainer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupArchiveAndValidatorTest {

    private val codec = BackupArchiveCodec()
    private val validator = BackupValidator()

    private fun sampleArchive(): DecodedBackupArchive {
        val imageBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3)
        val relPath = "receipts/receipt_01.jpg"
        val data = BackupDataSnapshot(
            preferences = BackupPreferencesDto(fullName = "Juan", preferredCurrencyCode = "PHP"),
            wallets = listOf(BackupWalletDto(1L, "Cash", "CASH", "PHP", 100_000L, null, false, 1L, 1L)),
            categories = listOf(BackupCategoryDto(1L, "Food", "food", "EXPENSE", null, null, true, false, 1L, 1L)),
            transactions = listOf(BackupTransactionDto(1L, 1L, 1L, "EXPENSE", 15_000L, "PHP", "Lunch", 10L, 10L, 10L, false, null)),
            receipts = listOf(BackupReceiptDto(1L, 1L, "Cafe", "2026-12-15", 15_000L, "PHP", relPath, 10L, 10L)),
            receiptItems = listOf(BackupReceiptItemDto(1L, 1L, "Coffee", "1", 15_000L, 10L, 10L)),
            budgets = emptyList(),
            savingsGoals = emptyList(),
            savingsContributions = emptyList(),
            recurringSchedules = emptyList(),
            recurringOccurrences = emptyList(),
        )
        val manifest = BackupManifest(
            formatVersion = BackupCryptoContainer.FORMAT_VERSION,
            schemaVersion = 1,
            createdAtEpochMillis = 100L,
            currencyFractionDigits = mapOf("PHP" to 2),
            entityCounts = BackupEntityCounts(1, 1, 1, 1, 1, 0, 0, 0, 0, 0),
            receiptFiles = listOf(
                BackupReceiptFileEntry(relPath, imageBytes.size.toLong(), BackupArchiveCodec.sha256Hex(imageBytes)),
            ),
        )
        return DecodedBackupArchive(manifest, data, mapOf(relPath to imageBytes))
    }

    @Test
    fun `zip archive round-trips and passes full integrity validation`() {
        val original = sampleArchive()
        val zipBytes = codec.encodeZip(original.manifest, original.data, original.receiptImages)
        val decoded = codec.decodeZip(zipBytes)

        assertTrue(validator.validate(decoded).isSuccess)
        assertEquals(original.manifest, decoded.manifest)
        assertEquals(original.data, decoded.data)
        assertArrayEquals(
            original.receiptImages["receipts/receipt_01.jpg"],
            decoded.receiptImages["receipts/receipt_01.jpg"],
        )
    }

    @Test
    fun `validator rejects newer schema, count mismatch, broken FK, and corrupted receipt image`() {
        val base = sampleArchive()

        // Newer incompatible schema
        val newerSchema = base.copy(manifest = base.manifest.copy(schemaVersion = 99))
        assertTrue(validator.validate(newerSchema, maxSupportedSchemaVersion = 1).isFailure)

        // Entity count mismatch
        val badCounts = base.copy(manifest = base.manifest.copy(entityCounts = base.manifest.entityCounts.copy(wallets = 5)))
        assertTrue(validator.validate(badCounts).isFailure)

        // Broken FK (transaction references missing wallet 999)
        val brokenFk = base.copy(
            data = base.data.copy(
                transactions = listOf(base.data.transactions.first().copy(walletId = 999L)),
            ),
        )
        assertTrue(validator.validate(brokenFk).isFailure)

        // Corrupted receipt image bytes failing SHA-256 check
        val badImage = base.copy(
            receiptImages = mapOf("receipts/receipt_01.jpg" to byteArrayOf(1, 2, 3, 4, 5, 6, 7)),
        )
        assertTrue(validator.validate(badImage).isFailure)

        // Missing receipt image
        val missingImage = base.copy(receiptImages = emptyMap())
        assertTrue(validator.validate(missingImage).isFailure)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `zip decoder rejects path traversal entries`() {
        val maliciousZip = ByteArrayOutputStream().use { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("../evil.txt"))
                zip.write("boom".toByteArray())
                zip.closeEntry()
            }
            out.toByteArray()
        }
        codec.decodeZip(maliciousZip)
    }
}
