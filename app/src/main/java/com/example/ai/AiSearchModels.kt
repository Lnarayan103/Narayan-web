package com.example.ai

import com.example.search.SearchResultItem

/**
 * Verified source citation returned by the self-hosted Narayan AI Search endpoint.
 * All URLs are strictly filtered through UrlNavigationPolicy before entering UI state.
 */
data class AiCitation(
    val index: Int,
    val title: String,
    val url: String,
    val domain: String,
    val snippet: String? = null
)

/**
 * Structured AI answer payload synthesized by the Narayan Search backend (GET /api/search/ai).
 */
data class AiAnswerPayload(
    val answer: String,
    val modelName: String? = null,
    val citations: List<AiCitation> = emptyList(),
    val followUpQuestions: List<String> = emptyList(),
    val relatedSources: List<SearchResultItem> = emptyList()
)
