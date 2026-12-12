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
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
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
    private const val MAX_CHUNKED_BYTES = 250L * 1024L * 1024L
    private const val DEDUPE_WINDOW_MS = 3_000L
    private const val HANDLED_URL_WINDOW_MS = 10_000L

    private val nextNotificationId = AtomicInteger(5200)
    private val recentDownloadTimestamps = ConcurrentHashMap<String, Long>()
    private val recentlyHandledSourceUrls = ConcurrentHashMap<String, Long>()
    private val chunkedSessions = ConcurrentHashMap<String, ChunkedDownloadSession>()
    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private class ChunkedDownloadSession(
        val sessionId: String,
        val tempFile: File,
        val outputStream: FileOutputStream,
        val fileName: String,
        val mimeType: String,
        val expectedBytes: Long,
        val notifId: Int,
        var receivedBytes: Long = 0L,
        var failed: Boolean = false
    )

    private val webViewCookieJar = object : CookieJar {
        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val raw = try {
                CookieManager.getInstance().getCookie(url.toString())
            } catch (_: Exception) {
                null
            } ?: return emptyList()
            val result = mutableListOf<Cookie>()
            raw.split(';').forEach { pair ->
                val trimmed = pair.trim()
                if (trimmed.isNotEmpty()) {
                    Cookie.parse(url, trimmed)?.let { result.add(it) }
                }
            }
            return result
        }

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            try {
                val cm = CookieManager.getInstance()
                val urlStr = url.toString()
                cookies.forEach { cookie ->
                    cm.setCookie(urlStr, cookie.toString())
                }
                cm.flush()
            } catch (_: Exception) {
            }
        }
    }

    private val defaultClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(webViewCookieJar)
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

    fun markSourceUrlHandled(sourceUrl: String?) {
        if (sourceUrl.isNullOrBlank()) return
        val now = System.currentTimeMillis()
        if (recentlyHandledSourceUrls.size > 60) {
            recentlyHandledSourceUrls.entries.removeIf { now - it.value > HANDLED_URL_WINDOW_MS }
        }
        recentlyHandledSourceUrls[sourceUrl] = now
    }

    fun wasRecentlyHandled(sourceUrl: String?): Boolean {
        if (sourceUrl.isNullOrBlank()) return false
        val ts = recentlyHandledSourceUrls[sourceUrl] ?: return false
        return System.currentTimeMillis() - ts < HANDLED_URL_WINDOW_MS
    }

    private fun shouldAcceptDownload(dedupeKey: String): Boolean {
        val now = System.currentTimeMillis()
        if (recentDownloadTimestamps.size > 50) {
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
            val hostKey = UrlValidator.displayHost(url).lowercase(Locale.ENGLISH)
            val useUserTrustedClient = hostKey in userApprovedSslHosts ||
                uri.host?.lowercase(Locale.ENGLISH) in userApprovedSslHosts

            try {
                val client = if (useUserTrustedClient) buildUserTrustedSslClient() else defaultClient

                val requestBuilder = Request.Builder()
                    .url(url)
                    .header(
                        "Accept",
                        "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8"
                    )
                    .header("Accept-Language", Locale.getDefault().toLanguageTag())

                if (!userAgent.isNullOrBlank()) {
                    requestBuilder.header("User-Agent", userAgent)
                }
                val refererHeader = pageReferer
                    ?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                    ?: if (!uri.scheme.isNullOrBlank() && !uri.authority.isNullOrBlank()) {
                        "${uri.scheme}://${uri.authority}/"
                    } else null
                if (refererHeader != null) {
                    requestBuilder.header("Referer", refererHeader)
                }

                client.newCall(requestBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) {
                        val isAuthBlocked = response.code == 401 || response.code == 403 || response.code == 407
                        if (isAuthBlocked) {
                            if (isSameOrigin(url, pageReferer) && onFallbackWebFetch != null) {
                                cancelNotification(appContext, notifId)
                                onFallbackWebFetch(url, initialName)
                                return@launch
                            }
                            if (!useUserTrustedClient && enqueueWithSystemDownloadManager(
                                    context = appContext,
                                    url = url,
                                    userAgent = userAgent,
                                    referer = refererHeader,
                                    contentDisposition = contentDisposition,
                                    mimeType = mimeType,
                                    fileName = initialName,
                                    onStatusMessage = onStatusMessage
                                )
                            ) {
                                cancelNotification(appContext, notifId)
                                return@launch
                            }
                            if (onFallbackWebFetch != null) {
                                cancelNotification(appContext, notifId)
                                onFallbackWebFetch(url, initialName)
                                return@launch
                            }
                        }
                        throw HttpStatusException(response.code)
                    }

                    val body = response.body ?: throw IllegalStateException("Empty download response")
                    val serverDisposition = response.header("Content-Disposition") ?: contentDisposition
                    val serverMime = normalizeMime(response.header("Content-Type"), mimeType)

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
                val handledBySystem = if (!useUserTrustedClient && e !is HttpStatusException) {
                    enqueueWithSystemDownloadManager(
                        context = appContext,
                        url = url,
                        userAgent = userAgent,
                        referer = pageReferer,
                        contentDisposition = contentDisposition,
                        mimeType = mimeType,
                        fileName = initialName,
                        onStatusMessage = onStatusMessage
                    )
                } else false

                if (handledBySystem) {
                    cancelNotification(appContext, notifId)
                } else if (e !is HttpStatusException && isSameOrigin(url, pageReferer) && onFallbackWebFetch != null) {
                    cancelNotification(appContext, notifId)
                    onFallbackWebFetch(url, initialName)
                } else {
                    postFailedNotification(appContext, notifId, initialName)
                    val reason = when (e) {
                        is HttpStatusException -> "Server returned HTTP ${e.code}"
                        else -> e.localizedMessage ?: "Download failed"
                    }
                    onStatusMessage("Download error: $reason")
                }
            }
        }
    }

    private class HttpStatusException(val code: Int) : RuntimeException("HTTP $code")

    fun enqueueWithSystemDownloadManager(
        context: Context,
        url: String,
        userAgent: String?,
        referer: String?,
        contentDisposition: String?,
        mimeType: String?,
        fileName: String,
        onStatusMessage: (String) -> Unit
    ): Boolean {
        val uri = try {
            Uri.parse(url)
        } catch (_: Exception) {
            return false
        }
        val scheme = uri.scheme?.lowercase(Locale.ENGLISH)
        if (scheme != "http" && scheme != "https") return false

        return try {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return false
            val normalizedMime = normalizeMime(mimeType, guessMimeFromFilename(fileName))
            val safeName = sanitizeFilename(
                extractFilename(url, contentDisposition, normalizedMime).ifBlank { fileName },
                normalizedMime
            )
            val request = DownloadManager.Request(uri).apply {
                setTitle(safeName)
                setDescription("Downloading via Cpanel")
                if (normalizedMime != "application/octet-stream") {
                    setMimeType(normalizedMime)
                }
                val cookies = try { CookieManager.getInstance().getCookie(url) } catch (_: Exception) { null }
                if (!cookies.isNullOrBlank()) {
                    addRequestHeader("Cookie", cookies)
                }
                if (!userAgent.isNullOrBlank()) {
                    addRequestHeader("User-Agent", userAgent)
                }
                if (!referer.isNullOrBlank() && (referer.startsWith("http://", true) || referer.startsWith("https://", true))) {
                    addRequestHeader("Referer", referer)
                }
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
            }
            dm.enqueue(request)
            onStatusMessage("Downloading $safeName via Android Downloads...")
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun isSameOrigin(urlA: String?, urlB: String?): Boolean {
        if (urlA.isNullOrBlank() || urlB.isNullOrBlank()) return false
        return try {
            val a = Uri.parse(urlA)
            val b = Uri.parse(urlB)
            a.scheme.equals(b.scheme, ignoreCase = true) &&
                a.host.equals(b.host, ignoreCase = true) &&
                a.port == b.port
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Injected at DOCUMENT_START (via WebViewCompat.addDocumentStartJavaScript) as well as page lifecycle.
     * Captures blobs created by URL.createObjectURL(), delays URL.revokeObjectURL() by 60s,
     * and intercepts <a download> / blob: anchor clicks synchronously before revocation!
     */
    fun buildBlobInterceptorInitScript(): String {
        return """
            (function() {
                if (window.__cpanelBlobShimInstalled) return;
                window.__cpanelBlobShimInstalled = true;
                window.__cpanelBlobs = Object.create(null);
                window.__cpanelBlobOrder = [];
                window.__cpanelDownloadNames = Object.create(null);
                window.__cpanelHandledUrls = Object.create(null);

                window.__cpanelExportBlob = function(blob, preferredName, sourceUrl) {
                    try {
                        if (!blob || !window.CpanelDownloader) return false;
                        var resolved = preferredName || (sourceUrl && window.__cpanelDownloadNames[sourceUrl]) || '';
                        var mime = blob.type || 'application/octet-stream';
                        var totalSize = typeof blob.size === 'number' ? blob.size : 0;

                        if (totalSize <= 1048576) {
                            var reader = new FileReader();
                            reader.onloadend = function() {
                                if (reader.result && window.CpanelDownloader) {
                                    window.CpanelDownloader.saveBase64Download(
                                        String(reader.result),
                                        resolved,
                                        mime,
                                        sourceUrl || ''
                                    );
                                }
                            };
                            reader.onerror = function() {
                                if (window.CpanelDownloader) {
                                    window.CpanelDownloader.reportDownloadError('Could not read file data.');
                                }
                            };
                            reader.readAsDataURL(blob);
                            return true;
                        }

                        var sessionId = 'cp_' + Date.now() + '_' + Math.floor(Math.random() * 100000);
                        var started = window.CpanelDownloader.beginChunkedDownload(
                            sessionId,
                            resolved,
                            mime,
                            totalSize,
                            sourceUrl || ''
                        );
                        if (!started) return false;

                        var chunkSize = 524288;
                        var offset = 0;
                        var pump = function() {
                            if (offset >= totalSize) {
                                window.CpanelDownloader.finishChunkedDownload(sessionId);
                                return;
                            }
                            var slice = blob.slice(offset, Math.min(offset + chunkSize, totalSize));
                            var fr = new FileReader();
                            fr.onloadend = function() {
                                if (!fr.result || !window.CpanelDownloader) {
                                    if (window.CpanelDownloader) {
                                        window.CpanelDownloader.abortChunkedDownload(sessionId, 'Chunk read failed');
                                    }
                                    return;
                                }
                                var str = String(fr.result);
                                var idx = str.indexOf(',');
                                var b64 = idx >= 0 ? str.slice(idx + 1) : str;
                                var ok = window.CpanelDownloader.appendDownloadChunk(sessionId, b64);
                                if (!ok) return;
                                offset += slice.size;
                                pump();
                            };
                            fr.onerror = function() {
                                if (window.CpanelDownloader) {
                                    window.CpanelDownloader.abortChunkedDownload(sessionId, 'File read error');
                                }
                            };
                            fr.readAsDataURL(slice);
                        };
                        pump();
                        return true;
                    } catch (e) {
                        if (window.CpanelDownloader) {
                            window.CpanelDownloader.reportDownloadError(String(e));
                        }
                        return false;
                    }
                };

                window.__cpanelTryHandleAnchor = function(anchor) {
                    try {
                        if (!anchor || !anchor.href) return false;
                        var href = String(anchor.href);
                        var dlName = anchor.getAttribute ? (anchor.getAttribute('download') || anchor.download || '') : (anchor.download || '');
                        if (dlName) {
                            window.__cpanelDownloadNames[href] = dlName;
                        }

                        if (href.indexOf('blob:') === 0) {
                            var lastTs = window.__cpanelHandledUrls[href] || 0;
                            if (Date.now() - lastTs < 2500) {
                                return true;
                            }
                            var cachedBlob = window.__cpanelBlobs[href];
                            if (cachedBlob) {
                                window.__cpanelHandledUrls[href] = Date.now();
                                return window.__cpanelExportBlob(cachedBlob, dlName, href);
                            }
                            // Synchronous XHR open+send holds Worker-created Blobs before immediate URL.revokeObjectURL()!
                            try {
                                window.__cpanelHandledUrls[href] = Date.now();
                                var xhr = new XMLHttpRequest();
                                xhr.open('GET', href, true);
                                xhr.responseType = 'blob';
                                xhr.onload = function() {
                                    if (xhr.response && (xhr.status === 200 || xhr.status === 0)) {
                                        window.__cpanelBlobs[href] = xhr.response;
                                        window.__cpanelExportBlob(xhr.response, dlName, href);
                                    } else {
                                        delete window.__cpanelHandledUrls[href];
                                    }
                                };
                                xhr.onerror = function() {
                                    delete window.__cpanelHandledUrls[href];
                                    if (window.CpanelDownloader) {
                                        window.CpanelDownloader.reportDownloadError('Unable to read generated blob file.');
                                    }
                                };
                                xhr.send();
                                return true;
                            } catch (xhrErr) {
                                delete window.__cpanelHandledUrls[href];
                            }
                        } else if (href.indexOf('data:') === 0 && (dlName || (anchor.hasAttribute && anchor.hasAttribute('download')))) {
                            var lastDataTs = window.__cpanelHandledUrls[href.slice(0, 96)] || 0;
                            if (Date.now() - lastDataTs < 2500) return true;
                            window.__cpanelHandledUrls[href.slice(0, 96)] = Date.now();
                            if (window.CpanelDownloader) {
                                window.CpanelDownloader.saveBase64Download(href, dlName, '', href.slice(0, 96));
                                return true;
                            }
                        }
                    } catch (e) {}
                    return false;
                };

                var URLObj = window.URL || window.webkitURL;
                if (URLObj && typeof URLObj.createObjectURL === 'function') {
                    var origCreate = URLObj.createObjectURL;
                    URLObj.createObjectURL = function(obj) {
                        var url = origCreate.apply(this, arguments);
                        try {
                            if (obj && typeof obj.size === 'number' && typeof url === 'string' && url.indexOf('blob:') === 0) {
                                window.__cpanelBlobs[url] = obj;
                                window.__cpanelBlobOrder.push(url);
                                if (window.__cpanelBlobOrder.length > 24) {
                                    var oldUrl = window.__cpanelBlobOrder.shift();
                                    delete window.__cpanelBlobs[oldUrl];
                                }
                            }
                        } catch (e) {}
                        return url;
                    };
                }

                if (URLObj && typeof URLObj.revokeObjectURL === 'function') {
                    var origRevoke = URLObj.revokeObjectURL;
                    URLObj.revokeObjectURL = function(url) {
                        setTimeout(function() {
                            try {
                                if (window.__cpanelBlobs) delete window.__cpanelBlobs[url];
                                origRevoke.call(URLObj, url);
                            } catch (e) {}
                        }, 60000);
                    };
                }

                document.addEventListener('click', function(ev) {
                    try {
                        var anchor = ev.target && ev.target.closest ? ev.target.closest('a') : null;
                        if (anchor && window.__cpanelTryHandleAnchor(anchor)) {
                            ev.preventDefault();
                        }
                    } catch (e) {}
                }, true);

                if (window.HTMLAnchorElement && HTMLAnchorElement.prototype) {
                    var origAnchorClick = HTMLAnchorElement.prototype.click;
                    if (typeof origAnchorClick === 'function') {
                        HTMLAnchorElement.prototype.click = function() {
                            if (window.__cpanelTryHandleAnchor(this)) {
                                return;
                            }
                            return origAnchorClick.apply(this, arguments);
                        };
                    }
                }

                if (window.EventTarget && EventTarget.prototype && typeof EventTarget.prototype.dispatchEvent === 'function') {
                    var origDispatch = EventTarget.prototype.dispatchEvent;
                    EventTarget.prototype.dispatchEvent = function(ev) {
                        try {
                            if (ev && ev.type === 'click' && this && this.tagName === 'A') {
                                if (window.__cpanelTryHandleAnchor(this)) {
                                    return true;
                                }
                            }
                        } catch (e) {}
                        return origDispatch.apply(this, arguments);
                    };
                }

                // Passkey / WebAuthn polyfill + Biometric AndroidKeyStore bridge (works on https:// & http://)
                var __cpToUint8 = function(val) {
                    if (!val) return new Uint8Array(0);
                    if (val instanceof ArrayBuffer) return new Uint8Array(val);
                    if (ArrayBuffer.isView(val)) return new Uint8Array(val.buffer, val.byteOffset, val.byteLength);
                    if (Array.isArray(val)) return new Uint8Array(val);
                    return new Uint8Array(0);
                };
                var __cpBufToB64Url = function(val) {
                    var bytes = __cpToUint8(val);
                    var bin = '';
                    for (var i = 0; i < bytes.length; i++) {
                        bin += String.fromCharCode(bytes[i]);
                    }
                    return btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
                };
                var __cpB64UrlToBuf = function(str) {
                    if (!str) return new ArrayBuffer(0);
                    var b64 = String(str).replace(/-/g, '+').replace(/_/g, '/');
                    while (b64.length % 4) b64 += '=';
                    var bin = atob(b64);
                    var out = new Uint8Array(bin.length);
                    for (var i = 0; i < bin.length; i++) {
                        out[i] = bin.charCodeAt(i);
                    }
                    return out.buffer;
                };
                var __cpMakeDomError = function(name, msg) {
                    try {
                        return new DOMException(msg || 'Passkey verification failed', name || 'NotAllowedError');
                    } catch (e) {
                        var err = new Error(msg || 'Passkey verification failed');
                        err.name = name || 'NotAllowedError';
                        return err;
                    }
                };

                if (typeof window.PublicKeyCredential === 'undefined') {
                    window.PublicKeyCredential = function PublicKeyCredential() {};
                }
                try {
                    window.PublicKeyCredential.isUserVerifyingPlatformAuthenticatorAvailable = function() {
                        return Promise.resolve(true);
                    };
                    window.PublicKeyCredential.isConditionalMediationAvailable = function() {
                        return Promise.resolve(false);
                    };
                } catch (pkStaticErr) {}

                window.__cpanelWaSeq = window.__cpanelWaSeq || 0;
                window.__cpanelWaPending = window.__cpanelWaPending || Object.create(null);

                window.__cpanelOnWebAuthnResult = function(reqId, payloadStr) {
                    try {
                        var pending = window.__cpanelWaPending && window.__cpanelWaPending[reqId];
                        if (!pending) {
                            for (var fi = 0; fi < window.frames.length; fi++) {
                                try {
                                    if (window.frames[fi] && typeof window.frames[fi].__cpanelOnWebAuthnResult === 'function') {
                                        window.frames[fi].__cpanelOnWebAuthnResult(reqId, payloadStr);
                                    }
                                } catch (fe) {}
                            }
                            return;
                        }
                        delete window.__cpanelWaPending[reqId];

                        var data = typeof payloadStr === 'string' ? JSON.parse(payloadStr) : payloadStr;
                        if (!data || !data.ok) {
                            var errName = (data && data.errorName) ? data.errorName : 'NotAllowedError';
                            var errMsg = (data && data.errorMessage) ? data.errorMessage : 'Passkey verification failed';
                            pending.reject(__cpMakeDomError(errName, errMsg));
                            return;
                        }

                        // Plain object with own properties avoids WebIDL prototype getter "Illegal invocation" in Chromium WebView
                        var cred = {
                            id: String(data.id),
                            rawId: __cpB64UrlToBuf(data.rawId),
                            type: 'public-key',
                            authenticatorAttachment: 'platform',
                            getClientExtensionResults: function() { return {}; },
                            toJSON: function() { return data; }
                        };

                        if (data.kind === 'create') {
                            var clientDataBuf = __cpB64UrlToBuf(data.clientDataJSON);
                            var attestBuf = __cpB64UrlToBuf(data.attestationObject);
                            var authDataBuf = __cpB64UrlToBuf(data.authenticatorData);
                            var pubKeyBuf = __cpB64UrlToBuf(data.publicKey);
                            var transportsList = Array.isArray(data.transports) ? data.transports : ['internal'];
                            var algVal = typeof data.publicKeyAlgorithm === 'number' ? data.publicKeyAlgorithm : -7;
                            cred.response = {
                                clientDataJSON: clientDataBuf,
                                attestationObject: attestBuf,
                                getTransports: function() { return transportsList.slice(); },
                                getAuthenticatorData: function() { return authDataBuf; },
                                getPublicKey: function() { return pubKeyBuf; },
                                getPublicKeyAlgorithm: function() { return algVal; }
                            };
                        } else {
                            var getClientBuf = __cpB64UrlToBuf(data.clientDataJSON);
                            var getAuthBuf = __cpB64UrlToBuf(data.authenticatorData);
                            var sigBuf = __cpB64UrlToBuf(data.signature);
                            var uhBuf = (data.userHandle && data.userHandle.length > 0) ? __cpB64UrlToBuf(data.userHandle) : null;
                            cred.response = {
                                clientDataJSON: getClientBuf,
                                authenticatorData: getAuthBuf,
                                signature: sigBuf,
                                userHandle: uhBuf
                            };
                        }
                        pending.resolve(cred);
                    } catch (e) {
                        if (window.__cpanelWaPending && window.__cpanelWaPending[reqId]) {
                            var p = window.__cpanelWaPending[reqId];
                            delete window.__cpanelWaPending[reqId];
                            p.reject(__cpMakeDomError('OperationError', String(e)));
                        }
                    }
                };

                var reportWebAuthnIssue = function(errName, errMsg, hasServerPasskeyIds) {
                    try {
                        if (window.CpanelDownloader && typeof window.CpanelDownloader.onWebAuthnIssue === 'function') {
                            window.CpanelDownloader.onWebAuthnIssue(
                                String(window.location.href || ''),
                                String(errName || ''),
                                String(errMsg || ''),
                                Boolean(hasServerPasskeyIds)
                            );
                        }
                    } catch (e) {}
                };

                var isNativeWebAuthnBlocked = function(err) {
                    var name = (err && err.name) ? String(err.name) : '';
                    var msg = (err && err.message) ? String(err.message).toLowerCase() : String(err || '').toLowerCase();
                    if (name === 'SecurityError' || name === 'NotSupportedError' || name === 'UnknownError') return true;
                    return msg.indexOf('unexpected request parameters') >= 0 ||
                        msg.indexOf('cannot support this request') >= 0 ||
                        msg.indexOf('origin') >= 0 ||
                        msg.indexOf('caller') >= 0 ||
                        msg.indexOf('asset') >= 0 ||
                        msg.indexOf('not allowed to use') >= 0 ||
                        msg.indexOf('secure context') >= 0;
                };

                var cpanelCreatePasskey = function(options) {
                    return new Promise(function(resolve, reject) {
                        if (!window.CpanelDownloader || typeof window.CpanelDownloader.createWebAuthnPasskey !== 'function') {
                            reject(__cpMakeDomError('NotSupportedError', 'In-app Passkey authenticator unavailable.'));
                            return;
                        }
                        var pk = (options && options.publicKey) || {};
                        var excludeArr = [];
                        if (Array.isArray(pk.excludeCredentials)) {
                            for (var i = 0; i < pk.excludeCredentials.length; i++) {
                                var ex = pk.excludeCredentials[i];
                                if (ex && ex.id) {
                                    excludeArr.push({ type: ex.type || 'public-key', id: __cpBufToB64Url(ex.id) });
                                }
                            }
                        }
                        var reqObj = {
                            challenge: __cpBufToB64Url(pk.challenge),
                            rp: pk.rp || {},
                            user: {
                                id: __cpBufToB64Url(pk.user && pk.user.id),
                                name: (pk.user && pk.user.name) || '',
                                displayName: (pk.user && pk.user.displayName) || ''
                            },
                            pubKeyCredParams: pk.pubKeyCredParams || [],
                            excludeCredentials: excludeArr,
                            authenticatorSelection: pk.authenticatorSelection || {},
                            timeout: pk.timeout || 60000
                        };
                        var reqId = 'wa_' + (++window.__cpanelWaSeq) + '_' + Date.now();
                        window.__cpanelWaPending[reqId] = { resolve: resolve, reject: reject };
                        try {
                            window.CpanelDownloader.createWebAuthnPasskey(
                                reqId,
                                JSON.stringify(reqObj),
                                String(window.location.origin || ''),
                                String(window.location.href || '')
                            );
                        } catch (e) {
                            delete window.__cpanelWaPending[reqId];
                            reject(__cpMakeDomError('OperationError', String(e)));
                        }
                    });
                };

                var cpanelGetPasskey = function(options) {
                    return new Promise(function(resolve, reject) {
                        if (!window.CpanelDownloader || typeof window.CpanelDownloader.getWebAuthnPasskey !== 'function') {
                            reject(__cpMakeDomError('NotSupportedError', 'In-app Passkey authenticator unavailable.'));
                            return;
                        }
                        var pk = (options && options.publicKey) || {};
                        var allowArr = [];
                        if (Array.isArray(pk.allowCredentials)) {
                            for (var i = 0; i < pk.allowCredentials.length; i++) {
                                var item = pk.allowCredentials[i];
                                if (item && item.id) {
                                    allowArr.push({ type: item.type || 'public-key', id: __cpBufToB64Url(item.id) });
                                }
                            }
                        }
                        var reqObj = {
                            challenge: __cpBufToB64Url(pk.challenge),
                            rpId: pk.rpId || window.location.hostname || '',
                            allowCredentials: allowArr,
                            userVerification: pk.userVerification || 'preferred',
                            timeout: pk.timeout || 60000
                        };
                        var reqId = 'wa_' + (++window.__cpanelWaSeq) + '_' + Date.now();
                        window.__cpanelWaPending[reqId] = { resolve: resolve, reject: reject };
                        try {
                            window.CpanelDownloader.getWebAuthnPasskey(
                                reqId,
                                JSON.stringify(reqObj),
                                String(window.location.origin || ''),
                                String(window.location.href || '')
                            );
                        } catch (e) {
                            delete window.__cpanelWaPending[reqId];
                            reject(__cpMakeDomError('OperationError', String(e)));
                        }
                    });
                };

                var credContainer = navigator.credentials;
                if (!credContainer) {
                    credContainer = {
                        get: function() { return Promise.reject(__cpMakeDomError('NotSupportedError', 'No credential options')); },
                        create: function() { return Promise.reject(__cpMakeDomError('NotSupportedError', 'No credential options')); },
                        preventSilentAccess: function() { return Promise.resolve(); },
                        store: function() { return Promise.resolve(); }
                    };
                    try {
                        Object.defineProperty(navigator, 'credentials', {
                            value: credContainer,
                            configurable: true,
                            enumerable: true,
                            writable: true
                        });
                    } catch (defCredErr) {
                        try { navigator.credentials = credContainer; } catch (e2) {}
                    }
                }

                if (credContainer) {
                    var origCredGet = (typeof credContainer.get === 'function') ? credContainer.get.bind(credContainer) : null;
                    var origCredCreate = (typeof credContainer.create === 'function') ? credContainer.create.bind(credContainer) : null;

                    credContainer.get = function(options) {
                        var isPasskey = Boolean(options && options.publicKey);
                        if (!isPasskey) {
                            return origCredGet ? origCredGet(options) : Promise.reject(__cpMakeDomError('NotSupportedError', 'Unsupported credential request'));
                        }
                        var pk = options.publicKey;
                        var rpId = pk.rpId || window.location.hostname || '';
                        var allowIds = [];
                        if (Array.isArray(pk.allowCredentials)) {
                            for (var i = 0; i < pk.allowCredentials.length; i++) {
                                if (pk.allowCredentials[i] && pk.allowCredentials[i].id) {
                                    allowIds.push(__cpBufToB64Url(pk.allowCredentials[i].id));
                                }
                            }
                        }

                        var hasLocal = false;
                        try {
                            if (window.CpanelDownloader && typeof window.CpanelDownloader.hasMatchingWebAuthnPasskey === 'function') {
                                hasLocal = Boolean(window.CpanelDownloader.hasMatchingWebAuthnPasskey(rpId, JSON.stringify(allowIds)));
                            }
                        } catch (chkErr) {}

                        if (hasLocal) {
                            return cpanelGetPasskey(options);
                        }

                        if (!window.isSecureContext || !origCredGet) {
                            reportWebAuthnIssue('NotAllowedError', 'No local passkey saved for this site in Cpanel yet.', allowIds.length > 0);
                            return Promise.reject(__cpMakeDomError('NotAllowedError', 'No passkey saved in Cpanel yet. Sign in with password/PIN first and add Fingerprint in site settings.'));
                        }

                        try {
                            return origCredGet(options).catch(function(err) {
                                var name = (err && err.name) ? err.name : 'Error';
                                var msg = (err && err.message) ? err.message : String(err);
                                if (isNativeWebAuthnBlocked(err)) {
                                    reportWebAuthnIssue(name, msg, allowIds.length > 0);
                                }
                                throw err;
                            });
                        } catch (syncErr) {
                            if (isNativeWebAuthnBlocked(syncErr)) {
                                reportWebAuthnIssue(syncErr && syncErr.name, syncErr && syncErr.message, allowIds.length > 0);
                            }
                            throw syncErr;
                        }
                    };

                    credContainer.create = function(options) {
                        var isPasskey = Boolean(options && options.publicKey);
                        if (!isPasskey) {
                            return origCredCreate ? origCredCreate(options) : Promise.reject(__cpMakeDomError('NotSupportedError', 'Unsupported credential request'));
                        }

                        if (!window.isSecureContext || !origCredCreate) {
                            return cpanelCreatePasskey(options);
                        }

                        try {
                            return origCredCreate(options).catch(function(err) {
                                if (isNativeWebAuthnBlocked(err)) {
                                    return cpanelCreatePasskey(options);
                                }
                                throw err;
                            });
                        } catch (syncErr) {
                            if (isNativeWebAuthnBlocked(syncErr)) {
                                return cpanelCreatePasskey(options);
                            }
                            throw syncErr;
                        }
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

                    if (window.__cpanelBlobs && window.__cpanelBlobs[target]) {
                        if (typeof window.__cpanelExportBlob === 'function') {
                            window.__cpanelExportBlob(window.__cpanelBlobs[target], resolvedName, target);
                            return;
                        }
                    }

                    var handleFetchedBlob = function(blob, contentDisp) {
                        if (!resolvedName || resolvedName === 'downloadfile.bin') {
                            if (contentDisp) {
                                var star = contentDisp.match(/filename\*\s*=\s*(?:UTF-8''|utf-8'')([^;\r\n]+)/i);
                                if (star && star[1]) {
                                    resolvedName = decodeURIComponent(star[1].replace(/['"]/g, '').trim());
                                } else {
                                    var m = contentDisp.match(/filename\s*=\s*"([^"]+)"|filename\s*=\s*([^;\r\n]+)/i);
                                    var raw = (m && (m[1] || m[2])) ? (m[1] || m[2]).replace(/['"]/g, '').trim() : '';
                                    if (raw) resolvedName = raw;
                                }
                            }
                        }
                        if (typeof window.__cpanelExportBlob === 'function') {
                            window.__cpanelExportBlob(blob, resolvedName, target);
                        } else {
                            var reader = new FileReader();
                            reader.onloadend = function() {
                                if (window.CpanelDownloader && reader.result) {
                                    window.CpanelDownloader.saveBase64Download(
                                        String(reader.result),
                                        resolvedName || '',
                                        blob.type || 'application/octet-stream',
                                        target
                                    );
                                }
                            };
                            reader.readAsDataURL(blob);
                        }
                    };

                    var tryXhrFallback = function(reason) {
                        try {
                            var xhr = new XMLHttpRequest();
                            xhr.open('GET', target, true);
                            xhr.withCredentials = true;
                            xhr.responseType = 'blob';
                            xhr.onload = function() {
                                if (xhr.response && (xhr.status === 200 || xhr.status === 0)) {
                                    handleFetchedBlob(xhr.response, xhr.getResponseHeader('Content-Disposition'));
                                } else if (window.CpanelDownloader) {
                                    window.CpanelDownloader.fallbackToSystemDownloader(target, resolvedName || '', 'HTTP ' + xhr.status);
                                }
                            };
                            xhr.onerror = function() {
                                if (window.CpanelDownloader) {
                                    window.CpanelDownloader.fallbackToSystemDownloader(target, resolvedName || '', reason || 'Network blocked');
                                }
                            };
                            xhr.send();
                        } catch (xhrErr) {
                            if (window.CpanelDownloader) {
                                window.CpanelDownloader.fallbackToSystemDownloader(target, resolvedName || '', String(xhrErr));
                            }
                        }
                    };

                    fetch(target, { credentials: 'include' })
                        .then(function(resp) {
                            if (!resp.ok) throw new Error('HTTP ' + resp.status);
                            var cd = resp.headers.get('content-disposition');
                            return resp.blob().then(function(blob) {
                                handleFetchedBlob(blob, cd);
                            });
                        })
                        .catch(function(err) {
                            tryXhrFallback(String(err));
                        });
                } catch (e) {
                    if (window.CpanelDownloader) {
                        window.CpanelDownloader.fallbackToSystemDownloader($quotedUrl, $quotedName, String(e));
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
        sourceUrl: String? = null,
        onStatusMessage: (String) -> Unit
    ) {
        if (!sourceUrl.isNullOrBlank()) {
            markSourceUrlHandled(sourceUrl)
        }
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
                onStatusMessage("File exceeds single-shot export limit.")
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

            val bytes = if (payload.isEmpty()) {
                ByteArray(0)
            } else if (header.contains(";base64", ignoreCase = true)) {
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
        private val hostContext: Context,
        private val userAgentProvider: () -> String?,
        private val pageUrlProvider: () -> String?,
        private val onStatusMessage: (String) -> Unit,
        private val onWebAuthnFallback: (pageUrl: String, reason: String) -> Unit = { _, _ -> },
        private val onWebAuthnResponse: (reqId: String, resultJson: String) -> Unit = { _, _ -> }
    ) {
        private val appContext = hostContext.applicationContext

        @JavascriptInterface
        fun hasMatchingWebAuthnPasskey(rpId: String?, allowIdsJson: String?): Boolean {
            return WebAuthnBridgeHelper.hasMatchingCredential(appContext, rpId, allowIdsJson)
        }

        @JavascriptInterface
        fun createWebAuthnPasskey(reqId: String?, requestJson: String?, pageOrigin: String?, pageUrl: String?) {
            val safeReqId = reqId ?: return
            WebAuthnBridgeHelper.handleCreate(
                context = hostContext,
                requestJson = requestJson.orEmpty(),
                pageOrigin = pageOrigin,
                pageUrl = pageUrl ?: pageUrlProvider()
            ) { outcome ->
                onWebAuthnResponse(safeReqId, outcome.resultJson)
            }
        }

        @JavascriptInterface
        fun getWebAuthnPasskey(reqId: String?, requestJson: String?, pageOrigin: String?, pageUrl: String?) {
            val safeReqId = reqId ?: return
            WebAuthnBridgeHelper.handleGet(
                context = hostContext,
                requestJson = requestJson.orEmpty(),
                pageOrigin = pageOrigin,
                pageUrl = pageUrl ?: pageUrlProvider()
            ) { outcome ->
                onWebAuthnResponse(safeReqId, outcome.resultJson)
            }
        }

        @JavascriptInterface
        fun onWebAuthnIssue(pageUrl: String?, errorName: String?, errorMessage: String?, hasServerPasskeyIds: Boolean) {
            val resolvedUrl = pageUrl?.takeIf { it.isNotBlank() } ?: pageUrlProvider().orEmpty()
            val reason = when {
                resolvedUrl.startsWith("http://", true) ->
                    "No Cpanel fingerprint saved for this HTTP site yet. Log in once with PIN/password & add Fingerprint in site Settings."
                hasServerPasskeyIds ->
                    "This passkey was saved in Chrome. Tap Chrome Passkey now, OR log in once with PIN & add Fingerprint in site Settings so Cpanel unlocks directly."
                errorName.equals("SecurityError", true) ->
                    "Site requires Chrome Passkey verification for this domain."
                !errorMessage.isNullOrBlank() ->
                    "Use Chrome Passkey now, or add Fingerprint inside site Settings to unlock directly in Cpanel."
                else ->
                    "Use Chrome Passkey to verify your Fingerprint on this site."
            }
            if (resolvedUrl.isNotBlank()) {
                onWebAuthnFallback(resolvedUrl, reason)
            }
        }

        @JavascriptInterface
        fun saveBase64Download(dataUrl: String?, suggestedFilename: String?, mimeType: String?, sourceUrl: String?) {
            if (dataUrl.isNullOrBlank()) {
                onStatusMessage("Empty download payload.")
                return
            }
            saveDataUrlAsync(
                context = appContext,
                dataUrl = dataUrl,
                suggestedFilename = suggestedFilename,
                mimeType = mimeType,
                sourceUrl = sourceUrl,
                onStatusMessage = onStatusMessage
            )
        }

        @JavascriptInterface
        fun beginChunkedDownload(
            sessionId: String?,
            suggestedFilename: String?,
            mimeType: String?,
            totalBytes: Long,
            sourceUrl: String?
        ): Boolean {
            if (sessionId.isNullOrBlank() || totalBytes < 0L || totalBytes > MAX_CHUNKED_BYTES) {
                onStatusMessage("Download rejected: invalid size.")
                return false
            }
            if (!sourceUrl.isNullOrBlank()) {
                markSourceUrlHandled(sourceUrl)
            }
            return try {
                ensureNotificationChannel(appContext)
                val effectiveMime = normalizeMime(mimeType, null)
                val rawSuggested = suggestedFilename?.takeIf {
                    it.isNotBlank() && !it.equals("downloadfile.bin", ignoreCase = true)
                } ?: "cpanel_file_${System.currentTimeMillis()}"
                val safeName = sanitizeFilename(rawSuggested, effectiveMime)
                val finalMime = if (effectiveMime == "application/octet-stream") {
                    guessMimeFromFilename(safeName) ?: effectiveMime
                } else effectiveMime

                val tempFile = File.createTempFile("cpdl_", ".tmp", appContext.cacheDir)
                val outStream = FileOutputStream(tempFile)
                val notifId = nextNotificationId.getAndIncrement()
                chunkedSessions[sessionId] = ChunkedDownloadSession(
                    sessionId = sessionId,
                    tempFile = tempFile,
                    outputStream = outStream,
                    fileName = safeName,
                    mimeType = finalMime,
                    expectedBytes = totalBytes,
                    notifId = notifId
                )
                onStatusMessage("Downloading $safeName...")
                postProgressNotification(appContext, notifId, safeName, 0, indeterminate = totalBytes <= 0L)
                true
            } catch (e: Exception) {
                onStatusMessage("Download error: ${e.localizedMessage ?: "Init failed"}")
                false
            }
        }

        @JavascriptInterface
        fun appendDownloadChunk(sessionId: String?, base64Chunk: String?): Boolean {
            if (sessionId.isNullOrBlank() || base64Chunk == null) return false
            val session = chunkedSessions[sessionId] ?: return false
            if (session.failed) return false
            return try {
                if (base64Chunk.isNotEmpty()) {
                    val decoded = Base64.decode(base64Chunk, Base64.DEFAULT)
                    if (session.receivedBytes + decoded.size > MAX_CHUNKED_BYTES) {
                        session.failed = true
                        abortChunkedDownload(sessionId, "File exceeds max size")
                        return false
                    }
                    session.outputStream.write(decoded)
                    session.receivedBytes += decoded.size
                    if (session.expectedBytes > 0L) {
                        val pct = ((session.receivedBytes * 100L) / session.expectedBytes).toInt().coerceIn(0, 100)
                        postProgressNotification(appContext, session.notifId, session.fileName, pct, indeterminate = false)
                    }
                }
                true
            } catch (e: Exception) {
                session.failed = true
                abortChunkedDownload(sessionId, e.localizedMessage ?: "Chunk write failed")
                false
            }
        }

        @JavascriptInterface
        fun finishChunkedDownload(sessionId: String?) {
            if (sessionId.isNullOrBlank()) return
            val session = chunkedSessions.remove(sessionId) ?: return
            downloadScope.launch {
                try {
                    session.outputStream.flush()
                    session.outputStream.close()
                    val (written, savedUri) = FileInputStream(session.tempFile).use { fis ->
                        writeStreamToDownloads(
                            context = appContext,
                            inputStream = fis,
                            fileName = session.fileName,
                            mimeType = session.mimeType,
                            totalBytes = session.tempFile.length(),
                            onProgressPercent = {}
                        )
                    }
                    postCompletedNotification(appContext, session.notifId, session.fileName, written, session.mimeType, savedUri)
                    onStatusMessage("Downloaded ${session.fileName}")
                } catch (e: Exception) {
                    postFailedNotification(appContext, session.notifId, session.fileName)
                    onStatusMessage("Download error: ${e.localizedMessage ?: "Save failed"}")
                } finally {
                    session.tempFile.delete()
                }
            }
        }

        @JavascriptInterface
        fun abortChunkedDownload(sessionId: String?, reason: String?) {
            if (sessionId.isNullOrBlank()) return
            val session = chunkedSessions.remove(sessionId) ?: return
            try { session.outputStream.close() } catch (_: Exception) {}
            session.tempFile.delete()
            postFailedNotification(appContext, session.notifId, session.fileName)
            onStatusMessage("Download error: ${reason?.take(100)?.ifBlank { null } ?: "Export interrupted"}")
        }

        @JavascriptInterface
        fun fallbackToSystemDownloader(url: String?, suggestedFilename: String?, errorReason: String?) {
            if (!url.isNullOrBlank() && (url.startsWith("http://", true) || url.startsWith("https://", true))) {
                val safeName = suggestedFilename?.takeIf { it.isNotBlank() } ?: "cpanel_download"
                val enqueued = enqueueWithSystemDownloadManager(
                    context = appContext,
                    url = url,
                    userAgent = userAgentProvider(),
                    referer = pageUrlProvider(),
                    contentDisposition = null,
                    mimeType = guessMimeFromFilename(safeName),
                    fileName = safeName,
                    onStatusMessage = onStatusMessage
                )
                if (enqueued) return
            }
            val cleanErr = when {
                errorReason.isNullOrBlank() -> "Download could not complete."
                errorReason.contains("Failed to fetch", ignoreCase = true) ->
                    "Site blocked direct export; try opening link in a tab."
                else -> errorReason.take(120)
            }
            onStatusMessage("Download error: $cleanErr")
        }

        @JavascriptInterface
        fun reportDownloadError(error: String?) {
            onStatusMessage("Download error: ${error?.take(120)?.ifBlank { null } ?: "Export failed"}")
        }
    }
}
