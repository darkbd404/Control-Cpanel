package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.UUID

sealed interface UrlValidationResult {
    data class Valid(val normalizedUrl: String) : UrlValidationResult
    data class Invalid(val reason: String) : UrlValidationResult
}

object UrlValidator {
    private val blockedSchemes = setOf(
        "javascript", "data", "file", "content", "intent", "vbscript", "blob", "about", "tel", "mailto"
    )

    private val ipv4WithOptionalPortRegex = Regex("^\\d{1,3}(\\.\\d{1,3}){3}(:\\d{1,5})?([/?#].*)?$")

    fun validateAndNormalize(raw: String, allowEmpty: Boolean = false): UrlValidationResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return if (allowEmpty) UrlValidationResult.Valid("") else UrlValidationResult.Invalid("Website URL is required")
        }
        if (trimmed.length > 2048) {
            return UrlValidationResult.Invalid("URL must be 2048 characters or fewer")
        }
        if (trimmed.any { it.isWhitespace() }) {
            return UrlValidationResult.Invalid("URL cannot contain spaces")
        }

        val lower = trimmed.lowercase()
        val colonIdx = lower.indexOf(':')
        if (colonIdx > 0 && !lower.startsWith("http://") && !lower.startsWith("https://")) {
            val maybeScheme = lower.substring(0, colonIdx)
            if (maybeScheme in blockedSchemes) {
                return UrlValidationResult.Invalid("Only http:// and https:// links are allowed")
            }
            if (maybeScheme.all { it.isLetter() || it == '+' || it == '-' || it == '.' }) {
                val afterColon = lower.substring(colonIdx + 1)
                val looksLikePort = afterColon.takeWhile { it != '/' && it != '?' && it != '#' }
                    .let { it.isNotEmpty() && it.all(Char::isDigit) }
                if (!looksLikePort) {
                    return UrlValidationResult.Invalid("Only http:// and https:// URLs or IP addresses are allowed")
                }
            }
        }

        val candidate = when {
            lower.startsWith("http://") || lower.startsWith("https://") -> trimmed
            ipv4WithOptionalPortRegex.matches(trimmed) ||
                lower.startsWith("[") ||
                lower == "localhost" ||
                lower.startsWith("localhost:") ||
                lower.startsWith("localhost/") -> "http://$trimmed"
            else -> "https://$trimmed"
        }

        return try {
            val parsed = URI(candidate)
            val scheme = parsed.scheme?.lowercase()
            val host = parsed.host
            if (scheme != "http" && scheme != "https") {
                UrlValidationResult.Invalid("Only http:// and https:// URLs are supported")
            } else if (host.isNullOrBlank()) {
                UrlValidationResult.Invalid("Enter a valid website URL or IP address")
            } else {
                UrlValidationResult.Valid(candidate)
            }
        } catch (_: Exception) {
            UrlValidationResult.Invalid("Invalid URL or IP format")
        }
    }

    fun isSafeWebNavigation(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.trim().lowercase()
        return lower.startsWith("https://") || lower.startsWith("http://")
    }

    fun isSecureHttps(url: String?): Boolean {
        return url?.trim()?.lowercase()?.startsWith("https://") == true
    }

    fun upgradeToHttps(url: String): String {
        val trimmed = url.trim()
        return if (trimmed.startsWith("http://", ignoreCase = true)) {
            "https://" + trimmed.substring(7)
        } else {
            trimmed
        }
    }

    fun displayHost(url: String): String {
        return try {
            val uri = URI(url.trim())
            val host = uri.host?.removePrefix("www.") ?: url
            val port = if (uri.port != -1 && uri.port != 80 && uri.port != 443) ":${uri.port}" else ""
            "$host$port"
        } catch (_: Exception) {
            url.removePrefix("https://").removePrefix("http://").trimEnd('/')
        }
    }

    fun toSlug(name: String): String {
        val normalized = name.trim().lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        return if (normalized.isEmpty()) "category" else normalized.take(50)
    }

    @Suppress("UNUSED_PARAMETER")
    fun isLikelyEmbeddedAuthBlocked(url: String): Boolean = false
}

object LocalIconStorage {
    private const val DIR_NAME = "app_icons"

    suspend fun savePickedIcon(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
            val input = context.contentResolver.openInputStream(uri) ?: return@withContext null
            val rawBitmap = input.use { BitmapFactory.decodeStream(it) } ?: return@withContext null
            val scaled = scaleCenterCrop(rawBitmap, 256)
            if (scaled !== rawBitmap) rawBitmap.recycle()

            val fileName = "icon_${UUID.randomUUID().toString().replace("-", "").take(12)}.png"
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            scaled.recycle()
            fileName
        } catch (_: Exception) {
            null
        }
    }

    fun resolveIconFile(context: Context, fileName: String?): File? {
        if (fileName.isNullOrBlank()) return null
        val safeName = File(fileName).name
        val file = File(File(context.filesDir, DIR_NAME), safeName)
        return if (file.exists() && file.isFile) file else null
    }

    private fun scaleCenterCrop(source: Bitmap, targetSize: Int): Bitmap {
        val minEdge = minOf(source.width, source.height)
        val xOffset = (source.width - minEdge) / 2
        val yOffset = (source.height - minEdge) / 2
        val square = Bitmap.createBitmap(source, xOffset, yOffset, minEdge, minEdge)
        val scaled = Bitmap.createScaledBitmap(square, targetSize, targetSize, true)
        if (square !== source && square !== scaled) square.recycle()
        return scaled
    }
}

fun observeNetworkOnline(context: Context): Flow<Boolean> = callbackFlow {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    fun checkNow(): Boolean {
        val active = cm?.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    trySend(checkNow())

    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            trySend(checkNow())
        }

        override fun onLost(network: Network) {
            trySend(checkNow())
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            trySend(networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
        }
    }

    try {
        cm?.registerDefaultNetworkCallback(callback)
    } catch (_: Exception) {
        trySend(true)
    }

    awaitClose {
        try {
            cm?.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
        }
    }
}.distinctUntilChanged()
