package com.example.privacy

import android.webkit.WebView

/**
 * Facade delegating WebView hardening to [SecureWebViewHelper].
 */
object WebViewSecurityConfigurator {

    const val PRIVATE_PROFILE_NAME = SecureWebViewHelper.PRIVATE_PROFILE_NAME

    fun isMultiProfileSupported(): Boolean = SecureWebViewHelper.isMultiProfileSupported()

    fun configure(
        webView: WebView,
        isDesktopMode: Boolean,
        isDarkTheme: Boolean,
        isPrivate: Boolean = false
    ) {
        SecureWebViewHelper.applySecureSettings(
            webView = webView,
            config = SecureWebViewConfig(
                enableJavaScript = true,
                enableDomStorage = true,
                isDesktopMode = isDesktopMode,
                isDarkTheme = isDarkTheme,
                isPrivate = isPrivate,
                blockThirdPartyCookies = true
            )
        )
    }

    fun purgePrivateSessionData() = SecureWebViewHelper.purgePrivateSessionData()

    fun applyDesktopMode(webView: WebView, isDesktopMode: Boolean) =
        SecureWebViewHelper.applyDesktopMode(webView, isDesktopMode)

    fun applyDarkModePreference(webView: WebView, isDarkTheme: Boolean) =
        SecureWebViewHelper.applyDarkModePreference(webView, isDarkTheme)
}
