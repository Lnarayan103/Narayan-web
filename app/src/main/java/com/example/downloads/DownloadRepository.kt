package com.example.downloads

import com.example.database.DownloadDao
import com.example.database.DownloadEntity
import com.example.database.DownloadStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class PendingDownloadRequest(
    val url: String,
    val suggestedFileName: String,
    val mimeType: String,
    val contentLength: Long,
    val userAgent: String,
    val isPrivateTab: Boolean
)

data class DownloadItem(
    val id: Long,
    val systemDownloadId: Long,
    val fileName: String,
    val url: String,
    val mimeType: String,
    val contentLength: Long,
    val status: DownloadStatus,
    val localUri: String?,
    val createdAt: Long
)

object DownloadFilenameSanitizer {
    private val UNSAFE_CHARS = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+")

    fun sanitize(rawName: String?): String {
        val cleaned = rawName
            .orEmpty()
            .replace("..", "_")
            .replace(UNSAFE_CHARS, "_")
            .trim()
            .trim('.')
            .take(120)
        return cleaned.ifBlank { "narayan_download_${System.currentTimeMillis()}" }
    }

    fun formatByteSize(bytes: Long): String {
        if (bytes <= 0L) return "Unknown size"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format("%.2f MB", mb)
        val gb = mb / 1024.0
        return String.format("%.2f GB", gb)
    }
}

interface DownloadRepository {
    fun observeDownloads(): Flow<List<DownloadItem>>
    suspend fun getActiveDownloads(): List<DownloadItem>
    suspend fun recordDownload(
        systemDownloadId: Long,
        fileName: String,
        url: String,
        mimeType: String,
        contentLength: Long,
        status: DownloadStatus
    ): Long
    suspend fun updateDownloadStatus(id: Long, status: DownloadStatus, localUri: String?)
    suspend fun deleteDownloadRecord(id: Long)
    suspend fun clearAllRecords()
}

class RoomDownloadRepository(
    private val downloadDao: DownloadDao
) : DownloadRepository {

    override fun observeDownloads(): Flow<List<DownloadItem>> =
        downloadDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getActiveDownloads(): List<DownloadItem> =
        downloadDao.getActiveDownloads().map { it.toDomain() }

    override suspend fun recordDownload(
        systemDownloadId: Long,
        fileName: String,
        url: String,
        mimeType: String,
        contentLength: Long,
        status: DownloadStatus
    ): Long {
        return downloadDao.insert(
            DownloadEntity(
                systemDownloadId = systemDownloadId,
                fileName = DownloadFilenameSanitizer.sanitize(fileName),
                url = url,
                mimeType = mimeType.ifBlank { "application/octet-stream" },
                contentLength = contentLength,
                status = status.name,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    override suspend fun updateDownloadStatus(
        id: Long,
        status: DownloadStatus,
        localUri: String?
    ) {
        downloadDao.updateStatus(id = id, status = status.name, localUri = localUri)
    }

    override suspend fun deleteDownloadRecord(id: Long) {
        downloadDao.deleteById(id)
    }

    override suspend fun clearAllRecords() {
        downloadDao.clearAll()
    }

    private fun DownloadEntity.toDomain() = DownloadItem(
        id = id,
        systemDownloadId = systemDownloadId,
        fileName = fileName,
        url = url,
        mimeType = mimeType,
        contentLength = contentLength,
        status = DownloadStatus.fromName(status),
        localUri = localUri,
        createdAt = createdAt
    )
}
