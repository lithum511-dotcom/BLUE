package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.blueChatDataStore by preferencesDataStore(name = "bluechat_prefs")

class PreferencesManager(private val context: Context) {
    private object Keys {
        val THEME_OVERRIDE_DARK = booleanPreferencesKey("theme_override_dark")
        val HAS_THEME_OVERRIDE = booleanPreferencesKey("has_theme_override")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
    }

    val darkThemePreference: Flow<Boolean?> = context.blueChatDataStore.data.map { prefs ->
        if (prefs[Keys.HAS_THEME_OVERRIDE] == true) {
            prefs[Keys.THEME_OVERRIDE_DARK] ?: true
        } else {
            null
        }
    }

    val appLockPinHash: Flow<String?> = context.blueChatDataStore.data.map { prefs ->
        if (prefs[Keys.APP_LOCK_ENABLED] == true) prefs[Keys.APP_LOCK_PIN_HASH] else null
    }

    val appLanguage: Flow<String> = context.blueChatDataStore.data.map { prefs ->
        prefs[Keys.APP_LANGUAGE] ?: "en"
    }

    suspend fun setThemeMode(dark: Boolean?) {
        context.blueChatDataStore.edit { prefs ->
            if (dark == null) {
                prefs[Keys.HAS_THEME_OVERRIDE] = false
            } else {
                prefs[Keys.HAS_THEME_OVERRIDE] = true
                prefs[Keys.THEME_OVERRIDE_DARK] = dark
            }
        }
    }

    suspend fun setAppLockPin(pinHash: String?) {
        context.blueChatDataStore.edit { prefs ->
            if (pinHash.isNullOrBlank()) {
                prefs[Keys.APP_LOCK_ENABLED] = false
                prefs.remove(Keys.APP_LOCK_PIN_HASH)
            } else {
                prefs[Keys.APP_LOCK_ENABLED] = true
                prefs[Keys.APP_LOCK_PIN_HASH] = pinHash
            }
        }
    }

    suspend fun setAppLanguage(lang: String) {
        val normalized = if (lang == "si") "si" else "en"
        context.blueChatDataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = normalized
        }
    }
}
