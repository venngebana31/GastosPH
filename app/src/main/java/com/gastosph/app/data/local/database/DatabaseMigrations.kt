package com.gastosph.app.data.local.database

import androidx.room.migration.Migration

/**
 * Central registry of Room schema migrations (spec §26, NFR-DATA-003).
 *
 * Destructive migrations (`fallbackToDestructiveMigration`) are intentionally NEVER
 * configured for production data. Every future schema version increment must add a
 * verified [Migration] here and a corresponding `MigrationTestHelper` test.
 */
object DatabaseMigrations {
    val ALL_MIGRATIONS: Array<Migration> = emptyArray()
}
