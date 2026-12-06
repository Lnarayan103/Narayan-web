package com.example.privacy

import android.graphics.Bitmap
import android.os.Message
import android.webkit.ConsoleMessage
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView

/**
 * Typed security events observed by [SecureWebChromeClient] while rendering untrusted web pages.
 */
sealed class WebSecurityEvent(val timestampMs: Long = System.currentTimeMillis()) {
    data class HardwarePermissionDenied(
        val origin: String,
        val requestedResources: List<String>
    ) : WebSecurityEvent()

    data class GeolocationDenied(
        val origin: String
    ) : WebSecurityEvent()

    data class PopupWindowBlocked(
        val sourceUrl: String,
        val isUserGesture: Boolean
    ) : WebSecurityEvent()

    data class ConsoleSecurityAlert(
        val message: String,
        val sourceId: String,
        val lineNumber: Int
    ) : WebSecurityEvent()

    data class UnsafeJsDialogBlocked(
        val dialogType: String,
        val sourceUrl: String
    ) : WebSecurityEvent()
}

interface SecureChromeEventListener {
    fun onProgressChanged(tabId: String, progress: Int)
    fun onTitleReceived(tabId: String, title: String)
    fun onFaviconReceived(tabId: String, icon: Bitmap?) {}
    fun onSecurityEvent(tabId: String, event: WebSecurityEvent) {}
}

/**
 * Custom [WebChromeClient] that monitors page loading progress, titles, and security events:
 * - Denies website camera/microphone/media permission requests without explicit user consent.
 * - Denies silent geolocation prompts.
 * - Blocks unrequested popup windows (`window.open` / `target=_blank` abuse).
 * - Monitors browser console messages for Content-Security-Policy, TLS, and Mixed-Content alerts.
 * - Cancels abusive modal JS prompt dialogs from untrusted pages.
 */
class SecureWebChromeClient(
    private val tabId: String,
    private val listener: SecureChromeEventListener
) : WebChromeClient() {

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        super.onProgressChanged(view, newProgress)
        listener.onProgressChanged(tabId, newProgress.coerceIn(0, 100))
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        super.onReceivedTitle(view, title)
        if (!title.isNullOrBlank()) {
            listener.onTitleReceived(tabId, title)
        }
    }

    override fun onReceivedIcon(view: WebView?, icon: Bitmap?) {
        super.onReceivedIcon(view, icon)
        listener.onFaviconReceived(tabId, icon)
    }

    override fun onPermissionRequest(request: PermissionRequest?) {
        if (request == null) return
        val origin = request.origin?.toString().orEmpty()
        val resources = request.resources?.toList().orEmpty()
        request.deny()
        listener.onSecurityEvent(
            tabId,
            WebSecurityEvent.HardwarePermissionDenied(
                origin = origin,
                requestedResources = resources
            )
        )
    }

    override fun onGeolocationPermissionsShowPrompt(
        origin: String?,
        callback: GeolocationPermissions.Callback?
    ) {
        callback?.invoke(origin, false, false)
        listener.onSecurityEvent(
            tabId,
            WebSecurityEvent.GeolocationDenied(origin = origin.orEmpty())
        )
    }

    override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: Message?
    ): Boolean {
        listener.onSecurityEvent(
            tabId,
            WebSecurityEvent.PopupWindowBlocked(
                sourceUrl = view?.url.orEmpty(),
                isUserGesture = isUserGesture
            )
        )
        return false
    }

    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
        if (consoleMessage != null) {
            val text = consoleMessage.message().orEmpty()
            if (isSecurityRelevantConsoleMessage(consoleMessage.messageLevel(), text)) {
                listener.onSecurityEvent(
                    tabId,
                    WebSecurityEvent.ConsoleSecurityAlert(
                        message = text,
                        sourceId = consoleMessage.sourceId().orEmpty(),
                        lineNumber = consoleMessage.lineNumber()
                    )
                )
            }
        }
        return super.onConsoleMessage(consoleMessage)
    }

    override fun onJsAlert(
        view: WebView?,
        url: String?,
        message: String?,
        result: JsResult?
    ): Boolean {
        result?.cancel()
        listener.onSecurityEvent(
            tabId,
            WebSecurityEvent.UnsafeJsDialogBlocked("alert", url.orEmpty())
        )
        return true
    }

    override fun onJsConfirm(
        view: WebView?,
        url: String?,
        message: String?,
        result: JsResult?
    ): Boolean {
        result?.cancel()
        listener.onSecurityEvent(
            tabId,
            WebSecurityEvent.UnsafeJsDialogBlocked("confirm", url.orEmpty())
        )
        return true
    }

    override fun onJsPrompt(
        view: WebView?,
        url: String?,
        message: String?,
        defaultValue: String?,
        result: JsPromptResult?
    ): Boolean {
        result?.cancel()
        listener.onSecurityEvent(
            tabId,
            WebSecurityEvent.UnsafeJsDialogBlocked("prompt", url.orEmpty())
        )
        return true
    }

    companion object {
        internal fun isSecurityRelevantConsoleMessage(
            level: ConsoleMessage.MessageLevel,
            message: String
        ): Boolean {
            if (level != ConsoleMessage.MessageLevel.ERROR &&
                level != ConsoleMessage.MessageLevel.WARNING
            ) {
                return false
            }
            val lower = message.lowercase()
            return lower.contains("mixed content") ||
                lower.contains("content security policy") ||
                lower.contains("csp") ||
                lower.contains("cors") ||
                lower.contains("certificate") ||
                lower.contains("blocked:") ||
                lower.contains("insecure")
        }
    }
}
