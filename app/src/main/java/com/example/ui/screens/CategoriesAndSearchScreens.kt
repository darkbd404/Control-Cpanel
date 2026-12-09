package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppCategory
import com.example.data.model.ManagedApp
import com.example.data.model.StarterCatalog
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CpanelCard
import com.example.ui.components.CpanelTextField
import com.example.ui.components.CpanelTopBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientActionButton
import com.example.ui.components.ManagedAppIcon
import com.example.ui.components.resolveIconVector
import com.example.ui.theme.LocalCpanelColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.parseHexColor
import com.example.util.UrlValidationResult
import com.example.util.UrlValidator

@Composable
fun CategoriesScreen(
    categories: List<AppCategory>,
    apps: List<ManagedApp>,
    onBack: () -> Unit,
    onSelectCategory: (AppCategory) -> Unit,
    onCreateCategory: (name: String, colorHex: String, iconKey: String) -> Unit,
    onUpdateCategory: (category: AppCategory, name: String, colorHex: String, iconKey: String) -> Unit,
    onDeleteCategory: (AppCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<AppCategory?>(null) }
    var deletingCategory by remember { mutableStateOf<AppCategory?>(null) }

    Column(modifier = modifier.fillMaxSize().testTag("categories_screen")) {
        CpanelTopBar(
            title = stringResource(R.string.screen_categories),
            subtitle = "${categories.size} category(ies) • unlimited custom support",
            onBack = onBack,
            actions = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.primaryButtonBrush)
                        .clickable { showCreateDialog = true }
                        .testTag("add_category_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add category", tint = Color.White)
                }
                Spacer(Modifier.width(6.dp))
            }
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (categories.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Folder,
                        title = "No categories yet",
                        subtitle = "Create categories like Domain, Hosting, Billing, or Social to organize apps.",
                        actionLabel = "Create Category",
                        onAction = { showCreateDialog = true }
                    )
                }
            } else {
                items(categories, key = { it.id }) { cat ->
                    val count = apps.count { it.categoryId == cat.id }
                    val accent = parseHexColor(cat.colorHex)
                    CpanelCard(
                        onClick = { onSelectCategory(cat) },
                        modifier = Modifier.fillMaxWidth().testTag("category_card_${cat.id}"),
                        cornerRadius = 18.dp,
                        borderColor = accent.copy(alpha = 0.36f),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(accent.copy(alpha = 0.2f))
                                    .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(13.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = resolveIconVector(cat.iconKey),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$count app${if (count == 1) "" else "s"} • tap to view",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            IconButton(
                                onClick = { editingCategory = cat },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(Icons.Filled.Edit, "Edit ${cat.name}", tint = Color(0xFF38BDF8), modifier = Modifier.size(19.dp))
                            }
                            IconButton(
                                onClick = { deletingCategory = cat },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(Icons.Filled.Delete, "Delete ${cat.name}", tint = colors.dangerRed, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                GradientActionButton(
                    text = "Create Custom Category",
                    icon = Icons.Filled.Add,
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    if (showCreateDialog) {
        CategoryEditorDialog(
            title = "New Category",
            initialName = "",
            initialColor = "#10B981",
            initialIcon = "folder",
            confirmLabel = "Create",
            onConfirm = { name, color, icon ->
                onCreateCategory(name, color, icon)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    editingCategory?.let { cat ->
        CategoryEditorDialog(
            title = "Edit Category",
            initialName = cat.name,
            initialColor = cat.colorHex,
            initialIcon = cat.iconKey,
            confirmLabel = "Update",
            onConfirm = { name, color, icon ->
                onUpdateCategory(cat, name, color, icon)
                editingCategory = null
            },
            onDismiss = { editingCategory = null }
        )
    }

    deletingCategory?.let { cat ->
        val linkedCount = apps.count { it.categoryId == cat.id }
        AlertDialog(
            onDismissRequest = { deletingCategory = null },
            containerColor = colors.cardSurface,
            title = { Text("Delete \"${cat.name}\"?", color = colors.textPrimary) },
            text = {
                Text(
                    text = if (linkedCount > 0) {
                        "$linkedCount app(s) in this category will be safely moved to another category."
                    } else {
                        "This empty category will be permanently deleted."
                    },
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteCategory(cat)
                    deletingCategory = null
                }) {
                    Text("Delete", color = colors.dangerRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCategory = null }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun CategoryEditorDialog(
    title: String,
    initialName: String,
    initialColor: String,
    initialIcon: String,
    confirmLabel: String,
    onConfirm: (name: String, colorHex: String, iconKey: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalCpanelColors.current
    var name by remember { mutableStateOf(initialName) }
    var colorHex by remember { mutableStateOf(initialColor) }
    var iconKey by remember { mutableStateOf(initialIcon) }
    val catIcons = remember { listOf("domain", "hosting", "social", "email", "server", "folder", "cloud", "code", "store", "analytics", "shield", "terminal", "link") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        title = { Text(title, color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CpanelTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = "Category Name",
                    placeholder = "e.g. Cloud VPS",
                    testTag = "category_dialog_name_input"
                )
                Text("Badge Color", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(StarterCatalog.availableColorHexes) { hex ->
                        ColorSwatchDot(
                            hex = hex,
                            selected = colorHex.equals(hex, ignoreCase = true),
                            onClick = { colorHex = hex }
                        )
                    }
                }
                Text("Icon", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(catIcons) { key ->
                        val selected = iconKey == key
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) parseHexColor(colorHex) else colors.cardElevated)
                                .border(1.dp, if (selected) Color.White else colors.cardBorder, RoundedCornerShape(10.dp))
                                .clickable { iconKey = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = resolveIconVector(key),
                                contentDescription = key,
                                tint = if (selected) Color.White else colors.textSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.trim().isNotEmpty()) onConfirm(name.trim(), colorHex, iconKey) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("category_dialog_confirm")
            ) {
                Text(confirmLabel, color = colors.accentStart, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun SearchScreen(
    apps: List<ManagedApp>,
    categories: List<AppCategory>,
    onBack: () -> Unit,
    onOpenUrl: (title: String, url: String, appId: String?) -> Unit,
    onOpenDetails: (ManagedApp) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    val colorMap = remember(categories) { categories.associate { it.id to it.colorHex } }

    var query by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }

    val directUrlCandidate = remember(query) {
        val trimmed = query.trim()
        val lower = trimmed.lowercase()
        if (!trimmed.contains(' ') && (trimmed.contains('.') || lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("[") || lower.startsWith("localhost"))) {
            (UrlValidator.validateAndNormalize(trimmed) as? UrlValidationResult.Valid)?.normalizedUrl
        } else null
    }

    val results = remember(apps, query, selectedCategoryId) {
        val q = query.trim()
        apps.filter { app ->
            val catOk = selectedCategoryId == null || app.categoryId == selectedCategoryId
            val textOk = q.isEmpty() ||
                app.name.contains(q, ignoreCase = true) ||
                app.url.contains(q, ignoreCase = true) ||
                app.categoryName.contains(q, ignoreCase = true) ||
                (app.description?.contains(q, ignoreCase = true) == true)
            catOk && textOk
        }
    }

    Column(modifier = modifier.fillMaxSize().testTag("search_screen")) {
        CpanelTopBar(
            title = stringResource(R.string.screen_search),
            subtitle = "Search apps or open any website URL",
            onBack = onBack
        )

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("global_search_input"),
            placeholder = { Text("Search apps or enter domain (e.g. salam864.shop)", color = colors.textMuted) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = colors.accentStart) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear", tint = colors.textSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.inputBg,
                unfocusedContainerColor = colors.inputBg,
                focusedBorderColor = colors.accentMid,
                unfocusedBorderColor = colors.cardBorder,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary
            )
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterPill(
                    label = "All",
                    selected = selectedCategoryId == null,
                    onClick = { selectedCategoryId = null }
                )
            }
            items(categories, key = { "sc_${it.id}" }) { cat ->
                FilterPill(
                    label = cat.name,
                    selected = selectedCategoryId == cat.id,
                    onClick = { selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id }
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (directUrlCandidate != null) {
                item(key = "direct_url_launch") {
                    CpanelCard(
                        onClick = { onOpenUrl(UrlValidator.displayHost(directUrlCandidate), directUrlCandidate, null) },
                        modifier = Modifier.fillMaxWidth().testTag("search_open_direct_url"),
                        borderColor = colors.accentMid,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.primaryButtonBrush),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.OpenInBrowser, null, tint = Color.White)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Open directly in Cpanel Browser", style = MaterialTheme.typography.titleSmall, color = colors.accentStart)
                                Text(directUrlCandidate, fontFamily = MonoFontFamily, fontSize = 12.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.accentStart)
                        }
                    }
                }
            }

            if (results.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Search,
                        title = "No saved apps matched",
                        subtitle = "Try another keyword or enter a full domain like example.com to open it directly in WebView."
                    )
                }
            } else {
                items(results, key = { "sr_${it.id}" }) { app ->
                    CpanelCard(
                        onClick = { onOpenUrl(app.name, app.url, app.id) },
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ManagedAppIcon(app = app, size = 44.dp, cornerRadius = 12.dp)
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
                                    CategoryBadge(label = app.categoryName, colorHex = colorMap[app.categoryId] ?: "#10B981")
                                }
                                Text(
                                    text = app.url,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.5.sp,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onOpenDetails(app) }, modifier = Modifier.size(38.dp)) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Details", tint = colors.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
