package com.example.network

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Builds validated Retrofit clients for the user-configured Narayan Search server URL.
 * Strictly permits only http:// and https:// base URLs and caches clients per normalized URL.
 */
class NarayanApiClientFactory {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val searchHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val suggestionHttpClient: OkHttpClient = searchHttpClient.newBuilder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedSearchApi: NarayanSearchApi? = null

    @Volatile
    private var cachedSuggestionApi: NarayanSearchApi? = null

    fun createSearchApi(rawBaseUrl: String): NarayanSearchApi? {
        val normalized = normalizeServerBaseUrl(rawBaseUrl) ?: return null
        if (normalized == cachedBaseUrl && cachedSearchApi != null) {
            return cachedSearchApi
        }
        synchronized(this) {
            if (normalized == cachedBaseUrl && cachedSearchApi != null) {
                return cachedSearchApi
            }
            val api = Retrofit.Builder()
                .baseUrl(normalized)
                .client(searchHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(NarayanSearchApi::class.java)
            cachedBaseUrl = normalized
            cachedSearchApi = api
            cachedSuggestionApi = null
            return api
        }
    }

    fun createSuggestionApi(rawBaseUrl: String): NarayanSearchApi? {
        val normalized = normalizeServerBaseUrl(rawBaseUrl) ?: return null
        if (normalized == cachedBaseUrl && cachedSuggestionApi != null) {
            return cachedSuggestionApi
        }
        synchronized(this) {
            val api = Retrofit.Builder()
                .baseUrl(normalized)
                .client(suggestionHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(NarayanSearchApi::class.java)
            cachedBaseUrl = normalized
            cachedSuggestionApi = api
            return api
        }
    }

    companion object {
        /**
         * Validates and normalizes a user-configured server URL to end with '/'.
         * Returns null for blank or non-http(s) URLs.
         */
        fun normalizeServerBaseUrl(rawUrl: String): String? {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return null
            val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                return null
            }
            return try {
                val uri = URI(withScheme)
                val scheme = uri.scheme?.lowercase()
                if ((scheme != "http" && scheme != "https") || uri.host.isNullOrBlank()) {
                    return null
                }
                val ascii = uri.toASCIIString()
                if (ascii.endsWith("/")) ascii else "$ascii/"
            } catch (_: Exception) {
                null
            }
        }
    }
}
