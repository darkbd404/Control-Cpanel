package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppCategory
import com.example.data.model.ManagedApp
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CpanelCard
import com.example.ui.components.CpanelTopBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassOutlineButton
import com.example.ui.components.GradientActionButton
import com.example.ui.components.ManagedAppIcon
import com.example.ui.components.resolveIconVector
import com.example.ui.theme.LocalCpanelColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.parseHexColor
import com.example.util.UrlValidator

@Composable
fun AppDetailsScreen(
    app: ManagedApp?,
    categories: List<AppCategory>,
    onBack: () -> Unit,
    onOpenApp: (ManagedApp) -> Unit,
    onEditApp: (ManagedApp) -> Unit,
    onDeleteApp: (ManagedApp) -> Unit,
    onChangeCategory: (ManagedApp, AppCategory) -> Unit,
    onToggleQuickAccess: (ManagedApp) -> Unit,
    onCopiedToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("app_details_screen")
    ) {
        CpanelTopBar(
            title = stringResource(R.string.screen_app_details),
            onBack = onBack,
            actions = {
                if (app != null) {
                    IconButton(
                        onClick = { onEditApp(app) },
                        modifier = Modifier.size(48.dp).testTag("details_top_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.action_edit_app),
                            tint = colors.textPrimary
                        )
                    }
                }
            }
        )

        if (app == null) {
            Box(modifier = Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Filled.Language,
                    title = "App not found",
                    subtitle = "This app may have been deleted.",
                    actionLabel = "Go Back",
                    onAction = onBack
                )
            }
            return
        }

        val catColorHex = categories.firstOrNull { it.id == app.categoryId }?.colorHex ?: "#0EA5E9"
        val isHttps = UrlValidator.isSecureHttps(app.url)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero info card (matching screenshot #4)
                CpanelCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ManagedAppIcon(app = app, size = 76.dp, cornerRadius = 20.dp)
                            Spacer(Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.name,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CategoryBadge(label = app.categoryName, colorHex = catColorHex)
                                    if (app.openCount > 0) {
                                        Text(
                                            text = "${app.openCount} opens",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textMuted
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = colors.subtleBorder)

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = app.url,
                                fontFamily = MonoFontFamily,
                                fontSize = 12.5.sp,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = null,
                                tint = parseHexColor(catColorHex),
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = app.categoryName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (isHttps) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                contentDescription = null,
                                tint = if (isHttps) colors.onlineGreen else StatusOffline,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isHttps) "HTTPS" else "HTTP",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isHttps) colors.onlineGreen else StatusOffline
                            )
                        }

                        if (!app.description.isNullOrBlank()) {
                            HorizontalDivider(color = colors.subtleBorder)
                            Text(
                                text = app.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                // Primary Open App (WebView) button
                GradientActionButton(
                    text = stringResource(R.string.action_open_app),
                    icon = Icons.Filled.OpenInBrowser,
                    onClick = { onOpenApp(app) },
                    modifier = Modifier.fillMaxWidth(),
                    height = 54.dp,
                    testTag = "details_open_app_button"
                )

                // Copy URL button
                GlassOutlineButton(
                    text = stringResource(R.string.action_copy_url),
                    icon = Icons.Filled.ContentCopy,
                    onClick = {
                        clipboard.setText(AnnotatedString(app.url))
                        onCopiedToast("Copied ${app.url}")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "details_copy_url_button"
                )

                // Actions Card (matching screenshot #4)
                Text(
                    text = "Actions",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                )

                CpanelCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        DetailActionRow(
                            icon = Icons.Filled.Edit,
                            iconTint = Color(0xFF38BDF8),
                            label = stringResource(R.string.action_edit_app),
                            onClick = { onEditApp(app) },
                            testTag = "details_action_edit"
                        )
                        HorizontalDivider(color = colors.subtleBorder)
                        DetailActionRow(
                            icon = Icons.Filled.PushPin,
                            iconTint = colors.accentStart,
                            label = if (app.pinnedQuickAccess) "Unpin from Quick Access" else "Pin to Quick Access",
                            onClick = { onToggleQuickAccess(app) },
                            testTag = "details_action_pin"
                        )
                        HorizontalDivider(color = colors.subtleBorder)
                        DetailActionRow(
                            icon = Icons.Filled.Folder,
                            iconTint = Color(0xFFFBBF24),
                            label = stringResource(R.string.action_change_category),
                            onClick = { showCategoryDialog = true },
                            testTag = "details_action_category"
                        )
                        HorizontalDivider(color = colors.subtleBorder)
                        DetailActionRow(
                            icon = Icons.Filled.Delete,
                            iconTint = colors.dangerRed,
                            label = stringResource(R.string.action_delete_app),
                            labelColor = colors.dangerRed,
                            onClick = { showDeleteDialog = true },
                            testTag = "details_action_delete"
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))
            }
        }

        if (showDeleteDialog) {
            DeleteAppConfirmDialog(
                appName = app.name,
                onConfirm = {
                    showDeleteDialog = false
                    onDeleteApp(app)
                },
                onDismiss = { showDeleteDialog = false }
            )
        }

        if (showCategoryDialog) {
            AlertDialog(
                onDismissRequest = { showCategoryDialog = false },
                containerColor = colors.cardSurface,
                title = { Text("Change Category", color = colors.textPrimary) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        categories.forEach { cat ->
                            val isCurrent = cat.id == app.categoryId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onChangeCategory(app, cat)
                                        showCategoryDialog = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = resolveIconVector(cat.iconKey),
                                    contentDescription = null,
                                    tint = parseHexColor(cat.colorHex),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected",
                                        tint = colors.accentStart,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showCategoryDialog = false }) {
                        Text("Close", color = colors.textSecondary)
                    }
                }
            )
        }
    }
}

@Composable
private fun DetailActionRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    labelColor: Color = LocalCpanelColors.current.textPrimary,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = labelColor
        )
    }
}
