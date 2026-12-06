package com.example.tabs

import com.example.privacy.ConnectionSecurityState
import com.example.privacy.SslErrorDetails
import com.example.privacy.UrlNavigationPolicy
import com.example.privacy.WebPageError
import com.example.privacy.WebSecurityEvent
import java.util.UUID

/**
 * Immutable per-tab state holding current navigation metadata, Chromium back/forward
 * capability flags, an ordered navigation history trail, and security telemetry.
 */
data class TabState(
    val id: String = UUID.randomUUID().toString(),
    val url: String = UrlNavigationPolicy.HOME_URL,
    val title: String = "New Tab",
    val isHome: Boolean = true,
    val isPrivate: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isDesktopMode: Boolean = false,
    val navigationHistory: List<String> = emptyList(),
    val historyIndex: Int = -1,
    val securityState: ConnectionSecurityState = ConnectionSecurityState.HOME,
    val pageError: WebPageError? = null,
    val sslError: SslErrorDetails? = null,
    val recentSecurityEvents: List<WebSecurityEvent> = emptyList()
) {
    val hasHistoryBack: Boolean
        get() = canGoBack || historyIndex > 0 || (!isHome && navigationHistory.isNotEmpty())

    val hasHistoryForward: Boolean
        get() = canGoForward || (historyIndex in 0 until navigationHistory.lastIndex)

    fun recordNavigation(targetUrl: String): TabState {
        if (targetUrl.isBlank() || targetUrl == UrlNavigationPolicy.HOME_URL) return this
        val currentUrl = navigationHistory.getOrNull(historyIndex)
        if (currentUrl == targetUrl) return this

        val truncated = if (historyIndex in navigationHistory.indices) {
            navigationHistory.subList(0, historyIndex + 1)
        } else {
            navigationHistory
        }
        val updatedHistory = truncated + targetUrl
        val newIndex = updatedHistory.lastIndex
        return copy(
            url = targetUrl,
            isHome = false,
            navigationHistory = updatedHistory,
            historyIndex = newIndex,
            canGoBack = newIndex > 0,
            canGoForward = false
        )
    }

    fun stepBackInHistory(): TabState {
        if (historyIndex > 0) {
            val prevIndex = historyIndex - 1
            return copy(
                url = navigationHistory[prevIndex],
                isHome = false,
                historyIndex = prevIndex,
                canGoBack = prevIndex > 0,
                canGoForward = true
            )
        }
        return copy(
            isHome = true,
            isLoading = false,
            progress = 0,
            securityState = ConnectionSecurityState.HOME,
            canGoBack = false,
            canGoForward = navigationHistory.isNotEmpty()
        )
    }

    fun stepForwardInHistory(): TabState {
        if (isHome && navigationHistory.isNotEmpty()) {
            val targetIndex = historyIndex.coerceIn(0, navigationHistory.lastIndex)
            return copy(
                url = navigationHistory[targetIndex],
                isHome = false,
                historyIndex = targetIndex,
                canGoBack = targetIndex > 0,
                canGoForward = targetIndex < navigationHistory.lastIndex
            )
        }
        if (historyIndex in 0 until navigationHistory.lastIndex) {
            val nextIndex = historyIndex + 1
            return copy(
                url = navigationHistory[nextIndex],
                isHome = false,
                historyIndex = nextIndex,
                canGoBack = true,
                canGoForward = nextIndex < navigationHistory.lastIndex
            )
        }
        return this
    }
}

data class TabUiState(
    val tabs: List<TabState> = listOf(TabState()),
    val activeTabId: String = tabs.first().id
) {
    val activeTab: TabState
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    val tabCount: Int
        get() = tabs.size
}
