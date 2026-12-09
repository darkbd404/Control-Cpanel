package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppCategory
import com.example.data.model.LayoutMode
import com.example.data.model.ManagedApp
import com.example.data.model.UiState
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CpanelCard
import com.example.ui.components.CpanelTopBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ManagedAppIcon
import com.example.ui.theme.LocalCpanelColors
import com.example.ui.theme.MonoFontFamily
import com.example.util.UrlValidator

@Composable
fun AppsScreen(
    appsState: UiState<List<ManagedApp>>,
    categories: List<AppCategory>,
    layoutMode: LayoutMode,
    initialCategoryId: String? = null,
    onBack: (() -> Unit)? = null,
    onToggleLayout: (LayoutMode) -> Unit,
    onAddApp: () -> Unit,
    onOpenApp: (ManagedApp) -> Unit,
    onOpenDetails: (ManagedApp) -> Unit,
    onEditApp: (ManagedApp) -> Unit,
    onDeleteApp: (ManagedApp) -> Unit,
    onOpenGlobalSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    val allApps = (appsState as? UiState.Success)?.data.orEmpty()
    val categoryColorMap = remember(categories) { categories.associate { it.id to it.colorHex } }

    var selectedCategoryId by remember(initialCategoryId) { mutableStateOf(initialCategoryId) }
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var appPendingDelete by remember { mutableStateOf<ManagedApp?>(null) }

    val filteredApps = remember(allApps, selectedCategoryId, query) {
        allApps.filter { app ->
            val catMatch = selectedCategoryId == null || app.categoryId == selectedCategoryId
            val q = query.trim()
            val textMatch = q.isEmpty() ||
                app.name.contains(q, ignoreCase = true) ||
                app.url.contains(q, ignoreCase = true) ||
                app.categoryName.contains(q, ignoreCase = true) ||
                (app.description?.contains(q, ignoreCase = true) == true)
            catMatch && textMatch
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("apps_screen")
    ) {
        CpanelTopBar(
            title = stringResource(R.string.screen_apps),
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = {
                        if (searchExpanded) {
                            query = ""
                            searchExpanded = false
                        } else {
                            searchExpanded = true
                        }
                    },
                    modifier = Modifier.size(44.dp).testTag("apps_search_toggle")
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
                    modifier = Modifier.size(44.dp).testTag("apps_layout_toggle")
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
                        .clickable(onClick = onAddApp)
                        .testTag("apps_add_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.action_add_app),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
        )

        AnimatedVisibility(visible = searchExpanded) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("apps_inline_search_input"),
                placeholder = { Text("Filter by name, domain, or category...", color = colors.textMuted) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = colors.textSecondary) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear", tint = colors.textSecondary)
                        }
                    } else {
                        TextButton(onClick = onOpenGlobalSearch) {
                            Text("All", color = colors.accentStart, fontSize = 12.sp)
                        }
                    }
                },
                singleLine = true,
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

        // Category Filter Pills
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            item(key = "filter_all") {
                FilterPill(
                    label = "All (${allApps.size})",
                    selected = selectedCategoryId == null,
                    onClick = { selectedCategoryId = null },
                    testTag = "filter_pill_all"
                )
            }
            items(categories, key = { "filter_${it.id}" }) { cat ->
                val count = allApps.count { it.categoryId == cat.id }
                FilterPill(
                    label = "${cat.name} ($count)",
                    selected = selectedCategoryId == cat.id,
                    onClick = {
                        selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                    },
                    testTag = "filter_pill_${cat.slug}"
                )
            }
        }

        when (appsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accentMid)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        icon = Icons.Filled.Info,
                        title = "Could not load apps",
                        subtitle = appsState.message
                    )
                }
            }
            is UiState.Success -> {
                if (filteredApps.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.TopCenter) {
                        EmptyStateCard(
                            icon = Icons.Filled.GridView,
                            title = if (query.isNotBlank()) "No matching apps" else "No apps in this category",
                            subtitle = if (query.isNotBlank()) "Try a different keyword or clear the filter." else "Add a custom website or app to manage it inside Cpanel.",
                            actionLabel = stringResource(R.string.action_add_app),
                            onAction = onAddApp,
                            modifier = Modifier.padding(top = 28.dp)
                        )
                    }
                } else {
                    AnimatedContent(
                        targetState = layoutMode,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "apps_layout_switch",
                        modifier = Modifier.fillMaxSize()
                    ) { mode ->
                        if (mode == LayoutMode.LIST) {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filteredApps, key = { it.id }) { app ->
                                    AppListRowCard(
                                        app = app,
                                        badgeHex = categoryColorMap[app.categoryId] ?: "#10B981",
                                        onOpenApp = { onOpenApp(app) },
                                        onOpenDetails = { onOpenDetails(app) },
                                        onEdit = { onEditApp(app) },
                                        onDelete = { appPendingDelete = app }
                                    )
                                }
                                item { Spacer(Modifier.height(12.dp)) }
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 156.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filteredApps, key = { it.id }) { app ->
                                    AppGridTileCard(
                                        app = app,
                                        badgeHex = categoryColorMap[app.categoryId] ?: "#10B981",
                                        onOpenApp = { onOpenApp(app) },
                                        onOpenDetails = { onOpenDetails(app) },
                                        onEdit = { onEditApp(app) },
                                        onDelete = { appPendingDelete = app }
                                    )
                                }
                            }
                        }
                    }
                }
            }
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
fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val colors = LocalCpanelColors.current
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .background(
                if (selected) colors.primaryButtonBrush
                else Brush.horizontalGradient(listOf(colors.cardElevated, colors.cardSurface))
            )
            .border(
                width = 1.dp,
                color = if (selected) Color.White.copy(alpha = 0.25f) else colors.cardBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) Color.White else colors.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
