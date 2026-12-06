package com.example.privacy

import android.annotation.SuppressLint
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.webkit.ProfileStore
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

data class SecureWebViewConfig(
    val enableJavaScript: Boolean = true,
    val enableDomStorage: Boolean = true,
    val isDesktopMode: Boolean = false,
    val isDarkTheme: Boolean = false,
    val isPrivate: Boolean = false,
    val blockThirdPartyCookies: Boolean = true
)

/**
 * Central helper for creating and hardening Chromium [WebView] instances.
 *
 * Security invariants enforced on every configured WebView:
 * - Local file and content URI access disabled (`allowFileAccess = false`, `allowContentAccess = false`).
 * - Cross-origin file URL access disabled (`allowFileAccessFromFileURLs = false`, `allowUniversalAccessFromFileURLs = false`).
 * - JavaScript and DOM storage enabled safely with popup windows and geolocation blocked.
 * - Mixed HTTP content on HTTPS pages strictly forbidden (`MIXED_CONTENT_NEVER_ALLOW`).
 * - Android Safe Browsing enabled and third-party cookies blocked by default.
 * - Private sessions isolated via AndroidX WebKit `ProfileStore` when supported.
 * - Never exposes unrestricted `@JavascriptInterface` native bridges.
 */
object SecureWebViewHelper {

    const val PRIVATE_PROFILE_NAME = "narayan_private_session"

    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    fun isMultiProfileSupported(): Boolean =
        WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    @SuppressLint("SetJavaScriptEnabled")
    @Suppress("DEPRECATION")
    fun applySecureSettings(
        webView: WebView,
        config: SecureWebViewConfig = SecureWebViewConfig()
    ) {
        if (config.isPrivate && isMultiProfileSupported()) {
            try {
                WebViewCompat.setProfile(webView, PRIVATE_PROFILE_NAME)
            } catch (_: IllegalStateException) {
                // Fallback to non-persistent cache & cookie cleanup on exit
            }
        }

        val settings = webView.settings

        // Standard modern web capabilities
        settings.javaScriptEnabled = config.enableJavaScript
        settings.domStorageEnabled = config.enableDomStorage &&
            (!config.isPrivate || isMultiProfileSupported())
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.setSupportZoom(true)
        settings.mediaPlaybackRequiresUserGesture = true

        // Strict file, content, and popup isolation
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.allowFileAccessFromFileURLs = false
        settings.allowUniversalAccessFromFileURLs = false
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(false)
        settings.setGeolocationEnabled(false)
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW

        if (config.isPrivate) {
            settings.cacheMode = WebSettings.LOAD_NO_CACHE
        } else {
            settings.cacheMode = WebSettings.LOAD_DEFAULT
        }

        // Safe Browsing protection
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.safeBrowsingEnabled = true
        } else if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
            WebSettingsCompat.setSafeBrowsingEnabled(settings, true)
        }

        // Cookie isolation
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, !config.blockThirdPartyCookies)

        applyDesktopMode(webView, config.isDesktopMode)
        applyDarkModePreference(webView, config.isDarkTheme)
    }

    fun attachSecureChromeClient(
        webView: WebView,
        tabId: String,
        listener: SecureChromeEventListener
    ): SecureWebChromeClient {
        return SecureWebChromeClient(tabId = tabId, listener = listener).also { client ->
            webView.webChromeClient = client
        }
    }

    fun applyDesktopMode(webView: WebView, isDesktopMode: Boolean) {
        val settings = webView.settings
        val defaultUa = WebSettings.getDefaultUserAgent(webView.context)
        settings.userAgentString = if (isDesktopMode) DESKTOP_USER_AGENT else defaultUa
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
    }

    fun applyDarkModePreference(webView: WebView, isDarkTheme: Boolean) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, isDarkTheme)
        }
    }

    fun purgePrivateSessionData() {
        if (isMultiProfileSupported()) {
            try {
                val store = ProfileStore.getInstance()
                val profile = store.getProfile(PRIVATE_PROFILE_NAME)
                if (profile != null) {
                    profile.cookieManager.removeAllCookies(null)
                    profile.cookieManager.flush()
                    profile.webStorage.deleteAllData()
                    store.deleteProfile(PRIVATE_PROFILE_NAME)
                }
                return
            } catch (_: Exception) {
                // Fall through to best-effort cleanup
            }
        }
        try {
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeSessionCookies(null)
            cookieManager.flush()
            WebStorage.getInstance().deleteAllData()
        } catch (_: Exception) {
            // Best-effort cleanup on older runtimes
        }
    }
}
