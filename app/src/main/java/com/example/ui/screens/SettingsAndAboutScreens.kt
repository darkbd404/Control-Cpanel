package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AccentPreset
import com.example.data.model.LayoutMode
import com.example.data.model.UserSettings
import com.example.ui.components.AnimatedServerGif
import com.example.ui.components.CpanelBrandLogo
import com.example.ui.components.CpanelCard
import com.example.ui.components.CpanelTextField
import com.example.ui.components.CpanelToggleSwitch
import com.example.ui.components.CpanelTopBar
import com.example.ui.components.GlassOutlineButton
import com.example.ui.components.GradientActionButton
import com.example.ui.components.ServerMachineRackVisualizer
import com.example.ui.theme.BannerBlue
import com.example.ui.theme.BannerIndigo
import com.example.ui.theme.BannerPurple
import com.example.ui.theme.LocalCpanelColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.parseHexColor

@Composable
fun SettingsScreen(
    settings: UserSettings,
    userAccountLabel: String?,
    onBack: (() -> Unit)? = null,
    onDarkModeChange: (Boolean) -> Unit,
    onAccentPresetChange: (AccentPreset) -> Unit,
    onLayoutModeChange: (LayoutMode) -> Unit,
    onDefaultHomeUrlChange: (String) -> Unit,
    onJavascriptChange: (Boolean) -> Unit,
    onDomStorageChange: (Boolean) -> Unit,
    onDesktopModeChange: (Boolean) -> Unit,
    onBlockPopupsChange: (Boolean) -> Unit,
    onAdBlockChange: (Boolean) -> Unit = {},
    onHttpsOnlyChange: (Boolean) -> Unit,
    onSafeBrowsingChange: (Boolean) -> Unit,
    onAutoReloadChange: (Boolean) -> Unit,
    onFullScreenDefaultChange: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onOpenAbout: () -> Unit,
    onOpenMainDomain: () -> Unit,
    onNotificationEmailChange: (String) -> Unit = {},
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    var showHomeUrlDialog by remember { mutableStateOf(false) }
    var showNotifyEmailDialog by remember { mutableStateOf(false) }
    var showClearCacheDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportBackup(uri)
    }

    Column(modifier = modifier.fillMaxSize().testTag("settings_screen")) {
        CpanelTopBar(
            title = stringResource(R.string.screen_settings),
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // General & Appearance
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionTitle("General & Theme")
                    CpanelCard(cornerRadius = 18.dp, contentPadding = PaddingValues(0.dp)) {
                        Column {
                            SettingsToggleRow(
                                title = "Enable Dark Mode",
                                subtitle = "Deep navy control panel aesthetic",
                                checked = settings.darkModeEnabled,
                                onCheckedChange = onDarkModeChange,
                                testTag = "settings_dark_mode_switch"
                            )
                            HorizontalDivider(color = colors.subtleBorder)
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Text("Theme Accent Preset", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val activePreset = settings.resolvedAccent()
                                    AccentPreset.entries.forEach { preset ->
                                        val selected = preset == activePreset
                                        val swatch = parseHexColor(preset.previewHex)
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(13.dp))
                                                .background(if (selected) swatch.copy(alpha = 0.2f) else colors.cardElevated)
                                                .border(
                                                    width = if (selected) 1.6.dp else 1.dp,
                                                    color = if (selected) swatch else colors.cardBorder,
                                                    shape = RoundedCornerShape(13.dp)
                                                )
                                                .clickable { onAccentPresetChange(preset) }
                                                .padding(vertical = 10.dp)
                                                .testTag("settings_accent_${preset.name.lowercase()}"),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(swatch),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (selected) {
                                                    Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = preset.name.lowercase().replaceFirstChar { it.uppercase() },
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = colors.textPrimary
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = colors.subtleBorder)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("App Layout", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                    Text("Default Apps screen layout", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LayoutMode.entries.forEach { mode ->
                                        FilterPill(
                                            label = mode.label,
                                            selected = settings.resolvedLayout() == mode,
                                            onClick = { onLayoutModeChange(mode) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Browser Settings
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionTitle("In-App Browser Settings")
                    CpanelCard(cornerRadius = 18.dp, contentPadding = PaddingValues(0.dp)) {
                        Column {
                            SettingsClickableRow(
                                title = "Default Home Page",
                                value = settings.defaultHomeUrl,
                                isMono = true,
                                onClick = { showHomeUrlDialog = true },
                                testTag = "settings_home_url_row"
                            )
                            HorizontalDivider(color = colors.subtleBorder)
                            SettingsToggleRow(
                                title = "Enable JavaScript",
                                subtitle = "Required by modern control panels",
                                checked = settings.javascriptEnabled,
                                onCheckedChange = onJavascriptChange
                            )
                            HorizontalDivider(color = colors.subtleBorder)
                            SettingsToggleRow(
                                title = "DOM Storage & Sessions",
                                subtitle = "Stay signed in to hosting portals",
                                checked = settings.domStorageEnabled,
                                onCheckedChange = onDomStorageChange
                            )
                            HorizontalDivider(color = colors.subtleBorder)
                            SettingsToggleRow(
                                title = "Desktop Mode by Default",
                                subtitle = "Request full desktop dashboards",
                                checked = settings.desktopModeEnabled,
                                onCheckedChange = onDesktopModeChange
                            )
                            HorizontalDivider(color = colors.subtleBorder)
                            SettingsToggleRow(
                                title = "Full-Screen Browsing Default",
                                subtitle = "Hide top & bottom bars on launch",
                                checked = settings.fullScreenBrowserDefault,
                                onCheckedChange = onFullScreenDefaultChange
                            )
                            HorizontalDivider(color = colors.subtleBorder)
                            SettingsToggleRow(
                                title = "Auto Reload on Reconnect",
                                subtitle = "Refresh web tabs when network returns",
                                checked = settings.autoReloadEnabled,
                                onCheckedChange = onAutoReloadChange
                            )
                        }
                    }
                }
            }

            // Security Settings
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionTitle("Security & Privacy")
                    CpanelCard(cornerRadius = 18.dp, contentPadding = PaddingValues(0.dp)) {
                        Column {
                            SettingsToggleRow(
                                title = "HTTPS-Only Mode",
                                subtitle = "Auto-upgrade http:// links to https://",
                                checked = settings.httpsOnlyEnabled,
                                onCheckedChange = onHttpsOnlyChange,
                                testTag = "settings_https_only_switch"
                            )
                            HorizontalDivider(color = colors.subtleBorder)
                            SettingsToggleRow(
                                title = "Block Unrequested Popups",
                                subtitle = "Allow login popups while blocking ad popups",
                                checked = settings.blockPopupsEnabled,
                                onCheckedChange = onBlockPopupsChange
                            )
                            HorizontalDivider(color = colors.subtleBorder)
                            SettingsToggleRow(
                                title = "Built-in Ad Blocker",
                                subtitle = "Block ad networks, banners, and ad trackers",
                                checked = settings.adBlockEnabled,
                                onCheckedChange = onAdBlockChange,
                                testTag = "settings_ad_block_switch"
                            )
                            HorizontalDivider(color = colors.subtleBorder)
                            SettingsToggleRow(
                                title = "WebView Safe Browsing",
                                subtitle = "Protect against unsafe pages",
                                checked = settings.safeBrowsingEnabled,
                                onCheckedChange = onSafeBrowsingChange
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    GlassOutlineButton(
                        text = "Clear Browser Cache & Cookies",
                        icon = Icons.Filled.DeleteSweep,
                        onClick = { showClearCacheDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "settings_clear_cache_button"
                    )
                }
            }

            // Panel Info & Cloud Account
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionTitle("Panel Info")
                    CpanelCard(cornerRadius = 18.dp, contentPadding = PaddingValues(0.dp)) {
                        Column {
                            SettingsInfoRow("Version", stringResource(R.string.app_version_number))
                            HorizontalDivider(color = colors.subtleBorder)
                            SettingsClickableRow(
                                title = "Your Domain",
                                value = UserSettings.DEFAULT_MAIN_DOMAIN,
                                isMono = true,
                                onClick = onOpenMainDomain
                            )
                            HorizontalDivider(color = colors.subtleBorder)
                            SettingsInfoRow("Account", userAccountLabel ?: "Cpanel Member")
                            HorizontalDivider(color = colors.subtleBorder)
                            SettingsClickableRow(
                                title = "FormSubmit Receiver Mail",
                                value = settings.notificationEmail,
                                isMono = true,
                                onClick = { showNotifyEmailDialog = true },
                                testTag = "settings_formsubmit_email_row"
                            )
                            HorizontalDivider(color = colors.subtleBorder)
                            SettingsInfoRow("Storage", "Encrypted Local Vault + FormSubmit")
                        }
                    }
                }
            }

            // Backup, About & Sign Out
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionTitle("Backup & Account")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassOutlineButton(
                            text = "Export JSON",
                            icon = Icons.Filled.Upload,
                            onClick = { exportLauncher.launch("cpanel-backup.json") },
                            modifier = Modifier.weight(1f),
                            testTag = "settings_export_backup_button"
                        )
                        GlassOutlineButton(
                            text = "Import JSON",
                            icon = Icons.Filled.Download,
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f),
                            testTag = "settings_import_backup_button"
                        )
                    }
                    GlassOutlineButton(
                        text = stringResource(R.string.screen_about),
                        icon = Icons.Filled.Info,
                        onClick = onOpenAbout,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "settings_about_button"
                    )
                    GlassOutlineButton(
                        text = stringResource(R.string.auth_sign_out),
                        icon = Icons.AutoMirrored.Filled.Logout,
                        onClick = { showSignOutDialog = true },
                        contentColor = colors.dangerRed,
                        borderColor = colors.dangerRed.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "settings_sign_out_button"
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showNotifyEmailDialog) {
        var draftMail by remember { mutableStateOf(settings.notificationEmail) }
        AlertDialog(
            onDismissRequest = { showNotifyEmailDialog = false },
            containerColor = colors.cardSurface,
            title = { Text("FormSubmit Receiver Email", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Sign-up alerts, login alerts, and password reset codes are delivered to this address via FormSubmit.co.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    CpanelTextField(
                        value = draftMail,
                        onValueChange = { draftMail = it },
                        label = "Receiver Gmail",
                        placeholder = UserSettings.DEFAULT_FORM_RECEIVER_EMAIL,
                        leadingIcon = Icons.Filled.Language
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onNotificationEmailChange(draftMail)
                    showNotifyEmailDialog = false
                }) {
                    Text("Save", color = colors.accentStart, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotifyEmailDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }

    if (showHomeUrlDialog) {
        var draftUrl by remember { mutableStateOf(settings.defaultHomeUrl) }
        AlertDialog(
            onDismissRequest = { showHomeUrlDialog = false },
            containerColor = colors.cardSurface,
            title = { Text("Default Home Page", color = colors.textPrimary) },
            text = {
                CpanelTextField(
                    value = draftUrl,
                    onValueChange = { draftUrl = it },
                    label = "Homepage URL",
                    placeholder = UserSettings.DEFAULT_MAIN_DOMAIN,
                    leadingIcon = Icons.Filled.Home
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDefaultHomeUrlChange(draftUrl)
                    showHomeUrlDialog = false
                }) {
                    Text("Save", color = colors.accentStart, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showHomeUrlDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }

    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            containerColor = colors.cardSurface,
            title = { Text("Clear browser data?", color = colors.textPrimary) },
            text = {
                Text(
                    "This clears WebView cache, browsing history, cookies, and web storage. Your saved Cpanel apps and categories are unaffected.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onClearCache()
                    showClearCacheDialog = false
                }) {
                    Text("Clear", color = colors.accentStart, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = colors.cardSurface,
            title = { Text("Lock Cpanel Vault?", color = colors.textPrimary) },
            text = {
                Text(
                    "Your saved apps, domains, categories, and recent tabs remain safely stored. Unlock anytime with your Passkey or Fingerprint.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSignOutDialog = false
                    onSignOut()
                }) {
                    Text(stringResource(R.string.auth_sign_out), color = colors.dangerRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = Color(0xFF93C5FD),
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    val colors = LocalCpanelColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        Spacer(Modifier.width(10.dp))
        CpanelToggleSwitch(checked = checked, onCheckedChange = onCheckedChange, testTag = testTag)
    }
}

@Composable
private fun SettingsInfoRow(label: String, value: String) {
    val colors = LocalCpanelColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SettingsClickableRow(
    title: String,
    value: String,
    isMono: Boolean = false,
    onClick: () -> Unit,
    testTag: String? = null
) {
    val colors = LocalCpanelColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                fontFamily = if (isMono) MonoFontFamily else null,
                fontSize = if (isMono) 12.sp else 13.sp,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.textMuted)
    }
}

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenMainDomain: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("about_screen")
    ) {
        // Decorative flowing purple-blue wave at bottom matching screenshot #8
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .align(Alignment.BottomCenter)
        ) {
            val backWave = Path().apply {
                moveTo(0f, size.height * 0.45f)
                cubicTo(
                    size.width * 0.25f, size.height * 0.05f,
                    size.width * 0.72f, size.height * 0.78f,
                    size.width, size.height * 0.30f
                )
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(
                path = backWave,
                brush = Brush.horizontalGradient(
                    listOf(BannerBlue.copy(alpha = 0.28f), BannerIndigo.copy(alpha = 0.42f), BannerPurple.copy(alpha = 0.45f))
                )
            )
            val frontWave = Path().apply {
                moveTo(0f, size.height * 0.68f)
                cubicTo(
                    size.width * 0.36f, size.height * 0.28f,
                    size.width * 0.66f, size.height * 0.96f,
                    size.width, size.height * 0.56f
                )
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(
                path = frontWave,
                brush = Brush.horizontalGradient(
                    listOf(BannerPurple.copy(alpha = 0.55f), BannerIndigo.copy(alpha = 0.65f), BannerBlue.copy(alpha = 0.45f))
                )
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            CpanelTopBar(title = stringResource(R.string.screen_about), onBack = onBack)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(106.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .border(1.5.dp, Color(0xFF38BDF8).copy(alpha = 0.45f), RoundedCornerShape(26.dp))
                    ) {
                        AnimatedServerGif(
                            gifResId = R.raw.gif_server_node,
                            fallbackResId = R.drawable.img_server_node_core,
                            contentDescription = "Cpanel animated server node",
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                        ) {
                            CpanelBrandLogo(size = 34.dp, cornerRadius = 10.dp, fontSize = 16.sp)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.brand_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.brand_tagline),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.accentStart,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.about_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))
                    ServerMachineRackVisualizer(isOnline = true, compact = true)
                    Spacer(Modifier.height(18.dp))

                    CpanelCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 20.dp,
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            AboutFeatureBullet("Unlimited Custom Apps & Categories")
                            AboutFeatureBullet("100% Integrated In-App WebView Browser")
                            AboutFeatureBullet("HTTPS Validation & Secure Cloud Sync")
                            AboutFeatureBullet("Domain, Hosting & Admin Control Hub")
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    GradientActionButton(
                        text = "Visit salam864.shop",
                        icon = Icons.Filled.OpenInBrowser,
                        onClick = onOpenMainDomain,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "about_open_domain_button"
                    )

                    Spacer(Modifier.height(26.dp))
                    Text(
                        text = stringResource(R.string.brand_subtitle),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Version ${stringResource(R.string.app_version_number)} • ${stringResource(R.string.about_footer_made)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(48.dp))
                }
            }
        }
    }
}

@Composable
private fun AboutFeatureBullet(text: String) {
    val colors = LocalCpanelColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = colors.onlineGreen,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(text = text, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
    }
}

private data class HubTileItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val tag: String,
    val onClick: () -> Unit
)

@Composable
fun MoreHubScreen(
    totalApps: Int,
    totalCategories: Int,
    onNavigateDomains: () -> Unit,
    onNavigateHosting: () -> Unit,
    onNavigateAdmin: () -> Unit,
    onNavigateCategories: () -> Unit,
    onNavigateSearch: () -> Unit,
    onNavigateAddApp: () -> Unit,
    onNavigateSettings: () -> Unit,
    onNavigateAbout: () -> Unit,
    onOpenMainDomain: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    val items = listOf(
        HubTileItem("Domain Manager", "salam864.shop & DNS", Icons.Filled.Language, Color(0xFF10B981), "hub_domains", onNavigateDomains),
        HubTileItem("Hosting Manager", "cPanel, WHM & servers", Icons.Filled.Dns, Color(0xFF0EA5E9), "hub_hosting", onNavigateHosting),
        HubTileItem("Admin Panel", "Reorder & shortcuts", Icons.Filled.AdminPanelSettings, colors.accentStart, "hub_admin", onNavigateAdmin),
        HubTileItem("Categories", "$totalCategories active", Icons.Filled.Folder, Color(0xFFF59E0B), "hub_categories", onNavigateCategories),
        HubTileItem("Add Custom App", "$totalApps saved apps", Icons.Filled.AddCircle, Color(0xFFA855F7), "hub_add_app", onNavigateAddApp),
        HubTileItem("Search & Browse", "Find app or open URL", Icons.Filled.Search, Color(0xFF38BDF8), "hub_search", onNavigateSearch),
        HubTileItem("WebView Portal", "Open salam864.shop", Icons.Filled.OpenInBrowser, Color(0xFF6366F1), "hub_portal", onOpenMainDomain),
        HubTileItem("Settings", "Theme & WebView", Icons.Filled.Settings, Color(0xFF94A3B8), "hub_settings", onNavigateSettings),
        HubTileItem("About Cpanel", "Version 1.0.0", Icons.Filled.Info, Color(0xFF22C55E), "hub_about", onNavigateAbout),
    )

    Column(modifier = modifier.fillMaxSize().testTag("more_hub_screen")) {
        CpanelTopBar(
            title = stringResource(R.string.screen_more),
            subtitle = "Every tool in one control panel"
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 154.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(items, key = { it.tag }) { tile ->
                Surface(
                    onClick = tile.onClick,
                    shape = RoundedCornerShape(20.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, tile.accent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag(tile.tag)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(tile.accent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(tile.icon, contentDescription = tile.title, tint = tile.accent, modifier = Modifier.size(24.dp))
                        }
                        Column {
                            Text(
                                text = tile.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tile.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
