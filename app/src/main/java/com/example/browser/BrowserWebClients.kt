package com.example.browser

import android.graphics.Bitmap
import android.net.http.SslError
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.privacy.NavigationDecision
import com.example.privacy.SslErrorDetails
import com.example.privacy.UrlNavigationPolicy
import com.example.privacy.WebPageError
import com.example.tabs.TabWebViewCallbacks

/**
 * Security-hardened WebViewClient for Narayan Browser.
 * - Filters every URL through [UrlNavigationPolicy] before allowing navigation.
 * - Never bypasses TLS/SSL errors: always invokes [SslErrorHandler.cancel].
 * - Reports main-frame load errors to render custom Compose error screens.
 */
class BrowserWebViewClient(
    private val tabId: String,
    private val navigationPolicy: UrlNavigationPolicy,
    private val callbacks: TabWebViewCallbacks
) : WebViewClient() {

    override fun shouldOverrideUrlLoading(
        view: WebView?,
        request: WebResourceRequest?
    ): Boolean {
        val rawUrl = request?.url?.toString() ?: return true
        return when (val decision = navigationPolicy.evaluateWebViewNavigation(rawUrl)) {
            is NavigationDecision.LoadWebUrl -> false
            is NavigationDecision.OpenExternalScheme -> {
                callbacks.onExternalSchemeRequested(tabId, decision.rawUri)
                true
            }
            is NavigationDecision.BlockedScheme -> {
                callbacks.onBlockedSchemeAttempt(tabId, decision.rawInput, decision.scheme)
                true
            }
            NavigationDecision.OpenHome -> true
        }
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        if (!url.isNullOrBlank()) {
            callbacks.onPageStarted(tabId, url)
        }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        if (!url.isNullOrBlank()) {
            callbacks.onPageFinished(
                tabId = tabId,
                url = url,
                title = view?.title,
                canGoBack = view?.canGoBack() ?: false,
                canGoForward = view?.canGoForward() ?: false
            )
        }
    }

    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
        super.doUpdateVisitedHistory(view, url, isReload)
        callbacks.onNavigationHistoryUpdated(
            tabId = tabId,
            canGoBack = view?.canGoBack() ?: false,
            canGoForward = view?.canGoForward() ?: false
        )
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?
    ) {
        if (request?.isForMainFrame == true) {
            val failingUrl = request.url?.toString().orEmpty()
            val errorCode = error?.errorCode ?: ERROR_UNKNOWN
            val description = error?.description?.toString()?.takeIf { it.isNotBlank() }
                ?: "Unable to reach the requested server."
            callbacks.onPageError(
                tabId = tabId,
                error = WebPageError(
                    url = failingUrl,
                    errorCode = errorCode,
                    description = description
                )
            )
        }
    }

    override fun onReceivedSslError(
        view: WebView?,
        handler: SslErrorHandler?,
        error: SslError?
    ) {
        // Strict TLS policy: NEVER call handler.proceed() automatically.
        handler?.cancel()
        val primaryError = error?.primaryError ?: SslError.SSL_INVALID
        val reason = when (primaryError) {
            SslError.SSL_EXPIRED -> "The server's security certificate has expired."
            SslError.SSL_IDMISMATCH -> "The certificate hostname does not match this website."
            SslError.SSL_NOTYETVALID -> "The server's security certificate is not yet valid."
            SslError.SSL_UNTRUSTED -> "The certificate authority is not trusted by Android."
            SslError.SSL_DATE_INVALID -> "The certificate date is invalid."
            else -> "A TLS certificate validation error occurred."
        }
        callbacks.onSslError(
            tabId = tabId,
            error = SslErrorDetails(
                url = error?.url ?: view?.url.orEmpty(),
                primaryErrorCode = primaryError,
                reason = reason
            )
        )
    }
}

/**
 * Security-hardened WebChromeClient.
 * Reports load progress and page titles while denying website hardware/location
 * permission requests until explicit user consent prompts are introduced in Phase 5.
 */
class BrowserWebChromeClient(
    private val tabId: String,
    private val callbacks: TabWebViewCallbacks
) : WebChromeClient() {

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        super.onProgressChanged(view, newProgress)
        callbacks.onProgressChanged(tabId, newProgress.coerceIn(0, 100))
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        super.onReceivedTitle(view, title)
        if (!title.isNullOrBlank()) {
            callbacks.onTitleReceived(tabId, title)
        }
    }

    override fun onPermissionRequest(request: PermissionRequest?) {
        // Never grant camera, microphone, or protected media permissions silently.
        request?.deny()
    }

    override fun onGeolocationPermissionsShowPrompt(
        origin: String?,
        callback: GeolocationPermissions.Callback?
    ) {
        // Never grant location permissions silently.
        callback?.invoke(origin, false, false)
    }
}
