package com.mediawave.viewer.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Composable
fun MediaWaveTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    accentColor: AppAccentColor = AppAccentColor.SKY,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> systemDark
    }

    val palette = remember(useDark, accentColor) {
        if (useDark) buildSlopeDarkPalette(accentColor) else buildSlopeLightPalette(accentColor)
    }

    val colorScheme = remember(palette) {
        if (palette.isDark) {
            darkColorScheme(
                primary = palette.accentPrimary,
                onPrimary = palette.onPrimary,
                primaryContainer = palette.accentPrimaryContainer,
                onPrimaryContainer = palette.onPrimaryContainer,
                secondary = palette.accentVoice,
                onSecondary = palette.onPrimary,
                secondaryContainer = palette.accentVoiceContainer,
                onSecondaryContainer = palette.onVoiceContainer,
                tertiary = palette.accentFavorite,
                onTertiary = palette.onPrimary,
                tertiaryContainer = palette.accentFavoriteContainer,
                onTertiaryContainer = palette.accentFavorite,
                error = palette.semanticError,
                errorContainer = palette.semanticErrorContainer,
                background = palette.surfaceCanvas,
                onBackground = palette.textPrimary,
                surface = palette.surfaceCanvas,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceHigh,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.textMuted,
                outlineVariant = palette.outlineVariant,
                surfaceContainerLowest = palette.surfaceCanvas,
                surfaceContainerLow = palette.surfaceCard,
                surfaceContainer = palette.surfaceLow,
                surfaceContainerHigh = palette.surfaceHigh,
                surfaceContainerHighest = palette.surfaceHighest
            )
        } else {
            lightColorScheme(
                primary = palette.accentPrimary,
                onPrimary = palette.onPrimary,
                primaryContainer = palette.accentPrimaryContainer,
                onPrimaryContainer = palette.onPrimaryContainer,
                secondary = palette.accentVoice,
                onSecondary = palette.onPrimary,
                secondaryContainer = palette.accentVoiceContainer,
                onSecondaryContainer = palette.onVoiceContainer,
                tertiary = palette.accentFavorite,
                onTertiary = palette.onPrimary,
                tertiaryContainer = palette.accentFavoriteContainer,
                onTertiaryContainer = palette.accentFavorite,
                error = palette.semanticError,
                errorContainer = palette.semanticErrorContainer,
                background = palette.surfaceCanvas,
                onBackground = palette.textPrimary,
                surface = palette.surfaceCanvas,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceHigh,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.textMuted,
                outlineVariant = palette.outlineVariant,
                surfaceContainerLowest = palette.surfaceCard,
                surfaceContainerLow = palette.surfaceCard,
                surfaceContainer = palette.surfaceLow,
                surfaceContainerHigh = palette.surfaceHigh,
                surfaceContainerHighest = palette.surfaceHighest
            )
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !useDark
            insetsController.isAppearanceLightNavigationBars = !useDark
        }
    }

    CompositionLocalProvider(LocalSlopeColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
