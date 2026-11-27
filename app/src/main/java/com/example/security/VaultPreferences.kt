package com.example.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.vaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "calc_vault_prefs")

data class CalcHistoryItem(
    val id: String,
    val expression: String,
    val result: String,
    val timestamp: Long
)

data class VaultSecurityConfig(
    val hasPinConfigured: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val pinLength: Int = 4,
    val autoLockMinutes: Int = 5,
    val biometricEnabled: Boolean = false,
    val autoLockOnBackground: Boolean = true,
    val blockScreenshots: Boolean = true,
    val lastBackupTimestamp: Long = 0L
)

class VaultPreferences(private val context: Context) {

    private object Keys {
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_LENGTH = intPreferencesKey("pin_length")
        val AUTO_LOCK_MINUTES = intPreferencesKey("auto_lock_minutes")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val AUTO_LOCK = booleanPreferencesKey("auto_lock_on_background")
        val BLOCK_SCREENSHOTS = booleanPreferencesKey("block_screenshots")
        val LAST_BACKUP = longPreferencesKey("last_backup_timestamp")
        val CACHED_UI_COPY_JSON = stringPreferencesKey("cached_ui_copy_json")
        val CALC_HISTORY_JSON = stringPreferencesKey("calc_history_json")
    }

    val configFlow: Flow<VaultSecurityConfig> = context.vaultDataStore.data.map { prefs ->
        val hash = prefs[Keys.PIN_HASH].orEmpty()
        val salt = prefs[Keys.PIN_SALT].orEmpty()
        VaultSecurityConfig(
            hasPinConfigured = hash.isNotBlank() && salt.isNotBlank(),
            pinHash = hash,
            pinSalt = salt,
            pinLength = prefs[Keys.PIN_LENGTH] ?: 4,
            autoLockMinutes = prefs[Keys.AUTO_LOCK_MINUTES] ?: 5,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            autoLockOnBackground = prefs[Keys.AUTO_LOCK] ?: true,
            blockScreenshots = prefs[Keys.BLOCK_SCREENSHOTS] ?: true,
            lastBackupTimestamp = prefs[Keys.LAST_BACKUP] ?: 0L
        )
    }

    val calcHistoryFlow: Flow<List<CalcHistoryItem>> = context.vaultDataStore.data.map { prefs ->
        val raw = prefs[Keys.CALC_HISTORY_JSON] ?: return@map emptyList()
        runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        CalcHistoryItem(
                            id = obj.optString("id"),
                            expression = obj.optString("expression"),
                            result = obj.optString("result"),
                            timestamp = obj.optLong("timestamp", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun addCalcHistory(expression: String, result: String) {
        context.vaultDataStore.edit { prefs ->
            val existing = runCatching {
                JSONArray(prefs[Keys.CALC_HISTORY_JSON] ?: "[]")
            }.getOrDefault(JSONArray())
            val next = JSONArray()
            next.put(
                JSONObject().apply {
                    put("id", "${System.currentTimeMillis()}-${(1000..9999).random()}")
                    put("expression", expression)
                    put("result", result)
                    put("timestamp", System.currentTimeMillis())
                }
            )
            val limit = minOf(existing.length(), 29)
            for (i in 0 until limit) {
                next.put(existing.getJSONObject(i))
            }
            prefs[Keys.CALC_HISTORY_JSON] = next.toString()
        }
    }

    suspend fun clearCalcHistory() {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.CALC_HISTORY_JSON] = "[]"
        }
    }

    val cachedUiCopyFlow: Flow<Map<String, String>> = context.vaultDataStore.data.map { prefs ->
        val raw = prefs[Keys.CACHED_UI_COPY_JSON] ?: return@map emptyMap()
        runCatching {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k, "")
                if (v.isNotEmpty()) result[k] = v
            }
            result
        }.getOrDefault(emptyMap())
    }

    suspend fun cacheUiCopyStrings(strings: Map<String, String>) {
        val json = JSONObject().apply {
            strings.forEach { (k, v) -> if (v.isNotEmpty()) put(k, v) }
        }.toString()
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.CACHED_UI_COPY_JSON] = json
        }
    }

    suspend fun savePin(hash: String, salt: String, length: Int) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.PIN_HASH] = hash
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.PIN_LENGTH] = length
        }
    }

    suspend fun resetPin() {
        context.vaultDataStore.edit { prefs ->
            prefs.remove(Keys.PIN_HASH)
            prefs.remove(Keys.PIN_SALT)
            prefs[Keys.PIN_LENGTH] = 4
        }
    }

    suspend fun setAutoLockMinutes(minutes: Int) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.AUTO_LOCK_MINUTES] = minutes
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_ENABLED] = enabled
        }
    }

    suspend fun setAutoLockEnabled(enabled: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.AUTO_LOCK] = enabled
        }
    }

    suspend fun setBlockScreenshots(enabled: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.BLOCK_SCREENSHOTS] = enabled
        }
    }

    suspend fun updateLastBackupTimestamp(timestamp: Long) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP] = timestamp
        }
    }
}
