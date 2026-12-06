package com.example

import com.example.bookmarks.BookmarkItem
import com.example.bookmarks.BookmarkRepository
import com.example.browser.BrowserOverlay
import com.example.browser.BrowserUiEffect
import com.example.browser.BrowserViewModel
import com.example.common.ThemeMode
import com.example.common.ThemePreferencesStore
import com.example.database.DownloadStatus
import com.example.downloads.DownloadExecutor
import com.example.downloads.DownloadFilenameSanitizer
import com.example.downloads.DownloadItem
import com.example.downloads.DownloadRepository
import com.example.downloads.EnqueueDownloadResult
import com.example.downloads.PendingDownloadRequest
import com.example.downloads.SystemDownloadState
import com.example.history.HistoryItem
import com.example.history.HistoryRepository
import com.example.history.SearchHistoryItem
import com.example.network.NarayanApiClientFactory
import com.example.privacy.ConnectionSecurityState
import com.example.privacy.SslErrorDetails
import com.example.privacy.UrlNavigationPolicy
import com.example.search.FallbackSearchProvider
import com.example.search.NarayanSearchRepository
import com.example.search.SearchCategory
import com.example.search.SearchQueryRouter
import com.example.search.SearchResultItem
import com.example.search.SearchUiResult
import com.example.search.ServerHealthStatus
import com.example.search.SuggestionSource
import com.example.settings.BrowserSettings
import com.example.settings.SettingsRepository
import com.example.tabs.BrowserTab
import com.example.tabs.TabPersistenceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BrowserViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeThemeStore: FakeThemePreferencesStore
    private lateinit var fakeBookmarks: FakeBookmarkRepository
    private lateinit var fakeHistory: FakeHistoryRepository
    private lateinit var fakeDownloads: FakeDownloadRepository
    private lateinit var fakeTabPersistence: FakeTabPersistenceRepository
    private lateinit var fakeDownloadExecutor: FakeDownloadExecutor
    private lateinit var fakeSearchRepo: FakeNarayanSearchRepository
    private lateinit var fakeSettingsRepo: FakeSettingsRepository
    private lateinit var viewModel: BrowserViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeThemeStore = FakeThemePreferencesStore()
        fakeBookmarks = FakeBookmarkRepository()
        fakeHistory = FakeHistoryRepository()
        fakeDownloads = FakeDownloadRepository()
        fakeTabPersistence = FakeTabPersistenceRepository()
        fakeDownloadExecutor = FakeDownloadExecutor()
        fakeSearchRepo = FakeNarayanSearchRepository()
        fakeSettingsRepo = FakeSettingsRepository(fakeThemeStore)
        viewModel = BrowserViewModel(
            navigationPolicy = UrlNavigationPolicy(SearchQueryRouter()),
            themePreferences = fakeThemeStore,
            bookmarkRepository = fakeBookmarks,
            historyRepository = fakeHistory,
            downloadRepository = fakeDownloads,
            tabPersistenceRepository = fakeTabPersistence,
            downloadExecutor = fakeDownloadExecutor,
            narayanSearchRepository = fakeSearchRepo,
            settingsRepository = fakeSettingsRepo
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `starts with single home tab`() = runTest {
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(1, state.tabs.size)
        assertTrue(state.activeTab.isHome)
        assertFalse(state.activeTab.isPrivate)
        assertEquals(ConnectionSecurityState.HOME, state.activeTab.securityState)
    }

    @Test
    fun `submitting url loads page records history and updates navigation state`() = runTest {
        val emitted = mutableListOf<BrowserUiEffect>()
        val job = launch { viewModel.effects.collect { emitted.add(it) } }
        advanceUntilIdle()

        viewModel.submitAddressOrQuery("example.com")
        advanceUntilIdle()

        val active = viewModel.uiState.value.activeTab
        assertFalse(active.isHome)
        assertEquals("https://example.com", active.url)
        assertEquals(ConnectionSecurityState.SECURE_HTTPS, active.securityState)
        assertTrue(emitted.any { it is BrowserUiEffect.LoadUrl && it.url == "https://example.com" })

        viewModel.onProgressChanged(active.id, 65)
        assertEquals(65, viewModel.uiState.value.activeTab.progress)
        assertTrue(viewModel.uiState.value.activeTab.isLoading)

        viewModel.onPageFinished(
            tabId = active.id,
            url = "https://example.com",
            title = "Example Domain",
            canGoBack = false,
            canGoForward = false
        )
        advanceUntilIdle()

        val finished = viewModel.uiState.value.activeTab
        assertFalse(finished.isLoading)
        assertEquals(100, finished.progress)
        assertEquals("Example Domain", finished.title)
        assertTrue(finished.canNavigateBack)
        assertEquals(1, viewModel.uiState.value.history.size)
        assertEquals("https://example.com", viewModel.uiState.value.history.first().url)

        assertTrue(viewModel.navigateBack())
        assertTrue(viewModel.uiState.value.activeTab.isHome)
        assertTrue(viewModel.uiState.value.activeTab.canNavigateForward)

        viewModel.navigateForward()
        assertFalse(viewModel.uiState.value.activeTab.isHome)

        job.cancel()
    }

    @Test
    fun `search without configured server reports ServerNotConfigured and opens fallback on request`() = runTest {
        val emitted = mutableListOf<BrowserUiEffect>()
        val job = launch { viewModel.effects.collect { emitted.add(it) } }
        advanceUntilIdle()

        viewModel.submitAddressOrQuery("kotlin coroutines")
        advanceUntilIdle()

        assertEquals(BrowserOverlay.SEARCH_RESULTS, viewModel.uiState.value.activeOverlay)
        assertTrue(viewModel.uiState.value.searchResult is SearchUiResult.ServerNotConfigured)
        assertEquals(1, viewModel.uiState.value.recentSearches.size)

        // User chooses fallback provider
        viewModel.setFallbackProvider(FallbackSearchProvider.BRAVE)
        advanceUntilIdle()
        viewModel.openFallbackWebSearch()
        advanceUntilIdle()

        assertEquals(BrowserOverlay.NONE, viewModel.uiState.value.activeOverlay)
        assertTrue(viewModel.uiState.value.activeTab.url.startsWith("https://search.brave.com/search?q="))

        job.cancel()
    }

    @Test
    fun `configured Narayan Search executes category queries bookmarks and opens results`() = runTest {
        advanceUntilIdle()
        viewModel.saveSearchServerUrl("https://search.narayan.local")
        advanceUntilIdle()
        assertEquals("https://search.narayan.local", viewModel.uiState.value.browserSettings.searchServerUrl)

        viewModel.submitAddressOrQuery("android security")
        advanceUntilIdle()

        val webResult = viewModel.uiState.value.searchResult as? SearchUiResult.Success
        assertNotNull(webResult)
        assertEquals(SearchCategory.WEB, webResult?.category)
        assertEquals(1, webResult?.items?.size)

        // Switch category to PDFs — must automatically re-query PDFs endpoint
        viewModel.selectSearchCategory(SearchCategory.PDFS)
        advanceUntilIdle()
        val pdfResult = viewModel.uiState.value.searchResult as? SearchUiResult.Success
        assertNotNull(pdfResult)
        assertEquals(SearchCategory.PDFS, pdfResult?.category)

        // Bookmark a search result directly
        val item = pdfResult!!.items.first()
        viewModel.toggleSearchResultBookmark(item)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.bookmarkedUrls.contains(item.url))

        // Open result in active browser tab
        viewModel.openSearchResultInActiveTab(item)
        advanceUntilIdle()
        assertEquals(BrowserOverlay.NONE, viewModel.uiState.value.activeOverlay)
        assertEquals(item.url, viewModel.uiState.value.activeTab.url)
    }

    @Test
    fun `live suggestions merge remote and local in standard tab but hide local history in private tab`() = runTest {
        advanceUntilIdle()
        viewModel.saveSearchServerUrl("https://search.narayan.local")
        fakeHistory.recordSearch("kotlin multiplatform", isPrivate = false)
        advanceUntilIdle()

        // Standard tab gets local match immediately, then merges debounced remote suggestions
        viewModel.onSearchInputChanged("kotlin")
        assertTrue(viewModel.uiState.value.suggestions.any { it.source == SuggestionSource.RECENT_SEARCH })

        advanceTimeBy(300L)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.suggestions.any { it.source == SuggestionSource.BACKEND })
        assertTrue(viewModel.uiState.value.suggestions.any { it.source == SuggestionSource.RECENT_SEARCH })

        // Private tab must NEVER leak local recent searches into suggestions
        viewModel.openNewPrivateTab()
        advanceUntilIdle()
        viewModel.onSearchInputChanged("kotlin")
        assertTrue(viewModel.uiState.value.suggestions.none { it.source == SuggestionSource.RECENT_SEARCH })

        advanceTimeBy(300L)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.suggestions.all { it.source == SuggestionSource.BACKEND })
    }

    @Test
    fun `server base url normalizer accepts http and https and rejects unsafe schemes`() {
        assertEquals(
            "https://search.example.com/",
            NarayanApiClientFactory.normalizeServerBaseUrl("https://search.example.com")
        )
        assertEquals(
            "http://10.0.2.2:8080/",
            NarayanApiClientFactory.normalizeServerBaseUrl("http://10.0.2.2:8080/")
        )
        assertNull(NarayanApiClientFactory.normalizeServerBaseUrl("javascript:alert(1)"))
        assertNull(NarayanApiClientFactory.normalizeServerBaseUrl("file:///etc/hosts"))
        assertNull(NarayanApiClientFactory.normalizeServerBaseUrl("search.example.com"))
    }

    @Test
    fun `load more search results appends next page and deduplicates`() = runTest {
        advanceUntilIdle()
        viewModel.saveSearchServerUrl("https://search.narayan.local")
        advanceUntilIdle()

        viewModel.executeNarayanSearch("privacy architecture", SearchCategory.NEWS)
        advanceUntilIdle()

        val page1 = viewModel.uiState.value.searchResult as SearchUiResult.Success
        assertEquals(1, page1.currentPage)
        assertTrue(page1.hasMore)
        assertEquals(1, page1.items.size)

        viewModel.loadMoreSearchResults()
        advanceUntilIdle()

        val page2 = viewModel.uiState.value.searchResult as SearchUiResult.Success
        assertEquals(2, page2.currentPage)
        assertFalse(page2.hasMore)
        assertFalse(page2.isLoadingMore)
        assertEquals(2, page2.items.size)
    }

    @Test
    fun `ai follow up runs AI query and copy answer emits CopyText effect`() = runTest {
        val emitted = mutableListOf<BrowserUiEffect>()
        val job = launch { viewModel.effects.collect { emitted.add(it) } }
        advanceUntilIdle()
        viewModel.saveSearchServerUrl("https://search.narayan.local")
        advanceUntilIdle()

        viewModel.askAiFollowUp("How does TLS 1.3 handshake work?")
        advanceUntilIdle()

        val result = viewModel.uiState.value.searchResult as? SearchUiResult.Success
        assertNotNull(result)
        assertEquals(SearchCategory.AI, result?.category)
        assertEquals("How does TLS 1.3 handshake work?", result?.query)

        viewModel.copyAiAnswer("TLS 1.3 reduces handshake latency to 1-RTT.")
        advanceUntilIdle()
        assertTrue(
            emitted.any {
                it is BrowserUiEffect.CopyText &&
                    it.text == "TLS 1.3 reduces handshake latency to 1-RTT."
            }
        )

        // Unsafe citation URL must be rejected
        viewModel.openVerifiedSearchUrl("javascript:alert(1)")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.activeTab.isHome)
        assertTrue(emitted.any { it is BrowserUiEffect.ShowMessage && it.message.contains("Blocked") })

        job.cancel()
    }

    @Test
    fun `search result download triggers explicit confirmation dialog for PDF and Image`() = runTest {
        advanceUntilIdle()
        val pdfItem = SearchResultItem(
            id = "pdf_1",
            title = "Android Security Whitepaper",
            url = "https://example.org/docs/android-security.pdf",
            domain = "example.org",
            description = "Comprehensive overview.",
            category = SearchCategory.PDFS,
            pageCount = 42,
            fileSize = "2.4 MB"
        )

        viewModel.requestSearchResultDownload(pdfItem)
        advanceUntilIdle()

        val pendingPdf = viewModel.uiState.value.pendingDownload
        assertNotNull(pendingPdf)
        assertEquals("application/pdf", pendingPdf?.mimeType)
        assertEquals("android-security.pdf", pendingPdf?.suggestedFileName)
        assertTrue("Must never download silently", viewModel.uiState.value.downloads.isEmpty())

        viewModel.dismissPendingDownload()

        val imageItem = SearchResultItem(
            id = "img_1",
            title = "Himalayas Sunrise",
            url = "https://example.org/gallery/sunrise",
            domain = "example.org",
            description = "",
            category = SearchCategory.IMAGES,
            imageUrl = "https://cdn.example.org/photos/sunrise.jpg"
        )
        viewModel.requestSearchResultDownload(imageItem)
        advanceUntilIdle()

        val pendingImg = viewModel.uiState.value.pendingDownload
        assertNotNull(pendingImg)
        assertEquals("https://cdn.example.org/photos/sunrise.jpg", pendingImg?.url)
        assertEquals("image/*", pendingImg?.mimeType)
    }

    @Test
    fun `private tabs never record history searches or persist tabs`() = runTest {
        val emitted = mutableListOf<BrowserUiEffect>()
        val job = launch { viewModel.effects.collect { emitted.add(it) } }
        advanceUntilIdle()

        viewModel.openNewPrivateTab()
        advanceUntilIdle()
        val privateTab = viewModel.uiState.value.activeTab
        assertTrue(privateTab.isPrivate)

        // Perform a search in private tab
        viewModel.submitAddressOrQuery("confidential research topic")
        advanceUntilIdle()

        // Complete load in private tab
        viewModel.onPageFinished(
            tabId = privateTab.id,
            url = "https://duckduckgo.com/?q=confidential+research+topic",
            title = "Search Results",
            canGoBack = false,
            canGoForward = false
        )
        advanceUntilIdle()

        assertTrue("Private searches must not be persisted", viewModel.uiState.value.recentSearches.isEmpty())
        assertTrue("Private visits must not be recorded in history", viewModel.uiState.value.history.isEmpty())
        assertTrue(
            "Private tabs must not be persisted to tab store",
            fakeTabPersistence.persistedTabs.none { it.isPrivate }
        )

        // Closing all private tabs destroys private session and leaves standard tab active
        viewModel.closeAllPrivateTabs()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.privateTabs.isEmpty())
        assertFalse(viewModel.uiState.value.activeTab.isPrivate)
        assertTrue(emitted.any { it is BrowserUiEffect.DestroyPrivateTabs })

        job.cancel()
    }

    @Test
    fun `bookmarks toggle add update and delete`() = runTest {
        advanceUntilIdle()
        val tabId = viewModel.uiState.value.activeTabId
        viewModel.loadUrlInTab(tabId, "https://en.wikipedia.org")
        viewModel.onPageFinished(tabId, "https://en.wikipedia.org", "Wikipedia", false, false)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isCurrentPageBookmarked)

        viewModel.toggleCurrentPageBookmark()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isCurrentPageBookmarked)
        assertEquals(1, viewModel.uiState.value.bookmarks.size)

        val saved = viewModel.uiState.value.bookmarks.first()
        viewModel.updateBookmark(saved.id, "Wiki Home", saved.url, "Reference")
        advanceUntilIdle()
        assertEquals("Wiki Home", viewModel.uiState.value.bookmarks.first().title)
        assertEquals("Reference", viewModel.uiState.value.bookmarks.first().folder)

        viewModel.toggleCurrentPageBookmark()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isCurrentPageBookmarked)
        assertTrue(viewModel.uiState.value.bookmarks.isEmpty())
    }

    @Test
    fun `download requires explicit confirmation and records enqueued download`() = runTest {
        advanceUntilIdle()
        val tabId = viewModel.uiState.value.activeTabId

        viewModel.onDownloadRequested(
            tabId = tabId,
            url = "https://example.org/files/report.pdf",
            userAgent = "NarayanTestUA",
            contentDisposition = "attachment; filename=report.pdf",
            mimeType = "application/pdf",
            contentLength = 204800L,
            isPrivateTab = false
        )
        advanceUntilIdle()

        val pending = viewModel.uiState.value.pendingDownload
        assertNotNull(pending)
        assertEquals("report.pdf", pending?.suggestedFileName)
        assertTrue("Download should not start before user confirms", viewModel.uiState.value.downloads.isEmpty())

        viewModel.confirmPendingDownload()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.pendingDownload)
        assertEquals(1, viewModel.uiState.value.downloads.size)
        assertEquals("report.pdf", viewModel.uiState.value.downloads.first().fileName)
        assertEquals(DownloadStatus.RUNNING, viewModel.uiState.value.downloads.first().status)
    }

    @Test
    fun `download filename sanitizer strips path traversal`() {
        val sanitized = DownloadFilenameSanitizer.sanitize("../../../etc/passwd?bad=1")
        assertFalse(sanitized.contains(".."))
        assertFalse(sanitized.contains("/"))
        assertFalse(sanitized.contains("\\"))
        assertFalse(sanitized.contains("?"))
    }

    @Test
    fun `multiple tab creation switching and closing maintains valid active tab`() = runTest {
        advanceUntilIdle()
        val firstTabId = viewModel.uiState.value.activeTabId

        viewModel.openNewTab("https://en.wikipedia.org")
        val secondTabId = viewModel.uiState.value.activeTabId
        assertEquals(2, viewModel.uiState.value.tabs.size)
        assertEquals("https://en.wikipedia.org", viewModel.uiState.value.activeTab.url)

        viewModel.selectTab(firstTabId)
        assertEquals(firstTabId, viewModel.uiState.value.activeTabId)

        viewModel.closeTab(firstTabId)
        assertEquals(1, viewModel.uiState.value.tabs.size)
        assertEquals(secondTabId, viewModel.uiState.value.activeTabId)

        viewModel.closeTab(secondTabId)
        assertEquals(1, viewModel.uiState.value.tabs.size)
        assertTrue(viewModel.uiState.value.activeTab.isHome)
    }

    @Test
    fun `ssl error sets danger state and return safe clears error`() = runTest {
        advanceUntilIdle()
        val tabId = viewModel.uiState.value.activeTabId
        viewModel.loadUrlInTab(tabId, "https://expired.badssl.com")

        viewModel.onSslError(
            tabId,
            SslErrorDetails(
                url = "https://expired.badssl.com",
                primaryErrorCode = 1,
                reason = "Expired certificate"
            )
        )
        assertEquals(ConnectionSecurityState.SSL_ERROR, viewModel.uiState.value.activeTab.securityState)
        assertNotNull(viewModel.uiState.value.activeTab.sslError)

        viewModel.dismissSslErrorAndReturnSafe()
        assertNull(viewModel.uiState.value.activeTab.sslError)
        assertTrue(viewModel.uiState.value.activeTab.isHome)
    }

    @Test
    fun `theme mode updates persist to store`() = runTest {
        advanceUntilIdle()
        viewModel.setThemeMode(ThemeMode.DARK)
        advanceUntilIdle()

        assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)
        assertEquals(ThemeMode.DARK, fakeThemeStore.currentMode)
    }

    private class FakeThemePreferencesStore : ThemePreferencesStore {
        private val flow = MutableStateFlow(ThemeMode.SYSTEM)
        val currentMode: ThemeMode get() = flow.value
        override val themeMode: Flow<ThemeMode> = flow
        override suspend fun setThemeMode(mode: ThemeMode) {
            flow.value = mode
        }
    }

    private class FakeSettingsRepository(
        private val themeStore: FakeThemePreferencesStore
    ) : SettingsRepository {
        private val flow = MutableStateFlow(BrowserSettings())
        override val settings: Flow<BrowserSettings> = flow

        override suspend fun updateSearchServerUrl(rawUrl: String): Result<String> {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) {
                flow.value = flow.value.copy(searchServerUrl = "")
                return Result.success("")
            }
            val normalized = NarayanApiClientFactory.normalizeServerBaseUrl(trimmed)?.removeSuffix("/")
                ?: return Result.failure(IllegalArgumentException("Invalid URL"))
            flow.value = flow.value.copy(searchServerUrl = normalized)
            return Result.success(normalized)
        }

        override suspend fun updateFallbackProvider(provider: FallbackSearchProvider) {
            flow.value = flow.value.copy(fallbackProvider = provider)
        }

        override suspend fun updateThemeMode(mode: ThemeMode) {
            themeStore.setThemeMode(mode)
            flow.value = flow.value.copy(themeMode = mode)
        }
    }

    private class FakeNarayanSearchRepository : NarayanSearchRepository {
        override suspend fun search(
            serverBaseUrl: String,
            query: String,
            category: SearchCategory,
            page: Int
        ): SearchUiResult {
            if (serverBaseUrl.isBlank()) {
                return SearchUiResult.ServerNotConfigured(query, category)
            }
            val item = SearchResultItem(
                id = "${category.apiSegment}_p${page}_1",
                title = "Result for $query (${category.label} p$page)",
                url = "https://docs.example.org/${category.apiSegment}/p$page/1",
                domain = "docs.example.org",
                description = "Indexed result from self-hosted Narayan backend.",
                category = category
            )
            return SearchUiResult.Success(
                query = query,
                category = category,
                items = listOf(item),
                totalResults = if (category == SearchCategory.AI) 1 else 2,
                elapsedMs = 35L,
                currentPage = page,
                hasMore = category != SearchCategory.AI && page < 2
            )
        }

        override suspend fun fetchSuggestions(serverBaseUrl: String, query: String): List<String> {
            if (serverBaseUrl.isBlank()) return emptyList()
            return listOf("$query tutorial", "$query documentation")
        }

        override suspend fun testServerConnection(serverBaseUrl: String): ServerHealthStatus {
            return if (NarayanApiClientFactory.normalizeServerBaseUrl(serverBaseUrl) != null) {
                ServerHealthStatus.Healthy(latencyMs = 24L, suggestionCount = 2)
            } else {
                ServerHealthStatus.Unreachable("Invalid URL")
            }
        }
    }

    private class FakeBookmarkRepository : BookmarkRepository {
        private val items = MutableStateFlow<List<BookmarkItem>>(emptyList())
        private var nextId = 1L

        override fun observeBookmarks(): Flow<List<BookmarkItem>> = items
        override fun searchBookmarks(query: String): Flow<List<BookmarkItem>> =
            items.map { list -> list.filter { it.title.contains(query, true) || it.url.contains(query, true) } }
        override fun observeIsBookmarked(url: String): Flow<Boolean> =
            items.map { list -> list.any { it.url == url } }

        override suspend fun toggleBookmark(title: String, url: String): Boolean {
            val existing = items.value.firstOrNull { it.url == url }
            return if (existing != null) {
                items.value = items.value.filterNot { it.id == existing.id }
                false
            } else {
                val now = System.currentTimeMillis()
                items.value = listOf(BookmarkItem(nextId++, title, url, "Bookmarks", now, now)) + items.value
                true
            }
        }

        override suspend fun addOrUpdateBookmark(title: String, url: String, folder: String) {
            toggleBookmark(title, url)
        }

        override suspend fun updateBookmark(id: Long, title: String, url: String, folder: String) {
            items.value = items.value.map {
                if (it.id == id) it.copy(title = title, url = url, folder = folder) else it
            }
        }

        override suspend fun deleteBookmark(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }
    }

    private class FakeHistoryRepository : HistoryRepository {
        private val historyFlow = MutableStateFlow<List<HistoryItem>>(emptyList())
        private val searchFlow = MutableStateFlow<List<SearchHistoryItem>>(emptyList())
        private var nextId = 1L

        override fun observeHistory(): Flow<List<HistoryItem>> = historyFlow
        override fun searchHistory(query: String): Flow<List<HistoryItem>> = historyFlow
        override fun observeRecentSearches(): Flow<List<SearchHistoryItem>> = searchFlow

        override suspend fun recordVisit(title: String, url: String, isPrivate: Boolean) {
            if (isPrivate) return
            historyFlow.value = listOf(
                HistoryItem(nextId++, title, url, 1, System.currentTimeMillis())
            ) + historyFlow.value
        }

        override suspend fun recordSearch(query: String, isPrivate: Boolean, category: String) {
            if (isPrivate) return
            searchFlow.value = listOf(
                SearchHistoryItem(nextId++, query, category, System.currentTimeMillis())
            ) + searchFlow.value
        }

        override suspend fun deleteHistoryItem(id: Long) {
            historyFlow.value = historyFlow.value.filterNot { it.id == id }
        }

        override suspend fun clearBrowsingHistory() {
            historyFlow.value = emptyList()
        }

        override suspend fun deleteSearchItem(id: Long) {
            searchFlow.value = searchFlow.value.filterNot { it.id == id }
        }

        override suspend fun clearSearchHistory() {
            searchFlow.value = emptyList()
        }
    }

    private class FakeDownloadRepository : DownloadRepository {
        private val flow = MutableStateFlow<List<DownloadItem>>(emptyList())
        private var nextId = 1L

        override fun observeDownloads(): Flow<List<DownloadItem>> = flow
        override suspend fun getActiveDownloads(): List<DownloadItem> =
            flow.value.filter { it.status == DownloadStatus.PENDING || it.status == DownloadStatus.RUNNING }

        override suspend fun recordDownload(
            systemDownloadId: Long,
            fileName: String,
            url: String,
            mimeType: String,
            contentLength: Long,
            status: DownloadStatus
        ): Long {
            val id = nextId++
            flow.value = listOf(
                DownloadItem(id, systemDownloadId, fileName, url, mimeType, contentLength, status, null, System.currentTimeMillis())
            ) + flow.value
            return id
        }

        override suspend fun updateDownloadStatus(id: Long, status: DownloadStatus, localUri: String?) {
            flow.value = flow.value.map { if (it.id == id) it.copy(status = status, localUri = localUri) else it }
        }

        override suspend fun deleteDownloadRecord(id: Long) {
            flow.value = flow.value.filterNot { it.id == id }
        }

        override suspend fun clearAllRecords() {
            flow.value = emptyList()
        }
    }

    private class FakeTabPersistenceRepository : TabPersistenceRepository {
        var persistedTabs: List<BrowserTab> = emptyList()
        override suspend fun restoreStandardTabs(): List<BrowserTab> = persistedTabs
        override suspend fun persistStandardTabs(tabs: List<BrowserTab>) {
            persistedTabs = tabs.filterNot { it.isPrivate }
        }
    }

    private class FakeDownloadExecutor : DownloadExecutor {
        override fun buildPendingRequest(
            url: String,
            userAgent: String,
            contentDisposition: String,
            mimeType: String,
            contentLength: Long,
            isPrivateTab: Boolean
        ): PendingDownloadRequest? {
            if (!url.startsWith("http://") && !url.startsWith("https://")) return null
            val name = url.substringAfterLast('/').ifBlank { "file.bin" }
            return PendingDownloadRequest(url, name, mimeType, contentLength, userAgent, isPrivateTab)
        }

        override fun enqueueDownload(request: PendingDownloadRequest): EnqueueDownloadResult =
            EnqueueDownloadResult(systemDownloadId = 42L, fileName = request.suggestedFileName)

        override fun queryDownloadState(systemDownloadId: Long): SystemDownloadState =
            SystemDownloadState(DownloadStatus.COMPLETED, "content://downloads/42")

        override fun openDownloadedFile(item: DownloadItem): Boolean = true
        override fun cancelSystemDownload(systemDownloadId: Long) = Unit
    }
}
