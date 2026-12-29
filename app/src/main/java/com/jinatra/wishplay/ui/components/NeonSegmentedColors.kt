package com.jinatra.wishplay.ui.components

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
        activeContainerColor = androidx.compose.ui.graphics.lerp(Color(0xFF17171F), accent, .25f), activeContentColor = accent, activeBorderColor = accent,
        inactiveContainerColor = Color(0xFF17171F), inactiveContentColor = Color(0xFFC3C3CE),
        inactiveBorderColor = accent.copy(alpha = .35f),
        disabledActiveContainerColor = Color(0xFF17171F), disabledInactiveContainerColor = Color(0xFF17171F))
}
