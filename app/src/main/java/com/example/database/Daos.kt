package com.example.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BrowserTabDao {
    @Query("SELECT * FROM browser_tabs ORDER BY sortOrder ASC")
    suspend fun getAllTabsOnce(): List<BrowserTabEntity>

    @Query("SELECT * FROM browser_tabs ORDER BY sortOrder ASC")
    fun observeTabs(): Flow<List<BrowserTabEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tabs: List<BrowserTabEntity>)

    @Query("DELETE FROM browser_tabs")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(tabs: List<BrowserTabEntity>) {
        deleteAll()
        if (tabs.isNotEmpty()) {
            insertAll(tabs)
        }
    }
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query(
        "SELECT * FROM bookmarks WHERE title LIKE '%' || :query || '%' OR url LIKE '%' || :query || '%' ORDER BY updatedAt DESC"
    )
    fun search(query: String): Flow<List<BookmarkEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE url = :url)")
    fun observeIsBookmarked(url: String): Flow<Boolean>

    @Query("SELECT * FROM bookmarks WHERE url = :url LIMIT 1")
    suspend fun getByUrl(url: String): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bookmark: BookmarkEntity): Long

    @Update
    suspend fun update(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM bookmarks WHERE url = :url")
    suspend fun deleteByUrl(url: String)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM browsing_history ORDER BY visitedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 250): Flow<List<HistoryEntity>>

    @Query(
        "SELECT * FROM browsing_history WHERE title LIKE '%' || :query || '%' OR url LIKE '%' || :query || '%' ORDER BY visitedAt DESC LIMIT 100"
    )
    fun search(query: String): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM browsing_history WHERE url = :url ORDER BY visitedAt DESC LIMIT 1")
    suspend fun getLatestByUrl(url: String): HistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: HistoryEntity): Long

    @Update
    suspend fun update(entry: HistoryEntity)

    @Query("DELETE FROM browsing_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM browsing_history")
    suspend fun clearAll()
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status IN ('PENDING', 'RUNNING')")
    suspend fun getActiveDownloads(): List<DownloadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(download: DownloadEntity): Long

    @Query("UPDATE downloads SET status = :status, localUri = :localUri WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, localUri: String?)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM downloads")
    suspend fun clearAll()
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 12): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SearchHistoryEntity): Long

    @Query("DELETE FROM search_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Dao
interface BrowserSettingsDao {
    @Query("SELECT * FROM browser_settings WHERE id = 1")
    fun observeSettings(): Flow<BrowserSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: BrowserSettingsEntity)
}

@Dao
interface WebsitePermissionDao {
    @Query("SELECT * FROM website_permissions ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<WebsitePermissionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(permission: WebsitePermissionEntity)

    @Query("DELETE FROM website_permissions WHERE origin = :origin")
    suspend fun deleteForOrigin(origin: String)
}
