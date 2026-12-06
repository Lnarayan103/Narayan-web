package com.example.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.bookmarks.BookmarkItem
import com.example.bookmarks.BookmarkRepository
import com.example.common.ThemeMode
import com.example.common.ThemePreferencesStore
import com.example.database.DownloadStatus
import com.example.downloads.DownloadExecutor
import com.example.downloads.DownloadItem
import com.example.downloads.DownloadRepository
import com.example.downloads.PendingDownloadRequest
import com.example.history.HistoryItem
import com.example.history.HistoryRepository
import com.example.history.SearchHistoryItem
import com.example.privacy.ConnectionSecurityState
import com.example.privacy.NavigationDecision
import com.example.privacy.SslErrorDetails
import com.example.privacy.UrlNavigationPolicy
import com.example.privacy.WebPageError
import com.example.search.DefaultQuickShortcuts
import com.example.search.FallbackSearchProvider
import com.example.search.NarayanSearchRepository
import com.example.search.QuickShortcut
import com.example.search.SearchCategory
import com.example.search.SearchResultItem
import com.example.search.SearchSuggestion
import com.example.search.SearchUiResult
import com.example.search.ServerHealthStatus
import com.example.search.SuggestionSource
import com.example.settings.BrowserSettings
import com.example.settings.SettingsRepository
import com.example.tabs.BrowserTab
import com.example.tabs.FindInPageState
import com.example.tabs.TabPersistenceRepository
import com.example.tabs.TabWebViewCallbacks
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class BrowserOverlay {
    NONE,
    TAB_SWITCHER,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS,
    SEARCH_RESULTS,
    SETTINGS
}

