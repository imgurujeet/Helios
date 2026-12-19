package ai.achaialabs.helios.heliosApp.data.local

import ai.achaialabs.helios.heliosApp.data.datastore.DataStoreProvider
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Clock


enum class NavigationStyle {
    MATERIAL,
    FLOATING
}
class AppPreference(
    dataStoreProvider: DataStoreProvider
) {
    // Grab the platform-specific DataStore from the provider
    private val dataStore = dataStoreProvider.getDataStore()

    /** The one DataStore for helios_prefs; share it (a second instance on the file crashes). */
    val store: DataStore<Preferences> get() = dataStore

    private val themeKey = booleanPreferencesKey("is_dark_theme")
    private val navigationStyleKey =
        stringPreferencesKey("navigation_style")

    private val adFreeUntilKey =
        longPreferencesKey("ad_free_until")


    val themeFlow: Flow<Boolean?> = dataStore.data.map { preferences ->
        preferences[themeKey]
    }

    private val lastNotificationPromptTimeKey =
        longPreferencesKey("last_notification_prompt_time")

    val lastNotificationPromptTimeFlow: Flow<Long> =
        dataStore.data.map { preferences ->
            preferences[lastNotificationPromptTimeKey] ?: 0L
        }


    val adFreeUntilFlow: Flow<Long> =
        dataStore.data.map { preferences ->
            preferences[adFreeUntilKey] ?: 0L
        }



    suspend fun saveAdFreeUntil(timestamp: Long) {
        dataStore.edit { preferences ->
            preferences[adFreeUntilKey] = timestamp
        }
    }

    suspend fun clearAdFreeUntil() {
        dataStore.edit { preferences ->
            preferences.remove(adFreeUntilKey)
        }
    }


    suspend fun saveTheme(isDark: Boolean) {
        dataStore.edit { preferences ->
            preferences[themeKey] = isDark
        }
    }

    val navigationStyleFlow: Flow<NavigationStyle> =
        dataStore.data.map { preferences ->
            NavigationStyle.valueOf(
                preferences[navigationStyleKey]
                    ?: NavigationStyle.FLOATING.name
            )
        }


    suspend fun saveNavigationStyle(style: NavigationStyle) {
        dataStore.edit { preferences ->
            preferences[navigationStyleKey] = style.name
        }
    }




    suspend fun saveLastNotificationPromptTime() {
        dataStore.edit { preferences ->
            preferences[lastNotificationPromptTimeKey] =
                Clock.System.now().toEpochMilliseconds()
        }
    }

    suspend fun resetLastNotificationPromptTime() {
        dataStore.edit { preferences ->
            preferences[lastNotificationPromptTimeKey] = 0L
        }
    }

    fun shouldShowPrompt(
        lastPromptTime: Long,
        permissionGranted: Boolean
    ): Boolean {

        if (permissionGranted) return false

        if (lastPromptTime == 0L) return true

        val twentyFourHours =
            24 * 60 * 60 * 1000L

        return Clock.System.now().toEpochMilliseconds() - lastPromptTime >= twentyFourHours
    }
}