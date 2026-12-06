package com.example.search

import com.example.ai.AiAnswerPayload
import com.example.ai.AiCitation
import com.example.network.NarayanApiClientFactory
import com.example.network.SearchResponseDto
import com.example.network.SearchResultDto
import com.example.privacy.NavigationDecision
import com.example.privacy.UrlNavigationPolicy
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

interface NarayanSearchRepository {
    suspend fun search(
        serverBaseUrl: String,
        query: String,
        category: SearchCategory,
        page: Int = 1
    ): SearchUiResult

    suspend fun fetchSuggestions(
        serverBaseUrl: String,
        query: String
    ): List<String>

    suspend fun testServerConnection(serverBaseUrl: String): ServerHealthStatus
}

/**
 * Executes real search and suggestion requests against the configurable self-hosted
 * Narayan Search backend. Never fabricates fake results; filters all returned URLs
 * (results, images, thumbnails, AI citations) through [UrlNavigationPolicy] so
 * untrusted API responses cannot inject unsafe schemes.
 */
class RemoteNarayanSearchRepository(
    private val apiClientFactory: NarayanApiClientFactory,
    private val navigationPolicy: UrlNavigationPolicy
) : NarayanSearchRepository {

    override suspend fun search(
        serverBaseUrl: String,
        query: String,
        category: SearchCategory,
        page: Int
    ): SearchUiResult {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return SearchUiResult.Idle

        if (serverBaseUrl.isBlank()) {
            return SearchUiResult.ServerNotConfigured(trimmedQuery, category)
        }

        val api = apiClientFactory.createSearchApi(serverBaseUrl)
            ?: return SearchUiResult.Error(
                query = trimmedQuery,
                category = category,
                reason = "Invalid Narayan Search server URL. Use a valid http:// or https:// address in Settings."
            )

        val safePage = page.coerceAtLeast(1)
        val startMs = System.currentTimeMillis()
        return try {
            val response: SearchResponseDto = when (category) {
                SearchCategory.WEB -> api.searchWeb(trimmedQuery, safePage)
                SearchCategory.AI -> api.searchAi(trimmedQuery)
                SearchCategory.IMAGES -> api.searchImages(trimmedQuery, safePage)
                SearchCategory.PDFS -> api.searchPdfs(trimmedQuery, safePage)
                SearchCategory.NEWS -> api.searchNews(trimmedQuery, safePage)
                SearchCategory.VIDEOS -> api.searchVideos(trimmedQuery, safePage)
            }
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            mapSearchResponse(
                response = response,
                query = trimmedQuery,
                category = category,
                requestedPage = safePage,
                elapsedMs = elapsed
            )
        } catch (e: HttpException) {
            SearchUiResult.Error(
                query = trimmedQuery,
                category = category,
                reason = "Narayan Search server returned HTTP ${e.code()} (${e.message()}).",
                statusCode = e.code()
            )
        } catch (_: UnknownHostException) {
            SearchUiResult.Error(
                query = trimmedQuery,
                category = category,
                reason = "Could not resolve the Narayan Search server host. Check your server URL or network connection."
            )
        } catch (_: SocketTimeoutException) {
            SearchUiResult.Error(
                query = trimmedQuery,
                category = category,
                reason = "Connection to the Narayan Search server timed out."
            )
        } catch (e: IOException) {
            SearchUiResult.Error(
                query = trimmedQuery,
                category = category,
                reason = "Unable to reach the Narayan Search backend (${e.localizedMessage ?: "network error"})."
            )
        } catch (e: Exception) {
            SearchUiResult.Error(
                query = trimmedQuery,
                category = category,
                reason = "Failed to parse search response: ${e.localizedMessage ?: "unexpected error"}."
            )
        }
    }

    internal fun mapSearchResponse(
        response: SearchResponseDto,
        query: String,
        category: SearchCategory,
        requestedPage: Int,
        elapsedMs: Long
    ): SearchUiResult.Success {
        val rawDtos = response.results
            ?: response.items
            ?: response.sources
            ?: emptyList()
        val items = mapResultItems(rawDtos, category, requestedPage)

        val rawSummary = (response.aiSummary ?: response.answer)?.trim()?.takeIf { it.isNotEmpty() }
        val validatedCitations = response.citations.orEmpty().mapIndexedNotNull { index, dto ->
            val safeUrl = sanitizeWebUrl(dto.url) ?: return@mapIndexedNotNull null
            val domain = dto.domain?.trim()?.takeIf { it.isNotEmpty() }
                ?: navigationPolicy.extractDisplayHost(safeUrl).ifBlank { safeUrl }
            AiCitation(
                index = dto.index?.takeIf { it > 0 } ?: (index + 1),
                title = dto.title?.trim()?.takeIf { it.isNotEmpty() } ?: domain,
                url = safeUrl,
                domain = domain,
                snippet = dto.snippet?.trim()?.takeIf { it.isNotEmpty() }
            )
        }

        val followUps = (response.followUpQuestions ?: response.followUps)
            .orEmpty()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(5)

        val aiPayload = if (rawSummary != null || validatedCitations.isNotEmpty() || followUps.isNotEmpty()) {
            val effectiveCitations = if (validatedCitations.isNotEmpty()) {
                validatedCitations
            } else if (category == SearchCategory.AI) {
                items.take(6).mapIndexed { idx, item ->
                    AiCitation(
                        index = idx + 1,
                        title = item.title,
                        url = item.url,
                        domain = item.domain,
                        snippet = item.description.takeIf { it.isNotBlank() }
                    )
                }
            } else {
                emptyList()
            }
            AiAnswerPayload(
                answer = rawSummary.orEmpty(),
                modelName = response.model?.trim()?.takeIf { it.isNotEmpty() },
                citations = effectiveCitations,
                followUpQuestions = followUps,
                relatedSources = items
            )
        } else {
            null
        }

        val resolvedPage = response.page?.takeIf { it >= 1 } ?: requestedPage
        val total = response.totalResults ?: response.total ?: items.size
        val hasMore = when {
            category == SearchCategory.AI -> false
            response.hasMore != null -> response.hasMore
            else -> items.isNotEmpty() && total > resolvedPage * items.size
        }

        return SearchUiResult.Success(
            query = query,
            category = category,
            items = items,
            aiSummary = rawSummary,
            aiPayload = aiPayload,
            totalResults = total,
            elapsedMs = elapsedMs,
            currentPage = resolvedPage,
            hasMore = hasMore,
            isLoadingMore = false
        )
    }

    private fun mapResultItems(
        rawDtos: List<SearchResultDto>,
        category: SearchCategory,
        page: Int
    ): List<SearchResultItem> {
        return rawDtos.mapIndexedNotNull { index, dto ->
            val safeUrl = sanitizeWebUrl(dto.url) ?: return@mapIndexedNotNull null
            val domain = dto.domain?.trim()?.takeIf { it.isNotEmpty() }
                ?: navigationPolicy.extractDisplayHost(safeUrl).ifBlank { safeUrl }
            val safeThumb = sanitizeWebUrl(dto.thumbnailUrl ?: dto.thumbnail)
            val safeImage = sanitizeWebUrl(dto.imageUrl) ?: if (category == SearchCategory.IMAGES) {
                safeThumb ?: safeUrl
            } else {
                null
            }
            val sourceLabel = (dto.publisher ?: dto.source)?.trim()?.takeIf { it.isNotEmpty() }
            val pageCount = (dto.pageCount ?: dto.pages)?.takeIf { it > 0 }
            SearchResultItem(
                id = dto.id?.trim()?.takeIf { it.isNotEmpty() }
                    ?: "${category.apiSegment}_p${page}_${index}_${safeUrl.hashCode()}",
                title = dto.title?.trim()?.takeIf { it.isNotEmpty() } ?: domain,
                url = safeUrl,
                domain = domain,
                description = (dto.description ?: dto.snippet).orEmpty().trim(),
                category = category,
                thumbnailUrl = safeThumb,
                imageUrl = safeImage,
                imageWidth = dto.width?.takeIf { it > 0 },
                imageHeight = dto.height?.takeIf { it > 0 },
                imageFormat = dto.format?.trim()?.uppercase()?.takeIf { it.isNotEmpty() },
                publishedAt = dto.publishedAt?.trim()?.takeIf { it.isNotEmpty() },
                source = sourceLabel,
                author = dto.author?.trim()?.takeIf { it.isNotEmpty() },
                topic = dto.topic?.trim()?.takeIf { it.isNotEmpty() },
                fileSize = dto.fileSize?.trim()?.takeIf { it.isNotEmpty() },
                pageCount = pageCount,
                mimeType = dto.mimeType?.trim()?.takeIf { it.isNotEmpty() },
                duration = dto.duration?.trim()?.takeIf { it.isNotEmpty() },
                channel = dto.channel?.trim()?.takeIf { it.isNotEmpty() },
                views = dto.views?.trim()?.takeIf { it.isNotEmpty() }
            )
        }
    }

    private fun sanitizeWebUrl(rawUrl: String?): String? {
        val candidate = rawUrl?.trim().orEmpty()
        if (candidate.isEmpty()) return null
        return if (navigationPolicy.evaluateWebViewNavigation(candidate) is NavigationDecision.LoadWebUrl) {
            candidate
        } else {
            null
        }
    }

    override suspend fun fetchSuggestions(
        serverBaseUrl: String,
        query: String
    ): List<String> {
        val trimmed = query.trim()
        if (trimmed.length < 2 || serverBaseUrl.isBlank()) return emptyList()
        val api = apiClientFactory.createSuggestionApi(serverBaseUrl) ?: return emptyList()
        return try {
            api.getSuggestions(trimmed)
                .suggestions
                .orEmpty()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(8)
        } catch (_: Exception) {
            emptyList()
        }
    }

    override suspend fun testServerConnection(serverBaseUrl: String): ServerHealthStatus {
        val normalized = NarayanApiClientFactory.normalizeServerBaseUrl(serverBaseUrl)
            ?: return ServerHealthStatus.Unreachable(
                "Enter a valid server URL starting with https:// or http://"
            )
        val api = apiClientFactory.createSuggestionApi(normalized)
            ?: return ServerHealthStatus.Unreachable("Unable to initialize HTTP client for URL.")
        val startMs = System.currentTimeMillis()
        return try {
            val response = api.getSuggestions("narayan")
            val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            ServerHealthStatus.Healthy(
                latencyMs = latency,
                suggestionCount = response.suggestions?.size ?: 0
            )
        } catch (e: HttpException) {
            ServerHealthStatus.Unreachable("Server responded with HTTP ${e.code()}")
        } catch (_: UnknownHostException) {
            ServerHealthStatus.Unreachable("Host could not be resolved")
        } catch (_: SocketTimeoutException) {
            ServerHealthStatus.Unreachable("Connection timed out")
        } catch (e: IOException) {
            ServerHealthStatus.Unreachable(e.localizedMessage ?: "Network unreachable")
        } catch (e: Exception) {
            ServerHealthStatus.Unreachable(e.localizedMessage ?: "Invalid response format")
        }
    }
}
