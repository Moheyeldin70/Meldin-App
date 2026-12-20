package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.localization.SupportedLanguages
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "meldin_prefs")

class PreferencesManager(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val COUNTRY_CODE = stringPreferencesKey("country_code")
        val LOCATION_DISCOVERY_ENABLED = booleanPreferencesKey("location_discovery_enabled")
        val USER_INTERESTS = stringSetPreferencesKey("user_interests")
        val INITIAL_PERMISSIONS_REQUESTED = booleanPreferencesKey("initial_permissions_requested")
    }

    val themePreference: Flow<ThemePreference> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemePreference.SYSTEM.name
        ThemePreference.entries.firstOrNull { it.name == raw } ?: ThemePreference.SYSTEM
    }

    val languageCode: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.LANGUAGE_CODE] ?: defaultDeviceLanguageCode()
    }

    val countryCode: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.COUNTRY_CODE] ?: ""
    }

    val locationDiscoveryEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.LOCATION_DISCOVERY_ENABLED] ?: false
    }

    val userInterests: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.USER_INTERESTS] ?: emptySet()
    }

    val initialPermissionsRequested: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.INITIAL_PERMISSIONS_REQUESTED] ?: false
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = preference.name
        }
    }

    suspend fun setLanguageCode(code: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE_CODE] = code
        }
    }

    suspend fun setCountryCode(code: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.COUNTRY_CODE] = code.trim().uppercase()
        }
    }

    suspend fun setLocationDiscoveryEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LOCATION_DISCOVERY_ENABLED] = enabled
        }
    }

    suspend fun setUserInterests(interests: Set<String>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_INTERESTS] = interests
        }
    }

    suspend fun setInitialPermissionsRequested(requested: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.INITIAL_PERMISSIONS_REQUESTED] = requested
        }
    }

    private fun defaultDeviceLanguageCode(): String {
        val deviceLang = Locale.getDefault().language
        return if (SupportedLanguages.any { it.code == deviceLang }) deviceLang else "en"
    }
}
