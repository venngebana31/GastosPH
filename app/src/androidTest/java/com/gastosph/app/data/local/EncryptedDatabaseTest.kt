package com.gastosph.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gastosph.app.data.local.database.GastosDatabase
import com.gastosph.app.data.local.entity.WalletEntity
import com.gastosph.app.data.local.entity.WalletType
import kotlinx.coroutines.test.runTest
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verifies SQLCipher encryption at rest on device/emulator (NFR-SEC-002, OD-015):
 * - Raw database file does not expose the plaintext SQLite header.
 * - Reopening with the correct passphrase restores data intact.
 * - Reopening with a wrong passphrase fails.
 */
@RunWith(AndroidJUnit4::class)
class EncryptedDatabaseTest {

    private lateinit var context: Context
    private val dbName = "test_encrypted_gastosph.db"

    @Before
    fun setUp() {
        System.loadLibrary("sqlcipher")
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    @Test
    fun sqlCipherEncryptsDatabaseAtRestAndRejectsWrongPassphrase() = runTest {
        val correctPassphrase = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
            .toByteArray(Charsets.US_ASCII)
        val wrongPassphrase = "fedcba9876543210fedcba9876543210fedcba9876543210fedcba9876543210"
            .toByteArray(Charsets.US_ASCII)

        val db1 = Room.databaseBuilder(context, GastosDatabase::class.java, dbName)
            .openHelperFactory(SupportOpenHelperFactory(correctPassphrase.copyOf()))
            .build()
        val insertedId = db1.walletDao().insert(
            WalletEntity(
                name = "Encrypted Wallet",
                type = WalletType.CASH,
                currencyCode = "PHP",
                openingBalanceMinor = 50_000L,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        db1.close()

        // Verify raw file on disk is NOT plaintext SQLite
        val dbFile = context.getDatabasePath(dbName)
        assertTrue(dbFile.exists() && dbFile.length() > 16)
        val header = dbFile.inputStream().use { stream ->
            ByteArray(16).also { stream.read(it) }
        }
        assertFalse(
            "Encrypted database must not start with plaintext SQLite header",
            String(header, Charsets.US_ASCII).startsWith("SQLite format 3"),
        )

        // Verify reopening with correct passphrase succeeds
        val db2 = Room.databaseBuilder(context, GastosDatabase::class.java, dbName)
            .openHelperFactory(SupportOpenHelperFactory(correctPassphrase.copyOf()))
            .build()
        val loaded = db2.walletDao().getById(insertedId)
        assertEquals("Encrypted Wallet", loaded?.name)
        db2.close()

        // Verify reopening with wrong passphrase fails
        val dbWrong = Room.databaseBuilder(context, GastosDatabase::class.java, dbName)
            .openHelperFactory(SupportOpenHelperFactory(wrongPassphrase))
            .build()
        var failed = false
        try {
            dbWrong.walletDao().getById(insertedId)
        } catch (_: Exception) {
            failed = true
        } finally {
            dbWrong.close()
        }
        assertTrue("Opening encrypted DB with wrong passphrase must fail", failed)
    }
}
