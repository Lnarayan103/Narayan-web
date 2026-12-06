package com.example.bookmarks

import com.example.database.BookmarkDao
import com.example.database.BookmarkEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class BookmarkItem(
    val id: Long,
    val title: String,
    val url: String,
    val folder: String,
    val createdAt: Long,
    val updatedAt: Long
)

interface BookmarkRepository {
    fun observeBookmarks(): Flow<List<BookmarkItem>>
    fun searchBookmarks(query: String): Flow<List<BookmarkItem>>
    fun observeIsBookmarked(url: String): Flow<Boolean>
    suspend fun toggleBookmark(title: String, url: String): Boolean
    suspend fun addOrUpdateBookmark(title: String, url: String, folder: String = BookmarkEntity.DEFAULT_FOLDER)
    suspend fun updateBookmark(id: Long, title: String, url: String, folder: String)
    suspend fun deleteBookmark(id: Long)
}

class RoomBookmarkRepository(
    private val bookmarkDao: BookmarkDao
) : BookmarkRepository {

    override fun observeBookmarks(): Flow<List<BookmarkItem>> =
        bookmarkDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun searchBookmarks(query: String): Flow<List<BookmarkItem>> =
        if (query.isBlank()) {
            observeBookmarks()
        } else {
            bookmarkDao.search(query.trim()).map { list -> list.map { it.toDomain() } }
        }

    override fun observeIsBookmarked(url: String): Flow<Boolean> =
        bookmarkDao.observeIsBookmarked(url)

    /**
     * Toggles a bookmark for [url]. Returns true if the URL is now bookmarked, false if removed.
     */
    override suspend fun toggleBookmark(title: String, url: String): Boolean {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isEmpty()) return false
        val existing = bookmarkDao.getByUrl(trimmedUrl)
        return if (existing != null) {
            bookmarkDao.deleteById(existing.id)
            false
        } else {
            val now = System.currentTimeMillis()
            bookmarkDao.upsert(
                BookmarkEntity(
                    title = title.trim().ifEmpty { trimmedUrl },
                    url = trimmedUrl,
                    createdAt = now,
                    updatedAt = now
                )
            )
            true
        }
    }

    override suspend fun addOrUpdateBookmark(title: String, url: String, folder: String) {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isEmpty()) return
        val existing = bookmarkDao.getByUrl(trimmedUrl)
        val now = System.currentTimeMillis()
        if (existing != null) {
            bookmarkDao.update(
                existing.copy(
                    title = title.trim().ifEmpty { trimmedUrl },
                    folder = folder.trim().ifEmpty { BookmarkEntity.DEFAULT_FOLDER },
                    updatedAt = now
                )
            )
        } else {
            bookmarkDao.upsert(
                BookmarkEntity(
                    title = title.trim().ifEmpty { trimmedUrl },
                    url = trimmedUrl,
                    folder = folder.trim().ifEmpty { BookmarkEntity.DEFAULT_FOLDER },
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    override suspend fun updateBookmark(id: Long, title: String, url: String, folder: String) {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isEmpty()) return
        val now = System.currentTimeMillis()
        bookmarkDao.upsert(
            BookmarkEntity(
                id = id,
                title = title.trim().ifEmpty { trimmedUrl },
                url = trimmedUrl,
                folder = folder.trim().ifEmpty { BookmarkEntity.DEFAULT_FOLDER },
                updatedAt = now
            )
        )
    }

    override suspend fun deleteBookmark(id: Long) {
        bookmarkDao.deleteById(id)
    }

    private fun BookmarkEntity.toDomain() = BookmarkItem(
        id = id,
        title = title,
        url = url,
        folder = folder,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}
