package com.example.tabs

import android.content.Context
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebView
import com.example.browser.BrowserWebViewClient
import com.example.privacy.SecureChromeEventListener
import com.example.privacy.SecureWebViewConfig
import com.example.privacy.SecureWebViewHelper
import com.example.privacy.SslErrorDetails
import com.example.privacy.UrlNavigationPolicy
import com.example.privacy.WebPageError
import com.example.privacy.WebSecurityEvent

interface TabWebViewCallbacks {
    fun onPageStarted(tabId: String, url: String)
    fun onPageFinished(tabId: String, url: String, title: String?, canGoBack: Boolean, canGoForward: Boolean)
    fun onProgressChanged(tabId: String, progress: Int)
    fun onTitleReceived(tabId: String, title: String)
    fun onNavigationHistoryUpdated(tabId: String, canGoBack: Boolean, canGoForward: Boolean)
    fun onPageError(tabId: String, error: WebPageError)
    fun onSslError(tabId: String, error: SslErrorDetails)
    fun onExternalSchemeRequested(tabId: String, rawUri: String)
    fun onBlockedSchemeAttempt(tabId: String, rawUrl: String, scheme: String)
    fun onFindMatchesUpdated(tabId: String, activeOrdinal: Int, totalMatches: Int)
    fun onSecurityEvent(tabId: String, event: WebSecurityEvent) {}
    fun onDownloadRequested(
        tabId: String,
        url: String,
        userAgent: String,
        contentDisposition: String,
        mimeType: String,
        contentLength: Long,
        isPrivateTab: Boolean
    )
}

/**
 * Owns live Chromium WebView instances keyed by tab ID and implements [WebViewInstancePool].
 * Switching tabs pauses and snapshots the outgoing WebView while preserving its live DOM,
 * scroll position, and native Chromium WebBackForwardList without reloading.
 */
