package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.data.model.AccentPreset

// Deep Navy / Midnight Palette (inspired by the Cpanel reference mockup)
val NavyAbyss = Color(0xFF06091A)
val NavyBase = Color(0xFF0A0F24)
val NavySurface = Color(0xFF101731)
val NavyCard = Color(0xFF131C3B)
val NavyCardElevated = Color(0xFF19244A)
val NavyBorder = Color(0xFF253261)
val NavyBorderSubtle = Color(0xFF1C274E)

// Light Theme Counterpart (when Dark Mode toggle is turned off)
val LightCanvas = Color(0xFFF3F6FC)
val LightSurface = Color(0xFFFFFFFF)
val LightCard = Color(0xFFFFFFFF)
val LightCardElevated = Color(0xFFEAF0FA)
val LightBorder = Color(0xFFD2DCEB)
val LightInk = Color(0xFF0D142B)
val LightInkMuted = Color(0xFF526082)

// Text Colors (Dark)
val DarkInk = Color(0xFFF6F8FF)
val DarkInkSecondary = Color(0xFFA7B4D6)
val DarkInkMuted = Color(0xFF7180A8)

// Brand Gradients & Accents
val OrangeStart = Color(0xFFFF8811)
val OrangeMid = Color(0xFFFF5E0E)
val OrangeEnd = Color(0xFFE63E00)

val PurpleStart = Color(0xFF9333EA)
val PurpleEnd = Color(0xFF6366F1)

val BlueStart = Color(0xFF2563EB)
val BlueEnd = Color(0xFF06B6D4)

val EmeraldStart = Color(0xFF10B981)
val EmeraldEnd = Color(0xFF059669)

// Welcome Banner Gradient (Electric Blue -> Violet -> Magenta-Purple)
val BannerBlue = Color(0xFF2E85FF)
val BannerIndigo = Color(0xFF6D5DF6)
val BannerPurple = Color(0xFFB35BFF)

// Stat Card Tints
val StatBlueTint = Color(0xFF0F2B5B)
val StatBlueAccent = Color(0xFF38BDF8)
val StatGreenTint = Color(0xFF0B3236)
val StatGreenAccent = Color(0xFF22C55E)
val StatPurpleTint = Color(0xFF2A194E)
val StatPurpleAccent = Color(0xFFC084FC)
val StatAmberTint = Color(0xFF3B2416)
val StatAmberAccent = Color(0xFFFB923C)

// Semantic Status
val StatusOnline = Color(0xFF22C55E)
val StatusOffline = Color(0xFFF59E0B)
val StatusDanger = Color(0xFFEF4444)
val StatusDangerContainer = Color(0xFF3B1522)

@Immutable
data class CpanelExtendedColors(
    val isDark: Boolean,
    val backgroundDeep: Color,
    val backgroundBase: Color,
    val cardSurface: Color,
    val cardElevated: Color,
    val cardBorder: Color,
    val subtleBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentStart: Color,
    val accentMid: Color,
    val accentEnd: Color,
    val navBarBg: Color,
    val inputBg: Color,
    val onlineGreen: Color,
    val dangerRed: Color,
    val bannerBrush: Brush,
    val primaryButtonBrush: Brush,
    val backgroundBrush: Brush,
)

fun buildExtendedColors(darkTheme: Boolean, preset: AccentPreset): CpanelExtendedColors {
    val (aStart, aMid, aEnd) = when (preset) {
        AccentPreset.ORANGE -> Triple(OrangeStart, OrangeMid, OrangeEnd)
        AccentPreset.PURPLE -> Triple(Color(0xFFA855F7), PurpleStart, PurpleEnd)
        AccentPreset.BLUE -> Triple(Color(0xFF38BDF8), BlueStart, Color(0xFF4F46E5))
        AccentPreset.EMERALD -> Triple(Color(0xFF34D399), EmeraldStart, Color(0xFF0D9488))
    }

    val bannerBrush = when (preset) {
        AccentPreset.ORANGE -> Brush.horizontalGradient(listOf(BannerBlue, BannerIndigo, BannerPurple))
        AccentPreset.PURPLE -> Brush.horizontalGradient(listOf(Color(0xFF6366F1), Color(0xFF9333EA), Color(0xFFEC4899)))
        AccentPreset.BLUE -> Brush.horizontalGradient(listOf(Color(0xFF0284C7), Color(0xFF2563EB), Color(0xFF7C3AED)))
        AccentPreset.EMERALD -> Brush.horizontalGradient(listOf(Color(0xFF059669), Color(0xFF0D9488), Color(0xFF2563EB)))
    }

    val primaryBrush = Brush.horizontalGradient(listOf(aStart, aMid, aEnd))

    return if (darkTheme) {
        CpanelExtendedColors(
            isDark = true,
            backgroundDeep = NavyAbyss,
            backgroundBase = NavyBase,
            cardSurface = NavyCard,
            cardElevated = NavyCardElevated,
            cardBorder = NavyBorder,
            subtleBorder = NavyBorderSubtle,
            textPrimary = DarkInk,
            textSecondary = DarkInkSecondary,
            textMuted = DarkInkMuted,
            accentStart = aStart,
            accentMid = aMid,
            accentEnd = aEnd,
            navBarBg = Color(0xFF0D142C),
            inputBg = Color(0xFF141D3D),
            onlineGreen = StatusOnline,
            dangerRed = StatusDanger,
            bannerBrush = bannerBrush,
            primaryButtonBrush = primaryBrush,
            backgroundBrush = Brush.verticalGradient(
                listOf(NavyAbyss, NavyBase, Color(0xFF080D22))
            )
        )
    } else {
        CpanelExtendedColors(
            isDark = false,
            backgroundDeep = LightCanvas,
            backgroundBase = Color(0xFFEDF2FA),
            cardSurface = LightCard,
            cardElevated = LightCardElevated,
            cardBorder = LightBorder,
            subtleBorder = Color(0xFFE2E8F4),
            textPrimary = LightInk,
            textSecondary = LightInkMuted,
            textMuted = Color(0xFF6E7D9E),
            accentStart = aStart,
            accentMid = aMid,
            accentEnd = aEnd,
            navBarBg = Color(0xFFFFFFFF),
            inputBg = Color(0xFFF1F5FC),
            onlineGreen = Color(0xFF16A34A),
            dangerRed = Color(0xFFDC2626),
            bannerBrush = bannerBrush,
            primaryButtonBrush = primaryBrush,
            backgroundBrush = Brush.verticalGradient(
                listOf(Color(0xFFF6F8FD), Color(0xFFEDF2FB))
            )
        )
    }
}

val LocalCpanelColors = staticCompositionLocalOf {
    buildExtendedColors(darkTheme = true, preset = AccentPreset.ORANGE)
}

fun parseHexColor(hex: String, fallback: Color = OrangeMid): Color {
    return try {
        val cleaned = hex.trim().removePrefix("#")
        val value = cleaned.toLong(16)
        when (cleaned.length) {
            6 -> Color(0xFF000000 or value)
            8 -> Color(value)
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
