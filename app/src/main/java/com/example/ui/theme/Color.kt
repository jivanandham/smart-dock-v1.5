package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * CompositionLocal indicating whether the active StandBy theme is currently in
 * Daylight Light Mode (`true`) or Nightstand Dark Mode (`false`).
 */
val LocalIsLightTheme = compositionLocalOf { false }

// Apple StandBy & iOS 18 Dark Liquid-Glass Palette
val AppleObsidianBg = Color(0xFF05070C)
val AppleMidnightSurface = Color(0xFF0B0F17)
val AppleGlassCard = Color(0xFF121824)
val AppleGlassElevated = Color(0xFF1A2232)
val AppleGlassSubtle = Color(0xFF0E131D)

// Apple iOS 18 Daylight Frosted Alabaster & Pearl Light Palette
val AppleDaylightBg = Color(0xFFF2F5FA)
val AppleDaylightSurface = Color(0xFFFFFFFF)
val AppleDaylightCard = Color(0xFFE8EEF7)
val AppleDaylightElevated = Color(0xFFDCE5F2)
val AppleDaylightBorder = Color(0xFFCBD5E1)
val AppleDaylightInkPrimary = Color(0xFF0F172A)
val AppleDaylightInkSecondary = Color(0xFF475569)

// iOS System Vibrant Accents
val AppleCoralRed = Color(0xFFFF453A)
val AppleCyanTeal = Color(0xFF64D2FF)
val AppleAmberGold = Color(0xFFFFD60A)
val AppleIndigoViolet = Color(0xFFBF5AF2)
val AppleSpringEmerald = Color(0xFF30D158)
val AppleSkyBlue = Color(0xFF0A84FF)
val AppleWarmOrange = Color(0xFFFF9F0A)

// Crisp iOS Dark Label Hierarchy
val AppleLabelPrimary = Color(0xFFF5F7FA)
val AppleLabelSecondary = Color(0xFF9BA3B4)
val AppleLabelTertiary = Color(0xFF636B7C)
val AppleGlassBorder = Color(0xFF2A3447)

// Specular Glass Rim Brushes for iOS Liquid-Glass Cards (Adapts to Light & Dark Themes)
@Composable
fun appleGlassBorderBrush(
    accent: Color = Color.White,
    topAlpha: Float = 0.28f,
    bottomAlpha: Float = 0.08f
): Brush {
    val isLight = LocalIsLightTheme.current
    return if (isLight) {
        Brush.linearGradient(
            colors = listOf(
                accent.copy(alpha = (topAlpha * 1.15f).coerceAtMost(0.55f)),
                Color(0xFF94A3B8).copy(alpha = 0.28f),
                accent.copy(alpha = (bottomAlpha * 1.4f).coerceAtMost(0.35f))
            ),
            start = Offset(0f, 0f),
            end = Offset(600f, 600f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                accent.copy(alpha = topAlpha),
                Color.White.copy(alpha = 0.10f),
                accent.copy(alpha = bottomAlpha)
            ),
            start = Offset(0f, 0f),
            end = Offset(600f, 600f)
        )
    }
}

@Composable
fun appleStandByBackgroundBrush(): Brush {
    val isLight = LocalIsLightTheme.current
    return if (isLight) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFF7F9FC),
                Color(0xFFEEF3FA),
                Color(0xFFE4ECF7)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0B101B),
                Color(0xFF060911),
                Color(0xFF030509)
            )
        )
    }
}

@Composable
fun appleGlassCardBrush(
    topColor: Color = Color(0xFF151C2B),
    bottomColor: Color = Color(0xFF0D121C)
): Brush {
    val isLight = LocalIsLightTheme.current
    return if (isLight && topColor == Color(0xFF151C2B) && bottomColor == Color(0xFF0D121C)) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFFFFFF).copy(alpha = 0.94f),
                Color(0xFFF1F5FB).copy(alpha = 0.92f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(topColor, bottomColor)
        )
    }
}

// Preserved Semantic Tokens mapped to Refined Apple Dark Glass Palette
val ValorantObsidian = AppleObsidianBg
val ValorantSlate = AppleMidnightSurface
val ValorantCard = AppleGlassCard
val ValorantCardElevated = AppleGlassElevated

val ValorantCrimson = AppleCoralRed
val RadianiteCyan = AppleCyanTeal
val KilljoyGold = AppleAmberGold
val OmenViolet = AppleIndigoViolet
val TacticalWhite = AppleLabelPrimary

val ObsidianBg = AppleObsidianBg
val ObsidianSurface = AppleMidnightSurface
val ObsidianCard = AppleGlassCard
val ObsidianCardElevated = AppleGlassElevated

val DockAmber = AppleWarmOrange
val DockAmberSoft = Color(0xFFFFD479)
val TensorCyan = AppleCyanTeal
val TensorCyanDim = Color(0xFF32ADE6)
val ChargingEmerald = AppleSpringEmerald
val GmailCoral = Color(0xFFFF5A52)
val OutlookBlue = AppleSkyBlue
val NightRed = Color(0xFFFF3B30)

val TextPrimary = AppleLabelPrimary
val TextSecondary = AppleLabelSecondary
val TextMuted = AppleLabelTertiary
val DividerSlate = AppleGlassBorder
