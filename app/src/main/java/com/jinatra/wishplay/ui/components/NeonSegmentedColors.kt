package com.jinatra.wishplay.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButtonColors
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.jinatra.wishplay.ui.theme.WishPlayThemeColors

/** Segmented-button colours matching the neon chips: accent when active, dark navy otherwise. */
@Composable
fun neonSegmentedColors(): SegmentedButtonColors {
    val accent = WishPlayThemeColors.accent
    return SegmentedButtonDefaults.colors(
        activeContainerColor = androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.surfaceContainer, accent, .25f), activeContentColor = accent, activeBorderColor = accent,
        inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainer, inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        inactiveBorderColor = accent.copy(alpha = .35f),
        disabledActiveContainerColor = MaterialTheme.colorScheme.surfaceContainer, disabledInactiveContainerColor = MaterialTheme.colorScheme.surfaceContainer)
}