class WebViewSessionStore(
    private val navigationPolicy: UrlNavigationPolicy
) : WebViewInstancePool {
    private val webViews = mutableMapOf<String, WebView>()
    private val privateTabIds = mutableSetOf<String>()

    fun getOrCreate(
        context: Context,
        tab: BrowserTab,
        isDarkTheme: Boolean,
        callbacks: TabWebViewCallbacks
    ): WebView {
        val existing = webViews[tab.id]
        if (existing != null) {
            SecureWebViewHelper.applyDarkModePreference(existing, isDarkTheme)
            existing.onResume()
            return existing
        }

        val webView = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            SecureWebViewHelper.applySecureSettings(
                webView = this,
                config = SecureWebViewConfig(
                    enableJavaScript = true,
                    enableDomStorage = true,
                    isDesktopMode = tab.isDesktopMode,
                    isDarkTheme = isDarkTheme,
                    isPrivate = tab.isPrivate,
                    blockThirdPartyCookies = true
                )
            )
            webViewClient = BrowserWebViewClient(
                tabId = tab.id,
                navigationPolicy = navigationPolicy,
                callbacks = callbacks
            )
            SecureWebViewHelper.attachSecureChromeClient(
                webView = this,
                tabId = tab.id,
                listener = object : SecureChromeEventListener {
                    override fun onProgressChanged(tabId: String, progress: Int) {
                        callbacks.onProgressChanged(tabId, progress)
                    }

                    override fun onTitleReceived(tabId: String, title: String) {
                        callbacks.onTitleReceived(tabId, title)
                    }

                    override fun onSecurityEvent(tabId: String, event: WebSecurityEvent) {
                        callbacks.onSecurityEvent(tabId, event)
                    }
                }
            )
            setFindListener { activeMatchOrdinal, numberOfMatches, isDoneCounting ->
                if (isDoneCounting) {
                    callbacks.onFindMatchesUpdated(tab.id, activeMatchOrdinal, numberOfMatches)
                }
            }
            setDownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
                callbacks.onDownloadRequested(
                    tabId = tab.id,
                    url = url.orEmpty(),
                    userAgent = userAgent.orEmpty(),
                    contentDisposition = contentDisposition.orEmpty(),
                    mimeType = mimetype.orEmpty(),
                    contentLength = contentLength,
                    isPrivateTab = tab.isPrivate
                )
            }
        }
        webViews[tab.id] = webView
        if (tab.isPrivate) {
            privateTabIds.add(tab.id)
        }
        return webView
    }

    fun getExisting(tabId: String): WebView? = webViews[tabId]

    override fun loadUrl(tabId: String, url: String) {
        webViews[tabId]?.loadUrl(url)
    }

    override fun reload(tabId: String) {
        webViews[tabId]?.reload()
    }

    override fun stopLoading(tabId: String) {
        webViews[tabId]?.stopLoading()
    }

    override fun goBack(tabId: String): Boolean {
        val wv = webViews[tabId] ?: return false
        return if (wv.canGoBack()) {
            wv.goBack()
            true
        } else {
            false
        }
    }

    override fun goForward(tabId: String): Boolean {
        val wv = webViews[tabId] ?: return false
        return if (wv.canGoForward()) {
            wv.goForward()
            true
        } else {
            false
        }
    }

    override fun onTabPaused(tabId: String): Bundle? {
        val wv = webViews[tabId] ?: return null
        wv.onPause()
        return Bundle().also { bundle ->
            wv.saveState(bundle)
        }
    }

    override fun onTabResumed(tabId: String, savedState: Bundle?) {
        val wv = webViews[tabId] ?: return
        if (wv.copyBackForwardList().size == 0 && savedState != null) {
            wv.restoreState(savedState)
        }
        wv.onResume()
    }

    fun setDesktopMode(tabId: String, enabled: Boolean) {
        val wv = webViews[tabId] ?: return
        SecureWebViewHelper.applyDesktopMode(wv, enabled)
        if (!wv.url.isNullOrBlank()) {
            wv.reload()
        }
    }

    fun updateDarkThemeForAll(isDarkTheme: Boolean) {
        webViews.values.forEach { wv ->
            SecureWebViewHelper.applyDarkModePreference(wv, isDarkTheme)
        }
    }

    fun findInPage(tabId: String, query: String) {
        val wv = webViews[tabId] ?: return
        if (query.isBlank()) {
            wv.clearMatches()
        } else {
            wv.findAllAsync(query)
        }
    }

    fun findNext(tabId: String, forward: Boolean) {
        webViews[tabId]?.findNext(forward)
    }

    fun clearFindMatches(tabId: String) {
        webViews[tabId]?.clearMatches()
    }

    override fun destroyTab(tabId: String) {
        val wasPrivate = privateTabIds.remove(tabId)
        val webView = webViews.remove(tabId)
        if (webView != null) {
            detachAndDestroy(webView, clearCache = wasPrivate)
        }
        if (wasPrivate && privateTabIds.isEmpty()) {
            SecureWebViewHelper.purgePrivateSessionData()
        }
    }

    fun destroyPrivateTabs() {
        val ids = privateTabIds.toList()
        privateTabIds.clear()
        ids.forEach { id ->
            val wv = webViews.remove(id)
            if (wv != null) {
                detachAndDestroy(wv, clearCache = true)
            }
        }
        if (ids.isNotEmpty()) {
            SecureWebViewHelper.purgePrivateSessionData()
        }
    }

    override fun destroyAll() {
        val hadPrivate = privateTabIds.isNotEmpty()
        val all = webViews.entries.toList()
        webViews.clear()
        privateTabIds.clear()
        all.forEach { (_, wv) -> detachAndDestroy(wv, clearCache = hadPrivate) }
        if (hadPrivate) {
            SecureWebViewHelper.purgePrivateSessionData()
        }
    }

    private fun detachAndDestroy(webView: WebView, clearCache: Boolean) {
        webView.stopLoading()
        webView.onPause()
        if (clearCache) {
            webView.clearCache(true)
            webView.clearHistory()
            webView.clearFormData()
        }
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.clearMatches()
        webView.destroy()
    }
}
