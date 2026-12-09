package com.example.util

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.util.Locale

object AdBlocker {

    private val authAndCoreAllowHosts = setOf(
        "accounts.google.com",
        "apis.google.com",
        "oauth2.googleapis.com",
        "www.googleapis.com",
        "gstatic.com",
        "googleusercontent.com",
        "appleid.apple.com",
        "github.com",
        "login.microsoftonline.com",
        "auth0.com",
        "clerk.com",
        "clerk.accounts.dev",
        "supabase.co",
        "firebaseapp.com",
        "recaptcha.net",
        "hcaptcha.com",
        "challenges.cloudflare.com",
        "infinall.ai"
    )

    private val adDomainSuffixes = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "tpc.googlesyndication.com",
        "amazon-adsystem.com",
        "adsystem.com",
        "adnxs.com",
        "criteo.com",
        "criteo.net",
        "taboola.com",
        "outbrain.com",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "media.net",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "propellerclick.com",
        "adsterra.com",
        "highperformanceformat.com",
        "monetag.com",
        "mgid.com",
        "revcontent.com",
        "smartadserver.com",
        "bidswitch.net",
        "casalemedia.com",
        "sharethrough.com",
        "teads.tv",
        "exoclick.com",
        "trafficjunky.net",
        "juicyads.com",
        "moatads.com",
        "serving-sys.com",
        "advertising.com",
        "adsrvr.org",
        "2mdn.net",
        "scorecardresearch.com",
        "quantserve.com",
        "buysellads.com",
        "carbonads.com",
        "flashtalking.com",
        "yieldmo.com",
        "triplelift.com",
        "33across.com",
        "lijit.com",
        "sovrn.com",
        "indexww.com",
        "demdex.net",
        "krxd.net",
        "bluekai.com",
        "mathtag.com",
        "adform.net",
        "adroll.com",
        "aniview.com",
        "onclickads.net",
        "realsrv.com",
        "hilltopads.net",
        "a-ads.com",
        "adcolony.com",
        "applovin.com",
        "unityads.unity3d.com",
        "vungle.com",
        "ironsrc.com",
        "mintegral.com",
        "chartboost.com"
    )

    private val adPathHints = listOf(
        "/pagead/",
        "adsbygoogle.js",
        "/show_ads.js",
        "/popunder",
        "/ads/adunit",
        "/adserver/",
        "/prebid"
    )

    fun isAdUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        return try {
            isAdUri(Uri.parse(rawUrl))
        } catch (_: Exception) {
            false
        }
    }

    fun isAdUri(uri: Uri?): Boolean {
        if (uri == null) return false
        val scheme = uri.scheme?.lowercase(Locale.ENGLISH) ?: return false
        if (scheme != "http" && scheme != "https") return false
        val host = uri.host?.lowercase(Locale.ENGLISH)?.trimEnd('.') ?: return false

        if (matchesDomainSuffix(host, authAndCoreAllowHosts)) {
            return false
        }

        if (matchesDomainSuffix(host, adDomainSuffixes)) {
            return true
        }

        if (host.startsWith("ads.") || host.startsWith("ad.") || host.startsWith("adserver.") || host.startsWith("pop.")) {
            return true
        }

        val fullLower = (uri.encodedPath ?: "").lowercase(Locale.ENGLISH)
        return adPathHints.any { fullLower.contains(it) }
    }

    fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    private fun matchesDomainSuffix(host: String, domainSet: Set<String>): Boolean {
        var current = host
        while (current.isNotEmpty()) {
            if (current in domainSet) return true
            val dotIdx = current.indexOf('.')
            if (dotIdx == -1 || dotIdx + 1 >= current.length) break
            current = current.substring(dotIdx + 1)
        }
        return false
    }
}
