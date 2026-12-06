package com.example.tabs

import android.os.Bundle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.privacy.ConnectionSecurityState
import com.example.privacy.NavigationDecision
import com.example.privacy.UrlNavigationPolicy
import com.example.privacy.WebSecurityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Abstraction over in-memory Chromium WebView instances managed per tab.
 * Enables [TabViewModel] to manage live WebViews, pause/resume on tab switches,
 * save/restore WebBackForwardList bundles, and destroy WebViews cleanly without
 * holding direct Android View references inside ViewModel unit tests.
 */
interface WebViewInstancePool {
    fun loadUrl(tabId: String, url: String)
    fun reload(tabId: String)
    fun stopLoading(tabId: String)
    fun goBack(tabId: String): Boolean
    fun goForward(tabId: String): Boolean
    fun onTabPaused(tabId: String): Bundle?
    fun onTabResumed(tabId: String, savedState: Bundle?)
    fun destroyTab(tabId: String)
    fun destroyAll()
}

/**
 * Dedicated ViewModel managing multiple in-memory browser tabs and their live WebView instances.
 * Preserves each tab's DOM, scroll position, WebBackForwardList snapshot, and history trail
 * across tab additions, switches, and removals.
 */
class TabViewModel(
    private val navigationPolicy: UrlNavigationPolicy,
    private val webViewPool: WebViewInstancePool
) : ViewModel() {

    private val _uiState = MutableStateFlow(TabUiState())
    val uiState: StateFlow<TabUiState> = _uiState.asStateFlow()

    // In-memory WebView state bundles (WebBackForwardList snapshots) per tab ID
    private val savedStateBundles = mutableMapOf<String, Bundle>()

    fun addTab(initialUrl: String? = null, isPrivate: Boolean = false): String {
        val currentActiveId = _uiState.value.activeTabId
        pauseTabInMemory(currentActiveId)

        val newTab = TabState(
            title = if (isPrivate) "Private Tab" else "New Tab",
            isPrivate = isPrivate
        )
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs + newTab,
                activeTabId = newTab.id
            )
        }

        if (!initialUrl.isNullOrBlank()) {
            navigateInTab(newTab.id, initialUrl)
        }
        return newTab.id
    }

    fun switchTab(targetTabId: String): Boolean {
        val current = _uiState.value
        if (current.activeTabId == targetTabId) return true
        if (current.tabs.none { it.id == targetTabId }) return false

        // Pause outgoing tab and snapshot its WebBackForwardList without destroying it
        pauseTabInMemory(current.activeTabId)

        _uiState.update { it.copy(activeTabId = targetTabId) }

        // Resume incoming tab with its preserved in-memory WebView & history snapshot
        webViewPool.onTabResumed(targetTabId, savedStateBundles[targetTabId])
        return true
    }

    fun removeTab(tabId: String) {
        savedStateBundles.remove(tabId)
        webViewPool.destroyTab(tabId)

        var nextActiveToResume: String? = null
        _uiState.update { state ->
            val removeIndex = state.tabs.indexOfFirst { it.id == tabId }
            if (removeIndex == -1) return@update state

            val remaining = state.tabs.filterNot { it.id == tabId }
            if (remaining.isEmpty()) {
                val freshTab = TabState()
                state.copy(
                    tabs = listOf(freshTab),
                    activeTabId = freshTab.id
                )
            } else {
                val nextActiveId = if (state.activeTabId == tabId) {
                    val neighborIndex = (removeIndex - 1).coerceAtLeast(0)
                    remaining[neighborIndex].id.also { nextActiveToResume = it }
                } else {
                    state.activeTabId
                }
                state.copy(
                    tabs = remaining,
                    activeTabId = nextActiveId
                )
            }
        }

        nextActiveToResume?.let { id ->
            webViewPool.onTabResumed(id, savedStateBundles[id])
        }
    }

    fun navigateInActiveTab(rawInput: String): NavigationDecision {
        return navigateInTab(_uiState.value.activeTabId, rawInput)
    }

    fun navigateInTab(tabId: String, rawInput: String): NavigationDecision {
        val decision = navigationPolicy.resolveUserInput(rawInput)
        when (decision) {
            is NavigationDecision.LoadWebUrl -> {
                val security = navigationPolicy.securityStateForUrl(
                    url = decision.url,
                    isHome = false,
                    hasSslError = false
                )
                updateTab(tabId) { tab ->
                    tab.recordNavigation(decision.url).copy(
                        isLoading = true,
                        progress = 10,
                        securityState = security,
                        pageError = null,
                        sslError = null
                    )
                }
                webViewPool.loadUrl(tabId, decision.url)
            }
            NavigationDecision.OpenHome -> {
                webViewPool.stopLoading(tabId)
                updateTab(tabId) {
                    it.copy(
                        isHome = true,
                        isLoading = false,
                        progress = 0,
                        securityState = ConnectionSecurityState.HOME
                    )
                }
            }
            is NavigationDecision.BlockedScheme,
            is NavigationDecision.OpenExternalScheme -> Unit
        }
        return decision
    }

    fun goBack(): Boolean {
        val tab = _uiState.value.activeTab
        if (!tab.hasHistoryBack) return false

        val webViewHandled = webViewPool.goBack(tab.id)
        updateTab(tab.id) { current ->
            val stepped = current.stepBackInHistory()
            if (webViewHandled) {
                stepped.copy(
                    securityState = navigationPolicy.securityStateForUrl(
                        url = stepped.url,
                        isHome = stepped.isHome,
                        hasSslError = false
                    )
                )
            } else {
                stepped
            }
        }
        return true
    }

    fun goForward(): Boolean {
        val tab = _uiState.value.activeTab
        if (!tab.hasHistoryForward) return false

        val webViewHandled = webViewPool.goForward(tab.id)
        updateTab(tab.id) { current ->
            val stepped = current.stepForwardInHistory()
            if (!webViewHandled && !stepped.isHome) {
                webViewPool.loadUrl(tab.id, stepped.url)
            }
            stepped.copy(
                securityState = navigationPolicy.securityStateForUrl(
                    url = stepped.url,
                    isHome = stepped.isHome,
                    hasSslError = false
                )
            )
        }
        return true
    }

    fun reloadOrStop() {
        val tab = _uiState.value.activeTab
        if (tab.isHome) return
        if (tab.isLoading) {
            webViewPool.stopLoading(tab.id)
            updateTab(tab.id) { it.copy(isLoading = false, progress = 0) }
        } else {
            updateTab(tab.id) { it.copy(isLoading = true, progress = 10, pageError = null) }
            webViewPool.reload(tab.id)
        }
    }

    fun onWebViewProgressChanged(tabId: String, progress: Int) {
        updateTab(tabId) {
            it.copy(
                progress = progress.coerceIn(0, 100),
                isLoading = progress in 1..99
            )
        }
    }

    fun onWebViewTitleChanged(tabId: String, title: String) {
        if (title.isBlank()) return
        updateTab(tabId) { it.copy(title = title) }
    }

    fun onWebViewNavigationSynced(
        tabId: String,
        url: String,
        canGoBack: Boolean,
        canGoForward: Boolean
    ) {
        val security = navigationPolicy.securityStateForUrl(
            url = url,
            isHome = false,
            hasSslError = false
        )
        updateTab(tabId) { tab ->
            tab.recordNavigation(url).copy(
                canGoBack = canGoBack,
                canGoForward = canGoForward,
                securityState = security
            )
        }
    }

    fun onSecurityEvent(tabId: String, event: WebSecurityEvent) {
        updateTab(tabId) { tab ->
            val updated = (listOf(event) + tab.recentSecurityEvents).take(MAX_SECURITY_EVENTS_PER_TAB)
            tab.copy(recentSecurityEvents = updated)
        }
    }

    fun getSavedBundle(tabId: String): Bundle? = savedStateBundles[tabId]

    private fun pauseTabInMemory(tabId: String) {
        val snapshot = webViewPool.onTabPaused(tabId)
        if (snapshot != null) {
            savedStateBundles[tabId] = snapshot
        }
    }

    private fun updateTab(tabId: String, transform: (TabState) -> TabState) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.id == tabId) transform(tab) else tab
                }
            )
        }
    }

    override fun onCleared() {
        savedStateBundles.clear()
        webViewPool.destroyAll()
        super.onCleared()
    }

    class Factory(
        private val navigationPolicy: UrlNavigationPolicy,
        private val webViewPool: WebViewInstancePool
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(TabViewModel::class.java)) {
                "Unsupported ViewModel class: ${modelClass.name}"
            }
            return TabViewModel(navigationPolicy, webViewPool) as T
        }
    }

    companion object {
        private const val MAX_SECURITY_EVENTS_PER_TAB = 20
    }
}
