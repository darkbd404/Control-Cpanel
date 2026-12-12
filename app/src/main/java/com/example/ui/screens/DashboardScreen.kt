package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppCategory
import com.example.data.model.LayoutMode
import com.example.data.model.ManagedApp
import com.example.data.model.SavedBrowserTab
import com.example.data.model.UiState
import com.example.data.model.UserSettings
import com.example.ui.components.AnimatedServerGif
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
import com.example.util.UrlValidationResult
import com.example.util.UrlValidator

@Composable
fun DashboardScreen(
    appsState: UiState<List<ManagedApp>>,
    categoriesState: UiState<List<AppCategory>>,
    settings: UserSettings,
    isOnline: Boolean,
    isRefreshing: Boolean,
    userDisplayName: String?,
    userAccountLabel: String?,
    onRefresh: () -> Unit,
    onOpenUrl: (title: String, url: String, appId: String?) -> Unit,
    savedTabs: List<SavedBrowserTab> = emptyList(),
    onResumeTab: (SavedBrowserTab?) -> Unit = {},
    onRemoveSavedTab: (String) -> Unit = {},
    onClearSavedTabs: () -> Unit = {},
    onOpenAppDetails: (String) -> Unit,
    onEditApp: (ManagedApp) -> Unit = {},
    onDeleteApp: (ManagedApp) -> Unit = {},
    onToggleQuickAccess: (ManagedApp) -> Unit = {},
    onToggleLayout: (LayoutMode) -> Unit = {},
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
    val layoutMode = settings.resolvedLayout()
    val host = remember(settings.defaultHomeUrl) { UrlValidator.displayHost(settings.defaultHomeUrl) }

    var showProfileDialog by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var appPendingDelete by remember { mutableStateOf<ManagedApp?>(null) }

    LaunchedEffect(Unit) { visible = true }

    val quickAccessApps = remember(apps) {
        val pinned = apps.filter { it.pinnedQuickAccess }
        if (pinned.isNotEmpty()) pinned else apps.take(3)
    }

    val directUrlCandidate = remember(query) {
        val trimmed = query.trim()
        val lower = trimmed.lowercase()
        if (trimmed.isNotEmpty() && !trimmed.contains(' ') &&
            (trimmed.contains('.') || lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("[") || lower.startsWith("localhost"))
        ) {
            (UrlValidator.validateAndNormalize(trimmed) as? UrlValidationResult.Valid)?.normalizedUrl
        } else null
    }

    val filteredApps = remember(apps, selectedCategoryId, query) {
        val q = query.trim()
        apps.filter { app ->
            val catMatch = selectedCategoryId == null || app.categoryId == selectedCategoryId
            val textMatch = q.isEmpty() ||
                app.name.contains(q, ignoreCase = true) ||
                app.url.contains(q, ignoreCase = true) ||
                app.categoryName.contains(q, ignoreCase = true) ||
                (app.description?.contains(q, ignoreCase = true) == true)
            catMatch && textMatch
        }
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
        // 1. Header Bar: Logo + Cpanel Brand + Search + Refresh + Profile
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
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = userDisplayName ?: userAccountLabel ?: "Account profile",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // 2. Top Navigation Shortcuts Row (Panel / Apps / Domain / Hosting / Admin)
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

        // 3. Animated Server Machine GIF Hero Card (replaces Welcome Back banner)
        item(key = "server_gif_hero") {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(380)) + slideInVertically(tween(380)) { -18 }
            ) {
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
                        .clickable { onOpenUrl(host, settings.defaultHomeUrl, null) }
                        .padding(14.dp)
                        .testTag("dashboard_server_gif_hero")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(144.dp)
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

                        ServerMachineRackVisualizer(isOnline = isOnline, compact = true)

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HomeEndpointChip(
                                icon = Icons.Filled.Dns,
                                label = "cPanel :2083",
                                tint = Color(0xFFFF8811),
                                onClick = { onOpenUrl("cPanel", "https://$host:2083/", null) },
                                modifier = Modifier.weight(1f)
                            )
                            HomeEndpointChip(
                                icon = Icons.Filled.Mail,
                                label = "Webmail",
                                tint = Color(0xFF38BDF8),
                                onClick = { onOpenUrl("Webmail", "https://webmail.$host/", null) },
                                modifier = Modifier.weight(1f)
                            )
                            HomeEndpointChip(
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
        }

        // 4. Four Tinted Stat Cards Row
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
                    onClick = { onOpenUrl(host, settings.defaultHomeUrl, null) },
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

        // 6. System Online Status Pill
        item(key = "system_status") {
            val dotColor = if (isOnline) colors.onlineGreen else StatusOffline
            CpanelCard(
                modifier = Modifier.fillMaxWidth().testTag("system_status_bar"),
                cornerRadius = 15.dp,
                borderColor = dotColor.copy(alpha = 0.38f),
                backgroundColor = if (colors.isDark) Color(0xFF0E1B2B) else colors.cardSurface,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                onClick = { onOpenUrl(host, settings.defaultHomeUrl, null) }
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
                        text = "• $host",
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

        // 6.5 Recent Browser Tabs Section (Persisted across browser close & app exit)
        if (savedTabs.isNotEmpty()) {
            item(key = "recent_tabs_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tab,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Recent Browser Tabs (${savedTabs.size})",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
                            color = colors.textPrimary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        TextButton(
                            onClick = { onResumeTab(null) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("home_resume_all_tabs")
                        ) {
                            Text(
                                text = "Resume All",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.accentStart
                            )
                        }
                        TextButton(
                            onClick = onClearSavedTabs,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("home_clear_recent_tabs")
                        ) {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            item(key = "recent_tabs_row") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("home_recent_tabs_row")
                ) {
                    items(savedTabs, key = { "rtab_${it.id}" }) { tab ->
                        RecentSavedTabCard(
                            tab = tab,
                            onResume = { onResumeTab(tab) },
                            onRemove = { onRemoveSavedTab(tab.id) }
                        )
                    }
                }
            }
        }

        // 7. Error State Banner (if database stream reported error)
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

        // 8. ALL Apps & Full Apps Controls directly on Home Screen
        item(key = "home_all_apps_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "All Apps (${apps.size})",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Search, filter, grid/list & manage links",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                IconButton(
                    onClick = {
                        if (searchExpanded) {
                            query = ""
                            searchExpanded = false
                        } else {
                            searchExpanded = true
                        }
                    },
                    modifier = Modifier
                        .size(42.dp)
                        .testTag("home_apps_search_toggle")
                ) {
                    Icon(
                        imageVector = if (searchExpanded) Icons.Filled.Close else Icons.Filled.Search,
                        contentDescription = stringResource(R.string.action_search),
                        tint = colors.textPrimary
                    )
                }
                IconButton(
                    onClick = {
                        onToggleLayout(if (layoutMode == LayoutMode.LIST) LayoutMode.GRID else LayoutMode.LIST)
                    },
                    modifier = Modifier
                        .size(42.dp)
                        .testTag("home_apps_layout_toggle")
                ) {
                    Icon(
                        imageVector = if (layoutMode == LayoutMode.LIST) Icons.Filled.GridView else Icons.AutoMirrored.Filled.ViewList,
                        contentDescription = "Toggle grid or list layout",
                        tint = colors.textPrimary
                    )
                }
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.primaryButtonBrush)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .clickable(onClick = onNavigateAddApp)
                        .testTag("home_apps_add_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.action_add_app),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        if (searchExpanded) {
            item(key = "home_apps_search_bar") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_apps_search_input"),
                    placeholder = {
                        Text(
                            "Filter apps or type http:// / https:// / IP to open...",
                            color = colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = colors.textSecondary) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear", tint = colors.textSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            if (directUrlCandidate != null) {
                                onOpenUrl(UrlValidator.displayHost(directUrlCandidate), directUrlCandidate, null)
                            }
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.inputBg,
                        unfocusedContainerColor = colors.inputBg,
                        focusedBorderColor = colors.accentMid,
                        unfocusedBorderColor = colors.cardBorder,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    )
                )
            }
        }

        if (directUrlCandidate != null) {
            item(key = "home_direct_url_launch") {
                CpanelCard(
                    onClick = { onOpenUrl(UrlValidator.displayHost(directUrlCandidate), directUrlCandidate, null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_open_direct_url"),
                    borderColor = colors.accentMid,
                    contentPadding = PaddingValues(13.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.primaryButtonBrush),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.OpenInBrowser, null, tint = Color.White)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Open Link / IP in Browser",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.accentStart
                            )
                            Text(
                                text = directUrlCandidate,
                                fontFamily = MonoFontFamily,
                                fontSize = 12.sp,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.accentStart)
                    }
                }
            }
        }

        // Category Filter Pills directly on Home
        item(key = "home_category_filters") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item(key = "home_filter_all") {
                    FilterPill(
                        label = "All (${apps.size})",
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null },
                        testTag = "home_filter_pill_all"
                    )
                }
                items(categories, key = { "home_filter_${it.id}" }) { cat ->
                    val count = apps.count { it.categoryId == cat.id }
                    FilterPill(
                        label = "${cat.name} ($count)",
                        selected = selectedCategoryId == cat.id,
                        onClick = {
                            selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                        },
                        testTag = "home_filter_pill_${cat.slug}"
                    )
                }
            }
        }

        if (filteredApps.isEmpty() && appsState is UiState.Success) {
            item(key = "home_apps_empty") {
                EmptyStateCard(
                    icon = Icons.Filled.GridView,
                    title = if (query.isNotBlank()) "No matching apps" else "No apps in this category",
                    subtitle = if (query.isNotBlank()) {
                        "Tap the card above to open any URL or IP directly, or clear your search filter."
                    } else {
                        "Add your domain, hosting panel, server IP, or website to launch inside Cpanel."
                    },
                    actionLabel = stringResource(R.string.action_add_app),
                    onAction = onNavigateAddApp
                )
            }
        } else if (layoutMode == LayoutMode.LIST) {
            items(filteredApps, key = { "home_app_row_${it.id}" }) { app ->
                AppListRowCard(
                    app = app,
                    badgeHex = categoryColorMap[app.categoryId] ?: "#10B981",
                    onOpenApp = { onOpenUrl(app.name, app.url, app.id) },
                    onOpenDetails = { onOpenAppDetails(app.id) },
                    onEdit = { onEditApp(app) },
                    onTogglePin = { onToggleQuickAccess(app) },
                    onDelete = { appPendingDelete = app }
                )
            }
        } else {
            val pairedRows = filteredApps.chunked(2)
            items(pairedRows, key = { row -> "home_grid_" + row.joinToString("_") { it.id } }) { rowApps ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowApps.forEach { app ->
                        AppGridTileCard(
                            app = app,
                            badgeHex = categoryColorMap[app.categoryId] ?: "#10B981",
                            onOpenApp = { onOpenUrl(app.name, app.url, app.id) },
                            onOpenDetails = { onOpenAppDetails(app.id) },
                            onEdit = { onEditApp(app) },
                            onTogglePin = { onToggleQuickAccess(app) },
                            onDelete = { appPendingDelete = app },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowApps.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        item(key = "bottom_spacer") {
            Spacer(Modifier.height(14.dp))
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

    if (showProfileDialog) {
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            containerColor = colors.cardSurface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CpanelBrandLogo(size = 38.dp, cornerRadius = 10.dp, fontSize = 17.sp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Cpanel Account",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = userAccountLabel?.takeIf { it.isNotBlank() } ?: "salam864.shop",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            },
            text = {
                Text(
                    text = "Local Control Vault active with FormSubmit mail alerts. ${apps.size} app(s) and ${categories.size} category(ies) are active in your workspace.",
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
private fun HomeEndpointChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        modifier = modifier.defaultMinSize(minHeight = 60.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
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

@Composable
private fun RecentSavedTabCard(
    tab: SavedBrowserTab,
    onResume: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = LocalCpanelColors.current
    val shape = RoundedCornerShape(16.dp)
    Surface(
        onClick = onResume,
        shape = shape,
        color = if (tab.isActive) colors.cardElevated else colors.cardSurface,
        border = BorderStroke(
            width = if (tab.isActive) 1.4.dp else 1.dp,
            color = if (tab.isActive) Color(0xFF38BDF8).copy(alpha = 0.65f) else colors.cardBorder
        ),
        modifier = Modifier
            .width(214.dp)
            .testTag("recent_tab_card_${tab.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 11.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (tab.isActive) Color(0xFF0EA5E9).copy(alpha = 0.22f)
                        else colors.accentMid.copy(alpha = 0.16f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Language,
                    contentDescription = null,
                    tint = if (tab.isActive) Color(0xFF38BDF8) else colors.accentStart,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = tab.title.ifBlank { UrlValidator.displayHost(tab.url) },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (tab.isActive) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF0EA5E9).copy(alpha = 0.22f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "Last",
                                fontFamily = MonoFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF38BDF8)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = UrlValidator.displayHost(tab.url),
                    fontFamily = MonoFontFamily,
                    fontSize = 10.5.sp,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Remove recent tab",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
