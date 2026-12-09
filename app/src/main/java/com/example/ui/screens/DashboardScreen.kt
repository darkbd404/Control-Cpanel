package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppCategory
import com.example.data.model.ManagedApp
import com.example.data.model.UiState
import com.example.data.model.UserSettings
import com.example.ui.components.AnimatedServerGif
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CpanelBrandLogo
import com.example.ui.components.CpanelCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ManagedAppIcon
import com.example.ui.components.ServerMachineRackVisualizer
import com.example.ui.components.ServerStatusPulseDot
import com.example.ui.theme.LocalCpanelColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatAmberAccent
import com.example.ui.theme.StatAmberTint
import com.example.ui.theme.StatBlueAccent
import com.example.ui.theme.StatBlueTint
import com.example.ui.theme.StatGreenAccent
import com.example.ui.theme.StatGreenTint
import com.example.ui.theme.StatPurpleAccent
import com.example.ui.theme.StatPurpleTint
import com.example.ui.theme.StatusOffline
import com.example.util.UrlValidator

@Composable
fun DashboardScreen(
    appsState: UiState<List<ManagedApp>>,
    categoriesState: UiState<List<AppCategory>>,
    settings: UserSettings,
    isOnline: Boolean,
    isRefreshing: Boolean,
    userDisplayName: String?,
    userEmail: String?,
    userPhotoUrl: String?,
    onRefresh: () -> Unit,
    onOpenUrl: (title: String, url: String, appId: String?) -> Unit,
    onOpenAppDetails: (String) -> Unit,
    onNavigateApps: () -> Unit,
    onNavigateDomains: () -> Unit,
    onNavigateHosting: () -> Unit,
    onNavigateAdmin: () -> Unit,
    onNavigateCategories: () -> Unit,
    onNavigateAddApp: () -> Unit,
    onNavigateSearch: () -> Unit,
    onNavigateSettings: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    val apps = (appsState as? UiState.Success)?.data.orEmpty()
    val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
    val categoryColorMap = remember(categories) { categories.associate { it.id to it.colorHex } }

    var showProfileDialog by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val quickAccessApps = remember(apps) {
        val pinned = apps.filter { it.pinnedQuickAccess }
        if (pinned.isNotEmpty()) pinned else apps.take(3)
    }

    val recentApps = remember(apps) {
        apps.sortedByDescending { it.createdAt?.seconds ?: 0L }.take(5)
    }

    val totalLaunches = remember(apps) { apps.sumOf { it.openCount } }
    val animatedAppsCount by animateIntAsState(
        targetValue = apps.size,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "apps_count"
    )
    val animatedCatCount by animateIntAsState(
        targetValue = categories.size,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "cat_count"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "dash_anim")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(850, easing = LinearEasing)),
        label = "sync_spin"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Header Bar: Logo + Cpanel Brand + Sync + Profile
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CpanelBrandLogo(size = 46.dp, cornerRadius = 13.dp, fontSize = 22.sp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.brand_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = stringResource(R.string.brand_tagline),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = colors.accentStart,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onNavigateSearch,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.cardSurface)
                        .border(1.dp, colors.cardBorder, CircleShape)
                        .testTag("dashboard_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.action_search),
                        tint = colors.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.cardSurface)
                        .border(1.dp, colors.cardBorder, CircleShape)
                        .testTag("dashboard_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.action_refresh),
                        tint = colors.textPrimary,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(if (isRefreshing) spinAngle else 0f)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = { showProfileDialog = true },
                    shape = CircleShape,
                    color = Color(0xFF1D4ED8),
                    border = BorderStroke(1.5.dp, Color(0xFF60A5FA).copy(alpha = 0.65f)),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("dashboard_profile_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (!userPhotoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = userPhotoUrl,
                                contentDescription = userDisplayName ?: "Account profile",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = userDisplayName ?: "Account profile",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Dashboard Navigation Shortcuts Row (Panel / Apps / Domain / Hosting / Admin)
        item(key = "nav_pills") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TopNavTile(
                    icon = Icons.Filled.Dashboard,
                    label = stringResource(R.string.nav_panel),
                    active = true,
                    onClick = {
                        onOpenUrl("My Domain", settings.defaultHomeUrl, apps.firstOrNull { it.url == settings.defaultHomeUrl }?.id)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dash_nav_panel")
                )
                TopNavTile(
                    icon = Icons.Filled.GridView,
                    label = stringResource(R.string.nav_apps),
                    active = false,
                    onClick = onNavigateApps,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dash_nav_apps")
                )
                TopNavTile(
                    icon = Icons.Filled.Language,
                    label = stringResource(R.string.nav_domain),
                    active = false,
                    onClick = onNavigateDomains,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dash_nav_domain")
                )
                TopNavTile(
                    icon = Icons.Filled.Dns,
                    label = stringResource(R.string.nav_hosting),
                    active = false,
                    onClick = onNavigateHosting,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dash_nav_hosting")
                )
                TopNavTile(
                    icon = Icons.Filled.AdminPanelSettings,
                    label = stringResource(R.string.nav_admin),
                    active = false,
                    onClick = onNavigateAdmin,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dash_nav_admin")
                )
            }
        }

        // 3. Welcome Banner (Blue -> Indigo -> Purple radiant card with Crown badge)
        item(key = "welcome_banner") {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(380)) + slideInVertically(tween(380)) { -18 }
            ) {
                val bannerShape = RoundedCornerShape(22.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(14.dp, bannerShape, ambientColor = Color(0xFF6D5DF6), spotColor = Color(0xFF6D5DF6))
                        .clip(bannerShape)
                        .background(colors.bannerBrush)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), bannerShape)
                        .clickable {
                            onOpenUrl("salam864.shop", settings.defaultHomeUrl, null)
                        }
                        .testTag("dashboard_welcome_banner")
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.11f),
                            radius = size.height * 0.9f,
                            center = Offset(size.width * 0.92f, size.height * 0.18f)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.08f),
                            radius = size.height * 0.55f,
                            center = Offset(size.width * 0.12f, size.height * 0.95f)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.18f))
                                .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = null,
                                tint = Color(0xFFFFCA28),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            val firstName = userDisplayName?.trim()?.split(" ")?.firstOrNull().orEmpty()
                            Text(
                                text = if (firstName.isNotEmpty()) "Welcome Back, $firstName!" else stringResource(R.string.welcome_banner_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = stringResource(R.string.welcome_banner_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 2
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Tap to open ${UrlValidator.displayHost(settings.defaultHomeUrl)} →",
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.95f),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // 4. Four Tinted Stat Cards Row (matching screenshot #1)
        item(key = "stats_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatGlassTile(
                    icon = Icons.Filled.GridView,
                    value = "$animatedAppsCount",
                    label = stringResource(R.string.stat_total_apps),
                    tintBg = if (colors.isDark) StatBlueTint else Color(0xFFE0F2FE),
                    accent = StatBlueAccent,
                    onClick = onNavigateApps,
                    modifier = Modifier.weight(1f).testTag("stat_total_apps")
                )
                StatGlassTile(
                    icon = Icons.Filled.Star,
                    value = "$animatedCatCount",
                    label = stringResource(R.string.stat_categories),
                    tintBg = if (colors.isDark) StatGreenTint else Color(0xFFDCFCE7),
                    accent = StatGreenAccent,
                    onClick = onNavigateCategories,
                    modifier = Modifier.weight(1f).testTag("stat_categories")
                )
                StatGlassTile(
                    icon = Icons.Filled.Favorite,
                    value = if (isOnline) "99%" else "OFF",
                    label = stringResource(R.string.stat_uptime),
                    tintBg = if (colors.isDark) StatPurpleTint else Color(0xFFF3E8FF),
                    accent = StatPurpleAccent,
                    onClick = onNavigateHosting,
                    modifier = Modifier.weight(1f).testTag("stat_uptime")
                )
                StatGlassTile(
                    icon = Icons.Filled.Bolt,
                    value = if (totalLaunches > 0) "$totalLaunches" else "Fast",
                    label = if (totalLaunches > 0) "Launches" else "Access",
                    tintBg = if (colors.isDark) StatAmberTint else Color(0xFFFFEDD5),
                    accent = StatAmberAccent,
                    onClick = { onOpenUrl("salam864.shop", settings.defaultHomeUrl, null) },
                    modifier = Modifier.weight(1f).testTag("stat_fast_access")
                )
            }
        }

        // 5. Quick Access Section
        item(key = "quick_access_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.section_quick_access),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
                    color = colors.textPrimary
                )
                TextButton(
                    onClick = onNavigateAdmin,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Manage",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accentStart
                    )
                }
            }
        }

        item(key = "quick_access_row") {
            if (appsState is UiState.Loading) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(92.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = colors.accentMid, strokeWidth = 2.5.dp)
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(quickAccessApps, key = { "qa_${it.id}" }) { app ->
                        QuickAccessShortcutCard(
                            app = app,
                            onClick = { onOpenUrl(app.name, app.url, app.id) }
                        )
                    }
                    item(key = "qa_settings") {
                        QuickAccessUtilityCard(
                            icon = Icons.Filled.Settings,
                            label = "Settings",
                            tint = Color(0xFF94A3B8),
                            onClick = onNavigateSettings
                        )
                    }
                    item(key = "qa_add") {
                        QuickAccessUtilityCard(
                            icon = Icons.Filled.Add,
                            label = "Add App",
                            tint = colors.accentStart,
                            onClick = onNavigateAddApp
                        )
                    }
                }
            }
        }

        // 6. System Online Status Pill + Live Server Machine Node Card
        item(key = "system_status") {
            val dotColor = if (isOnline) colors.onlineGreen else StatusOffline
            CpanelCard(
                modifier = Modifier.fillMaxWidth().testTag("system_status_bar"),
                cornerRadius = 15.dp,
                borderColor = dotColor.copy(alpha = 0.38f),
                backgroundColor = if (colors.isDark) Color(0xFF0E1B2B) else colors.cardSurface,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                onClick = { onOpenUrl("salam864.shop", settings.defaultHomeUrl, null) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ServerStatusPulseDot(isOnline = isOnline, dotSize = 8.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isOnline) stringResource(R.string.status_system_online) else stringResource(R.string.status_system_offline),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isOnline) dotColor else StatusOffline
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "• ${UrlValidator.displayHost(settings.defaultHomeUrl)}",
                        fontFamily = MonoFontFamily,
                        fontSize = 11.5.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = stringResource(R.string.app_version_label),
                        fontFamily = MonoFontFamily,
                        fontSize = 11.5.sp,
                        color = colors.textMuted
                    )
                }
            }
        }

        // 6b. Live Server Machine Telemetry Card (Animated GIF + Rack Canvas)
        item(key = "server_machine_telemetry") {
            CpanelCard(
                modifier = Modifier.fillMaxWidth().testTag("dashboard_server_machine_card"),
                cornerRadius = 20.dp,
                borderColor = Color(0xFF38BDF8).copy(alpha = 0.32f),
                contentPadding = PaddingValues(14.dp),
                onClick = onNavigateHosting
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        ) {
                            AnimatedServerGif(
                                gifResId = R.raw.gif_server_node,
                                fallbackResId = R.drawable.img_server_node_core,
                                contentDescription = "Live server node animation",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Server Cluster & Node Matrix",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isOnline) "Real-time blades active • Tap for Hosting Manager" else "Local standby mode",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open Hosting Manager",
                            tint = colors.accentStart
                        )
                    }
                    ServerMachineRackVisualizer(isOnline = isOnline, compact = true)
                }
            }
        }

        // 7. Error State Banner (if Firestore stream reported error)
        if (appsState is UiState.Error) {
            item(key = "apps_error") {
                EmptyStateCard(
                    icon = Icons.Filled.Refresh,
                    title = "Sync issue",
                    subtitle = appsState.message,
                    actionLabel = stringResource(R.string.action_retry),
                    onAction = onRefresh
                )
            }
        }

        // 8. Recently Added Apps Section
        item(key = "recent_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.section_recent_apps),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
                    color = colors.textPrimary
                )
                TextButton(
                    onClick = onNavigateApps,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("dashboard_view_all_apps")
                ) {
                    Text(
                        text = stringResource(R.string.action_view_all),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accentStart
                    )
                }
            }
        }

        if (recentApps.isEmpty() && appsState is UiState.Success) {
            item(key = "recent_empty") {
                EmptyStateCard(
                    icon = Icons.Filled.GridView,
                    title = "No apps yet",
                    subtitle = "Add your first domain, hosting panel, or website to launch it inside Cpanel.",
                    actionLabel = stringResource(R.string.action_add_app),
                    onAction = onNavigateAddApp
                )
            }
        } else {
            itemsIndexed(recentApps, key = { _, app -> "recent_${app.id}" }) { index, app ->
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(260, delayMillis = (index * 45).coerceAtMost(220))) +
                        slideInVertically(tween(260, delayMillis = (index * 45).coerceAtMost(220))) { 16 }
                ) {
                    CpanelCard(
                        onClick = { onOpenUrl(app.name, app.url, app.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recent_app_${app.id}"),
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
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
                                    CategoryBadge(
                                        label = app.categoryName,
                                        colorHex = categoryColorMap[app.categoryId] ?: "#10B981"
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = app.url,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.5.sp,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onOpenAppDetails(app.id) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Details for ${app.name}",
                                    tint = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "bottom_spacer") {
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showProfileDialog) {
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            containerColor = colors.cardSurface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!userPhotoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = userPhotoUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(40.dp).clip(CircleShape)
                        )
                    } else {
                        CpanelBrandLogo(size = 38.dp, cornerRadius = 10.dp, fontSize = 17.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Cpanel Account",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = userEmail?.takeIf { it.isNotBlank() } ?: "salam864.shop",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            },
            text = {
                Text(
                    text = "Synced via Google Account & Firebase Firestore. ${apps.size} app(s) and ${categories.size} category(ies) are active across your workspace.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showProfileDialog = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("profile_sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        tint = colors.dangerRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.auth_sign_out), color = colors.dangerRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showProfileDialog = false
                        onNavigateAdmin()
                    }) {
                        Text("Admin", color = colors.accentStart)
                    }
                    TextButton(onClick = { showProfileDialog = false }) {
                        Text("Close", color = colors.textSecondary)
                    }
                }
            }
        )
    }
}

