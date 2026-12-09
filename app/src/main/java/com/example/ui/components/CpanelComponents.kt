package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.ManagedApp
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalCpanelColors
import com.example.ui.theme.OrangeEnd
import com.example.ui.theme.OrangeMid
import com.example.ui.theme.OrangeStart
import com.example.ui.theme.parseHexColor
import com.example.util.LocalIconStorage

/**
 * Iconic orange-gradient rounded "cP" monogram badge matching the Cpanel brand identity.
 */
@Composable
fun CpanelBrandLogo(
    size: Dp = 44.dp,
    cornerRadius: Dp = 12.dp,
    fontSize: TextUnit = 21.sp,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .shadow(elevation = 10.dp, shape = shape, ambientColor = colors.accentMid, spotColor = colors.accentMid)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(colors.accentStart, colors.accentMid, colors.accentEnd)
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.25f), shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "cP",
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            letterSpacing = (-1).sp,
            color = Color.White
        )
    }
}

/**
 * Primary orange/accent gradient button with tactile spring press animation.
 */
@Composable
fun GradientActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 52.dp,
    testTag: String? = null
) {
    val colors = LocalCpanelColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "btn_scale"
    )
    val shape = RoundedCornerShape(16.dp)
    val finalModifier = modifier
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        .scale(scale)
        .defaultMinSize(minHeight = height)
        .shadow(
            elevation = if (enabled) 10.dp else 0.dp,
            shape = shape,
            ambientColor = colors.accentMid.copy(alpha = 0.5f),
            spotColor = colors.accentMid.copy(alpha = 0.5f)
        )
        .clip(shape)
        .background(
            brush = if (enabled) colors.primaryButtonBrush else Brush.horizontalGradient(
                listOf(colors.cardBorder, colors.cardBorder)
            )
        )
        .border(1.dp, Color.White.copy(alpha = if (enabled) 0.22f else 0.08f), shape)
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = androidx.compose.material3.ripple(color = Color.White),
            onClick = onClick
        )
        .padding(horizontal = 20.dp, vertical = 12.dp)

    Box(modifier = finalModifier, contentAlignment = Alignment.Center) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = if (enabled) 1f else 0.6f),
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                color = Color.White.copy(alpha = if (enabled) 1f else 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GlassOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    contentColor: Color = LocalCpanelColors.current.textPrimary,
    borderColor: Color = LocalCpanelColors.current.cardBorder,
    height: Dp = 50.dp,
    testTag: String? = null
) {
    val colors = LocalCpanelColors.current
    val shape = RoundedCornerShape(16.dp)
    Surface(
        onClick = onClick,
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .defaultMinSize(minHeight = height),
        shape = shape,
        color = colors.cardSurface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, borderColor),
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                    tint = contentColor
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CpanelTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = LocalCpanelColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("top_bar_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = colors.textPrimary
                )
            }
        } else {
            Spacer(Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            content = actions
        )
    }
}

@Composable
fun CpanelCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    borderColor: Color = LocalCpanelColors.current.cardBorder,
    backgroundColor: Color = LocalCpanelColors.current.cardSurface,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = backgroundColor,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 2.dp
        ) {
            Box(modifier = Modifier.padding(contentPadding)) {
                content()
            }
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = backgroundColor,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 2.dp
        ) {
            Box(modifier = Modifier.padding(contentPadding)) {
                content()
            }
        }
    }
}

