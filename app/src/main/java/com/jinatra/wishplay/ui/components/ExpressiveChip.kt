package com.jinatra.wishplay.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.jinatra.wishplay.ui.theme.WishPlayThemeColors

@Composable
fun ExpressiveChip(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null, label: String, count: Int? = null) {
    val accent = WishPlayThemeColors.accent
    FilterChip(selected = selected, onClick = onClick, modifier = modifier.heightIn(min = 48.dp),
        label = { Text(if (count == null) label else "$label $count") },
        leadingIcon = if (selected) { { Icon(Icons.Default.Check, null, Modifier.size(18.dp)) } } else leadingIcon,
        shape = RoundedCornerShape(50),
        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selected,
            borderColor = accent.copy(alpha = .35f), selectedBorderColor = accent),
        colors = FilterChipDefaults.filterChipColors(containerColor = Color(0xFF14112B),
            labelColor = Color(0xFFC3BED7), iconColor = accent,
            selectedContainerColor = androidx.compose.ui.graphics.lerp(Color(0xFF14112B), accent, .25f), selectedLabelColor = accent,
            selectedLeadingIconColor = accent))
}
