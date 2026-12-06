package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.bookmarks.BookmarkItem
import com.example.bookmarks.BookmarkRepository
import com.example.browser.BrowserScreen
import com.example.browser.BrowserViewModel
import com.example.common.ThemeMode
import com.example.common.ThemePreferencesStore
import com.example.database.DownloadStatus
import com.example.design.NarayanBrowserTheme
import com.example.downloads.DownloadExecutor
import com.example.downloads.DownloadItem
import com.example.downloads.DownloadRepository
import com.example.downloads.EnqueueDownloadResult
import com.example.downloads.PendingDownloadRequest
import com.example.downloads.SystemDownloadState
import com.example.history.HistoryItem
import com.example.history.HistoryRepository
import com.example.history.SearchHistoryItem
import com.example.privacy.UrlNavigationPolicy
import com.example.search.FallbackSearchProvider
import com.example.search.NarayanSearchRepository
import com.example.search.SearchCategory
import com.example.search.SearchQueryRouter
import com.example.search.SearchUiResult
import com.example.search.ServerHealthStatus
import com.example.settings.BrowserSettings
import com.example.settings.SettingsRepository
import com.example.tabs.BrowserTab
import com.example.tabs.TabPersistenceRepository
import com.example.tabs.WebViewSessionStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app name matches Narayan Browser`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Narayan Browser", appName)
    }

    @Test
    fun `home screen renders and tab switcher creates new tab`() {
        val policy = UrlNavigationPolicy(SearchQueryRouter())
        val themeStore = object : ThemePreferencesStore {
            private val state = MutableStateFlow(ThemeMode.SYSTEM)
            override val themeMode: Flow<ThemeMode> = state
            override suspend fun setThemeMode(mode: ThemeMode) {
                state.value = mode
            }
        }
        val emptyBookmarks = object : BookmarkRepository {
            override fun observeBookmarks(): Flow<List<BookmarkItem>> = flowOf(emptyList())
            override fun searchBookmarks(query: String): Flow<List<BookmarkItem>> = flowOf(emptyList())
            override fun observeIsBookmarked(url: String): Flow<Boolean> = flowOf(false)
            override suspend fun toggleBookmark(title: String, url: String): Boolean = true
            override suspend fun addOrUpdateBookmark(title: String, url: String, folder: String) = Unit
            override suspend fun updateBookmark(id: Long, title: String, url: String, folder: String) = Unit
            override suspend fun deleteBookmark(id: Long) = Unit
        }
        val emptyHistory = object : HistoryRepository {
            override fun observeHistory(): Flow<List<HistoryItem>> = flowOf(emptyList())
            override fun searchHistory(query: String): Flow<List<HistoryItem>> = flowOf(emptyList())
            override fun observeRecentSearches(): Flow<List<SearchHistoryItem>> = flowOf(emptyList())
            override suspend fun recordVisit(title: String, url: String, isPrivate: Boolean) = Unit
            override suspend fun recordSearch(query: String, isPrivate: Boolean, category: String) = Unit
            override suspend fun deleteHistoryItem(id: Long) = Unit
            override suspend fun clearBrowsingHistory() = Unit
            override suspend fun deleteSearchItem(id: Long) = Unit
            override suspend fun clearSearchHistory() = Unit
        }
        val emptyDownloads = object : DownloadRepository {
            override fun observeDownloads(): Flow<List<DownloadItem>> = flowOf(emptyList())
            override suspend fun getActiveDownloads(): List<DownloadItem> = emptyList()
            override suspend fun recordDownload(
                systemDownloadId: Long,
                fileName: String,
                url: String,
                mimeType: String,
                contentLength: Long,
                status: DownloadStatus
            ): Long = 1L
            override suspend fun updateDownloadStatus(id: Long, status: DownloadStatus, localUri: String?) = Unit
            override suspend fun deleteDownloadRecord(id: Long) = Unit
            override suspend fun clearAllRecords() = Unit
        }
        val noopTabPersistence = object : TabPersistenceRepository {
            override suspend fun restoreStandardTabs(): List<BrowserTab> = emptyList()
            override suspend fun persistStandardTabs(tabs: List<BrowserTab>) = Unit
        }
        val noopDownloadExecutor = object : DownloadExecutor {
            override fun buildPendingRequest(
                url: String,
                userAgent: String,
                contentDisposition: String,
                mimeType: String,
                contentLength: Long,
                isPrivateTab: Boolean
            ): PendingDownloadRequest? = null
            override fun enqueueDownload(request: PendingDownloadRequest): EnqueueDownloadResult =
                EnqueueDownloadResult(-1L, request.suggestedFileName, "Disabled in test")
            override fun queryDownloadState(systemDownloadId: Long): SystemDownloadState? = null
            override fun openDownloadedFile(item: DownloadItem): Boolean = false
            override fun cancelSystemDownload(systemDownloadId: Long) = Unit
        }
        val noopSearchRepo = object : NarayanSearchRepository {
            override suspend fun search(
                serverBaseUrl: String,
                query: String,
                category: SearchCategory,
                page: Int
            ): SearchUiResult = SearchUiResult.ServerNotConfigured(query, category)
            override suspend fun fetchSuggestions(serverBaseUrl: String, query: String): List<String> = emptyList()
            override suspend fun testServerConnection(serverBaseUrl: String): ServerHealthStatus =
                ServerHealthStatus.Unreachable("Disabled in test")
        }
        val noopSettingsRepo = object : SettingsRepository {
            private val flow = MutableStateFlow(BrowserSettings())
            override val settings: Flow<BrowserSettings> = flow
            override suspend fun updateSearchServerUrl(rawUrl: String): Result<String> = Result.success(rawUrl)
            override suspend fun updateFallbackProvider(provider: FallbackSearchProvider) = Unit
            override suspend fun updateThemeMode(mode: ThemeMode) = Unit
        }

        val viewModel = BrowserViewModel(
            navigationPolicy = policy,
            themePreferences = themeStore,
            bookmarkRepository = emptyBookmarks,
            historyRepository = emptyHistory,
            downloadRepository = emptyDownloads,
            tabPersistenceRepository = noopTabPersistence,
            downloadExecutor = noopDownloadExecutor,
            narayanSearchRepository = noopSearchRepo,
            settingsRepository = noopSettingsRepo
        )
        val sessionStore = WebViewSessionStore(policy)

        composeTestRule.setContent {
            NarayanBrowserTheme(themeMode = ThemeMode.LIGHT) {
                BrowserScreen(
                    viewModel = viewModel,
                    sessionStore = sessionStore
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("address_bar_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_search_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tabs_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_tabs_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tab_switcher_screen").assertIsDisplayed()

        composeTestRule.onNodeWithTag("tab_switcher_new_tab_fab").performClick()
        composeTestRule.waitForIdle()

        assertEquals(2, viewModel.uiState.value.tabs.size)
        sessionStore.destroyAll()
    }
}
