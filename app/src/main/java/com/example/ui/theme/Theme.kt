package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.AccentPreset

private val CpanelShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CpanelTheme(
    darkTheme: Boolean = true,
    accentPreset: AccentPreset = AccentPreset.ORANGE,
    content: @Composable () -> Unit
) {
    val extended = remember(darkTheme, accentPreset) {
        buildExtendedColors(darkTheme = darkTheme, preset = accentPreset)
    }

    val colorScheme = remember(darkTheme, extended) {
        if (darkTheme) {
            darkColorScheme(
                primary = extended.accentMid,
                onPrimary = Color.White,
                primaryContainer = extended.accentEnd.copy(alpha = 0.25f),
                onPrimaryContainer = extended.accentStart,
                secondary = BannerIndigo,
                onSecondary = Color.White,
                secondaryContainer = Color(0xFF212B59),
                onSecondaryContainer = Color(0xFFD6DCFF),
                tertiary = BannerBlue,
                onTertiary = Color.White,
                background = extended.backgroundDeep,
                onBackground = extended.textPrimary,
                surface = extended.cardSurface,
                onSurface = extended.textPrimary,
                surfaceVariant = extended.cardElevated,
                onSurfaceVariant = extended.textSecondary,
                outline = extended.cardBorder,
                outlineVariant = extended.subtleBorder,
                error = StatusDanger,
                onError = Color.White,
                errorContainer = StatusDangerContainer,
                onErrorContainer = Color(0xFFFFDAD6)
            )
        } else {
            lightColorScheme(
                primary = extended.accentMid,
                onPrimary = Color.White,
                primaryContainer = extended.accentStart.copy(alpha = 0.16f),
                onPrimaryContainer = extended.accentEnd,
                secondary = BannerIndigo,
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE7EAFF),
                onSecondaryContainer = Color(0xFF26306B),
                tertiary = BannerBlue,
                onTertiary = Color.White,
                background = extended.backgroundDeep,
                onBackground = extended.textPrimary,
                surface = extended.cardSurface,
                onSurface = extended.textPrimary,
                surfaceVariant = extended.cardElevated,
                onSurfaceVariant = extended.textSecondary,
                outline = extended.cardBorder,
                outlineVariant = extended.subtleBorder,
                error = Color(0xFFDC2626),
                onError = Color.White,
                errorContainer = Color(0xFFFEE2E2),
                onErrorContainer = Color(0xFF7F1D1D)
            )
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalCpanelColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = CpanelShapes,
            content = content
        )
    }
}
