package com.jinatra.wishplay.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

val LocalThemeFamily = staticCompositionLocalOf { ThemeFamily.BLACK }

/** For full-colour screens: the theme's dark form with white text, whatever the light or dark setting. */
@Composable
fun OnColour(content: @Composable () -> Unit) {
    val scheme = LocalThemeFamily.current.scheme(dark = true)
    MaterialTheme(colorScheme = scheme, shapes = MaterialTheme.shapes, typography = MaterialTheme.typography) {
        CompositionLocalProvider(LocalContentColor provides Color.White, content = content)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WishPlayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    family: ThemeFamily = ThemeFamily.BLACK,
    content: @Composable () -> Unit
) {
    val colorScheme = family.scheme(darkTheme)

    val customColors = WishPlayCustomColors(
        pageBackground = colorScheme.background,
        surfaceContainer = colorScheme.surfaceContainer,
        surfaceContainerHigh = colorScheme.surfaceContainerHigh,
        surfaceContainerHighest = colorScheme.surfaceContainerHighest,
        outlineVariant = colorScheme.outlineVariant,
        success = if (darkTheme) SuccessGreenDark else SuccessGreenLight,
        successContainer = if (darkTheme) SuccessGreenContainerDark else SuccessGreenContainerLight,
        accent = colorScheme.primary,
        onAccent = colorScheme.onPrimary,
        track = colorScheme.surfaceContainerHighest,
        scrim = if (darkTheme) ScrimDark else ScrimLight,
        error = if (darkTheme) ErrorDark else ErrorLight,
        errorContainer = if (darkTheme) ErrorContainerDark else ErrorContainerLight
    )

    CompositionLocalProvider(LocalWishPlayColors provides customColors, LocalThemeFamily provides family) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = Shapes(extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
                medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(36.dp)),
            typography = WishPlayTypography,
            content = content
        )
    }
}
