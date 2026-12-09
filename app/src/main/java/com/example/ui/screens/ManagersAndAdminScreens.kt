package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppCategory
import com.example.data.model.ManagedApp
import com.example.data.model.UserSettings
import com.example.ui.components.AnimatedServerGif
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CpanelCard
import com.example.ui.components.CpanelTopBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassOutlineButton
import com.example.ui.components.GradientActionButton
import com.example.ui.components.ManagedAppIcon
import com.example.ui.components.ServerMachineRackVisualizer
import com.example.ui.components.ServerStatusPulseDot
import com.example.ui.components.resolveIconVector
import com.example.ui.theme.LocalCpanelColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.parseHexColor
import com.example.util.UrlValidator

@Composable
fun DomainManagerScreen(
    apps: List<ManagedApp>,
    categories: List<AppCategory>,
    mainDomainUrl: String,
    isOnline: Boolean,
    onBack: () -> Unit,
    onOpenUrl: (title: String, url: String, appId: String?) -> Unit,
    onOpenDetails: (ManagedApp) -> Unit,
    onAddDomainApp: (domainCategoryId: String?) -> Unit,
    onCopiedToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val domainCategory = remember(categories) {
        categories.firstOrNull {
            it.slug.contains("domain", ignoreCase = true) || it.name.contains("domain", ignoreCase = true)
        }
    }
    val domainApps = remember(apps, domainCategory) {
        apps.filter {
            it.categoryId == domainCategory?.id ||
                it.categoryName.contains("domain", ignoreCase = true) ||
                it.url.contains("namecheap", ignoreCase = true) ||
                it.url.contains("cloudflare", ignoreCase = true) ||
                it.url.contains("salam864.shop", ignoreCase = true)
        }
    }

    Column(modifier = modifier.fillMaxSize().testTag("domain_manager_screen")) {
        CpanelTopBar(
            title = stringResource(R.string.screen_domains),
            subtitle = "${domainApps.size} connected domain link(s)",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = { onAddDomainApp(domainCategory?.id) },
                    modifier = Modifier.size(44.dp).testTag("domain_add_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add domain", tint = colors.accentStart)
                }
            }
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Primary Domain Hero Card: https://salam864.shop/
            item(key = "primary_domain_card") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0F294D), Color(0xFF1A2563), Color(0xFF2F1D5E))
                            )
                        )
                        .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF0EA5E9).copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Language,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PRIMARY DOMAIN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF7DD3FC)
                                )
                                Text(
                                    text = UrlValidator.displayHost(mainDomainUrl),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        (if (isOnline) colors.onlineGreen else StatusOffline).copy(alpha = 0.2f)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = if (isOnline) colors.onlineGreen else StatusOffline,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isOnline) "SSL Active" else "Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }

                        Text(
                            text = mainDomainUrl,
                            fontFamily = MonoFontFamily,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.8f)
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GradientActionButton(
                                text = "Open Site",
                                icon = Icons.Filled.OpenInBrowser,
                                onClick = { onOpenUrl("My Domain", mainDomainUrl, null) },
                                height = 44.dp,
                                modifier = Modifier.weight(1f),
                                testTag = "domain_open_primary"
                            )
                            GlassOutlineButton(
                                text = "Copy URL",
                                icon = Icons.Filled.ContentCopy,
                                onClick = {
                                    clipboard.setText(AnnotatedString(mainDomainUrl))
                                    onCopiedToast("Copied $mainDomainUrl")
                                },
                                height = 44.dp,
                                contentColor = Color.White,
                                borderColor = Color.White.copy(alpha = 0.3f),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Quick DNS & Domain Diagnostic Shortcuts (all open in-app WebView!)
            item(key = "domain_tools") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Quick Domain Tools",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val host = UrlValidator.displayHost(mainDomainUrl)
                        QuickToolChip(
                            icon = Icons.Filled.Dns,
                            label = "DNS Lookup",
                            tint = Color(0xFF38BDF8),
                            onClick = { onOpenUrl("DNS Checker", "https://dnschecker.org/#A/$host", null) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickToolChip(
                            icon = Icons.Filled.Lock,
                            label = "SSL Check",
                            tint = Color(0xFF22C55E),
                            onClick = { onOpenUrl("SSL Check", "https://www.ssllabs.com/ssltest/analyze.html?d=$host", null) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickToolChip(
                            icon = Icons.Filled.Language,
                            label = "WHOIS",
                            tint = Color(0xFFC084FC),
                            onClick = { onOpenUrl("WHOIS Lookup", "https://who.is/whois/$host", null) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item(key = "domain_list_header") {
                Text(
                    text = "Saved Domains & Registrars",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
            }

            if (domainApps.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Language,
                        title = "No domains added",
                        subtitle = "Add Namecheap, Cloudflare, or your custom domain websites.",
                        actionLabel = "Add Domain",
                        onAction = { onAddDomainApp(domainCategory?.id) }
                    )
                }
            } else {
                items(domainApps, key = { "dom_${it.id}" }) { app ->
                    ManagerAppRow(
                        app = app,
                        badgeHex = domainCategory?.colorHex ?: "#10B981",
                        onOpen = { onOpenUrl(app.name, app.url, app.id) },
                        onDetails = { onOpenDetails(app) }
                    )
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}

@Composable
fun HostingManagerScreen(
    apps: List<ManagedApp>,
    categories: List<AppCategory>,
    mainDomainUrl: String,
    isOnline: Boolean,
    onBack: () -> Unit,
    onOpenUrl: (title: String, url: String, appId: String?) -> Unit,
    onOpenDetails: (ManagedApp) -> Unit,
    onAddHostingApp: (hostingCategoryId: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    val host = remember(mainDomainUrl) { UrlValidator.displayHost(mainDomainUrl) }
    val hostingCategory = remember(categories) {
        categories.firstOrNull {
            it.slug.contains("hosting", ignoreCase = true) || it.name.contains("hosting", ignoreCase = true)
        }
    }
    val serverCategory = remember(categories) {
        categories.firstOrNull {
            it.slug.contains("server", ignoreCase = true) || it.name.contains("server", ignoreCase = true)
        }
    }

    val hostingApps = remember(apps, hostingCategory, serverCategory) {
        apps.filter {
            it.categoryId == hostingCategory?.id ||
                it.categoryId == serverCategory?.id ||
                it.categoryName.contains("hosting", ignoreCase = true) ||
                it.categoryName.contains("server", ignoreCase = true) ||
                it.url.contains("cpanel", ignoreCase = true) ||
                it.url.contains(":2083")
        }
    }

    Column(modifier = modifier.fillMaxSize().testTag("hosting_manager_screen")) {
        CpanelTopBar(
            title = stringResource(R.string.screen_hosting),
            subtitle = "${hostingApps.size} hosting & server endpoint(s)",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = { onAddHostingApp(hostingCategory?.id) },
                    modifier = Modifier.size(44.dp).testTag("hosting_add_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add hosting panel", tint = colors.accentStart)
                }
            }
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "hosting_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0A142D), Color(0xFF151E48), Color(0xFF0E3A5F))
                            )
                        )
                        .border(1.dp, Color(0xFF60A5FA).copy(alpha = 0.4f), RoundedCornerShape(22.dp))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Animated Server Rack GIF Showcase
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(136.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        ) {
                            AnimatedServerGif(
                                gifResId = R.raw.gif_server_rack,
                                fallbackResId = R.drawable.img_server_machine_rack,
                                contentDescription = "Animated server cluster rack",
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color(0xD9070D1E))
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(Color.White.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Storage,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "SERVER CONTROL ENDPOINTS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFBAE6FD)
                                    )
                                    Text(
                                        text = host,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                ServerStatusPulseDot(isOnline = isOnline, dotSize = 8.dp)
                            }
                        }

                        // Live animated blade & cooling fan telemetry
                        ServerMachineRackVisualizer(isOnline = isOnline, compact = true)

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QuickToolChip(
                                icon = Icons.Filled.Dns,
                                label = "cPanel :2083",
                                tint = Color(0xFFFF8811),
                                onClick = { onOpenUrl("cPanel", "https://$host:2083/", null) },
                                modifier = Modifier.weight(1f)
                            )
                            QuickToolChip(
                                icon = Icons.Filled.Mail,
                                label = "Webmail",
                                tint = Color(0xFF38BDF8),
                                onClick = { onOpenUrl("Webmail", "https://webmail.$host/", null) },
                                modifier = Modifier.weight(1f)
                            )
                            QuickToolChip(
                                icon = Icons.Filled.Terminal,
                                label = "WHM :2087",
                                tint = Color(0xFFC084FC),
                                onClick = { onOpenUrl("WHM", "https://$host:2087/", null) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item(key = "hosting_list_header") {
                Text(
                    text = "Hosting & Server Panels",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
            }

            if (hostingApps.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Dns,
                        title = "No hosting panels yet",
                        subtitle = "Add your cPanel, WHM, Hostinger, VPS, or server dashboard URLs.",
                        actionLabel = "Add Hosting Panel",
                        onAction = { onAddHostingApp(hostingCategory?.id) }
                    )
                }
            } else {
                items(hostingApps, key = { "host_${it.id}" }) { app ->
                    val hex = categories.firstOrNull { it.id == app.categoryId }?.colorHex ?: "#0EA5E9"
                    ManagerAppRow(
                        app = app,
                        badgeHex = hex,
                        onOpen = { onOpenUrl(app.name, app.url, app.id) },
                        onDetails = { onOpenDetails(app) }
                    )
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}

@Composable
fun AdminPanelScreen(
    apps: List<ManagedApp>,
    categories: List<AppCategory>,
    onBack: () -> Unit,
    onAddApp: () -> Unit,
    onEditApp: (ManagedApp) -> Unit,
    onDeleteApp: (ManagedApp) -> Unit,
    onMoveApp: (appId: String, moveUp: Boolean) -> Unit,
    onToggleQuickAccess: (ManagedApp) -> Unit,
    onOpenCategoriesManager: () -> Unit,
    onRestoreStarters: () -> Unit,
    onOpenUrl: (title: String, url: String, appId: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var appPendingDelete by remember { mutableStateOf<ManagedApp?>(null) }

    val pinnedApps = remember(apps) { apps.filter { it.pinnedQuickAccess } }

    Column(modifier = modifier.fillMaxSize().testTag("admin_panel_screen")) {
        CpanelTopBar(
            title = stringResource(R.string.screen_admin),
            subtitle = "Apps, order, shortcuts & categories",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = onRestoreStarters,
                    modifier = Modifier.size(44.dp).testTag("admin_restore_starters")
                ) {
                    Icon(Icons.Filled.Restore, contentDescription = "Restore starter apps", tint = colors.textSecondary)
                }
                IconButton(
                    onClick = onAddApp,
                    modifier = Modifier.size(44.dp).testTag("admin_add_app")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add app", tint = colors.accentStart)
                }
            }
        )

        // Quick Admin Summary Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AdminMetricPill("Apps", "${apps.size}", Color(0xFF38BDF8), Modifier.weight(1f))
            AdminMetricPill("Pinned", "${pinnedApps.size}", colors.accentStart, Modifier.weight(1f))
            AdminMetricPill("Categories", "${categories.size}", Color(0xFF22C55E), Modifier.weight(1f))
        }

        // Segmented Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterPill(
                label = "Order & Edit",
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.weight(1f),
                testTag = "admin_tab_order"
            )
            FilterPill(
                label = "Shortcuts",
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.weight(1f),
                testTag = "admin_tab_shortcuts"
            )
            FilterPill(
                label = "Categories",
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                modifier = Modifier.weight(1f),
                testTag = "admin_tab_categories"
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        GradientActionButton(
                            text = "Add New Custom App",
                            icon = Icons.Filled.Add,
                            onClick = onAddApp,
                            height = 48.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    itemsIndexed(apps, key = { _, app -> "adm_${app.id}" }) { index, app ->
                        CpanelCard(
                            modifier = Modifier.fillMaxWidth().testTag("admin_app_${app.id}"),
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ManagedAppIcon(app = app, size = 42.dp, cornerRadius = 11.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = UrlValidator.displayHost(app.url),
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveApp(app.id, true) },
                                    enabled = index > 0,
                                    modifier = Modifier.size(34.dp).testTag("admin_move_up_${app.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowUpward,
                                        contentDescription = "Move up",
                                        tint = if (index > 0) colors.textPrimary else colors.textMuted.copy(alpha = 0.35f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveApp(app.id, false) },
                                    enabled = index < apps.lastIndex,
                                    modifier = Modifier.size(34.dp).testTag("admin_move_down_${app.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowDownward,
                                        contentDescription = "Move down",
                                        tint = if (index < apps.lastIndex) colors.textPrimary else colors.textMuted.copy(alpha = 0.35f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onEditApp(app) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "Edit ${app.name}",
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { appPendingDelete = app },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Delete ${app.name}",
                                        tint = colors.dangerRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Text(
                            text = "Tap the pin icon to control which apps appear in the Dashboard Quick Access strip.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    items(apps, key = { "pin_${it.id}" }) { app ->
                        CpanelCard(
                            onClick = { onToggleQuickAccess(app) },
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            borderColor = if (app.pinnedQuickAccess) colors.accentMid.copy(alpha = 0.65f) else colors.cardBorder,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ManagedAppIcon(app = app, size = 42.dp, cornerRadius = 11.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                    Text(
                                        text = if (app.pinnedQuickAccess) "Pinned to Dashboard" else "Not pinned",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (app.pinnedQuickAccess) colors.accentStart else colors.textMuted
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (app.pinnedQuickAccess) colors.accentMid.copy(alpha = 0.22f)
                                            else colors.cardElevated
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PushPin,
                                        contentDescription = "Toggle pin",
                                        tint = if (app.pinnedQuickAccess) colors.accentStart else colors.textMuted,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    item {
                        GradientActionButton(
                            text = "Open Full Categories Manager",
                            icon = Icons.Filled.Folder,
                            onClick = onOpenCategoriesManager,
                            height = 48.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    items(categories, key = { "adm_cat_${it.id}" }) { cat ->
                        val count = apps.count { it.categoryId == cat.id }
                        CpanelCard(
                            onClick = onOpenCategoriesManager,
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(parseHexColor(cat.colorHex).copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = resolveIconVector(cat.iconKey),
                                        contentDescription = null,
                                        tint = parseHexColor(cat.colorHex),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cat.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                    Text("$count app(s)", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.textMuted)
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(6.dp))
                        GlassOutlineButton(
                            text = "Open Main Domain (${UrlValidator.displayHost(UserSettings.DEFAULT_MAIN_DOMAIN)})",
                            icon = Icons.Filled.OpenInBrowser,
                            onClick = { onOpenUrl("My Domain", UserSettings.DEFAULT_MAIN_DOMAIN, null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
        }
    }

    appPendingDelete?.let { target ->
        DeleteAppConfirmDialog(
            appName = target.name,
            onConfirm = {
                onDeleteApp(target)
                appPendingDelete = null
            },
            onDismiss = { appPendingDelete = null }
        )
    }
}

@Composable
private fun AdminMetricPill(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val colors = LocalCpanelColors.current
    CpanelCard(
        modifier = modifier,
        cornerRadius = 14.dp,
        borderColor = accent.copy(alpha = 0.35f),
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 10.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
        }
    }
}

@Composable
private fun QuickToolChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = colors.cardSurface.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 11.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ManagerAppRow(
    app: ManagedApp,
    badgeHex: String,
    onOpen: () -> Unit,
    onDetails: () -> Unit
) {
    val colors = LocalCpanelColors.current
    CpanelCard(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ManagedAppIcon(app = app, size = 46.dp, cornerRadius = 13.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = app.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    CategoryBadge(label = app.categoryName, colorHex = badgeHex)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = app.url,
                    fontFamily = MonoFontFamily,
                    fontSize = 11.5.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDetails, modifier = Modifier.size(38.dp)) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Details", tint = colors.textSecondary)
            }
        }
    }
}
