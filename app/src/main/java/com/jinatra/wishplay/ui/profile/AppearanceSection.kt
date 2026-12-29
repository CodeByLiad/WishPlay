package com.jinatra.wishplay.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jinatra.wishplay.ui.library.Choice
import com.jinatra.wishplay.ui.theme.ThemeFamily

/** Light or dark, then one preview card for each theme. */
@Composable
fun AppearanceSection(family: String, mode: String, onFamily: (String) -> Unit, onMode: (String) -> Unit) {
    val dark = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (key, label) ->
                Choice(label, mode == key) { onMode(key) }
            }
        }
        ThemeFamily.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { entry ->
                    ThemeCard(entry, dark, entry.key == family, Modifier.weight(1f)) { onFamily(entry.key) }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Text("The app icon takes the theme's colour after you leave the app.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ThemeCard(family: ThemeFamily, dark: Boolean, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val preview = family.scheme(dark)
    val outline = MaterialTheme.colorScheme.onSurface
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
            .border(3.dp, if (selected) outline else Color.Transparent, RoundedCornerShape(24.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(preview.background).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.size(56.dp, 8.dp).clip(CircleShape).background(preview.onBackground.copy(alpha = .7f)))
            Box(Modifier.fillMaxWidth().height(26.dp).clip(RoundedCornerShape(8.dp)).background(preview.surfaceContainer))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp, 14.dp).clip(CircleShape).background(preview.primary))
                Box(Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(preview.tertiary))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(family.label, color = outline, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
            if (selected) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = outline)
        }
    }
}
