package com.example.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class AiCitationDto(
    val index: Int? = null,
    val title: String? = null,
    val url: String? = null,
    val domain: String? = null,
    val snippet: String? = null
)

@JsonClass(generateAdapter = true)
data class SearchResultDto(
    val id: String? = null,
    val title: String? = null,
    val url: String? = null,
    val domain: String? = null,
    val description: String? = null,
    val snippet: String? = null,
    @Json(name = "thumbnail_url") val thumbnailUrl: String? = null,
    val thumbnail: String? = null,
    @Json(name = "image_url") val imageUrl: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val format: String? = null,
    @Json(name = "published_at") val publishedAt: String? = null,
    val source: String? = null,
    val publisher: String? = null,
    val author: String? = null,
    val topic: String? = null,
    @Json(name = "file_size") val fileSize: String? = null,
    @Json(name = "page_count") val pageCount: Int? = null,
    val pages: Int? = null,
    @Json(name = "mime_type") val mimeType: String? = null,
    val duration: String? = null,
    val channel: String? = null,
    val views: String? = null
)

@JsonClass(generateAdapter = true)
data class SearchResponseDto(
    val query: String? = null,
    val category: String? = null,
    val results: List<SearchResultDto>? = null,
    val items: List<SearchResultDto>? = null,
    val sources: List<SearchResultDto>? = null,
    @Json(name = "ai_summary") val aiSummary: String? = null,
    val answer: String? = null,
    val citations: List<AiCitationDto>? = null,
    @Json(name = "follow_up_questions") val followUpQuestions: List<String>? = null,
    val followUps: List<String>? = null,
    val model: String? = null,
    @Json(name = "total_results") val totalResults: Int? = null,
    val total: Int? = null,
    val page: Int? = null,
    @Json(name = "has_more") val hasMore: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class SuggestionsResponseDto(
    val query: String? = null,
    val suggestions: List<String>? = null
)

/**
 * Retrofit contract for the self-hosted Narayan Search backend
 * (Node.js / Express / PostgreSQL / Typesense / Qdrant / Redis / Scrapy).
 */
interface NarayanSearchApi {

    @GET("api/search/web")
    suspend fun searchWeb(
        @Query("q") query: String,
        @Query("page") page: Int = 1
    ): SearchResponseDto

    @GET("api/search/ai")
    suspend fun searchAi(
        @Query("q") query: String
    ): SearchResponseDto

    @GET("api/search/images")
    suspend fun searchImages(
        @Query("q") query: String,
        @Query("page") page: Int = 1
    ): SearchResponseDto

    @GET("api/search/pdfs")
    suspend fun searchPdfs(
        @Query("q") query: String,
        @Query("page") page: Int = 1
    ): SearchResponseDto

    @GET("api/search/news")
    suspend fun searchNews(
        @Query("q") query: String,
        @Query("page") page: Int = 1
    ): SearchResponseDto

    @GET("api/search/videos")
    suspend fun searchVideos(
        @Query("q") query: String,
        @Query("page") page: Int = 1
    ): SearchResponseDto

    @GET("api/search/suggestions")
    suspend fun getSuggestions(
        @Query("q") query: String
    ): SuggestionsResponseDto
}
