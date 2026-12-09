package com.example.ui.screens

import android.view.ViewGroup
import android.webkit.SslErrorHandler
import android.webkit.WebView
import android.widget.FrameLayout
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.ManagedApp
import com.example.ui.components.ManagedAppIcon
import com.example.ui.theme.LocalCpanelColors
import com.example.ui.theme.MonoFontFamily
import com.example.util.UrlValidator

sealed interface BrowserErrorState {
    data class LoadError(val title: String, val message: String, val failingUrl: String) : BrowserErrorState
    data class SslWarning(val host: String, val message: String, val failingUrl: String) : BrowserErrorState
}

class BrowserTabState(
    val id: String,
    val webView: WebView,
    initialTitle: String,
    initialUrl: String,
    initialDesktopMode: Boolean
) {
    var title by mutableStateOf(initialTitle)
    var url by mutableStateOf(initialUrl)
    var loadProgress by mutableIntStateOf(0)
    var isLoading by mutableStateOf(true)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var desktopMode by mutableStateOf(initialDesktopMode)
    var blockedAdsCount by mutableIntStateOf(0)
    var errorState by mutableStateOf<BrowserErrorState?>(null)
    var pendingSslHandler: SslErrorHandler? = null

    var popupWebView by mutableStateOf<WebView?>(null)
    var popupTitle by mutableStateOf("Account Verification")
    var popupUrl by mutableStateOf("")
    var popupProgress by mutableIntStateOf(0)
}

@Composable
fun BrowserLinkActionStrip(
    canEditSavedApp: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onEditOrBookmark: () -> Unit,
    onClear: () -> Unit,
    onGo: () -> Unit
) {
    val colors = LocalCpanelColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.navBarBg)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LinkQuickPill(
            label = "Copy",
            icon = Icons.Filled.ContentCopy,
            tint = Color(0xFF38BDF8),
            onClick = onCopy,
            tag = "webview_link_copy_button",
            modifier = Modifier.weight(1f)
        )
        LinkQuickPill(
            label = "Share",
            icon = Icons.Filled.Share,
            tint = Color(0xFFA855F7),
            onClick = onShare,
            tag = "webview_link_share_button",
            modifier = Modifier.weight(1f)
        )
        LinkQuickPill(
            label = if (canEditSavedApp) "Edit" else "Save",
            icon = if (canEditSavedApp) Icons.Filled.Edit else Icons.Filled.BookmarkAdd,
            tint = colors.accentStart,
            onClick = onEditOrBookmark,
            tag = "webview_link_edit_button",
            modifier = Modifier.weight(1f)
        )
        LinkQuickPill(
            label = "Clear",
            icon = Icons.Filled.Clear,
            tint = colors.textSecondary,
            onClick = onClear,
            tag = "webview_link_clear_button",
            modifier = Modifier.weight(1f)
        )
        LinkQuickPill(
            label = "Go",
            icon = Icons.AutoMirrored.Filled.ArrowForward,
            tint = colors.onlineGreen,
            onClick = onGo,
            tag = "webview_link_go_button",
            modifier = Modifier.weight(0.85f)
        )
    }
}

@Composable
private fun LinkQuickPill(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = colors.cardElevated,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        modifier = modifier
            .height(34.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BrowserOAuthPopupOverlay(
    popupWebView: WebView,
    title: String,
    url: String,
    progress: Int,
    onClosePopup: () -> Unit
) {
    val colors = LocalCpanelColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.navBarBg)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = colors.onlineGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title.ifBlank { "Sign-In Verification" },
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (url.isNotBlank()) {
                            Text(
                                text = UrlValidator.displayHost(url),
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                color = colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onClosePopup,
                        modifier = Modifier.size(36.dp).testTag("webview_close_popup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close login window",
                            tint = colors.textPrimary
                        )
                    }
                }
                if (progress in 1..99) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(colors.subtleBorder)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress / 100f)
                                .height(3.dp)
                                .background(colors.primaryButtonBrush)
                        )
                    }
                }
                AndroidView(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.White),
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { container ->
                        if (container.childCount != 1 || container.getChildAt(0) !== popupWebView) {
                            (popupWebView.parent as? ViewGroup)?.removeView(popupWebView)
                            container.removeAllViews()
                            container.addView(
                                popupWebView,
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
}

@Composable
fun BrowserTabsSwitcherSheet(
    tabs: List<BrowserTabState>,
    activeTabId: String,
    savedApps: List<ManagedApp>,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: (title: String, url: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalCpanelColors.current
    val quickTools = savedApps.sortedByDescending { it.pinnedQuickAccess }.take(12)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundDeep.copy(alpha = 0.97f))
            .testTag("webview_tabs_switcher")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sheet Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.navBarBg)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Browser Tabs (${tabs.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "All active workspaces & quick tools stay alive in memory",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }

                Surface(
                    onClick = { onNewTab("Google Search", "https://www.google.com/") },
                    shape = RoundedCornerShape(12.dp),
                    color = colors.accentMid.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, colors.accentStart.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("webview_new_tab_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = colors.accentStart, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "New Tab",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.accentStart
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(40.dp).testTag("webview_close_tabs_sheet")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close tab switcher", tint = colors.textPrimary)
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (quickTools.isNotEmpty()) {
                    item(key = "quick_tools_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Important Links & Saved Tools (Open in New Tab)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF38BDF8)
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(quickTools, key = { it.id }) { app ->
                                    Surface(
                                        onClick = { onNewTab(app.name, app.url) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = colors.cardSurface,
                                        border = BorderStroke(1.dp, colors.cardBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ManagedAppIcon(
                                                app = app,
                                                size = 26.dp,
                                                cornerRadius = 7.dp
                                            )
                                            Column {
                                                Text(
                                                    text = app.name,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = colors.textPrimary,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = UrlValidator.displayHost(app.url),
                                                    fontFamily = MonoFontFamily,
                                                    fontSize = 9.5.sp,
                                                    color = colors.textMuted,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }

                items(tabs, key = { it.id }) { tab ->
                    val isSelected = tab.id == activeTabId
                    Surface(
                        onClick = { onSelectTab(tab.id) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) colors.cardElevated else colors.cardSurface,
                        border = BorderStroke(
                            width = if (isSelected) 1.6.dp else 1.dp,
                            color = if (isSelected) colors.accentStart else colors.cardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("webview_tab_card_${tab.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) colors.accentMid.copy(alpha = 0.22f)
                                        else Color(0xFF1E3A5F).copy(alpha = 0.45f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tab.title.take(1).uppercase().ifBlank { "W" },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSelected) colors.accentStart else Color(0xFF7DD3FC)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = tab.title.ifBlank { "New Tab" },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (tab.isLoading) {
                                        Text(
                                            text = "${tab.loadProgress}%",
                                            fontFamily = MonoFontFamily,
                                            fontSize = 10.sp,
                                            color = colors.accentStart
                                        )
                                    }
                                    if (tab.desktopMode) {
                                        Icon(
                                            imageVector = Icons.Filled.Computer,
                                            contentDescription = "Desktop Mode",
                                            tint = Color(0xFF38BDF8),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    if (tab.blockedAdsCount > 0) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Shield,
                                                contentDescription = null,
                                                tint = colors.onlineGreen,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "${tab.blockedAdsCount}",
                                                fontFamily = MonoFontFamily,
                                                fontSize = 10.sp,
                                                color = colors.onlineGreen
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = tab.url,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                    color = colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onCloseTab(tab.id) },
                                modifier = Modifier.size(36.dp).testTag("webview_close_tab_${tab.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close tab",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
