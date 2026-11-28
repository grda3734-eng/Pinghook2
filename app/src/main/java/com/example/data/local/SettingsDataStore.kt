package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AccentOption
import com.example.data.model.DnsProtocol
import com.example.data.model.LanguageOption
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pinghook_settings")

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentOption: AccentOption = AccentOption.NEON_GREEN,
    val languageOption: LanguageOption = LanguageOption.AUTO,
    val defaultProtocol: DnsProtocol = DnsProtocol.DOH,
    val lowLatencyWifiEnabled: Boolean = true,
    val autoNetworkSwitchEnabled: Boolean = true,
    val lastActivePackageName: String = ""
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val DEFAULT_PROTOCOL = stringPreferencesKey("default_protocol")
        val LOW_LATENCY_WIFI = booleanPreferencesKey("low_latency_wifi")
        val AUTO_NETWORK_SWITCH = booleanPreferencesKey("auto_network_switch")
        val LAST_ACTIVE_PACKAGE = stringPreferencesKey("last_active_package")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            accentOption = AccentOption.fromKey(prefs[Keys.ACCENT_COLOR]),
            languageOption = LanguageOption.fromCode(prefs[Keys.LANGUAGE_CODE]),
            defaultProtocol = DnsProtocol.fromKey(prefs[Keys.DEFAULT_PROTOCOL]),
            lowLatencyWifiEnabled = prefs[Keys.LOW_LATENCY_WIFI] ?: true,
            autoNetworkSwitchEnabled = prefs[Keys.AUTO_NETWORK_SWITCH] ?: true,
            lastActivePackageName = prefs[Keys.LAST_ACTIVE_PACKAGE].orEmpty()
        )
    }

    suspend fun getCurrentSettings(): UserSettings = settingsFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.storageKey }
    }

    suspend fun setAccentOption(accent: AccentOption) {
        context.dataStore.edit { it[Keys.ACCENT_COLOR] = accent.storageKey }
    }

    suspend fun setLanguageOption(language: LanguageOption) {
        context.dataStore.edit { it[Keys.LANGUAGE_CODE] = language.code }
    }

    suspend fun setDefaultProtocol(protocol: DnsProtocol) {
        context.dataStore.edit { it[Keys.DEFAULT_PROTOCOL] = protocol.storageKey }
    }

    suspend fun setLowLatencyWifiEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOW_LATENCY_WIFI] = enabled }
    }

    suspend fun setAutoNetworkSwitchEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_NETWORK_SWITCH] = enabled }
    }

    suspend fun setLastActivePackageName(packageName: String) {
        context.dataStore.edit { it[Keys.LAST_ACTIVE_PACKAGE] = packageName }
    }
}
