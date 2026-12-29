package com.jinatra.wishplay.ui.road

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jinatra.wishplay.domain.model.Game
import com.jinatra.wishplay.ui.components.WishPlaySwitch

val Ground = Color(0xFF0B0B0F)
val Raised = Color(0xFF17171F)
val Muted = Color(0xFFC3C3CE)
val Danger = Color(0xFFFF9B9B)

/** The colour behind the system bars, set by full-colour screens so they run edge to edge. */
var edgeTint by mutableStateOf(Ground)

/** A dark shade of the game's own colour, always deep enough for white text. */
fun gameTint(hex: String): Color {
    val base = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color(0xFF1D3B8F))
    return lerp(base, Color.Black, .22f)
}

@Composable
fun Cover(game: Game, modifier: Modifier = Modifier) {
    Box(modifier.background(gameTint(game.hueHex)), contentAlignment = Alignment.Center) {
        Text(game.title.take(1).uppercase(), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        if (!game.coverUrl.isNullOrBlank()) {
            var loaded by remember(game.coverUrl) { mutableStateOf("Artwork loading") }
            AsyncImage(game.coverUrl, contentDescription = null, contentScale = ContentScale.Crop,
                onSuccess = { loaded = "Artwork loaded" }, onError = { loaded = "Artwork unavailable" },
                modifier = Modifier.matchParentSize().semantics { stateDescription = loaded })
        }
    }
}

@Composable
fun Pill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = true, danger: Boolean = false) {
    Box(
        modifier.clip(CircleShape)
            .background(if (danger) Danger else if (filled) Color.White else Color(0xE6202028))
            .clickable(role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (filled || danger) Color(0xFF08080A) else Color.White, fontWeight = FontWeight.Bold)
    }
}

/** A page with a Back button, a large title and a scrolling body. */
@Composable
fun RoadPage(title: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null, content: LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().background(Ground),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Pill("Back", onBack, filled = false)
                action?.invoke()
            }
        }
        item {
            Text(title, color = Color.White, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
        }
        content()
    }
}

@Composable
fun CardBox(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Raised).padding(horizontal = 16.dp, vertical = 4.dp), content = content)
}

@Composable
fun LineRow(title: String, note: String? = null, onClick: (() -> Unit)? = null, end: @Composable () -> Unit = {
    if (onClick != null) Text("›", color = Muted, fontSize = 20.sp)
}) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .defaultMinSize(minHeight = 52.dp).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
            if (note != null) Text(note, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        end()
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, note: String? = null) {
    LineRow(title, note) { WishPlaySwitch(checked = checked, onCheckedChange = onChange) }
}

@Composable
fun GameLine(game: Game, note: String, onClick: () -> Unit, end: @Composable () -> Unit = { Text("›", color = Muted, fontSize = 20.sp) }) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Cover(game, Modifier.width(56.dp).height(76.dp).clip(RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f)) {
            Text(game.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(note, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        end()
    }
}
