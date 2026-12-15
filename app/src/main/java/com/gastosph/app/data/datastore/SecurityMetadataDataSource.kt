package com.gastosph.app.data.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.gastosph.app.core.security.PinAttemptState
import com.gastosph.app.core.security.PinHashRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Stores non-plaintext authentication metadata (spec §21.12):
 * - Salted PBKDF2 PIN verifier (`salt`, `hash`, `iterations`)
 * - Security configuration version
 * - Failed-attempt counter and temporary lockout timestamp
 *
 * Plaintext PINs, backup passwords, and raw database encryption keys are NEVER stored here.
 */
@Singleton
class SecurityMetadataDataSource @Inject constructor(
    @SecurityMetadataDataStore private val dataStore: DataStore<Preferences>,
) {
    val hasPinConfiguredFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_PIN_SALT_B64] != null && prefs[KEY_PIN_HASH_B64] != null
    }

    val attemptStateFlow: Flow<PinAttemptState> = dataStore.data.map { prefs ->
        PinAttemptState(
            failedAttempts = prefs[KEY_FAILED_ATTEMPTS] ?: 0,
            lockoutUntilEpochMillis = prefs[KEY_LOCKOUT_UNTIL_MILLIS] ?: 0L,
        )
    }

    suspend fun readPinHashRecord(): PinHashRecord? {
        val prefs = dataStore.data.first()
        val saltB64 = prefs[KEY_PIN_SALT_B64] ?: return null
        val hashB64 = prefs[KEY_PIN_HASH_B64] ?: return null
        val iterations = prefs[KEY_PIN_ITERATIONS] ?: return null
        return PinHashRecord(
            salt = Base64.getDecoder().decode(saltB64),
            hash = Base64.getDecoder().decode(hashB64),
            iterations = iterations,
        )
    }

    suspend fun savePinHashRecord(record: PinHashRecord) {
        val encoder = Base64.getEncoder()
        dataStore.edit { prefs ->
            prefs[KEY_SECURITY_VERSION] = CURRENT_SECURITY_VERSION
            prefs[KEY_PIN_SALT_B64] = encoder.encodeToString(record.salt)
            prefs[KEY_PIN_HASH_B64] = encoder.encodeToString(record.hash)
            prefs[KEY_PIN_ITERATIONS] = record.iterations
            prefs[KEY_FAILED_ATTEMPTS] = 0
            prefs[KEY_LOCKOUT_UNTIL_MILLIS] = 0L
        }
    }

    suspend fun saveAttemptState(state: PinAttemptState) {
        dataStore.edit { prefs ->
            prefs[KEY_FAILED_ATTEMPTS] = state.failedAttempts
            prefs[KEY_LOCKOUT_UNTIL_MILLIS] = state.lockoutUntilEpochMillis
        }
    }

    private companion object {
        const val CURRENT_SECURITY_VERSION = 1

        val KEY_SECURITY_VERSION = intPreferencesKey("security_config_version")
        val KEY_PIN_SALT_B64 = stringPreferencesKey("pin_salt_b64")
        val KEY_PIN_HASH_B64 = stringPreferencesKey("pin_hash_b64")
        val KEY_PIN_ITERATIONS = intPreferencesKey("pin_iterations")
        val KEY_FAILED_ATTEMPTS = intPreferencesKey("pin_failed_attempts")
        val KEY_LOCKOUT_UNTIL_MILLIS = longPreferencesKey("pin_lockout_until_millis")
    }
}
