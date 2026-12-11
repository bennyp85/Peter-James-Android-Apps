package com.webuilt.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

val LocalWeBuiltColors = staticCompositionLocalOf { WarmParchmentColors }

@Composable
fun WeBuiltTheme(
    themeMode: WeBuiltThemeMode,
    content: @Composable () -> Unit
) {
    val palette = when (themeMode) {
        WeBuiltThemeMode.PARCHMENT -> WarmParchmentColors
        WeBuiltThemeMode.SLATE -> SlateDarkColors
    }

    val materialScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accentGold,
            onPrimary = palette.background,
            background = palette.background,
            onBackground = palette.onBackground,
            surface = palette.surface,
            onSurface = palette.onBackground
        )
    } else {
        lightColorScheme(
            primary = palette.accentGold,
            onPrimary = palette.cardSurface,
            background = palette.background,
            onBackground = palette.onBackground,
            surface = palette.surface,
            onSurface = palette.onBackground
        )
    }

    CompositionLocalProvider(LocalWeBuiltColors provides palette) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = WeBuiltTypography,
            content = content
        )
    }
}
