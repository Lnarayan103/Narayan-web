package com.example.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.common.ThemeMode
import com.example.common.ThemePreferencesStore
import com.example.common.narayanPreferencesDataStore
import com.example.database.BrowserSettingsDao
import com.example.database.BrowserSettingsEntity
import com.example.network.NarayanApiClientFactory
import com.example.search.FallbackSearchProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import java.io.IOException

data class BrowserSettings(
    val searchServerUrl: String = "",
    val fallbackProvider: FallbackSearchProvider = FallbackSearchProvider.DUCKDUCKGO,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val blockThirdPartyCookies: Boolean = true,
    val trackingProtectionEnabled: Boolean = true
)

interface SettingsRepository {
    val settings: Flow<BrowserSettings>
    suspend fun updateSearchServerUrl(rawUrl: String): Result<String>
    suspend fun updateFallbackProvider(provider: FallbackSearchProvider)
    suspend fun updateThemeMode(mode: ThemeMode)
}

class RoomSettingsRepository(
    private val context: Context,
    private val browserSettingsDao: BrowserSettingsDao,
    private val themePreferences: ThemePreferencesStore
) : SettingsRepository {

    private val fallbackProviderKey = stringPreferencesKey("fallback_search_provider")

    private val fallbackProviderFlow: Flow<FallbackSearchProvider> =
        context.narayanPreferencesDataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(androidx.datastore.preferences.core.emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { prefs -> FallbackSearchProvider.fromKey(prefs[fallbackProviderKey]) }

    override val settings: Flow<BrowserSettings> = combine(
        browserSettingsDao.observeSettings(),
        fallbackProviderFlow,
        themePreferences.themeMode
    ) { entity, fallback, theme ->
        BrowserSettings(
            searchServerUrl = entity?.searchServerUrl.orEmpty(),
            fallbackProvider = fallback,
            themeMode = theme,
            blockThirdPartyCookies = entity?.blockThirdPartyCookies ?: true,
            trackingProtectionEnabled = entity?.trackingProtectionEnabled ?: true
        )
    }

    override suspend fun updateSearchServerUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        val validated = if (trimmed.isEmpty()) {
            ""
        } else {
            NarayanApiClientFactory.normalizeServerBaseUrl(trimmed)?.removeSuffix("/")
                ?: return Result.failure(
                    IllegalArgumentException("Server URL must start with https:// or http:// and include a valid host.")
                )
        }

        val current = browserSettingsDao.observeSettings().firstOrNull()
        val updated = (current ?: BrowserSettingsEntity()).copy(
            id = BrowserSettingsEntity.SINGLETON_ID,
            searchServerUrl = validated,
            updatedAt = System.currentTimeMillis()
        )
        browserSettingsDao.upsert(updated)
        return Result.success(validated)
    }

    override suspend fun updateFallbackProvider(provider: FallbackSearchProvider) {
        context.narayanPreferencesDataStore.edit { prefs ->
            prefs[fallbackProviderKey] = provider.storageKey
        }
    }

    override suspend fun updateThemeMode(mode: ThemeMode) {
        themePreferences.setThemeMode(mode)
        val current = browserSettingsDao.observeSettings().firstOrNull()
        val updated = (current ?: BrowserSettingsEntity()).copy(
            id = BrowserSettingsEntity.SINGLETON_ID,
            themeMode = mode.storageKey,
            updatedAt = System.currentTimeMillis()
        )
        browserSettingsDao.upsert(updated)
    }
}
