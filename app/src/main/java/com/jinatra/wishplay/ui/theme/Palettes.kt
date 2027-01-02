package com.jinatra.wishplay.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** The colour themes. Each has a dark and a light form, and its own launcher icon. */
enum class ThemeFamily(
    val key: String, val label: String,
    private val darkMain: Long, private val darkAccent: Long,
    private val lightMain: Long, private val lightAccent: Long, private val lightInk: Long
) {
    BLACK("black", "Black", 0xFFA98BFF, 0xFFA98BFF, 0xFF5B3FA8, 0xFF5B3FA8, 0xFF0B0B0F),
    PORCELAIN("porcelain", "Porcelain", 0xFF6F86FF, 0xFFFF6B45, 0xFF3452FF, 0xFFFF5A36, 0xFF14161F),
    MATCHA("matcha", "Matcha", 0xFF6DB36A, 0xFFF2822E, 0xFF2E6A39, 0xFFF0701F, 0xFF14201A),
    LAGOON("lagoon", "Lagoon", 0xFF2FB3B5, 0xFFFF7F5F, 0xFF0B8A8F, 0xFFFF7A59, 0xFF0A2224),
    SAFFRON("saffron", "Saffron", 0xFFF59A4D, 0xFFF2822E, 0xFFD4580A, 0xFFE8590C, 0xFF231710),
    CINNABAR("cinnabar", "Cinnabar", 0xFFFF6B5E, 0xFFFF9A1F, 0xFFC4121F, 0xFFFF8A00, 0xFF2A0C0E),
    WISTERIA("wisteria", "Wisteria", 0xFFA98BFF, 0xFF8F6BF5, 0xFF6B46D6, 0xFF7C4DE8, 0xFF1D1530),
    BLUSH("blush", "Blush", 0xFFFF5FA2, 0xFFB27CF0, 0xFFE0116B, 0xFF7B2CBF, 0xFF2B0F1E),
    GRAPHITE("graphite", "Graphite", 0xFFFF6B45, 0xFFFF6B45, 0xFFD63A1F, 0xFFFF4D2E, 0xFF141414);

    fun scheme(dark: Boolean): ColorScheme = if (dark) darkScheme() else lightScheme()

    private fun darkScheme(): ColorScheme {
        // Black keeps a deeper ground than the colour themes, which share one charcoal.
        val black = this == BLACK
        val ground = if (black) Color(0xFF0B0B0F) else Color(0xFF121214)
        val card = if (black) Color(0xFF17171F) else Color(0xFF1B1B1E)
        val high = if (black) Color(0xFF202028) else Color(0xFF232327)
        val highest = if (black) Color(0xFF2B2B36) else Color(0xFF2E2E33)
        val main = Color(darkMain)
        val onMain = Color(0xFF0A0B10)
        val ink = if (black) Color.White else Color(0xFFF2F2F3)
        val muted = if (black) Color(0xFFC3C3CE) else Color(0xFFA9A9B1)
        return darkColorScheme(
            primary = main, onPrimary = onMain, primaryContainer = main, onPrimaryContainer = onMain,
            secondary = main, onSecondary = onMain, secondaryContainer = highest, onSecondaryContainer = ink,
            tertiary = Color(darkAccent), onTertiary = onMain, tertiaryContainer = high, onTertiaryContainer = ink,
            background = ground, onBackground = ink, surface = ground, onSurface = ink,
            surfaceVariant = card, onSurfaceVariant = muted,
            surfaceContainerLowest = ground, surfaceContainerLow = card, surfaceContainer = card,
            surfaceContainerHigh = high, surfaceContainerHighest = highest,
            outline = Color(0xFF8C8C99), outlineVariant = highest,
            error = ErrorDark, errorContainer = ErrorContainerDark, onErrorContainer = OnErrorContainerDark
        )
    }

    private fun lightScheme(): ColorScheme {
        val black = this == BLACK
        val ground = if (black) Color.White else Color(0xFFF4F3EE)
        val card = if (black) Color(0xFFF1F1F4) else Color.White
        val high = if (black) Color(0xFFE8E8EC) else Color(0xFFE9E7DF)
        val highest = if (black) Color(0xFFDDDDE3) else Color(0xFFE0DDD3)
        val main = Color(lightMain)
        val ink = Color(lightInk)
        return lightColorScheme(
            primary = main, onPrimary = Color.White, primaryContainer = main, onPrimaryContainer = Color.White,
            secondary = main, onSecondary = Color.White, secondaryContainer = highest, onSecondaryContainer = ink,
            tertiary = Color(lightAccent), onTertiary = Color.White, tertiaryContainer = high, onTertiaryContainer = ink,
            background = ground, onBackground = ink, surface = ground, onSurface = ink,
            surfaceVariant = card, onSurfaceVariant = Color(0xFF55555C),
            surfaceContainerLowest = card, surfaceContainerLow = card, surfaceContainer = card,
            surfaceContainerHigh = high, surfaceContainerHighest = highest,
            outline = Color(0xFF77777F), outlineVariant = highest,
            error = ErrorLight, errorContainer = ErrorContainerLight, onErrorContainer = OnErrorContainerLight
        )
    }

    companion object {
        fun fromKey(key: String?) = entries.find { it.key == key } ?: BLACK
    }
}