data class BrowserUiState(
    val tabs: List<BrowserTab> = listOf(BrowserTab()),
    val activeTabId: String = tabs.first().id,
    val activeOverlay: BrowserOverlay = BrowserOverlay.NONE,
    val isSecuritySheetVisible: Boolean = false,
    val findInPage: FindInPageState = FindInPageState(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val quickShortcuts: List<QuickShortcut> = DefaultQuickShortcuts.items,
    val pendingLoads: Map<String, String> = emptyMap(),
    val bookmarks: List<BookmarkItem> = emptyList(),
    val history: List<HistoryItem> = emptyList(),
    val recentSearches: List<SearchHistoryItem> = emptyList(),
    val downloads: List<DownloadItem> = emptyList(),
    val pendingDownload: PendingDownloadRequest? = null,
    // Phase 3: Narayan Search & Settings
    val selectedSearchCategory: SearchCategory = SearchCategory.WEB,
    val searchQuery: String = "",
    val searchResult: SearchUiResult = SearchUiResult.Idle,
    val suggestions: List<SearchSuggestion> = emptyList(),
    val browserSettings: BrowserSettings = BrowserSettings(),
    val serverHealthStatus: ServerHealthStatus = ServerHealthStatus.Idle
) {
    val activeTab: BrowserTab
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    val isTabSwitcherVisible: Boolean
        get() = activeOverlay == BrowserOverlay.TAB_SWITCHER

    val isCurrentPageBookmarked: Boolean
        get() = !activeTab.isHome && bookmarks.any { it.url == activeTab.url }

    val bookmarkedUrls: Set<String>
        get() = bookmarks.mapTo(HashSet()) { it.url }

    val standardTabs: List<BrowserTab>
        get() = tabs.filterNot { it.isPrivate }

    val privateTabs: List<BrowserTab>
        get() = tabs.filter { it.isPrivate }
}

sealed class BrowserUiEffect {
    data class LoadUrl(val tabId: String, val url: String) : BrowserUiEffect()
    data class Reload(val tabId: String) : BrowserUiEffect()
    data class StopLoading(val tabId: String) : BrowserUiEffect()
    data class GoBack(val tabId: String) : BrowserUiEffect()
    data class GoForward(val tabId: String) : BrowserUiEffect()
    data class SetDesktopMode(val tabId: String, val enabled: Boolean) : BrowserUiEffect()
    data class FindInPage(val tabId: String, val query: String) : BrowserUiEffect()
    data class FindNext(val tabId: String, val forward: Boolean) : BrowserUiEffect()
    data class ClearFind(val tabId: String) : BrowserUiEffect()
    data class DestroyTab(val tabId: String) : BrowserUiEffect()
    data object DestroyPrivateTabs : BrowserUiEffect()
    data object DestroyAllTabs : BrowserUiEffect()
    data class OpenExternalUri(val rawUri: String) : BrowserUiEffect()
    data class ShareUrl(val url: String, val title: String?) : BrowserUiEffect()
    data class CopyUrl(val url: String) : BrowserUiEffect()
    data class CopyText(val label: String, val text: String, val confirmationMessage: String) : BrowserUiEffect()
    data class ShowMessage(val message: String) : BrowserUiEffect()
}

class BrowserViewModel(
    private val navigationPolicy: UrlNavigationPolicy,
    private val themePreferences: ThemePreferencesStore,
    private val bookmarkRepository: BookmarkRepository,
    private val historyRepository: HistoryRepository,
    private val downloadRepository: DownloadRepository,
    private val tabPersistenceRepository: TabPersistenceRepository,
    private val downloadExecutor: DownloadExecutor,
    private val narayanSearchRepository: NarayanSearchRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel(), TabWebViewCallbacks {

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<BrowserUiEffect>(extraBufferCapacity = 32)
    val effects: SharedFlow<BrowserUiEffect> = _effects.asSharedFlow()

    private var suggestionJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            themePreferences.themeMode.collect { mode ->
                _uiState.update { it.copy(themeMode = mode) }
            }
        }
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _uiState.update {
                    it.copy(
                        browserSettings = settings,
                        themeMode = settings.themeMode
                    )
                }
            }
        }
        viewModelScope.launch {
            bookmarkRepository.observeBookmarks().collect { items ->
                _uiState.update { it.copy(bookmarks = items) }
            }
        }
        viewModelScope.launch {
            historyRepository.observeHistory().collect { items ->
                _uiState.update { it.copy(history = items) }
            }
        }
        viewModelScope.launch {
            historyRepository.observeRecentSearches().collect { items ->
                _uiState.update { it.copy(recentSearches = items) }
            }
        }
        viewModelScope.launch {
            downloadRepository.observeDownloads().collect { items ->
                _uiState.update { it.copy(downloads = items) }
            }
        }
        restoreSavedTabs()
    }

    private fun restoreSavedTabs() {
        viewModelScope.launch {
            val restored = tabPersistenceRepository.restoreStandardTabs()
            if (restored.isNotEmpty()) {
                val restoredPending = restored
                    .filter { !it.isHome && it.url.startsWith("http", ignoreCase = true) }
                    .associate { it.id to it.url }
                _uiState.update { state ->
                    state.copy(
                        tabs = restored,
                        activeTabId = restored.first().id,
                        pendingLoads = state.pendingLoads + restoredPending
                    )
                }
            }
        }
    }

    private fun persistStandardTabsAsync() {
        val snapshot = _uiState.value.tabs
        viewModelScope.launch {
            tabPersistenceRepository.persistStandardTabs(snapshot)
        }
    }

    // --- Address Bar, Search Routing, Categories & Suggestions (Phase 3) ---

    fun submitAddressOrQuery(rawInput: String) {
        clearSuggestions()
        val activeTab = _uiState.value.activeTab
        val trimmed = rawInput.trim()
        when (val decision = navigationPolicy.resolveUserInput(trimmed)) {
            is NavigationDecision.OpenHome -> navigateActiveTabHome()
            is NavigationDecision.LoadWebUrl -> {
                if (isSearchQuery(trimmed, decision.url)) {
                    executeNarayanSearch(
                        query = trimmed,
                        category = _uiState.value.selectedSearchCategory
                    )
                } else {
                    loadUrlInTab(activeTab.id, decision.url)
                }
            }
            is NavigationDecision.OpenExternalScheme -> {
                _effects.tryEmit(BrowserUiEffect.OpenExternalUri(decision.rawUri))
            }
            is NavigationDecision.BlockedScheme -> {
                onBlockedSchemeAttempt(activeTab.id, decision.rawInput, decision.scheme)
            }
        }
    }

    fun selectSearchCategory(category: SearchCategory) {
        val currentState = _uiState.value
        _uiState.update { it.copy(selectedSearchCategory = category) }
        if (currentState.activeOverlay == BrowserOverlay.SEARCH_RESULTS &&
            currentState.searchQuery.isNotBlank()
        ) {
            executeNarayanSearch(currentState.searchQuery, category)
        }
    }

    fun executeNarayanSearch(
        query: String,
        category: SearchCategory = _uiState.value.selectedSearchCategory
    ) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        clearSuggestions()

        val activeTab = _uiState.value.activeTab
        if (!activeTab.isPrivate) {
            viewModelScope.launch {
                historyRepository.recordSearch(
                    query = trimmed,
                    isPrivate = false,
                    category = category.name
                )
            }
        }

        val serverUrl = _uiState.value.browserSettings.searchServerUrl
        _uiState.update {
            it.copy(
                selectedSearchCategory = category,
                searchQuery = trimmed,
                activeOverlay = BrowserOverlay.SEARCH_RESULTS,
                isSecuritySheetVisible = false,
                searchResult = SearchUiResult.Loading(trimmed, category)
            )
        }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val result = narayanSearchRepository.search(
                serverBaseUrl = serverUrl,
                query = trimmed,
                category = category
            )
            _uiState.update { state ->
                if (state.searchQuery == trimmed && state.selectedSearchCategory == category) {
                    state.copy(searchResult = result)
                } else {
                    state
                }
            }
        }
    }

    fun openFallbackWebSearch(
        query: String = _uiState.value.searchQuery,
        category: SearchCategory = _uiState.value.selectedSearchCategory
    ) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val provider = _uiState.value.browserSettings.fallbackProvider
        val fallbackUrl = provider.buildFallbackUrl(trimmed, category)
        loadUrlInTab(_uiState.value.activeTabId, fallbackUrl)
    }

    fun openSearchResultInActiveTab(result: SearchResultItem) {
        loadUrlInTab(_uiState.value.activeTabId, result.url)
    }

    fun openSearchResultInNewTab(result: SearchResultItem) {
        val isPrivate = _uiState.value.activeTab.isPrivate
        openNewTab(initialUrl = result.url, isPrivate = isPrivate)
    }

    fun toggleSearchResultBookmark(result: SearchResultItem) {
        viewModelScope.launch {
            val added = bookmarkRepository.toggleBookmark(
                title = result.title,
                url = result.url
            )
            _effects.tryEmit(
                BrowserUiEffect.ShowMessage(
                    if (added) "Bookmark saved" else "Bookmark removed"
                )
            )
        }
    }

    fun openVerifiedSearchUrl(rawUrl: String) {
        val decision = navigationPolicy.evaluateWebViewNavigation(rawUrl)
        if (decision is NavigationDecision.LoadWebUrl) {
            loadUrlInTab(_uiState.value.activeTabId, decision.url)
        } else {
            _effects.tryEmit(BrowserUiEffect.ShowMessage("Blocked unsupported or unsafe URL"))
        }
    }

    fun askAiFollowUp(question: String) {
        val trimmed = question.trim()
        if (trimmed.isNotEmpty()) {
            executeNarayanSearch(trimmed, SearchCategory.AI)
        }
    }

    fun copyAiAnswer(answer: String) {
        val trimmed = answer.trim()
        if (trimmed.isNotEmpty()) {
            _effects.tryEmit(
                BrowserUiEffect.CopyText(
                    label = "Narayan AI Answer",
                    text = trimmed,
                    confirmationMessage = "AI answer copied to clipboard"
                )
            )
        }
    }

    fun requestSearchResultDownload(result: SearchResultItem) {
        val targetUrl = if (result.category == SearchCategory.IMAGES) {
            result.bestPreviewImageUrl ?: result.url
        } else {
            result.url
        }
        val inferredMimeType = result.mimeType ?: when (result.category) {
            SearchCategory.PDFS -> "application/pdf"
            SearchCategory.IMAGES -> "image/*"
            else -> "application/octet-stream"
        }
        val activeTab = _uiState.value.activeTab
        val pending = downloadExecutor.buildPendingRequest(
            url = targetUrl,
            userAgent = "",
            contentDisposition = "",
            mimeType = inferredMimeType,
            contentLength = -1L,
            isPrivateTab = activeTab.isPrivate
        )
        if (pending == null) {
            _effects.tryEmit(
                BrowserUiEffect.ShowMessage("Blocked download from unsupported URL scheme")
            )
            return
        }
        _uiState.update { it.copy(pendingDownload = pending) }
    }

    fun loadMoreSearchResults() {
        val current = _uiState.value.searchResult as? SearchUiResult.Success ?: return
        if (!current.hasMore || current.isLoadingMore) return
        val serverUrl = _uiState.value.browserSettings.searchServerUrl
        if (serverUrl.isBlank()) return

        val nextPage = current.currentPage + 1
        _uiState.update { state ->
            val latest = state.searchResult as? SearchUiResult.Success ?: return@update state
            state.copy(searchResult = latest.copy(isLoadingMore = true))
        }

        viewModelScope.launch {
            val nextResult = narayanSearchRepository.search(
                serverBaseUrl = serverUrl,
                query = current.query,
                category = current.category,
                page = nextPage
            )
            _uiState.update { state ->
                val latest = state.searchResult as? SearchUiResult.Success ?: return@update state
                if (latest.query != current.query || latest.category != current.category) {
                    return@update state
                }
                when (nextResult) {
                    is SearchUiResult.Success -> {
                        val existingUrls = latest.items.mapTo(HashSet()) { it.url }
                        val appended = nextResult.items.filter { existingUrls.add(it.url) }
                        state.copy(
                            searchResult = latest.copy(
                                items = latest.items + appended,
                                totalResults = maxOf(latest.totalResults, nextResult.totalResults),
                                currentPage = nextResult.currentPage,
                                hasMore = nextResult.hasMore && appended.isNotEmpty(),
                                isLoadingMore = false
                            )
                        )
                    }
                    else -> {
                        state.copy(searchResult = latest.copy(isLoadingMore = false))
                    }
                }
            }
        }
    }

    fun onSearchInputChanged(rawInput: String) {
        suggestionJob?.cancel()
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(suggestions = emptyList()) }
            return
        }

        val stateSnapshot = _uiState.value
        val isPrivate = stateSnapshot.activeTab.isPrivate
        val localSuggestions = if (isPrivate) {
            emptyList()
        } else {
            buildLocalSuggestions(trimmed, stateSnapshot.recentSearches, stateSnapshot.bookmarks)
        }
        _uiState.update { it.copy(suggestions = localSuggestions) }

        val serverUrl = stateSnapshot.browserSettings.searchServerUrl
        if (serverUrl.isBlank() || trimmed.length < 2) return

        suggestionJob = viewModelScope.launch {
            delay(SUGGESTION_DEBOUNCE_MS)
            val remote = narayanSearchRepository.fetchSuggestions(serverUrl, trimmed)
            if (remote.isEmpty()) return@launch
            val merged = mergeSuggestions(remote, localSuggestions)
            _uiState.update { it.copy(suggestions = merged) }
        }
    }

    fun selectSuggestion(suggestion: SearchSuggestion) {
        clearSuggestions()
        if (!suggestion.targetUrl.isNullOrBlank()) {
            loadUrlInTab(_uiState.value.activeTabId, suggestion.targetUrl)
        } else {
            submitAddressOrQuery(suggestion.text)
        }
    }

    fun clearSuggestions() {
        suggestionJob?.cancel()
        if (_uiState.value.suggestions.isNotEmpty()) {
            _uiState.update { it.copy(suggestions = emptyList()) }
        }
    }

    private fun buildLocalSuggestions(
        query: String,
        recentSearches: List<SearchHistoryItem>,
        bookmarks: List<BookmarkItem>
    ): List<SearchSuggestion> {
        val searchMatches = recentSearches
            .filter { it.query.contains(query, ignoreCase = true) }
            .take(4)
            .map {
                SearchSuggestion(
                    text = it.query,
                    source = SuggestionSource.RECENT_SEARCH
                )
            }
        val bookmarkMatches = bookmarks
            .filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.url.contains(query, ignoreCase = true)
            }
            .take(3)
            .map {
                SearchSuggestion(
                    text = it.title,
                    subtitle = extractDisplayHost(it.url),
                    targetUrl = it.url,
                    source = SuggestionSource.BOOKMARK
                )
            }
        return (searchMatches + bookmarkMatches).take(6)
    }

    private fun mergeSuggestions(
        remoteTerms: List<String>,
        localSuggestions: List<SearchSuggestion>
    ): List<SearchSuggestion> {
        val seen = HashSet<String>()
        val result = mutableListOf<SearchSuggestion>()
        remoteTerms.forEach { term ->
            val key = term.lowercase()
            if (seen.add(key)) {
                result.add(SearchSuggestion(text = term, source = SuggestionSource.BACKEND))
            }
        }
        localSuggestions.forEach { item ->
            val key = (item.targetUrl ?: item.text).lowercase()
            if (seen.add(key)) {
                result.add(item)
            }
        }
        return result.take(8)
    }

    private fun isSearchQuery(rawInput: String, resolvedUrl: String): Boolean {
        return rawInput.isNotBlank() &&
            !rawInput.startsWith("http://", ignoreCase = true) &&
            !rawInput.startsWith("https://", ignoreCase = true) &&
            resolvedUrl.startsWith("https://duckduckgo.com/?q=", ignoreCase = true)
    }

    // --- Settings Actions ---

    fun showSettings() {
        _uiState.update { it.copy(serverHealthStatus = ServerHealthStatus.Idle) }
        openOverlay(BrowserOverlay.SETTINGS)
    }

    fun saveSearchServerUrl(rawUrl: String) {
        viewModelScope.launch {
            val result = settingsRepository.updateSearchServerUrl(rawUrl)
            result.fold(
                onSuccess = { saved ->
                    _uiState.update { it.copy(serverHealthStatus = ServerHealthStatus.Idle) }
                    _effects.tryEmit(
                        BrowserUiEffect.ShowMessage(
                            if (saved.isBlank()) {
                                "Search server URL cleared"
                            } else {
                                "Narayan Search server saved"
                            }
                        )
                    )
                },
                onFailure = { error ->
                    _effects.tryEmit(
                        BrowserUiEffect.ShowMessage(
                            error.message ?: "Invalid server URL"
                        )
                    )
                }
            )
        }
    }

    fun testSearchServerConnection(rawUrl: String) {
        _uiState.update { it.copy(serverHealthStatus = ServerHealthStatus.Testing) }
        viewModelScope.launch {
            val status = narayanSearchRepository.testServerConnection(rawUrl)
            _uiState.update { it.copy(serverHealthStatus = status) }
        }
    }

    fun setFallbackProvider(provider: FallbackSearchProvider) {
        viewModelScope.launch {
            settingsRepository.updateFallbackProvider(provider)
        }
    }

    // --- Quick Shortcuts & Direct Navigation ---

    fun openQuickShortcut(shortcut: QuickShortcut) {
        val activeTab = _uiState.value.activeTab
        loadUrlInTab(activeTab.id, shortcut.url)
    }

    fun openUrlInActiveTab(url: String) {
        val activeTab = _uiState.value.activeTab
        loadUrlInTab(activeTab.id, url)
    }

    fun loadUrlInTab(tabId: String, url: String) {
        clearSuggestions()
        val security = navigationPolicy.securityStateForUrl(
            url = url,
            isHome = false,
            hasSslError = false
        )
        val displayHost = navigationPolicy.extractDisplayHost(url).ifBlank { url }
        _uiState.update { state ->
            state.copy(
                activeOverlay = BrowserOverlay.NONE,
                isSecuritySheetVisible = false,
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            url = url,
                            title = if (tab.isHome) displayHost else tab.title,
                            isHome = false,
                            isLoading = true,
                            progress = 10,
                            hasLoadedWebPage = true,
                            securityState = security,
                            pageError = null,
                            sslError = null
                        )
                    } else {
                        tab
                    }
                },
                pendingLoads = state.pendingLoads + (tabId to url)
            )
        }
        persistStandardTabsAsync()
        _effects.tryEmit(BrowserUiEffect.LoadUrl(tabId, url))
    }

    fun consumePendingLoad(tabId: String, url: String) {
        _uiState.update { state ->
            if (state.pendingLoads[tabId] == url) {
                state.copy(pendingLoads = state.pendingLoads - tabId)
            } else {
                state
            }
        }
    }

    fun navigateActiveTabHome() {
        val tab = _uiState.value.activeTab
        closeFindInPage()
        clearSuggestions()
        if (tab.isLoading) {
            _effects.tryEmit(BrowserUiEffect.StopLoading(tab.id))
        }
        updateTab(tab.id) {
            it.copy(
                isHome = true,
                isLoading = false,
                progress = 0,
                securityState = ConnectionSecurityState.HOME,
                pageError = null,
                sslError = null
            )
        }
        persistStandardTabsAsync()
    }

    fun navigateBack(): Boolean {
        val state = _uiState.value
        if (state.pendingDownload != null) {
            dismissPendingDownload()
            return true
        }
        if (state.findInPage.isVisible) {
            closeFindInPage()
            return true
        }
        if (state.isSecuritySheetVisible) {
            dismissSecuritySheet()
            return true
        }
        if (state.activeOverlay != BrowserOverlay.NONE) {
            closeOverlay()
            return true
        }

        val tab = state.activeTab
        if (tab.isHome) {
            return false
        }
        if (tab.canWebViewGoBack) {
            _effects.tryEmit(BrowserUiEffect.GoBack(tab.id))
            return true
        }
        navigateActiveTabHome()
        return true
    }

    fun navigateForward() {
        val tab = _uiState.value.activeTab
        if (tab.isHome && tab.hasLoadedWebPage) {
            val restoredSecurity = navigationPolicy.securityStateForUrl(
                url = tab.url,
                isHome = false,
                hasSslError = false
            )
            updateTab(tab.id) {
                it.copy(
                    isHome = false,
                    securityState = restoredSecurity,
                    pageError = null
                )
            }
            persistStandardTabsAsync()
        } else if (!tab.isHome && tab.canWebViewGoForward) {
            _effects.tryEmit(BrowserUiEffect.GoForward(tab.id))
        }
    }

    fun reloadOrStop() {
        val tab = _uiState.value.activeTab
        if (tab.isHome) return
        if (tab.isLoading) {
            _effects.tryEmit(BrowserUiEffect.StopLoading(tab.id))
            updateTab(tab.id) { it.copy(isLoading = false, progress = 0) }
        } else {
            updateTab(tab.id) {
                it.copy(
                    isLoading = true,
                    progress = 10,
                    pageError = null,
                    sslError = null
                )
            }
            _effects.tryEmit(BrowserUiEffect.Reload(tab.id))
        }
    }

    fun retryActiveTab() {
        val tab = _uiState.value.activeTab
        if (tab.isHome) return
        if (tab.pageError?.isBlockedScheme == true) {
            navigateActiveTabHome()
            return
        }
        updateTab(tab.id) {
            it.copy(
                isLoading = true,
                progress = 10,
                pageError = null,
                sslError = null
            )
        }
        _effects.tryEmit(BrowserUiEffect.Reload(tab.id))
    }

    // --- Tab & Private Browsing Management ---

    fun openNewTab(initialUrl: String? = null, isPrivate: Boolean = false) {
        closeFindInPage()
        clearSuggestions()
        val newTab = BrowserTab(
            title = if (isPrivate) "Private Tab" else "New Tab",
            isPrivate = isPrivate
        )
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs + newTab,
                activeTabId = newTab.id,
                activeOverlay = BrowserOverlay.NONE,
                isSecuritySheetVisible = false
            )
        }
        if (!isPrivate) {
            persistStandardTabsAsync()
        }
        if (!initialUrl.isNullOrBlank()) {
            loadUrlInTab(newTab.id, initialUrl)
        }
    }

    fun openNewPrivateTab(initialUrl: String? = null) = openNewTab(initialUrl, isPrivate = true)

    fun selectTab(tabId: String) {
        closeFindInPage()
        clearSuggestions()
        _uiState.update { state ->
            if (state.tabs.any { it.id == tabId }) {
                state.copy(
                    activeTabId = tabId,
                    activeOverlay = BrowserOverlay.NONE,
                    isSecuritySheetVisible = false
                )
            } else {
                state
            }
        }
    }

    fun closeTab(tabId: String) {
        _effects.tryEmit(BrowserUiEffect.DestroyTab(tabId))
        _uiState.update { state ->
            val currentIndex = state.tabs.indexOfFirst { it.id == tabId }
            if (currentIndex == -1) return@update state

            val remaining = state.tabs.filterNot { it.id == tabId }
            if (remaining.isEmpty()) {
                val freshTab = BrowserTab()
                state.copy(
                    tabs = listOf(freshTab),
                    activeTabId = freshTab.id,
                    activeOverlay = BrowserOverlay.NONE,
                    pendingLoads = state.pendingLoads - tabId
                )
            } else {
                val nextActiveId = if (state.activeTabId == tabId) {
                    val fallbackIndex = (currentIndex - 1).coerceAtLeast(0)
                    remaining[fallbackIndex].id
                } else {
                    state.activeTabId
                }
                state.copy(
                    tabs = remaining,
                    activeTabId = nextActiveId,
                    pendingLoads = state.pendingLoads - tabId
                )
            }
        }
        persistStandardTabsAsync()
    }

    fun closeAllPrivateTabs() {
        val privateIds = _uiState.value.privateTabs.map { it.id }.toSet()
        if (privateIds.isEmpty()) return

        closeFindInPage()
        clearSuggestions()
        _effects.tryEmit(BrowserUiEffect.DestroyPrivateTabs)
        _uiState.update { state ->
            val remaining = state.tabs.filterNot { it.isPrivate }
            if (remaining.isEmpty()) {
                val freshTab = BrowserTab()
                state.copy(
                    tabs = listOf(freshTab),
                    activeTabId = freshTab.id,
                    activeOverlay = BrowserOverlay.NONE,
                    pendingLoads = state.pendingLoads - privateIds
                )
            } else {
                val nextActive = if (state.activeTabId in privateIds) {
                    remaining.last().id
                } else {
                    state.activeTabId
                }
                state.copy(
                    tabs = remaining,
                    activeTabId = nextActive,
                    pendingLoads = state.pendingLoads - privateIds
                )
            }
        }
        _effects.tryEmit(BrowserUiEffect.ShowMessage("Private session cleared"))
        persistStandardTabsAsync()
    }

    fun closeAllTabs() {
        closeFindInPage()
        clearSuggestions()
        _effects.tryEmit(BrowserUiEffect.DestroyAllTabs)
        val freshTab = BrowserTab()
        _uiState.update { state ->
            state.copy(
                tabs = listOf(freshTab),
                activeTabId = freshTab.id,
                activeOverlay = BrowserOverlay.NONE,
                isSecuritySheetVisible = false,
                pendingLoads = emptyMap()
            )
        }
        persistStandardTabsAsync()
    }

    // --- Overlays ---

    fun showTabSwitcher() = openOverlay(BrowserOverlay.TAB_SWITCHER)
    fun hideTabSwitcher() = closeOverlay()
    fun showBookmarks() = openOverlay(BrowserOverlay.BOOKMARKS)
    fun showHistory() = openOverlay(BrowserOverlay.HISTORY)
    fun showDownloads() {
        openOverlay(BrowserOverlay.DOWNLOADS)
        refreshActiveDownloads()
    }

    fun closeOverlay() {
        clearSuggestions()
        _uiState.update { it.copy(activeOverlay = BrowserOverlay.NONE) }
    }

    private fun openOverlay(overlay: BrowserOverlay) {
        closeFindInPage()
        clearSuggestions()
        _uiState.update {
            it.copy(
                activeOverlay = overlay,
                isSecuritySheetVisible = false
            )
        }
    }

    fun showSecuritySheet() {
        _uiState.update { it.copy(isSecuritySheetVisible = true) }
    }

    fun dismissSecuritySheet() {
        _uiState.update { it.copy(isSecuritySheetVisible = false) }
    }

    // --- Bookmarks ---

    fun toggleCurrentPageBookmark() {
        val tab = _uiState.value.activeTab
        if (tab.isHome) return
        viewModelScope.launch {
            val added = bookmarkRepository.toggleBookmark(
                title = tab.title.ifBlank { extractDisplayHost(tab.url) },
                url = tab.url
            )
            _effects.tryEmit(
                BrowserUiEffect.ShowMessage(
                    if (added) "Bookmark saved" else "Bookmark removed"
                )
            )
        }
    }

    fun updateBookmark(id: Long, title: String, url: String, folder: String) {
        viewModelScope.launch {
            bookmarkRepository.updateBookmark(id, title, url, folder)
            _effects.tryEmit(BrowserUiEffect.ShowMessage("Bookmark updated"))
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            bookmarkRepository.deleteBookmark(id)
            _effects.tryEmit(BrowserUiEffect.ShowMessage("Bookmark deleted"))
        }
    }

    // --- History & Recent Searches ---

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            historyRepository.deleteHistoryItem(id)
        }
    }

    fun clearBrowsingHistory() {
        viewModelScope.launch {
            historyRepository.clearBrowsingHistory()
            _effects.tryEmit(BrowserUiEffect.ShowMessage("Browsing history cleared"))
        }
    }

    fun deleteSearchHistoryItem(id: Long) {
        viewModelScope.launch {
            historyRepository.deleteSearchItem(id)
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            historyRepository.clearSearchHistory()
            _effects.tryEmit(BrowserUiEffect.ShowMessage("Recent searches cleared"))
        }
    }

    // --- Downloads ---

    override fun onDownloadRequested(
        tabId: String,
        url: String,
        userAgent: String,
        contentDisposition: String,
        mimeType: String,
        contentLength: Long,
        isPrivateTab: Boolean
    ) {
        val request = downloadExecutor.buildPendingRequest(
            url = url,
            userAgent = userAgent,
            contentDisposition = contentDisposition,
            mimeType = mimeType,
            contentLength = contentLength,
            isPrivateTab = isPrivateTab
        )
        if (request == null) {
            _effects.tryEmit(
                BrowserUiEffect.ShowMessage("Blocked download from unsupported URL scheme")
            )
            return
        }
        _uiState.update { it.copy(pendingDownload = request) }
    }

    fun confirmPendingDownload() {
        val request = _uiState.value.pendingDownload ?: return
        _uiState.update { it.copy(pendingDownload = null) }

        val result = downloadExecutor.enqueueDownload(request)
        if (result.errorMessage != null || result.systemDownloadId < 0L) {
            _effects.tryEmit(
                BrowserUiEffect.ShowMessage(result.errorMessage ?: "Unable to start download")
            )
            return
        }

        viewModelScope.launch {
            downloadRepository.recordDownload(
                systemDownloadId = result.systemDownloadId,
                fileName = result.fileName,
                url = request.url,
                mimeType = request.mimeType,
                contentLength = request.contentLength,
                status = DownloadStatus.RUNNING
            )
            _effects.tryEmit(BrowserUiEffect.ShowMessage("Downloading ${result.fileName}"))
        }
    }

    fun dismissPendingDownload() {
        _uiState.update { it.copy(pendingDownload = null) }
    }

    fun refreshActiveDownloads() {
        viewModelScope.launch {
            val active = downloadRepository.getActiveDownloads()
            active.forEach { item ->
                val state = downloadExecutor.queryDownloadState(item.systemDownloadId)
                if (state != null && (state.status != item.status || state.localUri != item.localUri)) {
                    downloadRepository.updateDownloadStatus(item.id, state.status, state.localUri)
                }
            }
        }
    }

    fun openDownload(item: DownloadItem) {
        val opened = downloadExecutor.openDownloadedFile(item)
        if (!opened) {
            _effects.tryEmit(
                BrowserUiEffect.ShowMessage("No installed app can open ${item.fileName}")
            )
        }
    }

    fun retryDownload(item: DownloadItem) {
        val request = PendingDownloadRequest(
            url = item.url,
            suggestedFileName = item.fileName,
            mimeType = item.mimeType,
            contentLength = item.contentLength,
            userAgent = "",
            isPrivateTab = _uiState.value.activeTab.isPrivate
        )
        _uiState.update { it.copy(pendingDownload = request) }
    }

    fun deleteDownloadRecord(item: DownloadItem) {
        if (item.status == DownloadStatus.PENDING || item.status == DownloadStatus.RUNNING) {
            downloadExecutor.cancelSystemDownload(item.systemDownloadId)
        }
        viewModelScope.launch {
            downloadRepository.deleteDownloadRecord(item.id)
        }
    }

    fun clearDownloadRecords() {
        viewModelScope.launch {
            downloadRepository.clearAllRecords()
            _effects.tryEmit(BrowserUiEffect.ShowMessage("Download list cleared"))
        }
    }

    // --- Desktop Mode, Theme, Share, Find in Page ---

    fun toggleDesktopMode() {
        val tab = _uiState.value.activeTab
        val nextEnabled = !tab.isDesktopMode
        updateTab(tab.id) { it.copy(isDesktopMode = nextEnabled) }
        persistStandardTabsAsync()
        if (!tab.isHome) {
            _effects.tryEmit(BrowserUiEffect.SetDesktopMode(tab.id, nextEnabled))
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
        viewModelScope.launch {
            settingsRepository.updateThemeMode(mode)
        }
    }

    fun shareCurrentUrl() {
        val tab = _uiState.value.activeTab
        if (tab.isHome) return
        _effects.tryEmit(BrowserUiEffect.ShareUrl(tab.url, tab.title))
    }

    fun copyCurrentUrl() {
        val tab = _uiState.value.activeTab
        if (tab.isHome) return
        _effects.tryEmit(BrowserUiEffect.CopyUrl(tab.url))
    }

    fun openFindInPage() {
        val tab = _uiState.value.activeTab
        if (tab.isHome) return
        _uiState.update {
            it.copy(findInPage = FindInPageState(isVisible = true))
        }
    }

    fun updateFindQuery(query: String) {
        val tab = _uiState.value.activeTab
        _uiState.update {
            it.copy(
                findInPage = it.findInPage.copy(
                    query = query,
                    activeMatchOrdinal = 0,
                    totalMatches = if (query.isBlank()) 0 else it.findInPage.totalMatches
                )
            )
        }
        _effects.tryEmit(BrowserUiEffect.FindInPage(tab.id, query))
    }

    fun findNextMatch(forward: Boolean) {
        val tab = _uiState.value.activeTab
        if (_uiState.value.findInPage.query.isNotBlank()) {
            _effects.tryEmit(BrowserUiEffect.FindNext(tab.id, forward))
        }
    }

    fun closeFindInPage() {
        val current = _uiState.value
        if (!current.findInPage.isVisible) return
        _effects.tryEmit(BrowserUiEffect.ClearFind(current.activeTabId))
        _uiState.update { it.copy(findInPage = FindInPageState()) }
    }

    fun dismissSslErrorAndReturnSafe() {
        val tab = _uiState.value.activeTab
        updateTab(tab.id) { it.copy(sslError = null) }
        if (tab.canWebViewGoBack) {
            _effects.tryEmit(BrowserUiEffect.GoBack(tab.id))
        } else {
            navigateActiveTabHome()
        }
    }

    fun extractDisplayHost(url: String): String = navigationPolicy.extractDisplayHost(url)

    // --- TabWebViewCallbacks ---

    override fun onPageStarted(tabId: String, url: String) {
        val security = navigationPolicy.securityStateForUrl(
            url = url,
            isHome = false,
            hasSslError = false
        )
        updateTab(tabId) {
            it.copy(
                url = url,
                isHome = false,
                isLoading = true,
                progress = it.progress.coerceAtLeast(10),
                hasLoadedWebPage = true,
                securityState = security,
                pageError = null,
                sslError = null
            )
        }
    }

    override fun onPageFinished(
        tabId: String,
        url: String,
        title: String?,
        canGoBack: Boolean,
        canGoForward: Boolean
    ) {
        var finishedTab: BrowserTab? = null
        updateTab(tabId) { current ->
            val resolvedTitle = title?.takeIf { it.isNotBlank() }
                ?: navigationPolicy.extractDisplayHost(url).ifBlank { url }
            val security = navigationPolicy.securityStateForUrl(
                url = url,
                isHome = current.isHome,
                hasSslError = current.sslError != null
            )
            current.copy(
                url = url,
                title = resolvedTitle,
                isLoading = false,
                progress = 100,
                canWebViewGoBack = canGoBack,
                canWebViewGoForward = canGoForward,
                hasLoadedWebPage = true,
                securityState = security
            ).also { finishedTab = it }
        }

        val tab = finishedTab ?: return
        if (!tab.isPrivate && !tab.isHome && tab.pageError == null && tab.sslError == null) {
            viewModelScope.launch {
                historyRepository.recordVisit(
                    title = tab.title,
                    url = tab.url,
                    isPrivate = tab.isPrivate
                )
            }
            persistStandardTabsAsync()
        }
    }

    override fun onProgressChanged(tabId: String, progress: Int) {
        updateTab(tabId) {
            it.copy(
                progress = progress,
                isLoading = progress in 1..99
            )
        }
    }

    override fun onTitleReceived(tabId: String, title: String) {
        updateTab(tabId) { it.copy(title = title) }
        persistStandardTabsAsync()
    }

    override fun onNavigationHistoryUpdated(
        tabId: String,
        canGoBack: Boolean,
        canGoForward: Boolean
    ) {
        updateTab(tabId) {
            it.copy(
                canWebViewGoBack = canGoBack,
                canWebViewGoForward = canGoForward
            )
        }
    }

    override fun onPageError(tabId: String, error: WebPageError) {
        updateTab(tabId) {
            it.copy(
                isLoading = false,
                progress = 0,
                pageError = error
            )
        }
    }

    override fun onSslError(tabId: String, error: SslErrorDetails) {
        updateTab(tabId) {
            it.copy(
                isLoading = false,
                progress = 0,
                securityState = ConnectionSecurityState.SSL_ERROR,
                sslError = error
            )
        }
    }

    override fun onExternalSchemeRequested(tabId: String, rawUri: String) {
        _effects.tryEmit(BrowserUiEffect.OpenExternalUri(rawUri))
    }

    override fun onBlockedSchemeAttempt(tabId: String, rawUrl: String, scheme: String) {
        updateTab(tabId) {
            it.copy(
                isHome = false,
                isLoading = false,
                progress = 0,
                pageError = WebPageError(
                    url = rawUrl,
                    errorCode = -900,
                    description = "Blocked unsupported or unsafe URL scheme: $scheme:",
                    isBlockedScheme = true
                )
            )
        }
    }

    override fun onFindMatchesUpdated(tabId: String, activeOrdinal: Int, totalMatches: Int) {
        if (tabId != _uiState.value.activeTabId) return
        _uiState.update { state ->
            state.copy(
                findInPage = state.findInPage.copy(
                    activeMatchOrdinal = if (totalMatches > 0) activeOrdinal + 1 else 0,
                    totalMatches = totalMatches
                )
            )
        }
    }

    private fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) transform(tab) else tab
                }
            )
        }
    }

    class Factory(
        private val navigationPolicy: UrlNavigationPolicy,
        private val themePreferences: ThemePreferencesStore,
        private val bookmarkRepository: BookmarkRepository,
        private val historyRepository: HistoryRepository,
        private val downloadRepository: DownloadRepository,
        private val tabPersistenceRepository: TabPersistenceRepository,
        private val downloadExecutor: DownloadExecutor,
        private val narayanSearchRepository: NarayanSearchRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(BrowserViewModel::class.java)) {
                "Unsupported ViewModel class: ${modelClass.name}"
            }
            return BrowserViewModel(
                navigationPolicy = navigationPolicy,
                themePreferences = themePreferences,
                bookmarkRepository = bookmarkRepository,
                historyRepository = historyRepository,
                downloadRepository = downloadRepository,
                tabPersistenceRepository = tabPersistenceRepository,
                downloadExecutor = downloadExecutor,
                narayanSearchRepository = narayanSearchRepository,
                settingsRepository = settingsRepository
            ) as T
        }
    }

    companion object {
        private const val SUGGESTION_DEBOUNCE_MS = 220L
    }
}
