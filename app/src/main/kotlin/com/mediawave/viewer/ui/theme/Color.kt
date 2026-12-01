package com.mediawave.viewer.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val label: String) {
    LIGHT("ライト"),
    DARK("ダーク"),
    SYSTEM("システム")
}

enum class AppAccentColor(
    val label: String,
    val swatchHex: Long,
    val lightPrimary: Color,
    val lightPrimaryDeep: Color,
    val lightContainer: Color,
    val lightOnContainer: Color,
    val darkPrimary: Color,
    val darkContainer: Color,
    val darkOnContainer: Color
) {
    SKY(
        label = "空色",
        swatchHex = 0xFF0EA5E9,
        lightPrimary = Color(0xFF0EA5E9),
        lightPrimaryDeep = Color(0xFF0284C7),
        lightContainer = Color(0xFFE0F2FE),
        lightOnContainer = Color(0xFF075985),
        darkPrimary = Color(0xFF38BDF8),
        darkContainer = Color(0xFF0C4A6E),
        darkOnContainer = Color(0xFFBAE6FD)
    ),
    LAVENDER(
        label = "パープル",
        swatchHex = 0xFF8B5CF6,
        lightPrimary = Color(0xFF8B5CF6),
        lightPrimaryDeep = Color(0xFF7C3AED),
        lightContainer = Color(0xFFEDE9FE),
        lightOnContainer = Color(0xFF5B21B6),
        darkPrimary = Color(0xFFA78BFA),
        darkContainer = Color(0xFF3B0764),
        darkOnContainer = Color(0xFFDDD6FE)
    ),
    SAKURA(
        label = "サクラ",
        swatchHex = 0xFFEC4899,
        lightPrimary = Color(0xFFEC4899),
        lightPrimaryDeep = Color(0xFFDB2777),
        lightContainer = Color(0xFFFCE7F3),
        lightOnContainer = Color(0xFF9D174D),
        darkPrimary = Color(0xFFF472B6),
        darkContainer = Color(0xFF500724),
        darkOnContainer = Color(0xFFFBCFE8)
    ),
    MINT(
        label = "ミント",
        swatchHex = 0xFF10B981,
        lightPrimary = Color(0xFF10B981),
        lightPrimaryDeep = Color(0xFF059669),
        lightContainer = Color(0xFFD1FAE5),
        lightOnContainer = Color(0xFF065F46),
        darkPrimary = Color(0xFF34D399),
        darkContainer = Color(0xFF064E3B),
        darkOnContainer = Color(0xFFA7F3D0)
    ),
    AMBER(
        label = "アンバー",
        swatchHex = 0xFFF59E0B,
        lightPrimary = Color(0xFFF59E0B),
        lightPrimaryDeep = Color(0xFFD97706),
        lightContainer = Color(0xFFFEF3C7),
        lightOnContainer = Color(0xFF92400E),
        darkPrimary = Color(0xFFFBBF24),
        darkContainer = Color(0xFF451A03),
        darkOnContainer = Color(0xFFFDE68A)
    ),
    SLATE(
        label = "モノクロ",
        swatchHex = 0xFF334155,
        lightPrimary = Color(0xFF334155),
        lightPrimaryDeep = Color(0xFF1E293B),
        lightContainer = Color(0xFFE2E8F0),
        lightOnContainer = Color(0xFF0F172A),
        darkPrimary = Color(0xFF94A3B8),
        darkContainer = Color(0xFF1E293B),
        darkOnContainer = Color(0xFFE2E8F0)
    )
}

@Immutable
data class SlopeColorPalette(
    val isDark: Boolean,
    val surfaceCanvas: Color,
    val surfaceCard: Color,
    val surfaceLow: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val outlineVariant: Color,
    val accentPrimary: Color,
    val accentPrimaryDeep: Color,
    val accentPrimaryContainer: Color,
    val onPrimary: Color,
    val onPrimaryContainer: Color,
    val accentVoice: Color,
    val accentVoiceContainer: Color,
    val onVoiceContainer: Color,
    val accentFavorite: Color,
    val accentFavoriteContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val semanticError: Color,
    val semanticErrorContainer: Color
)

