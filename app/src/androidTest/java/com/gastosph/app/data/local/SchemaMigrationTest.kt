package com.gastosph.app.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gastosph.app.data.local.database.DatabaseMigrations
import com.gastosph.app.data.local.database.GastosDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Room schema & migration verification harness (spec §26, Acceptance Criterion 16).
 *
 * Validates that exported schema v1 creates cleanly via [MigrationTestHelper] and runs
 * [DatabaseMigrations.ALL_MIGRATIONS] against future versions when added.
 */
@RunWith(AndroidJUnit4::class)
class SchemaMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        GastosDatabase::class.java,
    )

    @Test
    fun exportedSchemaV1CreatesAndValidatesCleanly() {
        helper.createDatabase(TEST_DB, 1).use { db ->
            db.execSQL(
                """
                INSERT INTO wallets (
                    id, name, type, currency_code, opening_balance_minor,
                    description, is_archived, created_at, updated_at
                ) VALUES (1, 'Cash', 'CASH', 'PHP', 50000, NULL, 0, 1000, 1000)
                """.trimIndent(),
            )
            db.query("SELECT opening_balance_minor FROM wallets WHERE id = 1").use { cursor ->
                cursor.moveToFirst()
                assertEquals(50_000L, cursor.getLong(0))
            }
        }

        // Validate opening at current schema version with all registered migrations.
        helper.runMigrationsAndValidate(
            TEST_DB,
            GastosDatabase.SCHEMA_VERSION,
            true,
            *DatabaseMigrations.ALL_MIGRATIONS,
        ).close()
    }

    companion object {
        private const val TEST_DB = "gastosph_migration_test.db"
    }
}