@Composable
private fun TopNavTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 62.dp)
            .clip(shape)
            .background(
                if (active) colors.primaryButtonBrush
                else Brush.verticalGradient(listOf(colors.cardElevated, colors.cardSurface))
            )
            .border(
                width = 1.dp,
                color = if (active) Color.White.copy(alpha = 0.25f) else colors.cardBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color.White else colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (active) Color.White else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun StatGlassTile(
    icon: ImageVector,
    value: String,
    label: String,
    tintBg: Color,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    val shape = RoundedCornerShape(18.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 96.dp),
        shape = shape,
        color = tintBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                color = colors.textPrimary,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun QuickAccessShortcutCard(
    app: ManagedApp,
    onClick: () -> Unit
) {
    val colors = LocalCpanelColors.current
    val shape = RoundedCornerShape(18.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier
            .width(86.dp)
            .defaultMinSize(minHeight = 94.dp)
            .testTag("quick_access_${app.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ManagedAppIcon(app = app, size = 44.dp, cornerRadius = 13.dp)
            Spacer(Modifier.height(8.dp))
            Text(
                text = app.name,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun QuickAccessUtilityCard(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    val colors = LocalCpanelColors.current
    val shape = RoundedCornerShape(18.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier
            .width(86.dp)
            .defaultMinSize(minHeight = 94.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(tint.copy(alpha = 0.18f))
                    .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(23.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