fun AppListRowCard(
    app: ManagedApp,
    badgeHex: String,
    onOpenApp: () -> Unit,
    onOpenDetails: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTogglePin: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    CpanelCard(
        onClick = onOpenApp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_row_${app.id}"),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(start = 12.dp, top = 11.dp, bottom = 11.dp, end = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ManagedAppIcon(app = app, size = 48.dp, cornerRadius = 14.dp)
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
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(38.dp).testTag("app_menu_${app.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Options for ${app.name}",
                        tint = colors.textMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
                AppOverflowMenu(
                    expanded = menuExpanded,
                    isPinned = app.pinnedQuickAccess,
                    onDismiss = { menuExpanded = false },
                    onOpen = onOpenApp,
                    onDetails = onOpenDetails,
                    onEdit = onEdit,
                    onTogglePin = onTogglePin,
                    onDelete = onDelete
                )
            }
            IconButton(
                onClick = onOpenDetails,
                modifier = Modifier.size(38.dp).testTag("app_details_btn_${app.id}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "App details",
                    tint = colors.textSecondary
                )
            }
        }
    }
}

@Composable
fun AppGridTileCard(
    app: ManagedApp,
    badgeHex: String,
    onOpenApp: () -> Unit,
    onOpenDetails: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTogglePin: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        onClick = onOpenApp,
        shape = RoundedCornerShape(20.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_grid_${app.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Options for ${app.name}",
                        tint = colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                AppOverflowMenu(
                    expanded = menuExpanded,
                    isPinned = app.pinnedQuickAccess,
                    onDismiss = { menuExpanded = false },
                    onOpen = onOpenApp,
                    onDetails = onOpenDetails,
                    onEdit = onEdit,
                    onTogglePin = onTogglePin,
                    onDelete = onDelete
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(4.dp))
                ManagedAppIcon(app = app, size = 56.dp, cornerRadius = 16.dp)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = app.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                CategoryBadge(label = app.categoryName, colorHex = badgeHex)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = UrlValidator.displayHost(app.url),
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun AppOverflowMenu(
    expanded: Boolean,
    isPinned: Boolean = false,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onDetails: () -> Unit,
    onEdit: () -> Unit,
    onTogglePin: (() -> Unit)? = null,
    onDelete: () -> Unit
) {
    val colors = LocalCpanelColors.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated
    ) {
        DropdownMenuItem(
            text = { Text("Open in WebView", color = colors.textPrimary) },
            leadingIcon = { Icon(Icons.Filled.OpenInBrowser, null, tint = colors.accentStart) },
            onClick = { onDismiss(); onOpen() }
        )
        DropdownMenuItem(
            text = { Text("App Details", color = colors.textPrimary) },
            leadingIcon = { Icon(Icons.Filled.Info, null, tint = colors.textSecondary) },
            onClick = { onDismiss(); onDetails() }
        )
        DropdownMenuItem(
            text = { Text("Edit App", color = colors.textPrimary) },
            leadingIcon = { Icon(Icons.Filled.Edit, null, tint = Color(0xFF38BDF8)) },
            onClick = { onDismiss(); onEdit() }
        )
        if (onTogglePin != null) {
            DropdownMenuItem(
                text = { Text(if (isPinned) "Unpin Quick Access" else "Pin to Quick Access", color = colors.textPrimary) },
                leadingIcon = { Icon(Icons.Filled.PushPin, null, tint = if (isPinned) Color(0xFFF59E0B) else colors.textSecondary) },
                onClick = { onDismiss(); onTogglePin() }
            )
        }
        DropdownMenuItem(
            text = { Text("Delete App", color = colors.dangerRed) },
            leadingIcon = { Icon(Icons.Filled.Delete, null, tint = colors.dangerRed) },
            onClick = { onDismiss(); onDelete() }
        )
    }
}

@Composable
fun DeleteAppConfirmDialog(
    appName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalCpanelColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text("Delete \"$appName\"?") },
        text = { Text("This app shortcut will be removed from your Cpanel dashboard and cloud workspace.") },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("confirm_delete_app")) {
                Text("Delete", color = colors.dangerRed, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )
}
