package com.example.common

import android.content.Context
import com.example.bookmarks.BookmarkRepository
import com.example.bookmarks.RoomBookmarkRepository
import com.example.database.NarayanDatabase
import com.example.downloads.BrowserDownloadManager
import com.example.downloads.DownloadExecutor
import com.example.downloads.DownloadRepository
import com.example.downloads.RoomDownloadRepository
import com.example.history.HistoryRepository
import com.example.history.RoomHistoryRepository
import com.example.network.NarayanApiClientFactory
import com.example.privacy.UrlNavigationPolicy
import com.example.search.NarayanSearchRepository
import com.example.search.RemoteNarayanSearchRepository
import com.example.search.SearchQueryRouter
import com.example.settings.RoomSettingsRepository
import com.example.settings.SettingsRepository
import com.example.tabs.RoomTabPersistenceRepository
import com.example.tabs.TabPersistenceRepository
import com.example.tabs.WebViewSessionStore

/**
 * Constructor-injection container wiring Phase 1, Phase 2, and Phase 3 dependencies:
 * Room database, repositories, Retrofit Narayan Search client, WebView session store,
 * and system DownloadManager.
 */
class AppContainer(appContext: Context) {
    val database: NarayanDatabase = NarayanDatabase.getInstance(appContext)
    val searchQueryRouter: SearchQueryRouter = SearchQueryRouter()
    val urlNavigationPolicy: UrlNavigationPolicy = UrlNavigationPolicy(searchQueryRouter)
    val themePreferences: ThemePreferencesStore = DataStoreThemePreferences(appContext)
    val webViewSessionStore: WebViewSessionStore = WebViewSessionStore(urlNavigationPolicy)

    val bookmarkRepository: BookmarkRepository = RoomBookmarkRepository(database.bookmarkDao())
    val historyRepository: HistoryRepository = RoomHistoryRepository(
        historyDao = database.historyDao(),
        searchHistoryDao = database.searchHistoryDao()
    )
    val downloadRepository: DownloadRepository = RoomDownloadRepository(database.downloadDao())
    val tabPersistenceRepository: TabPersistenceRepository = RoomTabPersistenceRepository(
        browserTabDao = database.browserTabDao(),
        navigationPolicy = urlNavigationPolicy
    )
    val downloadExecutor: DownloadExecutor = BrowserDownloadManager(
        context = appContext,
        navigationPolicy = urlNavigationPolicy
    )

    val apiClientFactory: NarayanApiClientFactory = NarayanApiClientFactory()
    val narayanSearchRepository: NarayanSearchRepository = RemoteNarayanSearchRepository(
        apiClientFactory = apiClientFactory,
        navigationPolicy = urlNavigationPolicy
    )
    val settingsRepository: SettingsRepository = RoomSettingsRepository(
        context = appContext,
        browserSettingsDao = database.browserSettingsDao(),
        themePreferences = themePreferences
    )
}
