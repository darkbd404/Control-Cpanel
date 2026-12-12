package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.RenderProcessGoneDetail
import android.webkit.ServiceWorkerController
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.model.ManagedApp
import com.example.data.model.SavedBrowserTab
import com.example.data.model.UserSettings
import com.example.ui.components.CpanelCard
import com.example.ui.components.GlassOutlineButton
import com.example.ui.components.GradientActionButton
import com.example.ui.theme.LocalCpanelColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusOffline
import com.example.util.AdBlocker
import com.example.util.UrlValidationResult
import com.example.util.UrlValidator
import com.example.util.WebDownloadHelper
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

private fun resolveMobileChromeUserAgent(context: Context): String {
    return try {
        val raw = WebSettings.getDefaultUserAgent(context)
        raw.replace("; wv", "")
            .replace(Regex("Version/\\d+(?:\\.\\d+)*\\s*"), "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    } catch (_: Exception) {
        "Mozilla/5.0 (Linux; Android 14; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}

private fun resolveDesktopChromeUserAgent(mobileUa: String): String {
    val chromeVer = Regex("Chrome/([0-9.]+)").find(mobileUa)?.groupValues?.getOrNull(1) ?: "131.0.0.0"
    return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeVer Safari/537.36"
}

private fun openInChromeCustomTab(
    context: Context,
    rawUrl: String,
    toolbarColorArgb: Int,
    onNotify: (String) -> Unit
) {
    val target = rawUrl.trim()
    if (!UrlValidator.isSafeWebNavigation(target)) {
        onNotify("Open a valid http:// or https:// website first.")
        return
    }
    val uri = try {
        Uri.parse(target)
    } catch (_: Exception) {
        onNotify("Invalid website URL.")
        return
    }
    try {
        val colorScheme = CustomTabColorSchemeParams.Builder()
            .setToolbarColor(toolbarColorArgb)
            .build()
        val customTabsIntent = CustomTabsIntent.Builder()
            .setDefaultColorSchemeParams(colorScheme)
            .setShowTitle(true)
            .setUrlBarHidingEnabled(false)
            .build()
        customTabsIntent.launchUrl(context, uri)
    } catch (_: Exception) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        } catch (_: Exception) {
            onNotify("Install or enable Chrome to complete Passkey verification.")
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewBrowserScreen(
    initialTitle: String,
    initialUrl: String,
    appId: String?,
    settings: UserSettings,
    savedApps: List<ManagedApp> = emptyList(),
    initialSavedTabs: List<SavedBrowserTab> = emptyList(),
    focusTabId: String? = null,
    openNewTabOnLaunch: Boolean = true,
    onPersistTabs: (List<SavedBrowserTab>) -> Unit = {},
    onClose: () -> Unit,
    onEditApp: ((String) -> Unit)? = null,
    onQuickSaveUrl: ((title: String, url: String) -> Unit)? = null,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = LocalCpanelColors.current
    val focusManager = LocalFocusManager.current
    val addressFocusRequester = remember { FocusRequester() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val mobileUa = remember(context) { resolveMobileChromeUserAgent(context) }
    val desktopUa = remember(mobileUa) { resolveDesktopChromeUserAgent(mobileUa) }

    val homeUrl = remember(settings.defaultHomeUrl) {
        when (val v = UrlValidator.validateAndNormalize(settings.defaultHomeUrl)) {
            is UrlValidationResult.Valid -> v.normalizedUrl
            is UrlValidationResult.Invalid -> UserSettings.DEFAULT_MAIN_DOMAIN
        }
    }

    val tabs = remember { mutableStateListOf<BrowserTabState>() }
    val approvedSslHosts = remember { mutableStateListOf<String>() }
    var activeTabId by remember { mutableStateOf("") }
    var showTabsSheet by remember { mutableStateOf(false) }
    var adBlockActive by remember(settings.adBlockEnabled) { mutableStateOf(settings.adBlockEnabled) }
    var editingAddress by remember { mutableStateOf(false) }
    var addressFieldValue by remember(initialUrl) {
        mutableStateOf(TextFieldValue(initialUrl, TextRange(0, initialUrl.length)))
    }
    var passkeyAssistState by remember { mutableStateOf<Pair<String, String>?>(null) }
    var fullScreen by remember(settings.fullScreenBrowserDefault) { mutableStateOf(settings.fullScreenBrowserDefault) }
    var customVideoView by remember { mutableStateOf<View?>(null) }
    var customVideoCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var fileUploadCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val singleFileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        fileUploadCallback?.onReceiveValue(if (uri == null) null else arrayOf(uri))
        fileUploadCallback = null
    }

    val multiFileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        fileUploadCallback?.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
        fileUploadCallback = null
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Granted or denied gracefully */ }

    fun requestNotificationsIfNeeded() {
        WebDownloadHelper.ensureNotificationChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !WebDownloadHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(Unit) {
        requestNotificationsIfNeeded()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                ServiceWorkerController.getInstance().serviceWorkerWebSettings.apply {
                    allowContentAccess = true
                    allowFileAccess = false
                    cacheMode = WebSettings.LOAD_DEFAULT
                }
            } catch (_: Exception) {
            }
        }
    }

    fun configureCommonWebSettings(wv: WebView, desktop: Boolean) {
        wv.setBackgroundColor(android.graphics.Color.WHITE)
        wv.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        wv.settings.apply {
            javaScriptEnabled = settings.javascriptEnabled
            domStorageEnabled = settings.domStorageEnabled
            databaseEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            loadWithOverviewMode = true
            useWideViewPort = true
            textZoom = 100
            allowFileAccess = false
            allowContentAccess = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(true)
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = if (settings.httpsOnlyEnabled) {
                WebSettings.MIXED_CONTENT_NEVER_ALLOW
            } else {
                WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = settings.safeBrowsingEnabled
            }
            userAgentString = if (desktop) desktopUa else mobileUa
        }
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_AUTHENTICATION)) {
                WebSettingsCompat.setWebAuthenticationSupport(
                    wv.settings,
                    WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_FOR_APP
                )
            }
        } catch (_: Exception) {
        }
        wv.setInitialScale(if (desktop) 50 else 0)
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(wv, true)
        }
    }

    fun injectViewportScript(wv: WebView?, desktop: Boolean) {
        if (wv == null || !settings.javascriptEnabled) return
        val viewportContent = if (desktop) {
            "width=1280, initial-scale=0.35, maximum-scale=5.0, user-scalable=yes"
        } else {
            "width=device-width, initial-scale=1.0, maximum-scale=5.0, user-scalable=yes"
        }
        val js = """
            (function() {
                try {
                    var meta = document.querySelector('meta[name="viewport"]');
                    if (!meta) {
                        meta = document.createElement('meta');
                        meta.name = 'viewport';
                        document.head.appendChild(meta);
                    }
                    meta.setAttribute('content', '$viewportContent');
                } catch (e) {}
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
    }

    fun buildSavedTabSnapshots(): List<SavedBrowserTab> {
        val now = System.currentTimeMillis()
        val persistable = tabs.filter { UrlValidator.isSafeWebNavigation(it.url) }
        return persistable.mapIndexed { idx, tab ->
            SavedBrowserTab(
                id = tab.id,
                title = tab.title.ifBlank { UrlValidator.displayHost(tab.url) }.take(100),
                url = tab.url.take(2048),
                desktopMode = tab.desktopMode,
                sortOrder = idx,
                isActive = tab.id == activeTabId,
                updatedAt = now
            )
        }
    }

    fun persistTabsNow() {
        onPersistTabs(buildSavedTabSnapshots())
    }

    fun activateTab(target: BrowserTabState) {
        activeTabId = target.id
        addressFieldValue = TextFieldValue(target.url, TextRange(0, target.url.length))
        editingAddress = false
        passkeyAssistState = null
        if (!target.hasLoadedUrl && target.url.isNotBlank()) {
            target.hasLoadedUrl = true
            target.isLoading = true
            target.loadProgress = 5
            target.webView.loadUrl(target.url)
        }
        persistTabsNow()
    }

    fun destroySingleTab(tab: BrowserTabState) {
        tab.pendingSslHandler?.cancel()
        tab.pendingSslHandler = null
        tab.webView.stopLoading()
        tab.webView.webChromeClient = null
        (tab.webView.parent as? ViewGroup)?.removeView(tab.webView)
        tab.webView.destroy()
    }

    fun closeTabById(closingId: String) {
        val idx = tabs.indexOfFirst { it.id == closingId }
        if (idx < 0) return
        val removed = tabs[idx]
        if (tabs.size <= 1) {
            persistTabsNow()
            onClose()
            return
        }
        val openerId = removed.openerTabId
        destroySingleTab(removed)
        tabs.removeAt(idx)
        if (activeTabId == closingId) {
            val next = tabs.firstOrNull { it.id == openerId } ?: tabs[(idx - 1).coerceAtLeast(0)]
            activateTab(next)
        } else {
            persistTabsNow()
        }
    }

    fun createTab(
        title: String,
        targetUrl: String,
        makeActive: Boolean = true,
        openerTabId: String? = null,
        windowTransport: WebView.WebViewTransport? = null,
        tabIdOverride: String? = null,
        desktopModeOverride: Boolean? = null,
        deferLoad: Boolean = false
    ): BrowserTabState {
        val tabId = tabIdOverride?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString().take(8)
        val wv = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        val initialDisplayTitle = title.ifBlank {
            if (targetUrl.isNotBlank()) UrlValidator.displayHost(targetUrl) else "Loading..."
        }
        val useDesktop = desktopModeOverride ?: settings.desktopModeEnabled
        val tab = BrowserTabState(
            id = tabId,
            webView = wv,
            initialTitle = initialDisplayTitle,
            initialUrl = targetUrl,
            initialDesktopMode = useDesktop,
            openerTabId = openerTabId
        ).apply {
            hasLoadedUrl = !deferLoad
            isLoading = !deferLoad && targetUrl.isNotBlank()
        }

        configureCommonWebSettings(wv, tab.desktopMode)

        if (settings.javascriptEnabled) {
            try {
                if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                    WebViewCompat.addDocumentStartJavaScript(
                        wv,
                        WebDownloadHelper.buildBlobInterceptorInitScript(),
                        setOf("*")
                    )
                }
            } catch (_: Exception) {
            }
        }

        wv.addJavascriptInterface(
            WebDownloadHelper.CpanelDownloadBridge(
                hostContext = context,
                userAgentProvider = { if (tab.desktopMode) desktopUa else mobileUa },
                pageUrlProvider = { tab.url },
                onStatusMessage = { msg -> mainHandler.post { onNotify(msg) } },
                onWebAuthnFallback = { pageUrl, reason ->
                    mainHandler.post {
                        passkeyAssistState = pageUrl to reason
                    }
                },
                onWebAuthnResponse = { reqId, resultJson ->
                    val jsCall = "window.__cpanelOnWebAuthnResult && window.__cpanelOnWebAuthnResult(${JSONObject.quote(reqId)}, ${JSONObject.quote(resultJson)});"
                    wv.post {
                        wv.evaluateJavascript(jsCall, null)
                    }
                }
            ),
            "CpanelDownloader"
        )

        wv.setDownloadListener { url, ua, contentDisposition, mimeType, _ ->
            requestNotificationsIfNeeded()
            if (WebDownloadHelper.wasRecentlyHandled(url) ||
                (url.startsWith("data:", true) && WebDownloadHelper.wasRecentlyHandled(url.take(96)))
            ) {
                if (tab.openerTabId != null && tab.url.isBlank() && !wv.canGoBack() && tabs.size > 1) {
                    mainHandler.post { closeTabById(tab.id) }
                }
                return@setDownloadListener
            }

            val guessed = URLUtil.guessFileName(url, contentDisposition, mimeType)
            when {
                url.startsWith("http://", true) || url.startsWith("https://", true) -> {
                    WebDownloadHelper.startHttpDownload(
                        context = context,
                        url = url,
                        userAgent = ua ?: (if (tab.desktopMode) desktopUa else mobileUa),
                        contentDisposition = contentDisposition,
                        mimeType = mimeType,
                        pageReferer = tab.url,
                        userApprovedSslHosts = approvedSslHosts.toSet(),
                        onFallbackWebFetch = { fallbackUrl, fallbackName ->
                            mainHandler.post {
                                if (settings.javascriptEnabled) {
                                    wv.evaluateJavascript(
                                        WebDownloadHelper.buildBlobFetchScript(fallbackUrl, fallbackName),
                                        null
                                    )
                                } else {
                                    WebDownloadHelper.enqueueWithSystemDownloadManager(
                                        context = context,
                                        url = fallbackUrl,
                                        userAgent = ua ?: (if (tab.desktopMode) desktopUa else mobileUa),
                                        referer = tab.url,
                                        contentDisposition = contentDisposition,
                                        mimeType = mimeType,
                                        fileName = fallbackName,
                                        onStatusMessage = { msg -> mainHandler.post { onNotify(msg) } }
                                    )
                                }
                            }
                        },
                        onStatusMessage = { msg -> mainHandler.post { onNotify(msg) } }
                    )
                }
                url.startsWith("blob:", true) -> {
                    if (settings.javascriptEnabled) {
                        wv.evaluateJavascript(WebDownloadHelper.buildBlobFetchScript(url, guessed), null)
                    } else {
                        onNotify("Enable JavaScript in Settings to export blob downloads.")
                    }
                }
                url.startsWith("data:", true) -> {
                    WebDownloadHelper.saveDataUrlAsync(
                        context = context,
                        dataUrl = url,
                        suggestedFilename = guessed,
                        mimeType = mimeType,
                        sourceUrl = url.take(96),
                        onStatusMessage = { msg -> mainHandler.post { onNotify(msg) } }
                    )
                }
                else -> onNotify("Unsupported download URL.")
            }
            if (tab.openerTabId != null && tab.url.isBlank() && !wv.canGoBack() && tabs.size > 1) {
                mainHandler.post { closeTabById(tab.id) }
            }
        }

        wv.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                if (adBlockActive && request != null && !request.isForMainFrame) {
                    if (AdBlocker.isAdUri(request.url)) {
                        mainHandler.post { tab.blockedAdsCount += 1 }
                        return AdBlocker.emptyResponse()
                    }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false
                val urlStr = uri.toString()

                if (urlStr.equals("about:blank", true) ||
                    urlStr.startsWith("data:", true) ||
                    urlStr.startsWith("blob:", true)
                ) {
                    return false
                }

                if (UrlValidator.isSafeWebNavigation(urlStr)) {
                    if (adBlockActive && openerTabId != null && AdBlocker.isAdUrl(urlStr)) {
                        mainHandler.post {
                            closeTabById(tab.id)
                        }
                        return true
                    }
                    val finalTarget = if (settings.httpsOnlyEnabled && urlStr.startsWith("http://", ignoreCase = true)) {
                        UrlValidator.upgradeToHttps(urlStr)
                    } else {
                        urlStr
                    }
                    if (finalTarget != urlStr) {
                        view?.loadUrl(finalTarget)
                        return true
                    }
                    return false
                }

                if (urlStr.startsWith("intent://", ignoreCase = true)) {
                    val fallback = Regex("S\\.browser_fallback_url=([^;]+)")
                        .find(urlStr)?.groupValues?.getOrNull(1)?.let(Uri::decode)
                    if (UrlValidator.isSafeWebNavigation(fallback)) {
                        view?.loadUrl(fallback!!)
                        return true
                    }
                }

                return try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                    true
                } catch (_: Exception) {
                    true
                }
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                tab.hasLoadedUrl = true
                tab.isLoading = true
                tab.errorState = null
                if (tab.id == activeTabId) {
                    passkeyAssistState = null
                }
                if (!url.isNullOrBlank() && UrlValidator.isSafeWebNavigation(url)) {
                    tab.url = url
                    if (tab.id == activeTabId && !editingAddress) {
                        addressFieldValue = TextFieldValue(url, TextRange(0, url.length))
                    }
                    persistTabsNow()
                }
                tab.canGoBack = view?.canGoBack() == true
                tab.canGoForward = view?.canGoForward() == true
                if (settings.javascriptEnabled) {
                    view?.evaluateJavascript(WebDownloadHelper.buildBlobInterceptorInitScript(), null)
                }
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                super.onPageCommitVisible(view, url)
                if (settings.javascriptEnabled) {
                    view?.evaluateJavascript(WebDownloadHelper.buildBlobInterceptorInitScript(), null)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                tab.hasLoadedUrl = true
                tab.isLoading = false
                tab.loadProgress = 100
                CookieManager.getInstance().flush()
                if (!url.isNullOrBlank() && UrlValidator.isSafeWebNavigation(url)) {
                    tab.url = url
                    if (tab.id == activeTabId && !editingAddress) {
                        addressFieldValue = TextFieldValue(url, TextRange(0, url.length))
                    }
                }
                val resolvedTitle = view?.title?.trim()
                if (!resolvedTitle.isNullOrBlank() && resolvedTitle != "about:blank") {
                    tab.title = resolvedTitle
                }
                tab.canGoBack = view?.canGoBack() == true
                tab.canGoForward = view?.canGoForward() == true
                injectViewportScript(view, tab.desktopMode)
                if (settings.javascriptEnabled) {
                    view?.evaluateJavascript(WebDownloadHelper.buildBlobInterceptorInitScript(), null)
                }
                persistTabsNow()
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame != true) return
                val code = error?.errorCode ?: 0
                // Ignore cancelled navigations/redirects or when content already rendered
                if (code == ERROR_UNSAFE_RESOURCE || code == -999 || code == -3 || code == -1) return
                val hasRenderedContent = (view?.contentHeight ?: 0) > 0 && tab.loadProgress > 25
                if (hasRenderedContent) return

                val isFatalNetworkError = code == ERROR_HOST_LOOKUP ||
                    code == ERROR_CONNECT ||
                    code == ERROR_TIMEOUT ||
                    code == ERROR_IO
                if (!isFatalNetworkError) return

                tab.isLoading = false
                val desc = error?.description?.toString()?.takeIf { it.isNotBlank() }
                    ?: "Could not reach the server."
                tab.errorState = BrowserErrorState.LoadError(
                    title = "Connection Issue",
                    message = desc,
                    failingUrl = request.url?.toString() ?: tab.url
                )
            }

            override fun onReceivedHttpError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?
            ) {
                // Intentionally never block HTTP status responses so cPanel, WHM, File Manager, and SPAs render cleanly.
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?
            ) {
                val failingUrl = error?.url ?: tab.url
                val displayHost = UrlValidator.displayHost(failingUrl).lowercase(Locale.ENGLISH)
                val rawHost = try { Uri.parse(failingUrl).host?.lowercase(Locale.ENGLISH) } catch (_: Exception) { null }
                if (displayHost in approvedSslHosts || (rawHost != null && rawHost in approvedSslHosts)) {
                    handler?.proceed()
                    return
                }
                tab.isLoading = false
                tab.pendingSslHandler?.cancel()
                tab.pendingSslHandler = handler
                tab.errorState = BrowserErrorState.SslWarning(
                    host = displayHost,
                    message = "The SSL certificate for $displayHost is self-signed or untrusted. Proceed only if you trust this server or IP.",
                    failingUrl = failingUrl
                )
            }

            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                tab.webView.reload()
                return true
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                tab.loadProgress = newProgress
                tab.isLoading = newProgress in 1..99
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                val clean = title?.trim()
                if (!clean.isNullOrBlank() && clean != "about:blank") {
                    tab.title = clean
                }
            }

            // Open target="_blank" and window.open() as REAL FULL BROWSER TABS (no cramped black popup box!)
            // Preserves window.opener & window.opener.postMessage for OAuth, AND renders cPanel File Manager full-screen!
            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                createTab(
                    title = "New Tab",
                    targetUrl = "",
                    makeActive = true,
                    openerTabId = tab.id,
                    windowTransport = transport
                )
                resultMsg.sendToTarget()
                return true
            }

            override fun onCloseWindow(window: WebView?) {
                val closing = tabs.firstOrNull { it.webView === window } ?: return
                closeTabById(closing.id)
                CookieManager.getInstance().flush()
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                callback?.invoke(origin, false, false)
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                customVideoView = view
                customVideoCallback = callback
            }

            override fun onHideCustomView() {
                customVideoView = null
                customVideoCallback?.onCustomViewHidden()
                customVideoCallback = null
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                fileUploadCallback?.onReceiveValue(null)
                fileUploadCallback = filePathCallback
                val mimeTypes = resolveAcceptMimeTypes(fileChooserParams?.acceptTypes)
                val isMultiple = fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                return try {
                    if (isMultiple) {
                        multiFileChooserLauncher.launch(mimeTypes)
                    } else {
                        singleFileChooserLauncher.launch(mimeTypes)
                    }
                    true
                } catch (_: Exception) {
                    fileUploadCallback = null
                    false
                }
            }
        }

        if (windowTransport != null) {
            windowTransport.webView = wv
        } else if (!deferLoad && targetUrl.isNotBlank()) {
            wv.loadUrl(targetUrl)
        }

        tabs.add(tab)
        if (makeActive) {
            activeTabId = tab.id
            addressFieldValue = TextFieldValue(tab.url, TextRange(0, tab.url.length))
        }
        return tab
    }

    remember(Unit) {
        if (tabs.isEmpty()) {
            val validSaved = initialSavedTabs.filter { UrlValidator.isSafeWebNavigation(it.url) }
            validSaved.forEach { saved ->
                createTab(
                    title = saved.title,
                    targetUrl = saved.url,
                    makeActive = false,
                    tabIdOverride = saved.id,
                    desktopModeOverride = saved.desktopMode,
                    deferLoad = true
                )
            }

            val targetFocusTab = if (!openNewTabOnLaunch) {
                tabs.firstOrNull { it.id == focusTabId }
                    ?: tabs.firstOrNull { validSaved.any { s -> s.isActive && s.id == it.id } }
                    ?: tabs.firstOrNull()
            } else {
                null
            }

            if (targetFocusTab != null) {
                activeTabId = targetFocusTab.id
                addressFieldValue = TextFieldValue(targetFocusTab.url, TextRange(0, targetFocusTab.url.length))
                targetFocusTab.hasLoadedUrl = true
                targetFocusTab.isLoading = true
                targetFocusTab.loadProgress = 5
                targetFocusTab.webView.loadUrl(targetFocusTab.url)
            } else if (initialUrl.isNotBlank()) {
                val normalizedTarget = initialUrl.trim().trimEnd('/').lowercase(Locale.ENGLISH)
                val matchingSaved = tabs.firstOrNull {
                    it.url.trim().trimEnd('/').lowercase(Locale.ENGLISH) == normalizedTarget
                }
                if (matchingSaved != null) {
                    activeTabId = matchingSaved.id
                    addressFieldValue = TextFieldValue(matchingSaved.url, TextRange(0, matchingSaved.url.length))
                    matchingSaved.hasLoadedUrl = true
                    matchingSaved.isLoading = true
                    matchingSaved.loadProgress = 5
                    matchingSaved.webView.loadUrl(matchingSaved.url)
                } else {
                    createTab(initialTitle, initialUrl, makeActive = true)
                }
            } else if (tabs.isNotEmpty()) {
                val first = tabs.first()
                activeTabId = first.id
                addressFieldValue = TextFieldValue(first.url, TextRange(0, first.url.length))
                first.hasLoadedUrl = true
                first.isLoading = true
                first.loadProgress = 5
                first.webView.loadUrl(first.url)
            } else {
                createTab("My Domain", homeUrl, makeActive = true)
            }
        }
        true
    }

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    LaunchedEffect(editingAddress) {
        if (editingAddress) {
            addressFieldValue = TextFieldValue(activeTab.url, TextRange(0, activeTab.url.length))
            addressFocusRequester.requestFocus()
        }
    }

    val isSecure = remember(activeTab.url) { UrlValidator.isSecureHttps(activeTab.url) }
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)
    val imeVisible = imeBottomPx > navBottomPx + 24

    LaunchedEffect(imeVisible, activeTab.id) {
        if (imeVisible && !editingAddress && settings.javascriptEnabled) {
            kotlinx.coroutines.delay(140L)
            activeTab.webView.evaluateJavascript(
                """
                (function() {
                    try {
                        var el = document.activeElement;
                        if (el && (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA' || el.isContentEditable)) {
                            el.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'nearest' });
                        }
                    } catch (e) {}
                })();
                """.trimIndent(),
                null
            )
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = if (activeTab.isLoading) (activeTab.loadProgress / 100f).coerceIn(0.04f, 0.99f) else 1f,
        animationSpec = tween(180),
        label = "browser_progress"
    )

    fun navigateActiveTab(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        val resolvedTarget = when (val validation = UrlValidator.validateAndNormalize(trimmed)) {
            is UrlValidationResult.Valid -> {
                if (settings.httpsOnlyEnabled) UrlValidator.upgradeToHttps(validation.normalizedUrl)
                else validation.normalizedUrl
            }
            is UrlValidationResult.Invalid -> {
                val looksLikeSearch = trimmed.contains(' ') || (!trimmed.contains('.') && !trimmed.contains(':') && !trimmed.equals("localhost", true))
                if (looksLikeSearch) {
                    "https://www.google.com/search?q=${Uri.encode(trimmed)}"
                } else {
                    onNotify(validation.reason)
                    return
                }
            }
        }

        activeTab.pendingSslHandler?.cancel()
        activeTab.pendingSslHandler = null
        activeTab.errorState = null
        activeTab.hasLoadedUrl = true
        activeTab.url = resolvedTarget
        activeTab.isLoading = true
        activeTab.loadProgress = 5
        passkeyAssistState = null
        addressFieldValue = TextFieldValue(resolvedTarget, TextRange(0, resolvedTarget.length))
        editingAddress = false
        focusManager.clearFocus()
        activeTab.webView.loadUrl(resolvedTarget)
        persistTabsNow()
    }

    fun applyDesktopMode(enabled: Boolean) {
        activeTab.desktopMode = enabled
        configureCommonWebSettings(activeTab.webView, enabled)
        activeTab.errorState = null
        val target = activeTab.url
        val adjusted = if (enabled && target.contains("://m.", ignoreCase = true)) {
            target.replaceFirst("://m.", "://www.", ignoreCase = true)
        } else target
        if (adjusted != target && adjusted.isNotBlank()) {
            activeTab.webView.loadUrl(adjusted)
        } else {
            activeTab.webView.reload()
        }
        persistTabsNow()
        onNotify(if (enabled) "Desktop Mode ON (1280px view)" else "Mobile Mode ON")
    }

    fun shareCurrentLink(urlToShare: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
            putExtra(Intent.EXTRA_TEXT, urlToShare)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share link via"))
    }

    BackHandler {
        when {
            showTabsSheet -> showTabsSheet = false
            customVideoView != null -> {
                customVideoCallback?.onCustomViewHidden()
                customVideoView = null
                customVideoCallback = null
            }
            editingAddress -> {
                editingAddress = false
                addressFieldValue = TextFieldValue(activeTab.url, TextRange(0, activeTab.url.length))
                focusManager.clearFocus()
            }
            activeTab.webView.canGoBack() -> {
                activeTab.errorState = null
                activeTab.webView.goBack()
            }
            tabs.size > 1 -> closeTabById(activeTab.id)
            fullScreen -> fullScreen = false
            else -> {
                persistTabsNow()
                onClose()
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                persistTabsNow()
                CookieManager.getInstance().flush()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        onDispose {
            persistTabsNow()
            fileUploadCallback?.onReceiveValue(null)
            fileUploadCallback = null
            tabs.forEach { destroySingleTab(it) }
            tabs.clear()
            CookieManager.getInstance().flush()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundDeep)
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .testTag("webview_browser_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Browser Header
            AnimatedVisibility(
                visible = !fullScreen,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.navBarBg)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                persistTabsNow()
                                onClose()
                            },
                            modifier = Modifier.size(40.dp).testTag("webview_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = colors.textPrimary
                            )
                        }

                        // Address / Search pill — tapping reveals & selects full URL + Copy/Share/Edit bar
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(13.dp))
                                .background(colors.inputBg)
                                .border(
                                    width = 1.dp,
                                    color = if (editingAddress) colors.accentMid else colors.cardBorder,
                                    shape = RoundedCornerShape(13.dp)
                                )
                                .clickable {
                                    if (!editingAddress) {
                                        addressFieldValue = TextFieldValue(activeTab.url, TextRange(0, activeTab.url.length))
                                        editingAddress = true
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .testTag("webview_address_bar"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isSecure) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                contentDescription = stringResource(if (isSecure) R.string.webview_secure else R.string.webview_insecure),
                                tint = if (isSecure) colors.onlineGreen else StatusOffline,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            if (editingAddress) {
                                BasicTextField(
                                    value = addressFieldValue,
                                    onValueChange = { addressFieldValue = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = MonoFontFamily,
                                        fontSize = 12.5.sp,
                                        color = colors.textPrimary
                                    ),
                                    cursorBrush = SolidColor(colors.accentMid),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Go
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onGo = { navigateActiveTab(addressFieldValue.text) }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusRequester(addressFocusRequester)
                                        .testTag("webview_url_input")
                                )
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Cancel URL edit",
                                    tint = colors.textMuted,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable {
                                            editingAddress = false
                                            addressFieldValue = TextFieldValue(activeTab.url, TextRange(0, activeTab.url.length))
                                            focusManager.clearFocus()
                                        }
                                )
                            } else {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = activeTab.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.5.sp),
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (activeTab.isLoading && activeTab.loadProgress in 1..99) {
                                            Text(
                                                text = "${activeTab.loadProgress}%",
                                                fontFamily = MonoFontFamily,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.accentStart,
                                                modifier = Modifier.testTag("webview_progress_percent")
                                            )
                                        }
                                    }
                                    Text(
                                        text = activeTab.url.ifBlank { "Loading..." },
                                        fontFamily = MonoFontFamily,
                                        fontSize = 10.sp,
                                        color = colors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Passkey / Fingerprint Chrome Custom Tab button
                        IconButton(
                            onClick = {
                                openInChromeCustomTab(
                                    context = context,
                                    rawUrl = activeTab.url.ifBlank { homeUrl },
                                    toolbarColorArgb = colors.navBarBg.toArgb(),
                                    onNotify = onNotify
                                )
                            },
                            modifier = Modifier.size(36.dp).testTag("webview_passkey_chrome_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = "Open with Chrome Passkey & Fingerprint",
                                tint = if (passkeyAssistState != null) colors.accentStart else Color(0xFF38BDF8),
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Ad Blocker Shield button + blocked count badge
                        IconButton(
                            onClick = {
                                adBlockActive = !adBlockActive
                                onNotify(if (adBlockActive) "Ad Blocker ON" else "Ad Blocker OFF")
                                activeTab.webView.reload()
                            },
                            modifier = Modifier.size(36.dp).testTag("webview_adblock_toggle")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = "Toggle Ad Blocker",
                                    tint = if (adBlockActive) colors.onlineGreen else colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (adBlockActive && activeTab.blockedAdsCount > 0) {
                                    Text(
                                        text = activeTab.blockedAdsCount.coerceAtMost(99).toString(),
                                        fontFamily = MonoFontFamily,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Desktop / Mobile Mode toggle
                        IconButton(
                            onClick = { applyDesktopMode(!activeTab.desktopMode) },
                            modifier = Modifier.size(36.dp).testTag("webview_desktop_toggle")
                        ) {
                            Icon(
                                imageVector = if (activeTab.desktopMode) Icons.Filled.Computer else Icons.Filled.Smartphone,
                                contentDescription = "Toggle desktop view",
                                tint = if (activeTab.desktopMode) colors.accentStart else colors.textSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    // Link Action Strip shown immediately when Search / Address bar is clicked
                    AnimatedVisibility(
                        visible = editingAddress,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        BrowserLinkActionStrip(
                            canEditSavedApp = appId != null && onEditApp != null && activeTab.id == tabs.firstOrNull()?.id,
                            onCopy = {
                                val target = addressFieldValue.text.ifBlank { activeTab.url }
                                clipboard.setText(AnnotatedString(target))
                                onNotify("Link copied to clipboard")
                            },
                            onShare = {
                                shareCurrentLink(addressFieldValue.text.ifBlank { activeTab.url })
                            },
                            onEditOrBookmark = {
                                if (appId != null && onEditApp != null && activeTab.id == tabs.firstOrNull()?.id) {
                                    onEditApp(appId)
                                } else {
                                    onQuickSaveUrl?.invoke(activeTab.title, activeTab.url)
                                }
                            },
                            onClear = {
                                addressFieldValue = TextFieldValue("", TextRange.Zero)
                            },
                            onGo = {
                                navigateActiveTab(addressFieldValue.text)
                            }
                        )
                    }

                    // Passkey Assist Banner (auto-shown if site WebAuthn rejects embedded WebView)
                    AnimatedVisibility(
                        visible = passkeyAssistState != null,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        passkeyAssistState?.let { (assistUrl, assistReason) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF0E223D))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Fingerprint,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = assistReason,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
                                    color = Color.White,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    onClick = {
                                        openInChromeCustomTab(
                                            context = context,
                                            rawUrl = assistUrl,
                                            toolbarColorArgb = colors.navBarBg.toArgb(),
                                            onNotify = onNotify
                                        )
                                        passkeyAssistState = null
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.accentMid
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.OpenInNew,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Chrome Passkey",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { passkeyAssistState = null },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Dismiss passkey banner",
                                        tint = Color(0xFF94A3B8),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Loading Progress Bar with % Percentage Indicator
                    if (activeTab.isLoading && activeTab.loadProgress in 0..99) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.navBarBg)
                                .padding(horizontal = 10.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(colors.subtleBorder)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedProgress)
                                        .height(4.dp)
                                        .background(colors.primaryButtonBrush)
                                )
                            }
                            Text(
                                text = "Loading ${activeTab.loadProgress}%",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.accentStart
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(colors.subtleBorder)
                        )
                    }
                }
            }

            // Center WebView Container (hot-swaps live Tab WebViews without losing state)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.White)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { container ->
                        val targetWv = activeTab.webView
                        if (container.childCount != 1 || container.getChildAt(0) !== targetWv) {
                            (targetWv.parent as? ViewGroup)?.removeView(targetWv)
                            container.removeAllViews()
                            container.addView(
                                targetWv,
                                ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    }
                )

                // Error / SSL Prompt Overlay
                activeTab.errorState?.let { err ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.backgroundBrush)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CpanelCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 22.dp,
                            contentPadding = PaddingValues(22.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                val isSsl = err is BrowserErrorState.SslWarning
                                Box(
                                    modifier = Modifier
                                        .size(62.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSsl) StatusOffline.copy(alpha = 0.2f)
                                            else colors.dangerRed.copy(alpha = 0.18f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isSsl) Icons.Filled.Security else Icons.Filled.WifiOff,
                                        contentDescription = null,
                                        tint = if (isSsl) StatusOffline else colors.dangerRed,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = when (err) {
                                        is BrowserErrorState.SslWarning -> "Untrusted SSL Certificate"
                                        is BrowserErrorState.LoadError -> err.title
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = when (err) {
                                        is BrowserErrorState.SslWarning -> err.message
                                        is BrowserErrorState.LoadError -> err.message
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = activeTab.url,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                    color = colors.textMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(20.dp))
                                if (err is BrowserErrorState.SslWarning) {
                                    GradientActionButton(
                                        text = "Proceed to Site Anyway",
                                        icon = Icons.Filled.Security,
                                        onClick = {
                                            val displayHost = UrlValidator.displayHost(err.failingUrl).lowercase(Locale.ENGLISH)
                                            if (displayHost !in approvedSslHosts) approvedSslHosts.add(displayHost)
                                            try {
                                                Uri.parse(err.failingUrl).host?.lowercase(Locale.ENGLISH)?.let { rawH ->
                                                    if (rawH !in approvedSslHosts) approvedSslHosts.add(rawH)
                                                }
                                            } catch (_: Exception) {
                                            }
                                            activeTab.pendingSslHandler?.proceed()
                                            activeTab.pendingSslHandler = null
                                            activeTab.errorState = null
                                            activeTab.isLoading = true
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "webview_ssl_proceed_button"
                                    )
                                    Spacer(Modifier.height(10.dp))
                                } else {
                                    GradientActionButton(
                                        text = stringResource(R.string.action_retry),
                                        icon = Icons.Filled.Refresh,
                                        onClick = {
                                            activeTab.errorState = null
                                            activeTab.webView.reload()
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "webview_retry_button"
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }
                                GlassOutlineButton(
                                    text = if (activeTab.desktopMode) "Switch to Mobile Mode" else stringResource(R.string.webview_toggle_desktop),
                                    icon = Icons.Filled.Computer,
                                    onClick = {
                                        activeTab.pendingSslHandler?.cancel()
                                        activeTab.pendingSslHandler = null
                                        applyDesktopMode(!activeTab.desktopMode)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    GlassOutlineButton(
                                        text = "Copy URL",
                                        icon = Icons.Filled.ContentCopy,
                                        onClick = {
                                            clipboard.setText(AnnotatedString(activeTab.url))
                                            onNotify("URL copied")
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    GlassOutlineButton(
                                        text = "App Home",
                                        icon = Icons.Filled.Home,
                                        onClick = {
                                            persistTabsNow()
                                            onClose()
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Browser Bar with Tabs Count Badge [ N ] (auto-hides while soft keyboard is open)
            AnimatedVisibility(
                visible = !fullScreen && !imeVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.navBarBg)
                        .border(1.dp, colors.subtleBorder)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            activeTab.errorState = null
                            activeTab.webView.goBack()
                        },
                        enabled = activeTab.canGoBack,
                        modifier = Modifier.size(48.dp).testTag("webview_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Page back",
                            tint = if (activeTab.canGoBack) colors.textPrimary else colors.textMuted.copy(alpha = 0.45f)
                        )
                    }

                    IconButton(
                        onClick = {
                            activeTab.errorState = null
                            activeTab.webView.goForward()
                        },
                        enabled = activeTab.canGoForward,
                        modifier = Modifier.size(48.dp).testTag("webview_forward_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Page forward",
                            tint = if (activeTab.canGoForward) colors.textPrimary else colors.textMuted.copy(alpha = 0.45f)
                        )
                    }

                    IconButton(
                        onClick = {
                            if (activeTab.isLoading) {
                                activeTab.webView.stopLoading()
                                activeTab.isLoading = false
                            } else {
                                activeTab.errorState = null
                                activeTab.webView.reload()
                            }
                        },
                        modifier = Modifier.size(48.dp).testTag("webview_reload_button")
                    ) {
                        Icon(
                            imageVector = if (activeTab.isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                            contentDescription = if (activeTab.isLoading) "Stop loading" else "Reload page",
                            tint = colors.textPrimary
                        )
                    }

                    // Multi-Tab Badge Button [ N ]
                    IconButton(
                        onClick = { showTabsSheet = true },
                        modifier = Modifier.size(48.dp).testTag("webview_tabs_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .border(2.dp, colors.accentStart, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tabs.size.toString(),
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            persistTabsNow()
                            onClose()
                        },
                        modifier = Modifier.size(48.dp).testTag("webview_home_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Home,
                            contentDescription = "Return to App Home",
                            tint = colors.accentStart
                        )
                    }

                    IconButton(
                        onClick = { fullScreen = true },
                        modifier = Modifier.size(48.dp).testTag("webview_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fullscreen,
                            contentDescription = stringResource(R.string.webview_fullscreen_enter),
                            tint = colors.textPrimary
                        )
                    }
                }
            }
        }

        // Tabs Switcher Sheet Overlay
        AnimatedVisibility(
            visible = showTabsSheet,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            BrowserTabsSwitcherSheet(
                tabs = tabs,
                activeTabId = activeTab.id,
                savedApps = savedApps,
                onSelectTab = { selectedId ->
                    val target = tabs.firstOrNull { it.id == selectedId }
                    if (target != null) {
                        activateTab(target)
                    }
                    showTabsSheet = false
                },
                onCloseTab = { closingId ->
                    closeTabById(closingId)
                    if (tabs.size <= 1) {
                        showTabsSheet = false
                    }
                },
                onNewTab = { title, url ->
                    createTab(title, url, makeActive = true)
                    persistTabsNow()
                    editingAddress = false
                    showTabsSheet = false
                },
                onDismiss = { showTabsSheet = false }
            )
        }

        // Floating pill to exit Full-Screen Browsing
        if (fullScreen && customVideoView == null) {
            Surface(
                onClick = { fullScreen = false },
                shape = RoundedCornerShape(50),
                color = colors.navBarBg.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("webview_exit_fullscreen_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.FullscreenExit,
                        contentDescription = stringResource(R.string.webview_fullscreen_exit),
                        tint = colors.accentStart,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Exit Full Screen",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                }
            }
        }

        // Full-screen HTML5 Video overlay
        customVideoView?.let { videoView ->
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        (videoView.parent as? ViewGroup)?.removeView(videoView)
                        addView(
                            videoView,
                            ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                }
            )
        }
    }
}

private fun resolveAcceptMimeTypes(rawTypes: Array<String>?): Array<String> {
    if (rawTypes.isNullOrEmpty()) return arrayOf("*/*")
    val tokens = rawTypes.flatMap { it.split(',') }.map { it.trim().lowercase(Locale.ENGLISH) }.filter { it.isNotBlank() }
    if (tokens.isEmpty() || "*/*" in tokens) return arrayOf("*/*")
    if (tokens.all { it.startsWith("image/") }) return arrayOf("image/*")
    if (tokens.all { it.startsWith("video/") }) return arrayOf("video/*")
    if (tokens.all { it.startsWith("audio/") }) return arrayOf("audio/*")
    return arrayOf("*/*")
}
