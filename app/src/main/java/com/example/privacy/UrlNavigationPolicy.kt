package com.example.privacy

import com.example.search.SearchQueryRouter
import java.net.URI

sealed class NavigationDecision {
    data class LoadWebUrl(val url: String) : NavigationDecision()
    data class OpenExternalScheme(val rawUri: String) : NavigationDecision()
    data class BlockedScheme(val rawInput: String, val scheme: String) : NavigationDecision()
    data object OpenHome : NavigationDecision()
}

/**
 * Validates and normalizes user address bar inputs and WebView navigation requests.
 * Enforces strict scheme filtering so untrusted content cannot invoke file:, content:,
 * data:, blob:, or javascript: navigations.
 */
class UrlNavigationPolicy(
    private val searchQueryRouter: SearchQueryRouter
) {

    fun resolveUserInput(rawInput: String): NavigationDecision {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || trimmed.equals(HOME_URL, ignoreCase = true)) {
            return NavigationDecision.OpenHome
        }

        // Check bare web addresses (including host:port such as localhost:3000) before
        // interpreting a colon as a URI scheme delimiter.
        if (looksLikeWebAddress(trimmed)) {
            val defaultScheme = if (isLocalHostOrIp(trimmed)) "http://" else "https://"
            val candidate = "$defaultScheme$trimmed"
            val sanitized = sanitizeHttpUrl(candidate)
            if (sanitized != null) {
                return NavigationDecision.LoadWebUrl(sanitized)
            }
        }

        val schemeMatch = SCHEME_PREFIX_REGEX.find(trimmed)
        if (schemeMatch != null) {
            val scheme = schemeMatch.groupValues[1].lowercase()
            return when {
                scheme == "http" || scheme == "https" -> {
                    val sanitized = sanitizeHttpUrl(trimmed)
                    if (sanitized != null) {
                        NavigationDecision.LoadWebUrl(sanitized)
                    } else {
                        NavigationDecision.LoadWebUrl(searchQueryRouter.buildSearchUrl(trimmed))
                    }
                }
                BLOCKED_SCHEMES.contains(scheme) -> NavigationDecision.BlockedScheme(trimmed, scheme)
                ALLOWED_EXTERNAL_SCHEMES.contains(scheme) -> NavigationDecision.OpenExternalScheme(trimmed)
                else -> NavigationDecision.BlockedScheme(trimmed, scheme)
            }
        }

        return NavigationDecision.LoadWebUrl(searchQueryRouter.buildSearchUrl(trimmed))
    }

    fun evaluateWebViewNavigation(rawUrl: String): NavigationDecision {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return NavigationDecision.BlockedScheme(rawUrl, "empty")
        }
        val schemeMatch = SCHEME_PREFIX_REGEX.find(trimmed)
        val scheme = schemeMatch?.groupValues?.get(1)?.lowercase()
            ?: return NavigationDecision.BlockedScheme(rawUrl, "unknown")

        return when {
            scheme == "http" || scheme == "https" -> NavigationDecision.LoadWebUrl(trimmed)
            ALLOWED_EXTERNAL_SCHEMES.contains(scheme) -> NavigationDecision.OpenExternalScheme(trimmed)
            else -> NavigationDecision.BlockedScheme(trimmed, scheme)
        }
    }

    fun securityStateForUrl(url: String?, isHome: Boolean, hasSslError: Boolean): ConnectionSecurityState {
        if (isHome || url.isNullOrBlank() || url.equals(HOME_URL, ignoreCase = true)) {
            return ConnectionSecurityState.HOME
        }
        if (hasSslError) {
            return ConnectionSecurityState.SSL_ERROR
        }
        return when {
            url.startsWith("https://", ignoreCase = true) -> ConnectionSecurityState.SECURE_HTTPS
            url.startsWith("http://", ignoreCase = true) -> ConnectionSecurityState.INSECURE_HTTP
            else -> ConnectionSecurityState.INSECURE_HTTP
        }
    }

    fun extractDisplayHost(url: String): String {
        if (url.isBlank() || url.equals(HOME_URL, ignoreCase = true)) return ""
        return try {
            val uri = URI(url)
            val host = uri.host?.removePrefix("www.")
            if (!host.isNullOrBlank()) host else url
        } catch (_: Exception) {
            url
        }
    }

    private fun looksLikeWebAddress(input: String): Boolean {
        if (input.contains(' ')) return false
        if (LOCALHOST_REGEX.matches(input)) return true
        if (IPV4_REGEX.matches(input)) return true
        return DOMAIN_REGEX.matches(input)
    }

    private fun isLocalHostOrIp(input: String): Boolean {
        return LOCALHOST_REGEX.matches(input) || IPV4_REGEX.matches(input)
    }

    private fun sanitizeHttpUrl(candidate: String): String? {
        return try {
            val uri = URI(candidate)
            val scheme = uri.scheme?.lowercase()
            if ((scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()) {
                uri.toASCIIString()
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val HOME_URL = "narayan://home"

        private val SCHEME_PREFIX_REGEX = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):")
        private val LOCALHOST_REGEX = Regex("^localhost(:\\d{1,5})?(/.*)?$", RegexOption.IGNORE_CASE)
        private val IPV4_REGEX = Regex(
            "^((25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\.){3}(25[0-5]|2[0-4]\\d|[01]?\\d\\d?)(:\\d{1,5})?(/.*)?$"
        )
        private val DOMAIN_REGEX = Regex(
            "^([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,24}(:\\d{1,5})?(/.*)?$"
        )

        private val BLOCKED_SCHEMES = setOf(
            "javascript",
            "file",
            "content",
            "data",
            "blob",
            "vbscript",
            "intent",
            "about",
            "chrome"
        )

        private val ALLOWED_EXTERNAL_SCHEMES = setOf("mailto", "tel", "sms", "geo")
    }
}
