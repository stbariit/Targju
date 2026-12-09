package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by
  preferencesDataStore(name = "pulsestream_settings")

data class AppSettings(
  val backendUrl: String = DEFAULT_BACKEND_URL,
  val themeMode: ThemeMode = ThemeMode.DARK,
  val autoplayEnabled: Boolean = true,
  val preferredQuality: String = "720p",
) {
  companion object {
    const val DEFAULT_BACKEND_URL = "http://10.0.2.2:8000"
  }
}

class SettingsRepository(private val context: Context) {
  private object Keys {
    val BACKEND_URL = stringPreferencesKey("backend_url")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val AUTOPLAY_ENABLED = booleanPreferencesKey("autoplay_enabled")
    val PREFERRED_QUALITY = stringPreferencesKey("preferred_quality")
  }

  val settingsFlow: Flow<AppSettings> =
    context.dataStore.data.map { prefs ->
      val url = prefs[Keys.BACKEND_URL] ?: AppSettings.DEFAULT_BACKEND_URL
      val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
      val themeMode =
        runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.DARK)
      val autoplay = prefs[Keys.AUTOPLAY_ENABLED] ?: true
      val quality = prefs[Keys.PREFERRED_QUALITY] ?: "720p"
      AppSettings(
        backendUrl = url,
        themeMode = themeMode,
        autoplayEnabled = autoplay,
        preferredQuality = quality,
      )
    }

  suspend fun setBackendUrl(url: String) {
    context.dataStore.edit { prefs -> prefs[Keys.BACKEND_URL] = url.trim() }
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.dataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setAutoplayEnabled(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.AUTOPLAY_ENABLED] = enabled }
  }

  suspend fun setPreferredQuality(quality: String) {
    context.dataStore.edit { prefs -> prefs[Keys.PREFERRED_QUALITY] = quality }
  }
}
