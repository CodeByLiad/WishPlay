package com.jinatra.wishplay.ui.components

import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.TextButton
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * A button that shows the current choice and opens the other choices as a two-column grid.
 * With [multi], each choice has a checkbox and the menu stays open so several can be picked.
 */
@Composable
fun <T> Dropdown(
    label: String,
    value: String,
    options: List<Pair<T, String>>,
    isSelected: (T) -> Boolean,
    onPick: (T) -> Unit,
    modifier: Modifier = Modifier,
    multi: Boolean = false,
    /** A filled button with the label above the value; give it a width, as long values are cut short. */
    tint: Color? = null
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        val content = if (tint != null) Color.White else MaterialTheme.colorScheme.onSurface
        Row(
            (if (tint != null) Modifier.fillMaxWidth() else Modifier)
                .clip(CircleShape).background(tint ?: MaterialTheme.colorScheme.surfaceContainer)
                .testTag(label).clickable(role = Role.DropdownList) { open = true }
                .defaultMinSize(minHeight = 48.dp).padding(start = 18.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (tint == null) Text("$label: $value", color = content, fontWeight = FontWeight.Bold)
            else Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(label, color = content, fontSize = 11.sp, lineHeight = 14.sp)
                Text(value, color = content, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = content)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Column(Modifier.width(320.dp).padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (key, text) ->
                            val chosen = isSelected(key)
                            val pick = { if (!multi) open = false; onPick(key) }
                            Row(
                                Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                    .background(if (chosen) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .testTag("option:$text")
                                    .then(
                                        if (multi) Modifier.toggleable(value = chosen, role = Role.Checkbox) { pick() }
                                        else Modifier.selectable(selected = chosen, role = Role.RadioButton) { pick() }
                                    )
                                    .heightIn(min = 52.dp).padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (multi) Checkbox(checked = chosen, onCheckedChange = null)
                                Text(
                                    text,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                if (multi) TextButton(onClick = { open = false }, modifier = Modifier.align(Alignment.End)) { Text("Done") }
            }
        }
    }
}
