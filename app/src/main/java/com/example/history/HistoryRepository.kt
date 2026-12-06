package com.example.history

import com.example.database.HistoryDao
import com.example.database.HistoryEntity
import com.example.database.SearchHistoryDao
import com.example.database.SearchHistoryEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class HistoryItem(
    val id: Long,
    val title: String,
    val url: String,
    val visitCount: Int,
    val visitedAt: Long
)

data class SearchHistoryItem(
    val id: Long,
    val query: String,
    val category: String,
    val searchedAt: Long
)

interface HistoryRepository {
    fun observeHistory(): Flow<List<HistoryItem>>
    fun searchHistory(query: String): Flow<List<HistoryItem>>
    fun observeRecentSearches(): Flow<List<SearchHistoryItem>>

    /**
     * Records a browsing visit. Strictly a no-op when [isPrivate] is true.
     */
    suspend fun recordVisit(title: String, url: String, isPrivate: Boolean)

    /**
     * Records a search query. Strictly a no-op when [isPrivate] is true.
     */
    suspend fun recordSearch(query: String, isPrivate: Boolean, category: String = "WEB")

    suspend fun deleteHistoryItem(id: Long)
    suspend fun clearBrowsingHistory()
    suspend fun deleteSearchItem(id: Long)
    suspend fun clearSearchHistory()
}

class RoomHistoryRepository(
    private val historyDao: HistoryDao,
    private val searchHistoryDao: SearchHistoryDao
) : HistoryRepository {

    override fun observeHistory(): Flow<List<HistoryItem>> =
        historyDao.observeRecent().map { list -> list.map { it.toDomain() } }

    override fun searchHistory(query: String): Flow<List<HistoryItem>> =
        if (query.isBlank()) {
            observeHistory()
        } else {
            historyDao.search(query.trim()).map { list -> list.map { it.toDomain() } }
        }

    override fun observeRecentSearches(): Flow<List<SearchHistoryItem>> =
        searchHistoryDao.observeRecent().map { list -> list.map { it.toDomain() } }

    override suspend fun recordVisit(title: String, url: String, isPrivate: Boolean) {
        if (isPrivate) return
        val trimmedUrl = url.trim()
        if (!trimmedUrl.startsWith("http://", ignoreCase = true) &&
            !trimmedUrl.startsWith("https://", ignoreCase = true)
        ) {
            return
        }
        val resolvedTitle = title.trim().ifEmpty { trimmedUrl }
        val now = System.currentTimeMillis()
        val existing = historyDao.getLatestByUrl(trimmedUrl)
        // Deduplicate rapid reloads/redirects within 30 minutes while keeping visit count accurate
        if (existing != null && (now - existing.visitedAt) < DEDUP_WINDOW_MS) {
            historyDao.update(
                existing.copy(
                    title = resolvedTitle,
                    visitCount = existing.visitCount + 1,
                    visitedAt = now
                )
            )
        } else {
            historyDao.insert(
                HistoryEntity(
                    title = resolvedTitle,
                    url = trimmedUrl,
                    visitCount = 1,
                    visitedAt = now
                )
            )
        }
    }

    override suspend fun recordSearch(query: String, isPrivate: Boolean, category: String) {
        if (isPrivate) return
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        searchHistoryDao.upsert(
            SearchHistoryEntity(
                query = trimmed,
                category = category,
                searchedAt = System.currentTimeMillis()
            )
        )
    }

    override suspend fun deleteHistoryItem(id: Long) {
        historyDao.deleteById(id)
    }

    override suspend fun clearBrowsingHistory() {
        historyDao.clearAll()
    }

    override suspend fun deleteSearchItem(id: Long) {
        searchHistoryDao.deleteById(id)
    }

    override suspend fun clearSearchHistory() {
        searchHistoryDao.clearAll()
    }

    private fun HistoryEntity.toDomain() = HistoryItem(
        id = id,
        title = title,
        url = url,
        visitCount = visitCount,
        visitedAt = visitedAt
    )

    private fun SearchHistoryEntity.toDomain() = SearchHistoryItem(
        id = id,
        query = query,
        category = category,
        searchedAt = searchedAt
    )

    companion object {
        private const val DEDUP_WINDOW_MS = 30L * 60L * 1000L
    }
}
