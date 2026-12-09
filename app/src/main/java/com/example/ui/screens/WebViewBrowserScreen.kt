package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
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
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.model.UserSettings
import com.example.ui.components.CpanelCard
import com.example.ui.components.GlassOutlineButton
import com.example.ui.components.GradientActionButton
import com.example.ui.theme.LocalCpanelColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusOffline
import com.example.util.UrlValidationResult
import com.example.util.UrlValidator

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

private sealed interface BrowserErrorState {
    data class LoadError(val title: String, val message: String, val failingUrl: String) : BrowserErrorState
    data class EmbeddedBlocked(val host: String, val reason: String) : BrowserErrorState
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewBrowserScreen(
    initialTitle: String,
    initialUrl: String,
    appId: String?,
    settings: UserSettings,
    onClose: () -> Unit,
    onEditApp: ((String) -> Unit)? = null,
    onQuickSaveUrl: ((title: String, url: String) -> Unit)? = null,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    val focusManager = LocalFocusManager.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val homeUrl = remember(settings.defaultHomeUrl) {
        when (val v = UrlValidator.validateAndNormalize(settings.defaultHomeUrl)) {
            is UrlValidationResult.Valid -> v.normalizedUrl
            is UrlValidationResult.Invalid -> UserSettings.DEFAULT_MAIN_DOMAIN
        }
    }

    var pageTitle by remember(initialUrl) { mutableStateOf(initialTitle.ifBlank { UrlValidator.displayHost(initialUrl) }) }
    var currentUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var editingAddress by remember { mutableStateOf(false) }
    var addressDraft by remember(initialUrl) { mutableStateOf(initialUrl) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var fullScreen by remember(settings.fullScreenBrowserDefault) { mutableStateOf(settings.fullScreenBrowserDefault) }
    var desktopMode by remember(settings.desktopModeEnabled) { mutableStateOf(settings.desktopModeEnabled) }
    var errorState by remember { mutableStateOf<BrowserErrorState?>(null) }
    var defaultUserAgent by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var customVideoView by remember { mutableStateOf<View?>(null) }
    var customVideoCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var fileUploadCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        fileUploadCallback?.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
        fileUploadCallback = null
    }

    val isSecure = remember(currentUrl) { UrlValidator.isSecureHttps(currentUrl) }

    fun navigateTo(raw: String) {
        when (val validation = UrlValidator.validateAndNormalize(raw)) {
            is UrlValidationResult.Invalid -> {
                onNotify(validation.reason)
            }
            is UrlValidationResult.Valid -> {
                val target = if (settings.httpsOnlyEnabled) {
                    UrlValidator.upgradeToHttps(validation.normalizedUrl)
                } else {
                    validation.normalizedUrl
                }
                errorState = null
                currentUrl = target
                addressDraft = target
                editingAddress = false
                focusManager.clearFocus()
                webViewRef?.loadUrl(target)
            }
        }
    }

    fun applyDesktopMode(enabled: Boolean) {
        desktopMode = enabled
        val wv = webViewRef ?: return
        val baseUa = defaultUserAgent ?: wv.settings.userAgentString
        wv.settings.userAgentString = if (enabled) DESKTOP_USER_AGENT else baseUa
        wv.settings.useWideViewPort = true
        wv.settings.loadWithOverviewMode = true
        errorState = null
        wv.reload()
        onNotify(if (enabled) "Desktop Mode enabled" else "Mobile Mode enabled")
    }

    BackHandler {
        when {
            customVideoView != null -> {
                customVideoCallback?.onCustomViewHidden()
                customVideoView = null
                customVideoCallback = null
            }
            editingAddress -> {
                editingAddress = false
                addressDraft = currentUrl
                focusManager.clearFocus()
            }
            webViewRef?.canGoBack() == true -> {
                errorState = null
                webViewRef?.goBack()
            }
            fullScreen -> fullScreen = false
            else -> onClose()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            fileUploadCallback?.onReceiveValue(null)
            fileUploadCallback = null
            webViewRef?.let { wv ->
                wv.stopLoading()
                wv.webChromeClient = null
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.destroy()
            }
            webViewRef = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundDeep)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("webview_browser_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Browser Header (collapses cleanly in full-screen mode)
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
                            .padding(horizontal = 6.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.size(44.dp).testTag("webview_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = colors.textPrimary
                            )
                        }

                        // Address / Title pill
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
                                        addressDraft = currentUrl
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
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            if (editingAddress) {
                                BasicTextField(
                                    value = addressDraft,
                                    onValueChange = { addressDraft = it },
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
                                        onGo = { navigateTo(addressDraft) }
                                    ),
                                    modifier = Modifier.weight(1f).testTag("webview_url_input")
                                )
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Cancel URL edit",
                                    tint = colors.textMuted,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable {
                                            editingAddress = false
                                            addressDraft = currentUrl
                                            focusManager.clearFocus()
                                        }
                                )
                            } else {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pageTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = currentUrl,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 10.5.sp,
                                        color = colors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Desktop / Mobile toggle
                        IconButton(
                            onClick = { applyDesktopMode(!desktopMode) },
                            modifier = Modifier.size(40.dp).testTag("webview_desktop_toggle")
                        ) {
                            Icon(
                                imageVector = if (desktopMode) Icons.Filled.Computer else Icons.Filled.Smartphone,
                                contentDescription = "Toggle desktop view",
                                tint = if (desktopMode) colors.accentStart else colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Edit saved app OR quick bookmark URL
                        if (appId != null && onEditApp != null) {
                            IconButton(
                                onClick = { onEditApp(appId) },
                                modifier = Modifier.size(40.dp).testTag("webview_edit_app_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = stringResource(R.string.action_edit_app),
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else if (onQuickSaveUrl != null) {
                            IconButton(
                                onClick = { onQuickSaveUrl(pageTitle, currentUrl) },
                                modifier = Modifier.size(40.dp).testTag("webview_bookmark_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BookmarkAdd,
                                    contentDescription = "Save as Cpanel app",
                                    tint = colors.accentStart,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Gradient Loading Progress Indicator
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(colors.subtleBorder)
                    ) {
                        if (isLoading && loadProgress in 1..99) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(loadProgress / 100f)
                                    .height(3.dp)
                                    .background(colors.primaryButtonBrush)
                            )
                        }
                    }
                }
            }

            // Center Integrated WebView Container
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.White)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            val baseUa = this.settings.userAgentString
                                ?.replace("; wv", "")
                                ?.replace("Version/4.0 ", "")
                                ?: this.settings.userAgentString
                            defaultUserAgent = baseUa

                            this.settings.apply {
                                javaScriptEnabled = settings.javascriptEnabled
                                domStorageEnabled = settings.domStorageEnabled
                                databaseEnabled = true
                                setSupportZoom(true)
                                builtInZoomControls = true
                                displayZoomControls = false
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                allowFileAccess = false
                                allowContentAccess = false
                                javaScriptCanOpenWindowsAutomatically = !settings.blockPopupsEnabled
                                setSupportMultipleWindows(true)
                                mediaPlaybackRequiresUserGesture = false
                                mixedContentMode = if (settings.httpsOnlyEnabled) {
                                    WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                } else {
                                    WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    safeBrowsingEnabled = settings.safeBrowsingEnabled
                                }
                                userAgentString = if (desktopMode) DESKTOP_USER_AGENT else baseUa
                            }

                            val createdWebView = this
                            CookieManager.getInstance().apply {
                                setAcceptCookie(true)
                                setAcceptThirdPartyCookies(createdWebView, true)
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val uri = request?.url ?: return false
                                    val urlStr = uri.toString()

                                    // Keep ALL HTTP/HTTPS navigation strictly inside Cpanel WebView
                                    if (UrlValidator.isSafeWebNavigation(urlStr)) {
                                        if (UrlValidator.isLikelyEmbeddedAuthBlocked(urlStr)) {
                                            errorState = BrowserErrorState.EmbeddedBlocked(
                                                host = UrlValidator.displayHost(urlStr),
                                                reason = "Google OAuth and similar identity providers block embedded WebViews for account security."
                                            )
                                            isLoading = false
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
                                        // Return false so THIS WebView handles the URL (never launches Chrome!)
                                        return false
                                    }

                                    // Block external app redirects (intent://, market://, tel:, mailto:, etc.)
                                    onNotify("Kept inside Cpanel — external link blocked (${uri.scheme ?: "unknown"})")
                                    return true
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    isLoading = true
                                    if (!url.isNullOrBlank() && UrlValidator.isSafeWebNavigation(url)) {
                                        currentUrl = url
                                        if (!editingAddress) addressDraft = url
                                    }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    loadProgress = 100
                                    if (!url.isNullOrBlank() && UrlValidator.isSafeWebNavigation(url)) {
                                        currentUrl = url
                                        if (!editingAddress) addressDraft = url
                                    }
                                    val resolvedTitle = view?.title?.trim()
                                    if (!resolvedTitle.isNullOrBlank() && resolvedTitle != "about:blank") {
                                        pageTitle = resolvedTitle
                                    }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        isLoading = false
                                        val desc = error?.description?.toString()?.takeIf { it.isNotBlank() }
                                            ?: "Could not connect to the server."
                                        errorState = BrowserErrorState.LoadError(
                                            title = "Unable to Load Page",
                                            message = desc,
                                            failingUrl = request.url?.toString() ?: currentUrl
                                        )
                                    }
                                }

                                override fun onReceivedHttpError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    errorResponse: WebResourceResponse?
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        val code = errorResponse?.statusCode ?: return
                                        val xFrame = errorResponse.responseHeaders?.entries
                                            ?.firstOrNull { it.key.equals("X-Frame-Options", ignoreCase = true) }
                                            ?.value
                                        if (code == 403 && UrlValidator.isLikelyEmbeddedAuthBlocked(request.url.toString())) {
                                            errorState = BrowserErrorState.EmbeddedBlocked(
                                                host = UrlValidator.displayHost(request.url.toString()),
                                                reason = "This page returned HTTP 403 restricting embedded WebView access."
                                            )
                                        } else if (xFrame != null && code >= 400) {
                                            errorState = BrowserErrorState.EmbeddedBlocked(
                                                host = UrlValidator.displayHost(request.url.toString()),
                                                reason = "Website security policy ($xFrame) prevented embedded rendering (HTTP $code)."
                                            )
                                        }
                                    }
                                }

                                override fun onReceivedSslError(
                                    view: WebView?,
                                    handler: SslErrorHandler?,
                                    error: SslError?
                                ) {
                                    // Always cancel untrusted SSL certificates for user safety
                                    handler?.cancel()
                                    isLoading = false
                                    errorState = BrowserErrorState.LoadError(
                                        title = "SSL Certificate Warning",
                                        message = "The security certificate for ${UrlValidator.displayHost(error?.url ?: currentUrl)} could not be verified. Connection was blocked to protect your data.",
                                        failingUrl = error?.url ?: currentUrl
                                    )
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                    isLoading = newProgress in 1..99
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    val clean = title?.trim()
                                    if (!clean.isNullOrBlank() && clean != "about:blank") {
                                        pageTitle = clean
                                    }
                                }

                                // Keep target="_blank" and window.open() strictly INSIDE the same WebView!
                                override fun onCreateWindow(
                                    view: WebView?,
                                    isDialog: Boolean,
                                    isUserGesture: Boolean,
                                    resultMsg: Message?
                                ): Boolean {
                                    if (settings.blockPopupsEnabled && !isUserGesture) {
                                        return false
                                    }
                                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                    val tempWebView = WebView(ctx).apply {
                                        webViewClient = object : WebViewClient() {
                                            override fun shouldOverrideUrlLoading(
                                                v: WebView?,
                                                req: WebResourceRequest?
                                            ): Boolean {
                                                val popupUrl = req?.url?.toString()
                                                if (UrlValidator.isSafeWebNavigation(popupUrl)) {
                                                    view?.loadUrl(popupUrl!!)
                                                }
                                                v?.destroy()
                                                return true
                                            }
                                        }
                                    }
                                    transport.webView = tempWebView
                                    resultMsg.sendToTarget()
                                    return true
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
                                    return try {
                                        fileChooserLauncher.launch("*/*")
                                        true
                                    } catch (_: Exception) {
                                        fileUploadCallback = null
                                        false
                                    }
                                }
                            }

                            webViewRef = this
                            loadUrl(initialUrl)
                        }
                    },
                    update = { wv ->
                        wv.settings.javaScriptEnabled = settings.javascriptEnabled
                        wv.settings.domStorageEnabled = settings.domStorageEnabled
                    }
                )

                // Error / Embedded Compatibility Overlay (stays cleanly inside Cpanel)
                errorState?.let { err ->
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
                                val isBlocked = err is BrowserErrorState.EmbeddedBlocked
                                Box(
                                    modifier = Modifier
                                        .size(62.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isBlocked) StatusOffline.copy(alpha = 0.2f)
                                            else colors.dangerRed.copy(alpha = 0.18f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isBlocked) Icons.Filled.Security else Icons.Filled.WifiOff,
                                        contentDescription = null,
                                        tint = if (isBlocked) StatusOffline else colors.dangerRed,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = when (err) {
                                        is BrowserErrorState.EmbeddedBlocked -> stringResource(R.string.webview_blocked_title)
                                        is BrowserErrorState.LoadError -> err.title
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = when (err) {
                                        is BrowserErrorState.EmbeddedBlocked -> "${err.reason}\n\n${stringResource(R.string.webview_blocked_desc)}"
                                        is BrowserErrorState.LoadError -> err.message
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = currentUrl,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                    color = colors.textMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(20.dp))
                                GradientActionButton(
                                    text = stringResource(R.string.action_retry),
                                    icon = Icons.Filled.Refresh,
                                    onClick = {
                                        errorState = null
                                        webViewRef?.reload()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "webview_retry_button"
                                )
                                Spacer(Modifier.height(10.dp))
                                GlassOutlineButton(
                                    text = if (desktopMode) "Switch to Mobile Mode" else stringResource(R.string.webview_toggle_desktop),
                                    icon = Icons.Filled.Computer,
                                    onClick = { applyDesktopMode(!desktopMode) },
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
                                            clipboard.setText(AnnotatedString(currentUrl))
                                            onNotify("URL copied")
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    GlassOutlineButton(
                                        text = "Home",
                                        icon = Icons.Filled.Home,
                                        onClick = { navigateTo(homeUrl) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Browser Controls (matching screenshot #3 + Fullscreen button)
            AnimatedVisibility(
                visible = !fullScreen,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.navBarBg)
                        .border(1.dp, colors.subtleBorder)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            errorState = null
                            webViewRef?.goBack()
                        },
                        enabled = canGoBack,
                        modifier = Modifier.size(48.dp).testTag("webview_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Page back",
                            tint = if (canGoBack) colors.textPrimary else colors.textMuted.copy(alpha = 0.45f)
                        )
                    }

                    IconButton(
                        onClick = {
                            errorState = null
                            webViewRef?.goForward()
                        },
                        enabled = canGoForward,
                        modifier = Modifier.size(48.dp).testTag("webview_forward_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Page forward",
                            tint = if (canGoForward) colors.textPrimary else colors.textMuted.copy(alpha = 0.45f)
                        )
                    }

                    IconButton(
                        onClick = {
                            if (isLoading) {
                                webViewRef?.stopLoading()
                                isLoading = false
                            } else {
                                errorState = null
                                webViewRef?.reload()
                            }
                        },
                        modifier = Modifier.size(48.dp).testTag("webview_reload_button")
                    ) {
                        Icon(
                            imageVector = if (isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                            contentDescription = if (isLoading) "Stop loading" else "Reload page",
                            tint = colors.textPrimary
                        )
                    }

                    IconButton(
                        onClick = { navigateTo(homeUrl) },
                        modifier = Modifier.size(48.dp).testTag("webview_home_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Home,
                            contentDescription = "Open homepage",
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
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        (videoView.parent as? ViewGroup)?.removeView(videoView)
                        addView(
                            videoView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
