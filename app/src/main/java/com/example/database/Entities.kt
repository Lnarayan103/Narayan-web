package com.example.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "browser_tabs")
data class BrowserTabEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val isHome: Boolean,
    val isDesktopMode: Boolean,
    val sortOrder: Int,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["url"], unique = true)]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val url: String,
    val folder: String = DEFAULT_FOLDER,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val DEFAULT_FOLDER = "Bookmarks"
    }
}

@Entity(
    tableName = "browsing_history",
    indices = [Index(value = ["url"]), Index(value = ["visitedAt"])]
)
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val url: String,
    val visitCount: Int = 1,
    val visitedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "downloads",
    indices = [Index(value = ["createdAt"])]
)
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val systemDownloadId: Long = -1L,
    val fileName: String,
    val url: String,
    val mimeType: String,
    val contentLength: Long = -1L,
    val status: String = DownloadStatus.PENDING.name,
    val localUri: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

enum class DownloadStatus {
    PENDING,
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELLED;

    companion object {
        fun fromName(name: String): DownloadStatus =
            entries.firstOrNull { it.name == name } ?: PENDING
    }
}

@Entity(
    tableName = "search_history",
    indices = [Index(value = ["query"], unique = true), Index(value = ["searchedAt"])]
)
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val query: String,
    val category: String = "WEB",
    val searchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "browser_settings")
data class BrowserSettingsEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val searchServerUrl: String = "",
    val themeMode: String = "system",
    val blockThirdPartyCookies: Boolean = true,
    val trackingProtectionEnabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

@Entity(
    tableName = "website_permissions",
    indices = [Index(value = ["origin", "permissionType"], unique = true)]
)
data class WebsitePermissionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val origin: String,
    val permissionType: String,
    val decision: String,
    val updatedAt: Long = System.currentTimeMillis()
)
