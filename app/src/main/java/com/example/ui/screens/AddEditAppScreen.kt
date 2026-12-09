package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppCategory
import com.example.data.model.ManagedApp
import com.example.data.model.StarterCatalog
import com.example.ui.components.AppIconTile
import com.example.ui.components.CpanelCard
import com.example.ui.components.CpanelTextField
import com.example.ui.components.CpanelToggleSwitch
import com.example.ui.components.CpanelTopBar
import com.example.ui.components.GlassOutlineButton
import com.example.ui.components.GradientActionButton
import com.example.ui.components.resolveIconVector
import com.example.ui.theme.LocalCpanelColors
import com.example.ui.theme.parseHexColor
import com.example.util.UrlValidationResult
import com.example.util.UrlValidator
import kotlinx.coroutines.launch

@Composable
fun AddEditAppScreen(
    existingApp: ManagedApp?,
    categories: List<AppCategory>,
    preselectedCategoryId: String? = null,
    isBusy: Boolean,
    onImportPickedIcon: suspend (android.net.Uri) -> String?,
    onSave: (
        name: String,
        url: String,
        selectedCategoryId: String,
        customCategoryName: String,
        customCategoryColor: String,
        iconUrl: String,
        localIconPath: String?,
        iconKey: String,
        accentHex: String,
        description: String,
        pinnedQuickAccess: Boolean,
        onError: (String) -> Unit
    ) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isEdit = existingApp != null
    val colors = LocalCpanelColors.current
    val scope = rememberCoroutineScope()

    val initialCatId = existingApp?.categoryId
        ?: preselectedCategoryId?.takeIf { id -> categories.any { it.id == id } }
        ?: categories.firstOrNull()?.id.orEmpty()

    var name by remember(existingApp?.id) { mutableStateOf(existingApp?.name.orEmpty()) }
    var iconUrl by remember(existingApp?.id) { mutableStateOf(existingApp?.iconUrl.orEmpty()) }
    var localIconPath by remember(existingApp?.id) { mutableStateOf(existingApp?.localIconPath?.takeIf { it.isNotBlank() }) }
    var selectedCategoryId by remember(existingApp?.id, categories) { mutableStateOf(initialCatId) }
    var useCustomCategory by remember { mutableStateOf(false) }
    var customCategoryName by remember { mutableStateOf("") }
    var customCategoryColor by remember { mutableStateOf("#10B981") }
    var websiteUrl by remember(existingApp?.id) { mutableStateOf(existingApp?.url.orEmpty()) }
    var description by remember(existingApp?.id) { mutableStateOf(existingApp?.description.orEmpty()) }
    var iconKey by remember(existingApp?.id) { mutableStateOf(existingApp?.iconKey ?: "globe") }
    var accentHex by remember(existingApp?.id) { mutableStateOf(existingApp?.accentHex ?: "#FF5E0E") }
    var pinnedQuickAccess by remember(existingApp?.id) { mutableStateOf(existingApp?.pinnedQuickAccess ?: false) }

    var categoryDropdownOpen by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = onImportPickedIcon(uri)
                if (savedPath != null) {
                    localIconPath = savedPath
                    formError = null
                } else {
                    formError = "Could not load selected image."
                }
            }
        }
    }

    val urlLiveError = remember(websiteUrl) {
        if (websiteUrl.isBlank()) null
        else (UrlValidator.validateAndNormalize(websiteUrl) as? UrlValidationResult.Invalid)?.reason
    }

    val selectedCategory = categories.firstOrNull { it.id == selectedCategoryId }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag(if (isEdit) "edit_app_screen" else "add_app_screen")
    ) {
        CpanelTopBar(
            title = stringResource(if (isEdit) R.string.screen_edit_app else R.string.screen_add_app),
            onBack = onBack
        )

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
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Upload Icon Zone (Add mode = dashed card matching screenshot #5; Edit mode = large centered icon + camera badge matching screenshot #6)
                if (isEdit || localIconPath != null || iconUrl.isNotBlank()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("upload_icon_preview")
                        ) {
                            AppIconTile(
                                name = name.ifBlank { "App" },
                                iconUrl = iconUrl.takeIf { it.isNotBlank() },
                                localIconPath = localIconPath,
                                iconKey = iconKey,
                                accentHex = accentHex,
                                size = 90.dp,
                                cornerRadius = 24.dp
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(colors.backgroundDeep)
                                    .border(1.5.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = "Upload icon",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (localIconPath != null) {
                            TextButton(onClick = { localIconPath = null }) {
                                Text("Remove uploaded photo", color = colors.textSecondary, fontSize = 12.sp)
                            }
                        } else {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Tap icon to upload from gallery",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                    }
                } else {
                    val borderColor = colors.cardBorder
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(124.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.cardSurface.copy(alpha = 0.72f))
                            .clickable {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("upload_icon_dropzone"),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawRoundRect(
                                color = borderColor,
                                cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                                style = Stroke(
                                    width = 1.6.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                                )
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF7C3AED).copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudUpload,
                                    contentDescription = null,
                                    tint = Color(0xFFC4B5FD),
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.label_upload_icon),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = stringResource(R.string.label_upload_icon_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                    }
                }

                // App Name
                CpanelTextField(
                    value = name,
                    onValueChange = { name = it.take(60); formError = null },
                    label = stringResource(R.string.label_app_name),
                    placeholder = "e.g. Namecheap",
                    leadingIcon = Icons.Filled.Widgets,
                    testTag = "input_app_name"
                )

                // Website URL
                CpanelTextField(
                    value = websiteUrl,
                    onValueChange = { websiteUrl = it; formError = null },
                    label = stringResource(R.string.label_website_url),
                    placeholder = "https://www.namecheap.com/",
                    leadingIcon = Icons.Filled.Link,
                    errorText = urlLiveError,
                    testTag = "input_app_url"
                )

                // Icon URL
                CpanelTextField(
                    value = iconUrl,
                    onValueChange = { iconUrl = it; formError = null },
                    label = stringResource(R.string.label_icon_url),
                    placeholder = "https://cdn.example.com/icon.png",
                    leadingIcon = Icons.Filled.Image,
                    trailingContent = if (iconUrl.isNotEmpty()) {
                        {
                            IconButton(onClick = { iconUrl = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear icon URL", tint = colors.textMuted)
                            }
                        }
                    } else null,
                    testTag = "input_icon_url"
                )

                // Category Selector + Custom Category Toggle
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.label_category),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        TextButton(
                            onClick = { useCustomCategory = !useCustomCategory },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("toggle_custom_category")
                        ) {
                            Icon(
                                imageVector = if (useCustomCategory) Icons.Filled.Folder else Icons.Filled.Add,
                                contentDescription = null,
                                tint = colors.accentStart,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (useCustomCategory) "Choose existing" else "Custom category",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accentStart
                            )
                        }
                    }

                    if (!useCustomCategory) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.inputBg)
                                    .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                                    .clickable { categoryDropdownOpen = true }
                                    .padding(horizontal = 14.dp, vertical = 15.dp)
                                    .testTag("category_dropdown_trigger"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = parseHexColor(selectedCategory?.colorHex ?: "#F59E0B"),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = selectedCategory?.name ?: "Select category",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Open categories",
                                    tint = colors.textSecondary
                                )
                            }
                            DropdownMenu(
                                expanded = categoryDropdownOpen,
                                onDismissRequest = { categoryDropdownOpen = false },
                                containerColor = colors.cardElevated,
                                modifier = Modifier.fillMaxWidth(0.86f)
                            ) {
                                categories.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat.name, color = colors.textPrimary) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = resolveIconVector(cat.iconKey),
                                                contentDescription = null,
                                                tint = parseHexColor(cat.colorHex)
                                            )
                                        },
                                        onClick = {
                                            selectedCategoryId = cat.id
                                            categoryDropdownOpen = false
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("+ New custom category", color = colors.accentStart, fontWeight = FontWeight.SemiBold) },
                                    onClick = {
                                        categoryDropdownOpen = false
                                        useCustomCategory = true
                                    }
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = useCustomCategory) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CpanelTextField(
                                value = customCategoryName,
                                onValueChange = { customCategoryName = it.take(40); formError = null },
                                label = stringResource(R.string.label_custom_category),
                                placeholder = "e.g. Cloud VPS, Analytics, Billing",
                                leadingIcon = Icons.Filled.Folder,
                                testTag = "input_custom_category"
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(StarterCatalog.availableColorHexes) { hex ->
                                    ColorSwatchDot(
                                        hex = hex,
                                        selected = customCategoryColor.equals(hex, ignoreCase = true),
                                        onClick = { customCategoryColor = hex }
                                    )
                                }
                            }
                        }
                    }
                }

                // Description
                CpanelTextField(
                    value = description,
                    onValueChange = { description = it.take(500) },
                    label = stringResource(R.string.label_description),
                    placeholder = "Short notes about this website or control panel...",
                    leadingIcon = Icons.Filled.Description,
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                    testTag = "input_app_description"
                )

                // Fallback Emblem & Color Customization Card
                CpanelCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Badge Style & Color",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(StarterCatalog.availableColorHexes) { hex ->
                                ColorSwatchDot(
                                    hex = hex,
                                    selected = accentHex.equals(hex, ignoreCase = true),
                                    onClick = { accentHex = hex }
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(StarterCatalog.availableIconKeys) { key ->
                                val selected = iconKey == key
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (selected) parseHexColor(accentHex) else colors.cardElevated)
                                        .border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) Color.White else colors.cardBorder,
                                            shape = RoundedCornerShape(11.dp)
                                        )
                                        .clickable { iconKey = key },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = resolveIconVector(key),
                                        contentDescription = key,
                                        tint = if (selected) Color.White else colors.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Pin to Quick Access toggle
                CpanelCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = null,
                            tint = colors.accentStart,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.label_pin_quick_access),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Show shortcut on Dashboard",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        CpanelToggleSwitch(
                            checked = pinnedQuickAccess,
                            onCheckedChange = { pinnedQuickAccess = it },
                            testTag = "switch_pin_quick_access"
                        )
                    }
                }

                if (formError != null) {
                    Text(
                        text = formError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.dangerRed,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                GradientActionButton(
                    text = if (isBusy) "Saving..." else stringResource(if (isEdit) R.string.action_update_app else R.string.action_add_app),
                    enabled = !isBusy,
                    onClick = {
                        if (useCustomCategory && customCategoryName.trim().isEmpty()) {
                            formError = "Please enter a custom category name."
                            return@GradientActionButton
                        }
                        onSave(
                            name,
                            websiteUrl,
                            selectedCategoryId,
                            if (useCustomCategory) customCategoryName else "",
                            customCategoryColor,
                            iconUrl,
                            localIconPath,
                            iconKey,
                            accentHex,
                            description,
                            pinnedQuickAccess
                        ) { err -> formError = err }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "save_app_button"
                )

                if (isEdit && existingApp != null) {
                    GlassOutlineButton(
                        text = stringResource(R.string.action_reset),
                        onClick = {
                            name = existingApp.name
                            websiteUrl = existingApp.url
                            iconUrl = existingApp.iconUrl.orEmpty()
                            localIconPath = existingApp.localIconPath?.takeIf { it.isNotBlank() }
                            selectedCategoryId = existingApp.categoryId
                            useCustomCategory = false
                            customCategoryName = ""
                            description = existingApp.description.orEmpty()
                            iconKey = existingApp.iconKey
                            accentHex = existingApp.accentHex
                            pinnedQuickAccess = existingApp.pinnedQuickAccess
                            formError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "reset_app_button"
                    )
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun ColorSwatchDot(
    hex: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val swatch = parseHexColor(hex)
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(swatch)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.2f),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "Selected color",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
