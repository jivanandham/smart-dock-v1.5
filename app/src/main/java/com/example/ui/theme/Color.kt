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

// iOS dark system palette (StandBy uses true black; grouped surfaces are neutral greys,
// not blue-tinted, so the accent colours carry the hue).
val AppleObsidianBg = Color(0xFF000000)            // systemBackground
val AppleMidnightSurface = Color(0xFF0C0C0E)
val AppleGlassCard = Color(0xFF1C1C1E)             // secondarySystemBackground
val AppleGlassElevated = Color(0xFF2C2C2E)         // tertiarySystemBackground
val AppleGlassSubtle = Color(0xFF141416)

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

// iOS dark label hierarchy (label / secondaryLabel / tertiaryLabel / separator)
val AppleLabelPrimary = Color(0xFFFFFFFF)
val AppleLabelSecondary = Color(0xFF98989F)
val AppleLabelTertiary = Color(0xFF5C5C61)
val AppleGlassBorder = Color(0xFF38383A)

// Hairline rim for glass cards. iOS uses neutral separators rather than coloured outlines,
// so the accent only tints the rim very slightly.
@Composable
fun appleGlassBorderBrush(
    accent: Color = Color.White,
    topAlpha: Float = 0.28f,
    bottomAlpha: Float = 0.08f
): Brush {
    val isLight = LocalIsLightTheme.current
    val tint = if (accent == Color.White) 0f else 0.25f
    return if (isLight) {
        Brush.verticalGradient(
            colors = listOf(
                Color.Black.copy(alpha = 0.10f),
                Color.Black.copy(alpha = 0.05f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                androidx.compose.ui.graphics.lerp(Color.White, accent, tint)
                    .copy(alpha = (topAlpha * 0.5f).coerceIn(0.08f, 0.16f)),
                Color.White.copy(alpha = (bottomAlpha * 0.5f).coerceIn(0.02f, 0.05f))
            )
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
                Color(0xFF0A0A0C),
                Color(0xFF000000),
                Color(0xFF000000)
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
            colors = if (topColor == Color(0xFF151C2B) && bottomColor == Color(0xFF0D121C)) {
                // Default card: iOS secondarySystemBackground, faintly lit from the top.
                listOf(Color(0xFF1F1F22), Color(0xFF19191B))
            } else {
                listOf(topColor, bottomColor)
            }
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
