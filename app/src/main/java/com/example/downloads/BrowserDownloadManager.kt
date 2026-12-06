package com.example.downloads

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import com.example.database.DownloadStatus
import com.example.privacy.NavigationDecision
import com.example.privacy.UrlNavigationPolicy

data class EnqueueDownloadResult(
    val systemDownloadId: Long,
    val fileName: String,
    val errorMessage: String? = null
)

data class SystemDownloadState(
    val status: DownloadStatus,
    val localUri: String?
)

interface DownloadExecutor {
    fun buildPendingRequest(
        url: String,
        userAgent: String,
        contentDisposition: String,
        mimeType: String,
        contentLength: Long,
        isPrivateTab: Boolean
    ): PendingDownloadRequest?

    fun enqueueDownload(request: PendingDownloadRequest): EnqueueDownloadResult
    fun queryDownloadState(systemDownloadId: Long): SystemDownloadState?
    fun openDownloadedFile(item: DownloadItem): Boolean
    fun cancelSystemDownload(systemDownloadId: Long)
}

/**
 * Integrates with Android's system DownloadManager without requiring broad storage permissions.
 * Validates URLs strictly (http/https only) and sanitizes file names before enqueuing.
 */
class BrowserDownloadManager(
    private val context: Context,
    private val navigationPolicy: UrlNavigationPolicy
) : DownloadExecutor {
    private val downloadManager: DownloadManager?
        get() = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager

    override fun buildPendingRequest(
        url: String,
        userAgent: String,
        contentDisposition: String,
        mimeType: String,
        contentLength: Long,
        isPrivateTab: Boolean
    ): PendingDownloadRequest? {
        val decision = navigationPolicy.evaluateWebViewNavigation(url)
        if (decision !is NavigationDecision.LoadWebUrl) return null

        val guessed = URLUtil.guessFileName(decision.url, contentDisposition, mimeType)
        val safeName = DownloadFilenameSanitizer.sanitize(guessed)
        return PendingDownloadRequest(
            url = decision.url,
            suggestedFileName = safeName,
            mimeType = mimeType.ifBlank { "application/octet-stream" },
            contentLength = contentLength,
            userAgent = userAgent,
            isPrivateTab = isPrivateTab
        )
    }

    override fun enqueueDownload(request: PendingDownloadRequest): EnqueueDownloadResult {
        val decision = navigationPolicy.evaluateWebViewNavigation(request.url)
        if (decision !is NavigationDecision.LoadWebUrl) {
            return EnqueueDownloadResult(
                systemDownloadId = -1L,
                fileName = request.suggestedFileName,
                errorMessage = "Only HTTP and HTTPS downloads are permitted."
            )
        }

        val manager = downloadManager ?: return EnqueueDownloadResult(
            systemDownloadId = -1L,
            fileName = request.suggestedFileName,
            errorMessage = "System DownloadManager is unavailable on this device."
        )

        val safeFileName = DownloadFilenameSanitizer.sanitize(request.suggestedFileName)
        return try {
            val dmRequest = DownloadManager.Request(Uri.parse(decision.url)).apply {
                setTitle(safeFileName)
                setDescription(navigationPolicy.extractDisplayHost(decision.url))
                setMimeType(request.mimeType)
                setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                if (request.userAgent.isNotBlank()) {
                    addRequestHeader("User-Agent", request.userAgent)
                }
                // Do not leak regular session cookies when downloading from a private tab
                if (!request.isPrivateTab) {
                    val cookies = CookieManager.getInstance().getCookie(decision.url)
                    if (!cookies.isNullOrBlank()) {
                        addRequestHeader("Cookie", cookies)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeFileName)
                } else {
                    setDestinationInExternalFilesDir(
                        context,
                        Environment.DIRECTORY_DOWNLOADS,
                        safeFileName
                    )
                }
            }
            val downloadId = manager.enqueue(dmRequest)
            EnqueueDownloadResult(systemDownloadId = downloadId, fileName = safeFileName)
        } catch (e: Exception) {
            EnqueueDownloadResult(
                systemDownloadId = -1L,
                fileName = safeFileName,
                errorMessage = e.localizedMessage ?: "Unable to start download."
            )
        }
    }

    override fun queryDownloadState(systemDownloadId: Long): SystemDownloadState? {
        if (systemDownloadId <= 0L) return null
        val manager = downloadManager ?: return null
        val query = DownloadManager.Query().setFilterById(systemDownloadId)
        return try {
            manager.query(query)?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                val uriIdx = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
                val statusCode = if (statusIdx >= 0) cursor.getInt(statusIdx) else -1
                val localUri = if (uriIdx >= 0) cursor.getString(uriIdx) else null
                val mappedStatus = when (statusCode) {
                    DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.COMPLETED
                    DownloadManager.STATUS_FAILED -> DownloadStatus.FAILED
                    DownloadManager.STATUS_RUNNING -> DownloadStatus.RUNNING
                    DownloadManager.STATUS_PENDING, DownloadManager.STATUS_PAUSED -> DownloadStatus.PENDING
                    else -> DownloadStatus.PENDING
                }
                SystemDownloadState(status = mappedStatus, localUri = localUri)
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun openDownloadedFile(item: DownloadItem): Boolean {
        val manager = downloadManager ?: return false
        val uri: Uri? = if (item.systemDownloadId > 0L) {
            manager.getUriForDownloadedFile(item.systemDownloadId)
        } else {
            item.localUri?.let { Uri.parse(it) }
        }
        if (uri == null) return false

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, item.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    override fun cancelSystemDownload(systemDownloadId: Long) {
        if (systemDownloadId > 0L) {
            try {
                downloadManager?.remove(systemDownloadId)
            } catch (_: Exception) {
                // Ignore if already removed
            }
        }
    }
}
