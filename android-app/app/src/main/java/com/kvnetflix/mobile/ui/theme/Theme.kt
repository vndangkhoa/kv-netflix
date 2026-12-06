package com.kvnetflix.mobile.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

data class AppColors(
    val bgPrimary: Color,
    val bgSecondary: Color,
    val bgTertiary: Color,
    val bgElevated: Color,
    val bgGrouped: Color,
    val glassSurface: Color,
    val glassSurfaceClear: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val separator: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textDim: Color,
    val accent: Color,
    val accentText: Color,
    val onAccent: Color,
    val accentHover: Color,
    val accentBg: Color,
    val accentBgHover: Color,
    val borderPrimary: Color,
    val borderSubtle: Color,
    val cardBackground: Color,
    val semanticGreen: Color,
    val semanticRed: Color,
    val semanticBlue: Color,
    val semanticOrange: Color,
    val semanticIndigo: Color,
    val hoverOverlay: Color,
    val scrim: Color,
    val isDark: Boolean
)

val LocalAppColors = staticCompositionLocalOf { appColors(isDark = true) }

object KvTheme {
    val colors: AppColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAppColors.current
}

fun appColors(isDark: Boolean): AppColors {
    return if (isDark) {
        AppColors(
            bgPrimary = DarkBgPrimary,
            bgSecondary = DarkBgSecondary,
            bgTertiary = DarkBgTertiary,
            bgElevated = DarkBgElevated,
            bgGrouped = DarkBgGrouped,
            glassSurface = DarkGlassSurface,
            glassSurfaceClear = DarkGlassSurfaceClear,
            glassBorder = DarkGlassBorder,
            glassHighlight = DarkGlassHighlight,
            separator = DarkSeparator,
            textPrimary = DarkTextPrimary,
            textSecondary = DarkTextSecondary,
            textMuted = DarkTextMuted,
            textDim = DarkTextMuted,
            accent = KvGold,
            accentText = KvGold,
            onAccent = KvOnAccent,
            accentHover = KvGoldHover,
            accentBg = KvGoldBgDark,
            accentBgHover = KvGoldBgDark,
            borderPrimary = DarkGlassBorder,
            borderSubtle = DarkSeparator,
            cardBackground = DarkBgSecondary,
            semanticGreen = DarkGreen,
            semanticRed = DarkRed,
            semanticBlue = DarkBlue,
            semanticOrange = DarkOrange,
            semanticIndigo = DarkIndigo,
            hoverOverlay = DarkHoverOverlay,
            scrim = DarkScrim,
            isDark = true
        )
    } else {
        AppColors(
            bgPrimary = LightBgPrimary,
            bgSecondary = LightBgSecondary,
            bgTertiary = LightBgTertiary,
            bgElevated = LightBgElevated,
            bgGrouped = LightBgGrouped,
            glassSurface = LightGlassSurface,
            glassSurfaceClear = LightGlassSurfaceClear,
            glassBorder = LightGlassBorder,
            glassHighlight = LightGlassHighlight,
            separator = LightSeparator,
            textPrimary = LightTextPrimary,
            textSecondary = LightTextSecondary,
            textMuted = LightTextMuted,
            textDim = LightTextMuted,
            accent = KvGold,
            accentText = KvGoldLightText,
            onAccent = KvOnAccent,
            accentHover = KvGoldHover,
            accentBg = KvGoldBgLight,
            accentBgHover = KvGoldBgLight,
            borderPrimary = LightGlassBorder,
            borderSubtle = LightSeparator,
            cardBackground = LightBgSecondary,
            semanticGreen = LightGreen,
            semanticRed = LightRed,
            semanticBlue = LightBlue,
            semanticOrange = LightOrange,
            semanticIndigo = LightIndigo,
            hoverOverlay = LightHoverOverlay,
            scrim = LightScrim,
            isDark = false
        )
    }
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun KvTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = appColors(darkTheme)
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            primaryContainer = colors.accentBg,
            onPrimaryContainer = colors.accentText,
            secondary = colors.accent,
            onSecondary = colors.onAccent,
            background = colors.bgPrimary,
            onBackground = colors.textPrimary,
            surface = colors.bgSecondary,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.bgTertiary,
            onSurfaceVariant = colors.textSecondary,
            error = colors.semanticRed,
            onError = Color.White,
            outline = colors.borderPrimary,
            outlineVariant = colors.separator
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            primaryContainer = colors.accentBg,
            onPrimaryContainer = colors.accentText,
            secondary = colors.accent,
            onSecondary = colors.onAccent,
            background = colors.bgPrimary,
            onBackground = colors.textPrimary,
            surface = colors.bgSecondary,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.bgTertiary,
            onSurfaceVariant = colors.textSecondary,
            error = colors.semanticRed,
            onError = Color.White,
            outline = colors.borderPrimary,
            outlineVariant = colors.separator
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(view, darkTheme) {
            val window = view.context.findActivity()?.window
            if (window != null) {
                @Suppress("DEPRECATION")
                window.statusBarColor = Color.Transparent.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color.Transparent.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
            onDispose {}
        }
    }

    CompositionLocalProvider(LocalAppColors provides colors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content
        )
    }
}
