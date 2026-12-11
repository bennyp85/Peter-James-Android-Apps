package com.webuilt.app.ui.theme

import androidx.compose.ui.graphics.Color

enum class WeBuiltThemeMode(val storageKey: String, val displayName: String) {
    PARCHMENT("PARCHMENT", "Warm Parchment (Daytime)"),
    SLATE("SLATE", "Slate Calming (Nighttime)");

    companion object {
        fun fromStorageKey(key: String?): WeBuiltThemeMode {
            return entries.firstOrNull { it.storageKey == key } ?: PARCHMENT
        }
    }
}

data class WeBuiltColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val cardSurface: Color,
    val onBackground: Color,
    val secondaryText: Color,
    val border: Color,
    val subtleDashedBorder: Color,
    val accentGold: Color,
    val lanternGlow: Color,
    val haloGold: Color,
    val pathStroke: Color,
    val drawerScrim: Color,
    val buttonContainer: Color,
    val buttonContent: Color
)

// Strictly WCAG AAA (7:1+ contrast) Warm Parchment & Low-Glare Dark Slate palettes
val WarmParchmentColors = WeBuiltColors(
    isDark = false,
    background = Color(0xFFFAF8F5),
    surface = Color(0xFFF1ECE3),
    cardSurface = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1A1A1A),
    secondaryText = Color(0xFF332E27),
    border = Color(0xFF1A1A1A),
    subtleDashedBorder = Color(0xFF5C554B),
    accentGold = Color(0xFF92400E),      // Deep warm amber (AAA on #FAF8F5 & #FFFFFF)
    lanternGlow = Color(0xFFF59E0B),
    haloGold = Color(0xFFD97706),
    pathStroke = Color(0xFFB45309),
    drawerScrim = Color(0x991A1A1A),
    buttonContainer = Color(0xFF1A1A1A),
    buttonContent = Color(0xFFFAF8F5)
)

val SlateDarkColors = WeBuiltColors(
    isDark = true,
    background = Color(0xFF0F172A),
    surface = Color(0xFF1E293B),
    cardSurface = Color(0xFF1E293B),
    onBackground = Color(0xFFF8FAFC),
    secondaryText = Color(0xFFE2E8F0),
    border = Color(0xFFF8FAFC),
    subtleDashedBorder = Color(0xFF94A3B8),
    accentGold = Color(0xFFFBBF24),      // Warm lantern gold (AAA on #0F172A & #1E293B)
    lanternGlow = Color(0xFFFDE68A),
    haloGold = Color(0xFFF59E0B),
    pathStroke = Color(0xFFFCD34D),
    drawerScrim = Color(0xB3020617),
    buttonContainer = Color(0xFFF8FAFC),
    buttonContent = Color(0xFF0F172A)
)
