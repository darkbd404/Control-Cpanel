package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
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
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.URLDecoder
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

object WebDownloadHelper {
    private const val CHANNEL_ID = "cpanel_downloads_v2"
    private const val CHANNEL_NAME = "Cpanel Downloads"
    private const val MAX_BASE64_LENGTH = 55_000_000
    private const val DEDUPE_WINDOW_MS = 2_500L

    private val nextNotificationId = AtomicInteger(5200)
    private val recentDownloadTimestamps = ConcurrentHashMap<String, Long>()
    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val defaultClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .build()
    }

    @SuppressLint("TrustAllX509TrustManager", "CustomX509TrustManager")
    private fun buildUserTrustedSslClient(): OkHttpClient {
        val trustAll = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        })
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, trustAll, SecureRandom())
        }
        return defaultClient.newBuilder()
            .sslSocketFactory(sslContext.socketFactory, trustAll[0] as X509TrustManager)
            .hostnameVerifier { _, _ -> true }
            .build()
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Live file download progress and completion status for Cpanel"
                    setSound(null, null)
                    enableVibration(false)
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

    private fun shouldAcceptDownload(dedupeKey: String): Boolean {
        val now = System.currentTimeMillis()
        if (recentDownloadTimestamps.size > 40) {
            recentDownloadTimestamps.entries.removeIf { now - it.value > DEDUPE_WINDOW_MS * 2 }
        }
        val previous = recentDownloadTimestamps.putIfAbsent(dedupeKey, now)
        if (previous != null) {
            if (now - previous < DEDUPE_WINDOW_MS) {
                return false
            }
            recentDownloadTimestamps[dedupeKey] = now
        }
        return true
    }

    fun startHttpDownload(
        context: Context,
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        pageReferer: String? = null,
        userApprovedSslHosts: Set<String> = emptySet(),
        onFallbackWebFetch: ((url: String, suggestedFilename: String) -> Unit)? = null,
        onStatusMessage: (String) -> Unit
    ) {
        val appContext = context.applicationContext
        val uri = try {
            Uri.parse(url)
        } catch (_: Exception) {
            onStatusMessage("Invalid download link.")
            return
        }
        val scheme = uri.scheme?.lowercase(Locale.ENGLISH)
        if (scheme != "http" && scheme != "https") {
            onStatusMessage("Unsupported download URL.")
            return
        }

        val initialGuess = extractFilename(url, contentDisposition, mimeType)
        val dedupeKey = "http|$url|${contentDisposition.orEmpty()}"
        if (!shouldAcceptDownload(dedupeKey)) {
            return
        }

        ensureNotificationChannel(appContext)
        val notifId = nextNotificationId.getAndIncrement()
        val initialName = sanitizeFilename(initialGuess, mimeType)
        onStatusMessage("Downloading $initialName...")
        postProgressNotification(appContext, notifId, initialName, 0, indeterminate = true)

        downloadScope.launch {
            try {
                val hostKey = UrlValidator.displayHost(url).lowercase(Locale.ENGLISH)
                val useUserTrustedClient = hostKey in userApprovedSslHosts ||
                    uri.host?.lowercase(Locale.ENGLISH) in userApprovedSslHosts
                val client = if (useUserTrustedClient) buildUserTrustedSslClient() else defaultClient

                val requestBuilder = Request.Builder().url(url)
                val cookies = CookieManager.getInstance().getCookie(url)
                if (!cookies.isNullOrBlank()) {
                    requestBuilder.header("Cookie", cookies)
                }
                if (!userAgent.isNullOrBlank()) {
                    requestBuilder.header("User-Agent", userAgent)
                }
                val refererHeader = pageReferer?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                    ?: if (!uri.scheme.isNullOrBlank() && !uri.authority.isNullOrBlank()) "${uri.scheme}://${uri.authority}/" else null
                if (refererHeader != null) {
                    requestBuilder.header("Referer", refererHeader)
                }

                client.newCall(requestBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) {
                        if ((response.code == 401 || response.code == 403 || response.code == 407) && onFallbackWebFetch != null) {
                            cancelNotification(appContext, notifId)
                            onFallbackWebFetch(url, initialName)
                            return@launch
                        }
                        throw IllegalStateException("Server returned HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IllegalStateException("Empty download response")
                    val serverDisposition = response.header("Content-Disposition") ?: contentDisposition
                    val serverMime = normalizeMime(
                        response.header("Content-Type"),
                        mimeType
                    )

                    val guessedFinal = extractFilename(
                        response.request.url.toString(),
                        serverDisposition,
                        serverMime
                    )
                    val safeName = sanitizeFilename(guessedFinal, serverMime)
                    val finalMime = if (serverMime == "application/octet-stream") {
                        guessMimeFromFilename(safeName) ?: serverMime
                    } else serverMime

                    val totalBytes = body.contentLength()
                    val (writtenBytes, savedUri) = writeStreamToDownloads(
                        context = appContext,
                        inputStream = body.byteStream(),
                        fileName = safeName,
                        mimeType = finalMime,
                        totalBytes = totalBytes
                    ) { progressPct ->
                        postProgressNotification(
                            appContext,
                            notifId,
                            safeName,
                            progressPct,
                            indeterminate = progressPct < 0
                        )
                    }

                    postCompletedNotification(appContext, notifId, safeName, writtenBytes, finalMime, savedUri)
                    onStatusMessage("Downloaded $safeName")
                }
            } catch (e: Exception) {
                if (onFallbackWebFetch != null && e !is IllegalStateException) {
                    cancelNotification(appContext, notifId)
                    onFallbackWebFetch(url, initialName)
                } else {
                    postFailedNotification(appContext, notifId, initialName)
                    onStatusMessage("Download error: ${e.localizedMessage ?: "Failed"}")
                }
            }
        }
    }

    /**
     * Captures blobs created by URL.createObjectURL() and <a download> filenames
     * before frameworks immediately call URL.revokeObjectURL().
     */
    fun buildBlobInterceptorInitScript(): String {
        return """
            (function() {
                if (window.__cpanelBlobShimInstalled) return;
                window.__cpanelBlobShimInstalled = true;
                window.__cpanelBlobs = Object.create(null);
                window.__cpanelBlobOrder = [];
                window.__cpanelDownloadNames = Object.create(null);

                var origCreate = URL.createObjectURL;
                if (typeof origCreate === 'function') {
                    URL.createObjectURL = function(obj) {
                        var url = origCreate.apply(this, arguments);
                        try {
                            if (obj && typeof obj.size === 'number' && typeof url === 'string' && url.indexOf('blob:') === 0) {
                                window.__cpanelBlobs[url] = obj;
                                window.__cpanelBlobOrder.push(url);
                                if (window.__cpanelBlobOrder.length > 14) {
                                    var oldUrl = window.__cpanelBlobOrder.shift();
                                    delete window.__cpanelBlobs[oldUrl];
                                }
                            }
                        } catch (e) {}
                        return url;
                    };
                }

                var origRevoke = URL.revokeObjectURL;
                if (typeof origRevoke === 'function') {
                    URL.revokeObjectURL = function(url) {
                        setTimeout(function() {
                            try {
                                if (window.__cpanelBlobs) delete window.__cpanelBlobs[url];
                                origRevoke.call(URL, url);
                            } catch (e) {}
                        }, 15000);
                    };
                }

                document.addEventListener('click', function(ev) {
                    try {
                        var anchor = ev.target && ev.target.closest ? ev.target.closest('a[download]') : null;
                        if (anchor && anchor.href && anchor.download) {
                            window.__cpanelDownloadNames[anchor.href] = anchor.download;
                        }
                    } catch (e) {}
                }, true);

                var origAnchorClick = HTMLAnchorElement && HTMLAnchorElement.prototype && HTMLAnchorElement.prototype.click;
                if (typeof origAnchorClick === 'function') {
                    HTMLAnchorElement.prototype.click = function() {
                        try {
                            if (this.href && this.download) {
                                window.__cpanelDownloadNames[this.href] = this.download;
                            }
                        } catch (e) {}
                        return origAnchorClick.apply(this, arguments);
                    };
                }
            })();
        """.trimIndent()
    }

    fun buildBlobFetchScript(targetUrl: String, suggestedFilename: String?): String {
        val cleanSuggested = suggestedFilename
            ?.takeIf { !it.equals("downloadfile.bin", ignoreCase = true) }
            .orEmpty()
        val quotedUrl = JSONObject.quote(targetUrl)
        val quotedName = JSONObject.quote(cleanSuggested)
        return """
            (function() {
                try {
                    var target = $quotedUrl;
                    var resolvedName = (window.__cpanelDownloadNames && window.__cpanelDownloadNames[target]) || $quotedName;
                    var sendBlob = function(blob) {
                        var reader = new FileReader();
                        reader.onloadend = function() {
                            if (window.CpanelDownloader && reader.result) {
                                window.CpanelDownloader.saveBase64Download(
                                    String(reader.result),
                                    resolvedName || '',
                                    blob.type || 'application/octet-stream'
                                );
                            }
                        };
                        reader.readAsDataURL(blob);
                    };

                    if (window.__cpanelBlobs && window.__cpanelBlobs[target]) {
                        sendBlob(window.__cpanelBlobs[target]);
                        return;
                    }

                    fetch(target, { credentials: 'include' })
                        .then(function(resp) {
                            if (!resp.ok) throw new Error('HTTP ' + resp.status);
                            if (!resolvedName || resolvedName === 'downloadfile.bin') {
                                var cd = resp.headers.get('content-disposition');
                                if (cd) {
                                    var m = cd.match(/filename\*?=(?:UTF-8'')?["']?([^"';]+)/i);
                                    if (m && m[1]) resolvedName = decodeURIComponent(m[1]);
                                }
                            }
                            return resp.blob();
                        })
                        .then(sendBlob)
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
        dataUrl: String,
        suggestedFilename: String?,
        mimeType: String?,
        onStatusMessage: (String) -> Unit
    ) {
        val dedupeKey = "data|${suggestedFilename.orEmpty()}|${dataUrl.take(96)}|${dataUrl.length}"
        if (!shouldAcceptDownload(dedupeKey)) {
            return
        }
        downloadScope.launch {
            saveDataUrlInternal(
                context = context.applicationContext,
                dataUrl = dataUrl,
                suggestedFilename = suggestedFilename,
                mimeType = mimeType,
                onStatusMessage = onStatusMessage
            )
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
            if (commaIdx <= 0 || commaIdx > dataUrl.length - 1) {
                onStatusMessage("Invalid downloadable data URL.")
                return
            }

            val header = dataUrl.substring(0, commaIdx)
            val payload = dataUrl.substring(commaIdx + 1)
            if (payload.length > MAX_BASE64_LENGTH) {
                onStatusMessage("File exceeds 40 MB in-memory export limit.")
                return
            }

            val headerMime = header.removePrefix("data:").substringBefore(';').trim().takeIf { it.contains('/') }
            val effectiveMime = normalizeMime(mimeType, headerMime)

            val rawSuggested = suggestedFilename?.takeIf {
                it.isNotBlank() && !it.equals("downloadfile.bin", ignoreCase = true)
            } ?: "cpanel_file_${System.currentTimeMillis()}"
            val safeName = sanitizeFilename(rawSuggested, effectiveMime)
            onStatusMessage("Downloading $safeName...")
            postProgressNotification(context, notifId, safeName, 0, indeterminate = true)

            val bytes = if (header.contains(";base64", ignoreCase = true)) {
                Base64.decode(payload, Base64.DEFAULT)
            } else {
                Uri.decode(payload).toByteArray(Charsets.UTF_8)
            }

            val (written, savedUri) = writeStreamToDownloads(
                context = context,
                inputStream = bytes.inputStream(),
                fileName = safeName,
                mimeType = effectiveMime,
                totalBytes = bytes.size.toLong(),
                onProgressPercent = {}
            )

            postCompletedNotification(context, notifId, safeName, written, effectiveMime, savedUri)
            onStatusMessage("Downloaded $safeName")
        } catch (e: Exception) {
            postFailedNotification(context, notifId, suggestedFilename ?: "Download")
            onStatusMessage("Download error: ${e.localizedMessage ?: "Failed"}")
        }
    }

    private fun writeStreamToDownloads(
        context: Context,
        inputStream: InputStream,
        fileName: String,
        mimeType: String,
        totalBytes: Long,
        onProgressPercent: (Int) -> Unit
    ): Pair<Long, Uri?> {
        val buffer = ByteArray(16 * 1024)
        var downloaded = 0L
        var lastNotifiedPct = -1
        var lastUpdateMs = 0L

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val safeMime = mimeType.ifBlank { "application/octet-stream" }
            val uniqueDisplayName = buildUniqueDisplayName(fileName)

            val itemUri = insertMediaStoreDownload(resolver, uniqueDisplayName, safeMime)
                ?: insertMediaStoreDownload(resolver, "${System.currentTimeMillis()}_$uniqueDisplayName", "application/octet-stream")

            if (itemUri != null) {
                val outStream = try {
                    resolver.openOutputStream(itemUri)
                } catch (_: Exception) {
                    null
                }
                if (outStream != null) {
                    try {
                        outStream.use { out ->
                            inputStream.use { input ->
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    out.write(buffer, 0, read)
                                    downloaded += read
                                    val now = System.currentTimeMillis()
                                    if (totalBytes > 0L) {
                                        val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                        if (pct != lastNotifiedPct && now - lastUpdateMs > 300L) {
                                            lastNotifiedPct = pct
                                            lastUpdateMs = now
                                            onProgressPercent(pct)
                                        }
                                    }
                                }
                                out.flush()
                            }
                        }

                        val doneValues = ContentValues().apply {
                            put(MediaStore.Downloads.IS_PENDING, 0)
                        }
                        resolver.update(itemUri, doneValues, null, null)
                        return downloaded to itemUri
                    } catch (t: Throwable) {
                        try {
                            resolver.delete(itemUri, null, null)
                        } catch (_: Exception) {
                        }
                        throw t
                    }
                } else {
                    try {
                        resolver.delete(itemUri, null, null)
                    } catch (_: Exception) {
                    }
                }
            }
        }

        // Legacy API (<29) OR fallback app-scoped Downloads directory
        val canWritePublic = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        val dir = if (canWritePublic) {
            @Suppress("DEPRECATION")
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        } else {
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        }
        dir?.mkdirs()
        val outFile = uniqueFile(dir, fileName)
        FileOutputStream(outFile).use { fos ->
            inputStream.use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    fos.write(buffer, 0, read)
                    downloaded += read
                    val now = System.currentTimeMillis()
                    if (totalBytes > 0L) {
                        val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                        if (pct != lastNotifiedPct && now - lastUpdateMs > 300L) {
                            lastNotifiedPct = pct
                            lastUpdateMs = now
                            onProgressPercent(pct)
                        }
                    }
                }
                fos.flush()
            }
        }
        MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf(mimeType), null)
        return downloaded to null
    }

    private fun insertMediaStoreDownload(
        resolver: android.content.ContentResolver,
        displayName: String,
        mimeType: String
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        } catch (_: Exception) {
            null
        }
    }

    private fun buildUniqueDisplayName(fileName: String): String {
        val base = fileName.substringBeforeLast('.')
        val ext = fileName.substringAfterLast('.', "")
        val suffix = (System.currentTimeMillis() % 10000L).toString()
        return if (ext.isNotEmpty() && base != fileName) {
            "${base}_$suffix.$ext"
        } else {
            "${fileName}_$suffix"
        }
    }

    private fun uniqueFile(dir: File?, rawName: String): File {
        var candidate = File(dir, rawName)
        if (!candidate.exists()) return candidate
        val base = rawName.substringBeforeLast('.')
        val ext = rawName.substringAfterLast('.', "")
        var counter = 1
        while (candidate.exists() && counter < 500) {
            val nextName = if (ext.isNotEmpty() && base != rawName) {
                "${base}_$counter.$ext"
            } else {
                "${rawName}_$counter"
            }
            candidate = File(dir, nextName)
            counter++
        }
        return candidate
    }

    private fun cancelNotification(context: Context, id: Int) {
        try {
            NotificationManagerCompat.from(context).cancel(id)
        } catch (_: Exception) {
        }
    }

    private fun postProgressNotification(
        context: Context,
        id: Int,
        filename: String,
        progressPct: Int,
        indeterminate: Boolean
    ) {
        if (!hasNotificationPermission(context)) return
        try {
            val subtitle = if (!indeterminate && progressPct in 0..100) {
                "Downloading • $progressPct%"
            } else {
                "Downloading to Downloads..."
            }
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_download)
                .setContentTitle(filename)
                .setContentText(subtitle)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setProgress(100, progressPct.coerceIn(0, 100), indeterminate)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: Exception) {
        }
    }

    private fun postCompletedNotification(
        context: Context,
        id: Int,
        filename: String,
        sizeBytes: Long,
        mimeType: String,
        uri: Uri?
    ) {
        if (!hasNotificationPermission(context)) return
        try {
            val sizeLabel = when {
                sizeBytes >= 1024L * 1024L -> String.format(Locale.ENGLISH, "%.2f MB", sizeBytes / (1024f * 1024f))
                sizeBytes >= 1024L -> "${sizeBytes / 1024L} KB"
                else -> "$sizeBytes B"
            }

            val viewDownloadsIntent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val openUriIntent = if (uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val specific = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (specific.resolveActivity(context.packageManager) != null) specific else viewDownloadsIntent
            } else viewDownloadsIntent

            val pendingIntent = PendingIntent.getActivity(
                context,
                id,
                openUriIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_download_done)
                .setContentTitle("Download complete")
                .setContentText("$filename • $sizeLabel")
                .setOngoing(false)
                .setAutoCancel(true)
                .setProgress(0, 0, false)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: Exception) {
        }
    }

    private fun postFailedNotification(context: Context, id: Int, filename: String) {
        if (!hasNotificationPermission(context)) return
        try {
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_download)
                .setContentTitle("Download failed")
                .setContentText(filename)
                .setOngoing(false)
                .setAutoCancel(true)
                .setProgress(0, 0, false)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: Exception) {
        }
    }

    private fun extractFilename(url: String, contentDisposition: String?, mimeType: String?): String {
        if (!contentDisposition.isNullOrBlank()) {
            val starMatch = Regex("filename\\*\\s*=\\s*(?:UTF-8''|utf-8'')([^;\\r\\n]+)")
                .find(contentDisposition)?.groupValues?.getOrNull(1)?.trim('"', '\'', ' ')
            if (!starMatch.isNullOrBlank()) {
                try {
                    return URLDecoder.decode(starMatch, "UTF-8")
                } catch (_: Exception) {
                    return starMatch
                }
            }
            val plainMatch = Regex("filename\\s*=\\s*\"([^\"]+)\"|filename\\s*=\\s*([^;\\r\\n]+)")
                .find(contentDisposition)
            val rawName = (plainMatch?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                ?: plainMatch?.groupValues?.getOrNull(2))?.trim('"', '\'', ' ')
            if (!rawName.isNullOrBlank()) {
                return rawName
            }
        }
        return URLUtil.guessFileName(url, contentDisposition, mimeType)
    }

    private fun normalizeMime(primary: String?, fallback: String?): String {
        val p = primary?.substringBefore(';')?.trim()?.lowercase(Locale.ENGLISH)
        if (!p.isNullOrBlank() && p.contains('/') && p != "application/octet-stream" && p != "binary/octet-stream") {
            return p
        }
        val f = fallback?.substringBefore(';')?.trim()?.lowercase(Locale.ENGLISH)
        if (!f.isNullOrBlank() && f.contains('/') && f != "application/octet-stream" && f != "binary/octet-stream") {
            return f
        }
        return "application/octet-stream"
    }

    fun sanitizeFilename(raw: String, mimeType: String?): String {
        val base = raw
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .substringBefore('?')
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .trim('.', '_')
            .take(80)
            .ifBlank { "cpanel_download_${System.currentTimeMillis()}" }

        val hasExtension = base.contains('.') && base.substringAfterLast('.').length in 1..6
        if (hasExtension) return base

        val ext = mimeType
            ?.substringBefore(';')
            ?.trim()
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

        @JavascriptInterface
        fun saveBase64Download(dataUrl: String?, suggestedFilename: String?, mimeType: String?) {
            if (dataUrl.isNullOrBlank()) {
                onStatusMessage("Empty download payload.")
                return
            }
            saveDataUrlAsync(
                context = appContext,
                dataUrl = dataUrl,
                suggestedFilename = suggestedFilename,
                mimeType = mimeType,
                onStatusMessage = onStatusMessage
            )
        }

        @JavascriptInterface
        fun reportDownloadError(error: String?) {
            onStatusMessage("Download error: ${error?.take(120)?.ifBlank { null } ?: "Export failed"}")
        }
    }
}
