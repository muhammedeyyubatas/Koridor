package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.engine.BoardTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.koridorDataStore: DataStore<Preferences> by preferencesDataStore(name = "koridor_prefs")

data class LocalUserPrefs(
    val displayName: String = "Oyuncu",
    val selectedTheme: BoardTheme = BoardTheme.CLASSIC_WOOD,
    val hostedWebBaseUrl: String = ""
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val SELECTED_THEME = stringPreferencesKey("selected_theme")
        val HOSTED_WEB_BASE_URL = stringPreferencesKey("hosted_web_base_url")
    }

    val prefsFlow: Flow<LocalUserPrefs> = context.koridorDataStore.data.map { prefs ->
        LocalUserPrefs(
            displayName = prefs[Keys.DISPLAY_NAME]?.takeIf { it.isNotBlank() } ?: "Oyuncu",
            selectedTheme = BoardTheme.fromRaw(prefs[Keys.SELECTED_THEME]),
            hostedWebBaseUrl = prefs[Keys.HOSTED_WEB_BASE_URL].orEmpty()
        )
    }

    suspend fun setDisplayName(name: String) {
        val clean = name.trim().take(24).ifBlank { "Oyuncu" }
        context.koridorDataStore.edit { it[Keys.DISPLAY_NAME] = clean }
    }

    suspend fun setSelectedTheme(theme: BoardTheme) {
        context.koridorDataStore.edit { it[Keys.SELECTED_THEME] = theme.name }
    }

    suspend fun setHostedWebBaseUrl(url: String) {
        val clean = url.trim().trimEnd('/').take(300)
        context.koridorDataStore.edit { it[Keys.HOSTED_WEB_BASE_URL] = clean }
    }
}