fun buildSlopeLightPalette(accent: AppAccentColor): SlopeColorPalette = SlopeColorPalette(
    isDark = false,
    surfaceCanvas = Color(0xFFF7FAFC),
    surfaceCard = Color(0xFFFFFFFF),
    surfaceLow = Color(0xFFF1F5F9),
    surfaceHigh = Color(0xFFE8F0F6),
    surfaceHighest = Color(0xFFDFE8F0),
    outlineVariant = Color(0xFFE2E8F0),
    accentPrimary = accent.lightPrimary,
    accentPrimaryDeep = accent.lightPrimaryDeep,
    accentPrimaryContainer = accent.lightContainer,
    onPrimary = Color(0xFFFFFFFF),
    onPrimaryContainer = accent.lightOnContainer,
    accentVoice = Color(0xFF0D9488),
    accentVoiceContainer = Color(0xFFCCFBF1),
    onVoiceContainer = Color(0xFF115E59),
    accentFavorite = Color(0xFFF43F5E),
    accentFavoriteContainer = Color(0xFFFFE4E6),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF94A3B8),
    semanticError = Color(0xFFEF4444),
    semanticErrorContainer = Color(0xFFFEE2E2)
)

fun buildSlopeDarkPalette(accent: AppAccentColor): SlopeColorPalette = SlopeColorPalette(
    isDark = true,
    surfaceCanvas = Color(0xFF0F1419),
    surfaceCard = Color(0xFF161E26),
    surfaceLow = Color(0xFF1E2934),
    surfaceHigh = Color(0xFF253240),
    surfaceHighest = Color(0xFF2E3E4F),
    outlineVariant = Color(0xFF2B3947),
    accentPrimary = accent.darkPrimary,
    accentPrimaryDeep = accent.darkPrimary,
    accentPrimaryContainer = accent.darkContainer,
    onPrimary = Color(0xFF062030),
    onPrimaryContainer = accent.darkOnContainer,
    accentVoice = Color(0xFF2DD4BF),
    accentVoiceContainer = Color(0xFF0D3D38),
    onVoiceContainer = Color(0xFF99F6E4),
    accentFavorite = Color(0xFFFB7185),
    accentFavoriteContainer = Color(0xFF4C1423),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFF94A3B8),
    textMuted = Color(0xFF64748B),
    semanticError = Color(0xFFF87171),
    semanticErrorContainer = Color(0xFF450A0A)
)

val LocalSlopeColors = staticCompositionLocalOf { buildSlopeLightPalette(AppAccentColor.SKY) }

object SlopeTheme {
    val colors: SlopeColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalSlopeColors.current
}

// Dynamic Compose-aware aliases for legacy Mw* tokens so all dialogs & subcomponents follow Light/Dark + Accent live
val MwSurface: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.surfaceCanvas
val MwSurfaceDim: Color @Composable @ReadOnlyComposable get() = if (SlopeTheme.colors.isDark) Color(0xFF0A0E12) else Color(0xFF0F172A)
val MwSurfaceBright: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.surfaceHighest
val MwSurfaceContainerLowest: Color @Composable @ReadOnlyComposable get() = if (SlopeTheme.colors.isDark) Color(0xFF0B0F14) else Color(0xFFFFFFFF)
val MwSurfaceContainerLow: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.surfaceCard
val MwSurfaceContainer: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.surfaceLow
val MwSurfaceContainerHigh: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.surfaceHigh
val MwSurfaceContainerHighest: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.surfaceHighest
val MwSurfaceVariant: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.surfaceHigh

val MwOnSurface: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.textPrimary
val MwOnSurfaceVariant: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.textSecondary
val MwOutline: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.textMuted
val MwOutlineVariant: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.outlineVariant

val MwPrimary: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.accentPrimary
val MwOnPrimary: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.onPrimary
val MwPrimaryContainer: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.accentPrimaryContainer
val MwOnPrimaryContainer: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.onPrimaryContainer
val MwPrimaryFixed: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.accentPrimaryContainer
val MwElectricIndigo: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.accentPrimaryDeep

val MwSecondary: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.accentVoice
val MwOnSecondary: Color @Composable @ReadOnlyComposable get() = Color(0xFFFFFFFF)
val MwSecondaryContainer: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.accentVoiceContainer
val MwOnSecondaryContainer: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.onVoiceContainer

val MwTertiary: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.accentFavorite
val MwOnTertiary: Color @Composable @ReadOnlyComposable get() = Color(0xFFFFFFFF)
val MwTertiaryContainer: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.accentFavoriteContainer
val MwOnTertiaryContainer: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.accentFavorite

val MwError: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.semanticError
val MwOnError: Color @Composable @ReadOnlyComposable get() = Color(0xFFFFFFFF)
val MwErrorContainer: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.semanticErrorContainer
val MwOnErrorContainer: Color @Composable @ReadOnlyComposable get() = SlopeTheme.colors.semanticError
