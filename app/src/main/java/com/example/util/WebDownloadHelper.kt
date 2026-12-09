package com.example.util

import android.Manifest
import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

object WebDownloadHelper {
    private const val CHANNEL_ID = "cpanel_downloads"
    private const val CHANNEL_NAME = "Cpanel Downloads"
    private const val MAX_BASE64_LENGTH = 45_000_000 // ~33 MB decoded safety limit
    private val nextNotificationId = AtomicInteger(4200)

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Download progress and completion status for Cpanel browser"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun startHttpDownload(
        context: Context,
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        onStatusMessage: (String) -> Unit
    ) {
        try {
            val uri = Uri.parse(url)
            val scheme = uri.scheme?.lowercase(Locale.ENGLISH)
            if (scheme != "http" && scheme != "https") {
                onStatusMessage("Unsupported download URL scheme.")
                return
            }

            val rawName = URLUtil.guessFileName(url, contentDisposition, mimeType)
            val safeName = sanitizeFilename(rawName, mimeType)
            val resolvedMime = mimeType?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
                ?: guessMimeFromFilename(safeName)

            val request = DownloadManager.Request(uri).apply {
                setTitle(safeName)
                setDescription("Downloading via Cpanel")
                if (!resolvedMime.isNullOrBlank()) {
                    setMimeType(resolvedMime)
                }
                val cookies = CookieManager.getInstance().getCookie(url)
                if (!cookies.isNullOrBlank()) {
                    addRequestHeader("Cookie", cookies)
                }
                if (!userAgent.isNullOrBlank()) {
                    addRequestHeader("User-Agent", userAgent)
                }
                addRequestHeader("Referer", "${uri.scheme}://${uri.authority ?: ""}/")
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)

                val canWritePublic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    ) == PackageManager.PERMISSION_GRANTED

                if (canWritePublic) {
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
                } else {
                    setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, safeName)
                }
            }

            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            if (dm == null) {
                onStatusMessage("Android DownloadManager unavailable.")
                return
            }
            dm.enqueue(request)
            onStatusMessage("Downloading $safeName (check notification bar)")
        } catch (e: Exception) {
            onStatusMessage(e.localizedMessage ?: "Download failed to start.")
        }
    }

    fun buildBlobFetchScript(blobUrl: String, suggestedFilename: String?): String {
        val quotedUrl = JSONObject.quote(blobUrl)
        val quotedName = JSONObject.quote(suggestedFilename ?: "")
        return """
            (function() {
                try {
                    fetch($quotedUrl)
                        .then(function(resp) {
                            if (!resp.ok) throw new Error('HTTP ' + resp.status);
                            return resp.blob();
                        })
                        .then(function(blob) {
                            var reader = new FileReader();
                            reader.onloadend = function() {
                                if (window.CpanelDownloader && reader.result) {
                                    window.CpanelDownloader.saveBase64Download(
                                        String(reader.result),
                                        $quotedName,
                                        blob.type || 'application/octet-stream'
                                    );
                                }
                            };
                            reader.readAsDataURL(blob);
                        })
                        .catch(function(err) {
                            if (window.CpanelDownloader) {
                                window.CpanelDownloader.reportDownloadError(String(err));
                            }
                        });
                } catch (e) {
                    if (window.CpanelDownloader) {
                        window.CpanelDownloader.reportDownloadError(String(e));
                    }
                }
            })();
        """.trimIndent()
    }

    fun saveDataUrlAsync(
        context: Context,
        scope: CoroutineScope,
        dataUrl: String,
        suggestedFilename: String?,
        mimeType: String?,
        onStatusMessage: (String) -> Unit
    ) {
        scope.launch(Dispatchers.IO) {
            saveDataUrlInternal(context.applicationContext, dataUrl, suggestedFilename, mimeType, onStatusMessage)
        }
    }

    private fun saveDataUrlInternal(
        context: Context,
        dataUrl: String,
        suggestedFilename: String?,
        mimeType: String?,
        onStatusMessage: (String) -> Unit
    ) {
        ensureNotificationChannel(context)
        val notifId = nextNotificationId.getAndIncrement()

        try {
            val commaIdx = dataUrl.indexOf(',')
            if (commaIdx <= 0 || commaIdx >= dataUrl.length - 1) {
                onStatusMessage("Invalid downloadable data URL.")
                return
            }

            val header = dataUrl.substring(0, commaIdx)
            val payload = dataUrl.substring(commaIdx + 1)
            if (payload.length > MAX_BASE64_LENGTH) {
                onStatusMessage("File exceeds 32 MB in-memory export limit.")
                return
            }

            val headerMime = header.removePrefix("data:").substringBefore(';').trim().takeIf { it.contains('/') }
            val effectiveMime = mimeType?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
                ?: headerMime
                ?: "application/octet-stream"

            val safeName = sanitizeFilename(suggestedFilename ?: "cpanel-download", effectiveMime)
            postProgressNotification(context, notifId, safeName)

            val bytes = if (header.contains(";base64", ignoreCase = true)) {
                Base64.decode(payload, Base64.DEFAULT)
            } else {
                Uri.decode(payload).toByteArray(Charsets.UTF_8)
            }

            var savedUri: Uri? = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, effectiveMime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create file in Downloads.")
                resolver.openOutputStream(itemUri)?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: throw IllegalStateException("Could not write download output.")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                savedUri = itemUri
            } else {
                val canWritePublic = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
                val dir = if (canWritePublic) {
                    @Suppress("DEPRECATION")
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                } else {
                    context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                }
                dir?.mkdirs()
                val outFile = File(dir, safeName)
                FileOutputStream(outFile).use { fos ->
                    fos.write(bytes)
                    fos.flush()
                }
                savedUri = Uri.fromFile(outFile)
            }

            postCompletedNotification(context, notifId, safeName, bytes.size, effectiveMime, savedUri)
            onStatusMessage("Saved $safeName to Downloads")
        } catch (e: Exception) {
            postFailedNotification(context, notifId, suggestedFilename ?: "Download")
            onStatusMessage(e.localizedMessage ?: "Download failed.")
        }
    }

    private fun postProgressNotification(context: Context, id: Int, filename: String) {
        if (!hasNotificationPermission(context)) return
        try {
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher_round)
                .setContentTitle("Downloading $filename")
                .setContentText("Saving file to Downloads...")
                .setOngoing(true)
                .setProgress(0, 0, true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: SecurityException) {
        }
    }

    private fun postCompletedNotification(
        context: Context,
        id: Int,
        filename: String,
        sizeBytes: Int,
        mimeType: String,
        uri: Uri?
    ) {
        if (!hasNotificationPermission(context)) return
        try {
            val sizeLabel = when {
                sizeBytes >= 1024 * 1024 -> String.format(Locale.ENGLISH, "%.2f MB", sizeBytes / (1024f * 1024f))
                sizeBytes >= 1024 -> "${sizeBytes / 1024} KB"
                else -> "$sizeBytes B"
            }

            val viewIntent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val openUriIntent = if (uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else viewIntent

            val pendingIntent = PendingIntent.getActivity(
                context,
                id,
                openUriIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher_round)
                .setContentTitle("Download complete")
                .setContentText("$filename • $sizeLabel")
                .setOngoing(false)
                .setAutoCancel(true)
                .setProgress(0, 0, false)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: SecurityException) {
        }
    }

    private fun postFailedNotification(context: Context, id: Int, filename: String) {
        if (!hasNotificationPermission(context)) return
        try {
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher_round)
                .setContentTitle("Download failed")
                .setContentText(filename)
                .setOngoing(false)
                .setAutoCancel(true)
                .setProgress(0, 0, false)
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: SecurityException) {
        }
    }

    fun sanitizeFilename(raw: String, mimeType: String?): String {
        val base = raw
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .trim('.', '_')
            .take(80)
            .ifBlank { "cpanel_download_${System.currentTimeMillis()}" }

        val hasExtension = base.contains('.') && base.substringAfterLast('.').length in 1..6
        if (hasExtension) return base

        val ext = mimeType
            ?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it.lowercase(Locale.ENGLISH)) }
            ?.takeIf { it.isNotBlank() }
        return if (ext != null) "$base.$ext" else base
    }

    private fun guessMimeFromFilename(filename: String): String? {
        val ext = filename.substringAfterLast('.', "").lowercase(Locale.ENGLISH)
        return if (ext.isNotEmpty()) MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) else null
    }

    class CpanelDownloadBridge(
        context: Context,
        private val onStatusMessage: (String) -> Unit
    ) {
        private val appContext = context.applicationContext
        private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        @JavascriptInterface
        fun saveBase64Download(dataUrl: String?, suggestedFilename: String?, mimeType: String?) {
            if (dataUrl.isNullOrBlank()) {
                onStatusMessage("Empty download payload.")
                return
            }
            saveDataUrlAsync(
                context = appContext,
                scope = ioScope,
                dataUrl = dataUrl,
                suggestedFilename = suggestedFilename,
                mimeType = mimeType,
                onStatusMessage = onStatusMessage
            )
        }

        @JavascriptInterface
        fun reportDownloadError(error: String?) {
            onStatusMessage(error?.take(120)?.ifBlank { null } ?: "Could not export file.")
        }
    }
}
