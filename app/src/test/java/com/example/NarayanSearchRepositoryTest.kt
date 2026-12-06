package com.example

import com.example.network.AiCitationDto
import com.example.network.NarayanApiClientFactory
import com.example.network.SearchResponseDto
import com.example.network.SearchResultDto
import com.example.privacy.UrlNavigationPolicy
import com.example.search.RemoteNarayanSearchRepository
import com.example.search.SearchCategory
import com.example.search.SearchQueryRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NarayanSearchRepositoryTest {

    private lateinit var repository: RemoteNarayanSearchRepository

    @Before
    fun setUp() {
        repository = RemoteNarayanSearchRepository(
            apiClientFactory = NarayanApiClientFactory(),
            navigationPolicy = UrlNavigationPolicy(SearchQueryRouter())
        )
    }

    @Test
    fun `maps AI search response with citations and follow-ups while stripping unsafe citation schemes`() {
        val dto = SearchResponseDto(
            query = "what is qdrant",
            category = "ai",
            answer = "Qdrant is an open-source vector similarity search engine written in Rust.",
            model = "narayan-rag-v1",
            citations = listOf(
                AiCitationDto(
                    index = 1,
                    title = "Qdrant Documentation",
                    url = "https://qdrant.tech/documentation/",
                    domain = "qdrant.tech"
                ),
                AiCitationDto(
                    index = 2,
                    title = "Malicious Script",
                    url = "javascript:alert(1)"
                ),
                AiCitationDto(
                    index = 3,
                    title = "Local File Escape",
                    url = "file:///etc/passwd"
                )
            ),
            followUpQuestions = listOf(
                "How does Qdrant compare to pgvector?",
                "How does Qdrant compare to pgvector?",
                "  "
            ),
            sources = listOf(
                SearchResultDto(
                    id = "src_1",
                    title = "Qdrant GitHub",
                    url = "https://github.com/qdrant/qdrant",
                    snippet = "High-performance vector database."
                )
            )
        )

        val result = repository.mapSearchResponse(
            response = dto,
            query = "what is qdrant",
            category = SearchCategory.AI,
            requestedPage = 1,
            elapsedMs = 120L
        )

        val payload = result.aiPayload
        assertNotNull(payload)
        assertEquals("narayan-rag-v1", payload?.modelName)
        assertEquals(1, payload?.citations?.size)
        assertEquals("https://qdrant.tech/documentation/", payload?.citations?.first()?.url)
        assertEquals(listOf("How does Qdrant compare to pgvector?"), payload?.followUpQuestions)
        assertEquals(1, result.items.size)
        assertFalse("AI category should not advertise page-2 pagination", result.hasMore)
    }

    @Test
    fun `maps PDF News Video and Image metadata and strips unsafe image thumbnails`() {
        val pdfResponse = SearchResponseDto(
            results = listOf(
                SearchResultDto(
                    id = "doc_1",
                    title = "RFC 9110 HTTP Semantics",
                    url = "https://www.rfc-editor.org/rfc/rfc9110.pdf",
                    author = "IETF",
                    fileSize = "1.8 MB",
                    pageCount = 194,
                    mimeType = "application/pdf",
                    publishedAt = "June 2022"
                ),
                SearchResultDto(
                    id = "bad_doc",
                    title = "Bad Scheme",
                    url = "file:///sdcard/secret.pdf"
                )
            ),
            totalResults = 12,
            page = 1,
            hasMore = true
        )

        val pdfMapped = repository.mapSearchResponse(pdfResponse, "rfc 9110", SearchCategory.PDFS, 1, 45L)
        assertEquals(1, pdfMapped.items.size)
        assertEquals(194, pdfMapped.items.first().pageCount)
        assertEquals("1.8 MB", pdfMapped.items.first().fileSize)
        assertEquals("IETF", pdfMapped.items.first().author)
        assertTrue(pdfMapped.hasMore)

        val imageResponse = SearchResponseDto(
            results = listOf(
                SearchResultDto(
                    id = "img_1",
                    title = "Mountain Lake",
                    url = "https://photos.example.org/lake",
                    imageUrl = "https://cdn.example.org/lake-full.webp",
                    thumbnailUrl = "javascript:evil()",
                    width = 1920,
                    height = 1080,
                    format = "webp"
                )
            )
        )
        val imageMapped = repository.mapSearchResponse(imageResponse, "lake", SearchCategory.IMAGES, 1, 30L)
        val img = imageMapped.items.first()
        assertEquals("https://cdn.example.org/lake-full.webp", img.imageUrl)
        assertNull("Unsafe thumbnail scheme must be stripped", img.thumbnailUrl)
        assertEquals("1920×1080", img.resolutionLabel)
        assertEquals("WEBP", img.imageFormat)

        val videoResponse = SearchResponseDto(
            results = listOf(
                SearchResultDto(
                    id = "vid_1",
                    title = "Compose Performance Deep Dive",
                    url = "https://video.example.org/watch/123",
                    thumbnailUrl = "https://cdn.example.org/thumb.jpg",
                    duration = "18:42",
                    channel = "Android Developers",
                    views = "124K views"
                )
            )
        )
        val videoMapped = repository.mapSearchResponse(videoResponse, "compose", SearchCategory.VIDEOS, 1, 28L)
        val vid = videoMapped.items.first()
        assertEquals("18:42", vid.duration)
        assertEquals("Android Developers", vid.channel)
        assertEquals("124K views", vid.views)
    }
}
