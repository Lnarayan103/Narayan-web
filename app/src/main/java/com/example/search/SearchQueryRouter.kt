package com.example.search

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

interface SearchEngineProvider {
    val providerName: String
    fun buildQueryUrl(query: String): String
}

/**
 * Phase 1 default search provider.
 * In Phase 3, this abstraction will swap seamlessly to the configurable self-hosted
 * Narayan Search backend API (/api/search/web, /api/search/suggestions, etc.).
 */
class DefaultWebSearchProvider(
    override val providerName: String = "DuckDuckGo"
) : SearchEngineProvider {

    override fun buildQueryUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8.name())
        return "https://duckduckgo.com/?q=$encoded"
    }
}

class SearchQueryRouter(
    private val provider: SearchEngineProvider = DefaultWebSearchProvider()
) {
    val activeProviderName: String
        get() = provider.providerName

    fun buildSearchUrl(query: String): String = provider.buildQueryUrl(query)
}

data class QuickShortcut(
    val id: String,
    val label: String,
    val domain: String,
    val url: String,
    val badgeLetter: String
)

object DefaultQuickShortcuts {
    val items: List<QuickShortcut> = listOf(
        QuickShortcut(
            id = "wikipedia",
            label = "Wikipedia",
            domain = "wikipedia.org",
            url = "https://en.wikipedia.org",
            badgeLetter = "W"
        ),
        QuickShortcut(
            id = "duckduckgo",
            label = "DuckDuckGo",
            domain = "duckduckgo.com",
            url = "https://duckduckgo.com",
            badgeLetter = "D"
        ),
        QuickShortcut(
            id = "github",
            label = "GitHub",
            domain = "github.com",
            url = "https://github.com",
            badgeLetter = "G"
        ),
        QuickShortcut(
            id = "mdn",
            label = "MDN Docs",
            domain = "developer.mozilla.org",
            url = "https://developer.mozilla.org",
            badgeLetter = "M"
        ),
        QuickShortcut(
            id = "hackernews",
            label = "Hacker News",
            domain = "news.ycombinator.com",
            url = "https://news.ycombinator.com",
            badgeLetter = "Y"
        ),
        QuickShortcut(
            id = "reuters",
            label = "Reuters",
            domain = "reuters.com",
            url = "https://www.reuters.com",
            badgeLetter = "R"
        )
    )
}