@Composable
fun CategoryBadge(
    label: String,
    colorHex: String,
    modifier: Modifier = Modifier
) {
    val badgeColor = parseHexColor(colorHex, Color(0xFF10B981))
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(badgeColor.copy(alpha = 0.22f))
            .border(1.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 2.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp),
            color = if (LocalCpanelColors.current.isDark) {
                badgeColor.copy(alpha = 1f).let { Color(
                    red = (it.red * 0.65f + 0.35f).coerceIn(0f, 1f),
                    green = (it.green * 0.65f + 0.35f).coerceIn(0f, 1f),
                    blue = (it.blue * 0.65f + 0.35f).coerceIn(0f, 1f),
                ) }
            } else badgeColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun resolveIconVector(iconKey: String): ImageVector = when (iconKey.lowercase()) {
    "domain", "globe" -> Icons.Filled.Language
    "hosting", "server" -> Icons.Filled.Dns
    "database" -> Icons.Filled.Storage
    "cloudflare", "cloud" -> Icons.Filled.Cloud
    "terminal" -> Icons.Filled.Terminal
    "shield", "security" -> Icons.Filled.Security
    "mail", "email" -> Icons.Filled.Email
    "gmail" -> Icons.Filled.MailOutline
    "youtube" -> Icons.Filled.PlayArrow
    "whatsapp", "social" -> Icons.AutoMirrored.Filled.Chat
    "github", "code" -> Icons.Filled.Code
    "store" -> Icons.Filled.Storefront
    "analytics" -> Icons.Filled.Analytics
    "link" -> Icons.Filled.Link
    "folder" -> Icons.Filled.Folder
    else -> Icons.Filled.Public
}

/**
 * Renders a crisp app icon tile: prioritizes locally uploaded Photo Picker icon,
 * then remote HTTPS Icon URL via Coil, and falls back to styled brand monogram/vector artwork.
 */
@Composable
fun AppIconTile(
    name: String,
    iconUrl: String? = null,
    localIconPath: String? = null,
    iconKey: String = "globe",
    accentHex: String = "#FF5E0E",
    size: Dp = 48.dp,
    cornerRadius: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val baseColor = parseHexColor(accentHex, OrangeMid)
    val darker = Color(
        red = (baseColor.red * 0.72f).coerceIn(0f, 1f),
        green = (baseColor.green * 0.72f).coerceIn(0f, 1f),
        blue = (baseColor.blue * 0.72f).coerceIn(0f, 1f),
    )
    val shape = RoundedCornerShape(cornerRadius)
    val localFile = remember(localIconPath) { LocalIconStorage.resolveIconFile(context, localIconPath) }
    val remoteUrl = iconUrl?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }

    val imageModel: Any? = localFile ?: remoteUrl

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(baseColor, darker)))
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (imageModel != null) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(imageModel)
                    .crossfade(true)
                    .build(),
                contentDescription = "$name icon",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    FallbackBrandGlyph(iconKey = iconKey, name = name, tileSize = size)
                },
                error = {
                    FallbackBrandGlyph(iconKey = iconKey, name = name, tileSize = size)
                }
            )
        } else {
            FallbackBrandGlyph(iconKey = iconKey, name = name, tileSize = size)
        }
    }
}

@Composable
fun ManagedAppIcon(
    app: ManagedApp,
    size: Dp = 48.dp,
    cornerRadius: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    AppIconTile(
        name = app.name,
        iconUrl = app.iconUrl,
        localIconPath = app.localIconPath,
        iconKey = app.iconKey,
        accentHex = app.accentHex,
        size = size,
        cornerRadius = cornerRadius,
        modifier = modifier
    )
}

@Composable
private fun FallbackBrandGlyph(iconKey: String, name: String, tileSize: Dp) {
    val monogram = when (iconKey.lowercase()) {
        "namecheap" -> "N"
        "cpanel" -> "cP"
        "facebook" -> "f"
        "gmail" -> "M"
        "github" -> "GH"
        else -> null
    }
    if (monogram != null) {
        val spSize = (tileSize.value * if (monogram.length == 1) 0.50f else 0.36f).sp
        Text(
            text = monogram,
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = spSize,
            color = Color.White,
            letterSpacing = (-0.5).sp
        )
    } else {
        Icon(
            imageVector = resolveIconVector(iconKey),
            contentDescription = "$name icon",
            tint = Color.White,
            modifier = Modifier.size(tileSize * 0.54f)
        )
    }
}

@Composable
fun CpanelTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 4,
    errorText: String? = null,
    testTag: String? = null
) {
    val colors = LocalCpanelColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
            placeholder = {
                Text(
                    text = placeholder,
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = leadingIcon?.let {
                {
                    Icon(
                        imageVector = it,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            },
            trailingIcon = trailingContent,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            isError = errorText != null,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.inputBg,
                unfocusedContainerColor = colors.inputBg,
                errorContainerColor = colors.inputBg,
                focusedBorderColor = colors.accentMid,
                unfocusedBorderColor = colors.cardBorder,
                errorBorderColor = colors.dangerRed,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                cursorColor = colors.accentMid
            ),
            textStyle = MaterialTheme.typography.bodyLarge
        )
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = colors.dangerRed,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }
    }
}

@Composable
fun CpanelToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val colors = LocalCpanelColors.current
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = colors.accentMid,
            checkedBorderColor = OrangeStart.copy(alpha = 0.4f),
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = colors.cardBorder,
            uncheckedBorderColor = Color.Transparent
        )
    )
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    CpanelCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(colors.accentMid.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accentStart,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                GradientActionButton(
                    text = actionLabel,
                    onClick = onAction,
                    height = 46.dp
                )
            }
        }
    }
}
