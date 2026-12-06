package com.example.search

import com.example.ai.AiAnswerPayload
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class SearchCategory(val apiSegment: String, val label: String) {
    WEB("web", "Web"),
    AI("ai", "AI"),
    IMAGES("images", "Images"),
    PDFS("pdfs", "PDFs"),
    NEWS("news", "News"),
    VIDEOS("videos", "Videos")
}

enum class FallbackSearchProvider(
    val storageKey: String,
    val displayName: String
) {
    DUCKDUCKGO("duckduckgo", "DuckDuckGo"),
    STARTPAGE("startpage", "Startpage"),
    BRAVE("brave", "Brave Search");

    fun buildFallbackUrl(query: String, category: SearchCategory = SearchCategory.WEB): String {
        val trimmed = query.trim()
        val effectiveQuery = if (category == SearchCategory.PDFS && !trimmed.contains("filetype:pdf", true)) {
            "$trimmed filetype:pdf"
        } else {
            trimmed
        }
        val encoded = URLEncoder.encode(effectiveQuery, StandardCharsets.UTF_8.name())
        return when (this) {
            DUCKDUCKGO -> when (category) {
                SearchCategory.IMAGES -> "https://duckduckgo.com/?q=$encoded&iax=images&ia=images"
                SearchCategory.NEWS -> "https://duckduckgo.com/?q=$encoded&iar=news&ia=news"
                SearchCategory.VIDEOS -> "https://duckduckgo.com/?q=$encoded&iax=videos&ia=videos"
                else -> "https://duckduckgo.com/?q=$encoded"
            }
            STARTPAGE -> when (category) {
                SearchCategory.IMAGES -> "https://www.startpage.com/sp/search?cat=pics&query=$encoded"
                SearchCategory.NEWS -> "https://www.startpage.com/sp/search?cat=news&query=$encoded"
                SearchCategory.VIDEOS -> "https://www.startpage.com/sp/search?cat=video&query=$encoded"
                else -> "https://www.startpage.com/sp/search?query=$encoded"
            }
            BRAVE -> when (category) {
                SearchCategory.IMAGES -> "https://search.brave.com/images?q=$encoded"
                SearchCategory.NEWS -> "https://search.brave.com/news?q=$encoded"
                SearchCategory.VIDEOS -> "https://search.brave.com/videos?q=$encoded"
                else -> "https://search.brave.com/search?q=$encoded"
            }
        }
    }

    companion object {
        fun fromKey(key: String?): FallbackSearchProvider =
            entries.firstOrNull { it.storageKey == key } ?: DUCKDUCKGO
    }
}

data class SearchResultItem(
    val id: String,
    val title: String,
    val url: String,
    val domain: String,
    val description: String,
    val category: SearchCategory,
    val thumbnailUrl: String? = null,
    val imageUrl: String? = null,
    val imageWidth: Int? = null,
    val imageHeight: Int? = null,
    val imageFormat: String? = null,
    val publishedAt: String? = null,
    val source: String? = null,
    val author: String? = null,
    val topic: String? = null,
    val fileSize: String? = null,
    val pageCount: Int? = null,
    val mimeType: String? = null,
    val duration: String? = null,
    val channel: String? = null,
    val views: String? = null
) {
    val bestPreviewImageUrl: String?
        get() = imageUrl ?: thumbnailUrl

    val resolutionLabel: String?
        get() = if (imageWidth != null && imageHeight != null && imageWidth > 0 && imageHeight > 0) {
            "${imageWidth}×${imageHeight}"
        } else {
            null
        }
}

sealed class SearchUiResult {
    data object Idle : SearchUiResult()
    data class Loading(val query: String, val category: SearchCategory) : SearchUiResult()
    data class Success(
        val query: String,
        val category: SearchCategory,
        val items: List<SearchResultItem>,
        val aiSummary: String? = null,
        val aiPayload: AiAnswerPayload? = null,
        val totalResults: Int = items.size,
        val elapsedMs: Long = 0L,
        val currentPage: Int = 1,
        val hasMore: Boolean = false,
        val isLoadingMore: Boolean = false
    ) : SearchUiResult()

    data class ServerNotConfigured(
        val query: String,
        val category: SearchCategory
    ) : SearchUiResult()

    data class Error(
        val query: String,
        val category: SearchCategory,
        val reason: String,
        val statusCode: Int? = null
    ) : SearchUiResult()
}

enum class SuggestionSource {
    BACKEND,
    RECENT_SEARCH,
    BOOKMARK
}

data class SearchSuggestion(
    val text: String,
    val subtitle: String? = null,
    val targetUrl: String? = null,
    val source: SuggestionSource
)

sealed class ServerHealthStatus {
    data object Idle : ServerHealthStatus()
    data object Testing : ServerHealthStatus()
    data class Healthy(val latencyMs: Long, val suggestionCount: Int) : ServerHealthStatus()
    data class Unreachable(val reason: String) : ServerHealthStatus()
}
