package com.example

import com.example.privacy.ConnectionSecurityState
import com.example.privacy.NavigationDecision
import com.example.privacy.UrlNavigationPolicy
import com.example.search.SearchQueryRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlNavigationPolicyTest {

    private val policy = UrlNavigationPolicy(SearchQueryRouter())

    @Test
    fun `resolve bare domain upgrades to https`() {
        val decision = policy.resolveUserInput("wikipedia.org")
        assertEquals(NavigationDecision.LoadWebUrl("https://wikipedia.org"), decision)
    }

    @Test
    fun `resolve explicit http url preserves http`() {
        val decision = policy.resolveUserInput("http://example.com/test")
        assertEquals(NavigationDecision.LoadWebUrl("http://example.com/test"), decision)
    }

    @Test
    fun `resolve localhost defaults to http`() {
        val decision = policy.resolveUserInput("localhost:3000/api")
        assertEquals(NavigationDecision.LoadWebUrl("http://localhost:3000/api"), decision)
    }

    @Test
    fun `resolve search phrase routes to search engine`() {
        val decision = policy.resolveUserInput("android jetpack compose webview")
        assertTrue(decision is NavigationDecision.LoadWebUrl)
        val url = (decision as NavigationDecision.LoadWebUrl).url
        assertTrue(url.startsWith("https://duckduckgo.com/?q="))
        assertTrue(url.contains("android"))
    }

    @Test
    fun `blocks unsafe schemes from address bar and webview`() {
        val unsafeInputs = listOf(
            "javascript:alert(1)",
            "file:///etc/hosts",
            "content://com.android.contacts/data",
            "data:text/html,<script>alert(1)</script>",
            "intent://scan/#Intent;end"
        )
        unsafeInputs.forEach { input ->
            assertTrue("Expected blocked scheme for $input", policy.resolveUserInput(input) is NavigationDecision.BlockedScheme)
            assertTrue("Expected WebView blocked scheme for $input", policy.evaluateWebViewNavigation(input) is NavigationDecision.BlockedScheme)
        }
    }

    @Test
    fun `allows mailto and tel as external schemes`() {
        assertTrue(policy.evaluateWebViewNavigation("mailto:hello@example.com") is NavigationDecision.OpenExternalScheme)
        assertTrue(policy.evaluateWebViewNavigation("tel:+15551234567") is NavigationDecision.OpenExternalScheme)
    }

    @Test
    fun `classifies connection security states accurately`() {
        assertEquals(
            ConnectionSecurityState.HOME,
            policy.securityStateForUrl(UrlNavigationPolicy.HOME_URL, isHome = true, hasSslError = false)
        )
        assertEquals(
            ConnectionSecurityState.SECURE_HTTPS,
            policy.securityStateForUrl("https://example.org", isHome = false, hasSslError = false)
        )
        assertEquals(
            ConnectionSecurityState.INSECURE_HTTP,
            policy.securityStateForUrl("http://example.org", isHome = false, hasSslError = false)
        )
        assertEquals(
            ConnectionSecurityState.SSL_ERROR,
            policy.securityStateForUrl("https://expired.badssl.com", isHome = false, hasSslError = true)
        )
    }

    @Test
    fun `extracts clean display host`() {
        assertEquals("en.wikipedia.org", policy.extractDisplayHost("https://en.wikipedia.org/wiki/Kotlin"))
        assertEquals("reuters.com", policy.extractDisplayHost("https://www.reuters.com/world"))
        assertEquals("", policy.extractDisplayHost(UrlNavigationPolicy.HOME_URL))
    }
}
