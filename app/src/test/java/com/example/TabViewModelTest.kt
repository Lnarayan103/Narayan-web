package com.example

import android.os.Bundle
import android.webkit.ConsoleMessage
import com.example.privacy.ConnectionSecurityState
import com.example.privacy.SecureWebChromeClient
import com.example.privacy.UrlNavigationPolicy
import com.example.privacy.WebSecurityEvent
import com.example.search.SearchQueryRouter
import com.example.tabs.TabViewModel
import com.example.tabs.WebViewInstancePool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TabViewModelTest {

    private lateinit var fakePool: FakeWebViewInstancePool
    private lateinit var viewModel: TabViewModel

    @Before
    fun setUp() {
        fakePool = FakeWebViewInstancePool()
        viewModel = TabViewModel(
            navigationPolicy = UrlNavigationPolicy(SearchQueryRouter()),
            webViewPool = fakePool
        )
    }

    @Test
    fun `switching tabs preserves independent navigation history for each tab`() {
        val tab1Id = viewModel.uiState.value.activeTabId
        viewModel.navigateInActiveTab("https://wikipedia.org")
        viewModel.navigateInActiveTab("https://kotlinlang.org")

        val tab2Id = viewModel.addTab("https://developer.android.com")
        viewModel.navigateInActiveTab("https://github.com")

        // Tab 2 should be active with its own 2-step history
        assertEquals(tab2Id, viewModel.uiState.value.activeTabId)
        assertEquals(
            listOf("https://developer.android.com", "https://github.com"),
            viewModel.uiState.value.activeTab.navigationHistory
        )
        assertTrue(fakePool.pausedTabs.contains(tab1Id))

        // Switch back to Tab 1 — Tab 1 history must remain intact and Tab 2 paused
        assertTrue(viewModel.switchTab(tab1Id))
        assertEquals(tab1Id, viewModel.uiState.value.activeTabId)
        assertEquals("https://kotlinlang.org", viewModel.uiState.value.activeTab.url)
        assertEquals(
            listOf("https://wikipedia.org", "https://kotlinlang.org"),
            viewModel.uiState.value.activeTab.navigationHistory
        )
        assertTrue(fakePool.pausedTabs.contains(tab2Id))
        assertTrue(fakePool.resumedTabs.contains(tab1Id))

        // Navigate back inside Tab 1 only
        assertTrue(viewModel.goBack())
        assertEquals("https://wikipedia.org", viewModel.uiState.value.activeTab.url)
        assertTrue(viewModel.uiState.value.activeTab.hasHistoryForward)

        // Switch back to Tab 2 — Tab 2 must still be on GitHub untouched
        assertTrue(viewModel.switchTab(tab2Id))
        assertEquals("https://github.com", viewModel.uiState.value.activeTab.url)
        assertEquals(1, viewModel.uiState.value.activeTab.historyIndex)

        // Go back and forward inside Tab 2
        assertTrue(viewModel.goBack())
        assertEquals("https://developer.android.com", viewModel.uiState.value.activeTab.url)
        assertTrue(viewModel.goForward())
        assertEquals("https://github.com", viewModel.uiState.value.activeTab.url)
    }

    @Test
    fun `removing tabs destroys webview instance and selects neighbor or spawns fresh tab`() {
        val tab1Id = viewModel.uiState.value.activeTabId
        val tab2Id = viewModel.addTab("https://example.com")
        val tab3Id = viewModel.addTab("https://example.org", isPrivate = true)

        assertEquals(3, viewModel.uiState.value.tabCount)
        assertTrue(viewModel.uiState.value.activeTab.isPrivate)

        // Remove active Tab 3 -> falls back to Tab 2 and destroys Tab 3 WebView
        viewModel.removeTab(tab3Id)
        assertEquals(2, viewModel.uiState.value.tabCount)
        assertEquals(tab2Id, viewModel.uiState.value.activeTabId)
        assertTrue(fakePool.destroyedTabs.contains(tab3Id))
        assertTrue(fakePool.resumedTabs.contains(tab2Id))

        // Remove remaining tabs -> closing final tab creates a clean Home tab
        viewModel.removeTab(tab2Id)
        assertEquals(tab1Id, viewModel.uiState.value.activeTabId)
        viewModel.removeTab(tab1Id)
        assertEquals(1, viewModel.uiState.value.tabCount)
        assertTrue(viewModel.uiState.value.activeTab.isHome)
        assertEquals(ConnectionSecurityState.HOME, viewModel.uiState.value.activeTab.securityState)
    }

    @Test
    fun `monitors loading progress title and security events per tab`() {
        val tabId = viewModel.uiState.value.activeTabId
        viewModel.navigateInActiveTab("https://example.com")

        viewModel.onWebViewProgressChanged(tabId, 45)
        assertEquals(45, viewModel.uiState.value.activeTab.progress)
        assertTrue(viewModel.uiState.value.activeTab.isLoading)

        viewModel.onWebViewTitleChanged(tabId, "Example Site")
        assertEquals("Example Site", viewModel.uiState.value.activeTab.title)

        val event = WebSecurityEvent.HardwarePermissionDenied(
            origin = "https://example.com",
            requestedResources = listOf("android.webkit.resource.VIDEO_CAPTURE")
        )
        viewModel.onSecurityEvent(tabId, event)
        assertEquals(1, viewModel.uiState.value.activeTab.recentSecurityEvents.size)
        assertEquals(event, viewModel.uiState.value.activeTab.recentSecurityEvents.first())

        viewModel.onWebViewProgressChanged(tabId, 100)
        assertFalse(viewModel.uiState.value.activeTab.isLoading)
    }

    @Test
    fun `console security filter identifies csp mixed content and ignores benign logs`() {
        assertTrue(
            SecureWebChromeClient.isSecurityRelevantConsoleMessage(
                ConsoleMessage.MessageLevel.ERROR,
                "Refused to execute inline script because it violates Content Security Policy"
            )
        )
        assertTrue(
            SecureWebChromeClient.isSecurityRelevantConsoleMessage(
                ConsoleMessage.MessageLevel.WARNING,
                "Mixed Content: The page was loaded over HTTPS, but requested an insecure image"
            )
        )
        assertFalse(
            SecureWebChromeClient.isSecurityRelevantConsoleMessage(
                ConsoleMessage.MessageLevel.LOG,
                "App initialized successfully"
            )
        )
    }

    private class FakeWebViewInstancePool : WebViewInstancePool {
        val loadedUrls = mutableMapOf<String, MutableList<String>>()
        val historyPositions = mutableMapOf<String, Int>()
        val pausedTabs = mutableListOf<String>()
        val resumedTabs = mutableListOf<String>()
        val destroyedTabs = mutableListOf<String>()
        var destroyedAll = false

        override fun loadUrl(tabId: String, url: String) {
            val list = loadedUrls.getOrPut(tabId) { mutableListOf() }
            list.add(url)
            historyPositions[tabId] = list.lastIndex
        }

        override fun reload(tabId: String) = Unit
        override fun stopLoading(tabId: String) = Unit

        override fun goBack(tabId: String): Boolean {
            val pos = historyPositions[tabId] ?: return false
            if (pos <= 0) return false
            historyPositions[tabId] = pos - 1
            return true
        }

        override fun goForward(tabId: String): Boolean {
            val list = loadedUrls[tabId] ?: return false
            val pos = historyPositions[tabId] ?: return false
            if (pos >= list.lastIndex) return false
            historyPositions[tabId] = pos + 1
            return true
        }

        override fun onTabPaused(tabId: String): Bundle? {
            pausedTabs.add(tabId)
            return null
        }

        override fun onTabResumed(tabId: String, savedState: Bundle?) {
            resumedTabs.add(tabId)
        }

        override fun destroyTab(tabId: String) {
            destroyedTabs.add(tabId)
            loadedUrls.remove(tabId)
            historyPositions.remove(tabId)
        }

        override fun destroyAll() {
            destroyedAll = true
            loadedUrls.clear()
            historyPositions.clear()
        }
    }
}
