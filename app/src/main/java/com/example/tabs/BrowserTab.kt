package com.example.tabs

import com.example.privacy.ConnectionSecurityState
import com.example.privacy.SslErrorDetails
import com.example.privacy.UrlNavigationPolicy
import com.example.privacy.WebPageError
import java.util.UUID

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Tab",
    val url: String = UrlNavigationPolicy.HOME_URL,
    val isHome: Boolean = true,
    val isPrivate: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canWebViewGoBack: Boolean = false,
    val canWebViewGoForward: Boolean = false,
    val hasLoadedWebPage: Boolean = false,
    val isDesktopMode: Boolean = false,
    val securityState: ConnectionSecurityState = ConnectionSecurityState.HOME,
    val pageError: WebPageError? = null,
    val sslError: SslErrorDetails? = null
) {
    val canNavigateBack: Boolean
        get() = !isHome && (canWebViewGoBack || hasLoadedWebPage)

    val canNavigateForward: Boolean
        get() = if (isHome) hasLoadedWebPage else canWebViewGoForward
}

data class FindInPageState(
    val isVisible: Boolean = false,
    val query: String = "",
    val activeMatchOrdinal: Int = 0,
    val totalMatches: Int = 0
)
