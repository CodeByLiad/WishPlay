package com.jinatra.wishplay.ui.road

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jinatra.wishplay.domain.model.Game
import com.jinatra.wishplay.ui.components.WishPlaySwitch

val Ground: Color @Composable get() = MaterialTheme.colorScheme.background
val Raised: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainer
val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val Ink: Color @Composable get() = MaterialTheme.colorScheme.onSurface
val Danger: Color @Composable get() = MaterialTheme.colorScheme.error

/** The colour behind the system bars, set by full-colour screens so they run edge to edge. */
var edgeTint by mutableStateOf<Color?>(null)

/** A dark shade of the game's own colour, always deep enough for white text. */
fun gameTint(hex: String): Color {
    val base = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color(0xFF1D3B8F))
    return lerp(base, Color.Black, .22f)
}

private val posterColours = java.util.concurrent.ConcurrentHashMap<String, String>()

/**
 * The colour of the game's poster, so the screen behind a card matches it. Falls back to the
 * game's stored colour while the image loads, or when there is none.
 */
@Composable
fun posterHex(game: Game): String {
    val url = game.coverUrl?.takeUnless { it.isBlank() } ?: return game.hueHex
    val context = androidx.compose.ui.platform.LocalContext.current
    val colour by androidx.compose.runtime.produceState(posterColours[url], url) {
        value = posterColours[url] ?: runCatching {
            val request = coil.request.ImageRequest.Builder(context).data(url).size(96).allowHardware(false).build()
            val drawable = coil.Coil.imageLoader(context).execute(request).drawable
            val bitmap = (drawable as android.graphics.drawable.BitmapDrawable).bitmap
            // Only the middle that a road card shows; colour cropped away would not match.
            val width = minOf(bitmap.width, (bitmap.height * 1.52f).toInt()).coerceAtLeast(1)
            val height = minOf(bitmap.height, (bitmap.width / 1.52f).toInt()).coerceAtLeast(1)
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, (bitmap.width - width) / 2, (bitmap.height - height) / 2, width, height)
            dominantHex(pixels)
        }.getOrNull()?.also { posterColours[url] = it }
    }
    return colour ?: game.hueHex
}

/** The most present vivid hue, darkened so white text stays readable. Grey art gives a dark grey. */
internal fun dominantHex(pixels: IntArray): String {
    val weights = FloatArray(24)
    val sums = Array(24) { FloatArray(2) }
    val hsv = FloatArray(3)
    for (pixel in pixels) {
        rgbToHsv(pixel, hsv)
        if (hsv[1] < .2f || hsv[2] < .15f) continue
        val bin = (hsv[0] / 15f).toInt().coerceIn(0, 23)
        val weight = hsv[1] * hsv[2]
        weights[bin] += weight
        sums[bin][0] += hsv[0] * weight
        sums[bin][1] += hsv[1] * weight
    }
    val best = weights.indices.maxByOrNull { weights[it] } ?: 0
    if (weights[best] < pixels.size * .01f) return "#34343C"
    return hsvToHex(sums[best][0] / weights[best], (sums[best][1] / weights[best]).coerceIn(.5f, .85f), .46f)
}

private fun rgbToHsv(pixel: Int, out: FloatArray) {
    val r = (pixel shr 16 and 255) / 255f
    val g = (pixel shr 8 and 255) / 255f
    val b = (pixel and 255) / 255f
    val max = maxOf(r, g, b)
    val delta = max - minOf(r, g, b)
    val hue = when {
        delta == 0f -> 0f
        max == r -> 60f * (((g - b) / delta + 6f) % 6f)
        max == g -> 60f * ((b - r) / delta + 2f)
        else -> 60f * ((r - g) / delta + 4f)
    }
    out[0] = hue; out[1] = if (max == 0f) 0f else delta / max; out[2] = max
}

private fun hsvToHex(h: Float, s: Float, v: Float): String {
    fun channel(n: Int): Int {
        val k = (n + h / 60f) % 6f
        return ((v - v * s * maxOf(0f, minOf(k, 4f - k, 1f))) * 255).toInt()
    }
    return "#%02X%02X%02X".format(channel(5), channel(3), channel(1))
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
fun Pill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = true, danger: Boolean = false,
    /** Set on a pill that is one choice among several, so screen readers say which is picked. */
    selected: Boolean? = null) {
    Box(
        modifier.clip(CircleShape)
            .background(if (danger) Danger else if (filled) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.primary, .3f))
            .then(if (selected == null) Modifier.clickable(role = Role.Button, onClick = onClick)
                else Modifier.selectable(selected, role = Role.Tab, onClick = onClick))
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (danger) MaterialTheme.colorScheme.onError else if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
    }
}

/** A page with a Back button, a large title and a scrolling body. */
@Composable
fun RoadPage(title: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null,
    floating: (@Composable () -> Unit)? = null,
    side: Dp = 20.dp, gap: Dp = 10.dp, content: LazyListScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Ground)) {
        // Back and the page's own button stay put while the list scrolls under them.
        Row(Modifier.fillMaxWidth().padding(start = side, end = side, top = 16.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Pill("Back", onBack, filled = false)
            action?.invoke()
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = side, end = side, bottom = if (floating != null) 96.dp else 40.dp),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            item {
                Text(title, color = Ink, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
            }
            content()
        }
        // The page's main action floats over the list, like the button bar on the home screen.
        if (floating != null) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp)) { floating() }
        }
    }
}

@Composable
fun CardBox(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Raised).padding(horizontal = 16.dp, vertical = 4.dp), content = content)
}

@Composable
fun LineRow(title: String, note: String? = null, onClick: (() -> Unit)? = null, modifier: Modifier = Modifier, end: @Composable () -> Unit = {
    if (onClick != null) Text("›", color = Muted, fontSize = 20.sp)
}) {
    Row(
        modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .defaultMinSize(minHeight = 56.dp).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontWeight = FontWeight.SemiBold)
            if (note != null) Text(note, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        end()
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, note: String? = null) {
    LineRow(title, note, modifier = Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange)) {
        WishPlaySwitch(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun GameLine(game: Game, note: String, onClick: () -> Unit, end: @Composable () -> Unit = { Text("›", color = Muted, fontSize = 20.sp) }) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Cover(game, Modifier.width(56.dp).height(76.dp).clip(RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f)) {
            Text(game.title, color = Ink, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(note, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        end()
    }
}
