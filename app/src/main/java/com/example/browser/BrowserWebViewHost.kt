package com.example.browser

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.tabs.BrowserTab
import com.example.tabs.TabWebViewCallbacks
import com.example.tabs.WebViewSessionStore

/**
 * Hosts the active tab's live Chromium WebView inside a Compose FrameLayout container.
 * Re-attaches existing per-tab WebView instances seamlessly when switching tabs so pages
 * keep their DOM state, scroll position, and native Chromium back/forward stack.
 */
@Composable
fun BrowserWebViewHost(
    activeTab: BrowserTab,
    pendingLoadUrl: String?,
    isDarkTheme: Boolean,
    sessionStore: WebViewSessionStore,
    callbacks: TabWebViewCallbacks,
    onPendingLoadConsumed: (tabId: String, url: String) -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(isDarkTheme) {
        sessionStore.updateDarkThemeForAll(isDarkTheme)
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            FrameLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        },
        update = { container ->
            val webView = sessionStore.getOrCreate(
                context = container.context,
                tab = activeTab,
                isDarkTheme = isDarkTheme,
                callbacks = callbacks
            )

            val currentlyAttached = container.getChildAt(0)
            if (currentlyAttached !== webView) {
                container.removeAllViews()
                (webView.parent as? ViewGroup)?.removeView(webView)
                container.addView(
                    webView,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }

            if (!pendingLoadUrl.isNullOrBlank()) {
                webView.loadUrl(pendingLoadUrl)
                onPendingLoadConsumed(activeTab.id, pendingLoadUrl)
            }
        }
    )
}
