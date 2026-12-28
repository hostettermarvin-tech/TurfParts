package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

private val Context.adminDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "turfparts_prefs"
)

class AdminPreferences(private val context: Context) {

    private object Keys {
        val PIN_HASH = stringPreferencesKey("admin_pin_hash")
        val PIN_SALT = stringPreferencesKey("admin_pin_salt")
        val IS_DEFAULT_PIN = booleanPreferencesKey("is_default_pin")
        val RECENT_UNITS = stringPreferencesKey("recent_units")
        val HAS_SEEDED = booleanPreferencesKey("has_seeded_v1")
        val HAS_SEEDED_TEMP_V2 = booleanPreferencesKey("has_seeded_temp_v2")
        val DARK_MODE = booleanPreferencesKey("dark_mode")

        // Reserved for v2 self-hosted company server integration
        val STORAGE_MODE = stringPreferencesKey("storage_mode")
        val SERVER_URL = stringPreferencesKey("server_url")
        val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
    }

    val isDefaultPinFlow: Flow<Boolean> = context.adminDataStore.data.map { prefs ->
        prefs[Keys.IS_DEFAULT_PIN] ?: true
    }

    val recentUnitsFlow: Flow<List<String>> = context.adminDataStore.data.map { prefs ->
        prefs[Keys.RECENT_UNITS]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()
    }

    val hasSeededFlow: Flow<Boolean> = context.adminDataStore.data.map { prefs ->
        prefs[Keys.HAS_SEEDED] ?: false
    }

    val hasSeededTempV2Flow: Flow<Boolean> = context.adminDataStore.data.map { prefs ->
        prefs[Keys.HAS_SEEDED_TEMP_V2] ?: false
    }

    val darkModeFlow: Flow<Boolean> = context.adminDataStore.data.map { prefs ->
        prefs[Keys.DARK_MODE] ?: false
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.adminDataStore.edit { editable ->
            editable[Keys.DARK_MODE] = enabled
        }
    }

    suspend fun ensureInitialized() {
        val prefs = context.adminDataStore.data.first()
        if (prefs[Keys.PIN_HASH] == null || prefs[Keys.PIN_SALT] == null) {
            val salt = generateSalt()
            val hash = hashPin("1234", salt)
            context.adminDataStore.edit { editable ->
                editable[Keys.PIN_SALT] = salt
                editable[Keys.PIN_HASH] = hash
                editable[Keys.IS_DEFAULT_PIN] = true
                editable[Keys.STORAGE_MODE] = "LOCAL_ONLY_V1"
            }
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        ensureInitialized()
        val prefs = context.adminDataStore.data.first()
        val salt = prefs[Keys.PIN_SALT] ?: return false
        val expectedHash = prefs[Keys.PIN_HASH] ?: return false
        return hashPin(pin, salt) == expectedHash
    }

    suspend fun updatePin(newPin: String) {
        val salt = generateSalt()
        val hash = hashPin(newPin, salt)
        context.adminDataStore.edit { editable ->
            editable[Keys.PIN_SALT] = salt
            editable[Keys.PIN_HASH] = hash
            editable[Keys.IS_DEFAULT_PIN] = false
        }
    }

    suspend fun recordRecentUnit(unitNumber: String) {
        val cleaned = unitNumber.trim()
        if (cleaned.isEmpty()) return
        context.adminDataStore.edit { editable ->
            val current = editable[Keys.RECENT_UNITS]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && it != cleaned }
                ?: emptyList()
            editable[Keys.RECENT_UNITS] = (listOf(cleaned) + current).take(6).joinToString(",")
        }
    }

    suspend fun markSeeded() {
        context.adminDataStore.edit { it[Keys.HAS_SEEDED] = true }
    }

    suspend fun markTempSeeded() {
        context.adminDataStore.edit { it[Keys.HAS_SEEDED_TEMP_V2] = true }
    }

    suspend fun clearRecentUnits() {
        context.adminDataStore.edit { it.remove(Keys.RECENT_UNITS) }
    }

    private fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$pin".toByteArray(Charsets.UTF_8)
        return digest.digest(input).joinToString("") { "%02x".format(it) }
    }
}
