package com.jinatra.wishplay.ui.store

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jinatra.wishplay.data.remote.api.Giveaway
import com.jinatra.wishplay.ui.components.Dropdown
import com.jinatra.wishplay.ui.road.*
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

private enum class Offer(val label: String) { ALL("All"), KEEP("Keep forever"), LIMITED("Limited time") }
private enum class Order(val label: String) { HIGH("Price: high to low"), LOW("Price: low to high"), ENDING("Ending soon") }

/** Each store's own colour, deep enough for white text. */
private fun storeColour(store: String) = Color(
    when (store) {
        "Steam" -> 0xFF17436B
        "Epic Games" -> 0xFF2A2A30
        "GOG" -> 0xFF5B2A86
        "itch.io" -> 0xFFB3304A
        "Google Play" -> 0xFF0F6B4C
        "App Store" -> 0xFF0A5FB4
        "PlayStation" -> 0xFF00439C
        "Xbox" -> 0xFF0E7A0D
        "Nintendo" -> 0xFFB80D15
        else -> 0xFF8A3418
    }
)

private fun timeLeft(endDate: String?): String? {
    val end = endDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    val days = ChronoUnit.DAYS.between(LocalDate.now(), end)
    return when {
        days < 0 -> null
        days == 0L -> "Ends today"
        days == 1L -> "1 day left"
        else -> "$days days left"
    }
}

@Composable
fun FreeScreen(viewModel: StoreViewModel, onBack: () -> Unit) {
    val giveaways by viewModel.giveaways.collectAsState()
    val uri = LocalUriHandler.current
    var offer by rememberSaveable { mutableStateOf(Offer.ALL) }
    var order by rememberSaveable { mutableStateOf(Order.HIGH) }
    LaunchedEffect(Unit) { viewModel.loadGiveaways() }
    val items = giveaways.items
    val shown = items.orEmpty()
        .filter { offer == Offer.ALL || it.limited == (offer == Offer.LIMITED) }
        .let { list ->
            when (order) {
                Order.HIGH -> list.sortedByDescending { it.value }
                Order.LOW -> list.sortedBy { it.value }
                Order.ENDING -> list.sortedBy { it.endDate ?: "9999" }
            }
        }

    fun claim(gift: Giveaway) {
        viewModel.remember(PendingVisit(free = true, title = gift.title, store = gift.store, imageUrl = gift.imageUrl)) {
            runCatching { uri.openUri(gift.claimUrl) }
        }
    }

    RoadPage("Free games", onBack, action = {
        // No total when no price is known: "$0 free now" would say nothing.
        if (shown.sumOf { it.value } > 0) Badge(
            "$" + String.format(Locale.US, "%.0f", shown.sumOf { it.value }) + " free now",
            Color(0xFF8A3418), Color.White, Modifier
        )
    }) {
        if (items == null) {
            items(5) { com.jinatra.wishplay.ui.components.SkeletonRow() }
            return@RoadPage
        }
        if (items.isEmpty()) {
            item { Text(if (giveaways.failed) giveaways.note ?: "The list did not load. Check your connection." else "Nothing is free to claim right now.", color = Muted) }
            if (giveaways.failed) item { Pill("Try again", viewModel::loadGiveaways, filled = false) }
            return@RoadPage
        }
        item {
            // Always one row: each filter gets half, whatever it currently says.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Dropdown("Type", offer.label, Offer.entries.map { it to it.label }, { it == offer }, { offer = it },
                    Modifier.weight(1f), tint = Color(0xFF5B3FA8))
                Dropdown("Sort by", order.label.removePrefix("Price: "), Order.entries.map { it to it.label }, { it == order }, { order = it },
                    Modifier.weight(1f), tint = Color(0xFF0F6B4C))
            }
        }
        giveaways.note?.let { note ->
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(note, color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    if (!note.endsWith("\u2026")) TextButton(onClick = viewModel::loadGiveaways) { Text("Try again", color = Ink) }
                }
            }
        }
        if (shown.isEmpty()) item {
            Text(
                if (offer == Offer.LIMITED) "No limited-time free play is listed right now." else "Nothing matches this filter.",
                color = Muted, modifier = Modifier.padding(vertical = 30.dp)
            )
        }
        // The first in the chosen order is the top pick; the rest are a shelf, three to a row.
        shown.firstOrNull()?.let { top -> item(key = "top") { TopPick(top) { claim(top) } } }
        if (shown.size > 1) item {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (shown.drop(1).none { it.limited }) "More to keep" else "More free games", color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                Text(if (shown.size == 2) "1 game" else "${shown.size - 1} games", color = Muted, fontSize = 12.sp)
            }
        }
        items(shown.drop(1).chunked(3), key = { it.first().id }) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { gift -> ShelfGame(gift, { claim(gift) }, Modifier.weight(1f)) }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (giveaways.note?.contains("Only Epic") != true) item { TextButton(onClick = { runCatching { uri.openUri("https://www.gamerpower.com") } }) { Text("Giveaway data by GamerPower", color = Muted) } }
    }
}

@Composable
private fun Art(gift: Giveaway, ratio: Float, small: Boolean = false) {
    val colour = storeColour(gift.store)
    Box(Modifier.fillMaxWidth().aspectRatio(ratio).background(colour)) {
        if (gift.imageUrl != null) {
            // Wide box art is shown whole on a tall tile, over a faded copy of itself, so no title is cut off.
            if (small) AsyncImage(gift.imageUrl, contentDescription = null, contentScale = ContentScale.Crop, alpha = .35f, modifier = Modifier.matchParentSize())
            AsyncImage(gift.imageUrl, contentDescription = null, contentScale = if (small) ContentScale.Fit else ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
        if (small) Text(gift.store, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1,
            modifier = Modifier.align(Alignment.BottomStart).padding(5.dp).clip(CircleShape).background(colour).padding(horizontal = 7.dp, vertical = 2.dp))
        else Badge(gift.store, colour, Color.White, Modifier.align(Alignment.TopStart).padding(8.dp))
    }
}

@Composable
private fun Price(gift: Giveaway, small: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (small) 5.dp else 8.dp)) {
        Text("FREE", color = Ink, fontSize = if (small) 14.sp else 18.sp, fontWeight = FontWeight.Black)
        gift.worth?.let { Text(it, color = Muted, fontSize = if (small) 11.sp else 13.sp, textDecoration = TextDecoration.LineThrough) }
    }
}

private fun note(gift: Giveaway) = listOfNotNull(if (gift.limited) "Limited time" else "Keep forever", timeLeft(gift.endDate)).joinToString(" · ")

@Composable
private fun ClaimButton(gift: Giveaway, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onClick, modifier = modifier, shape = CircleShape) {
        Text(if (gift.limited) "Play" else "Claim", fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TopPick(gift: Giveaway, onClaim: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Raised)) {
        Art(gift, 2.3f)
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text(gift.title, color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Price(gift)
                Text(note(gift), color = Muted, fontSize = 12.sp)
            }
            ClaimButton(gift, onClaim)
        }
    }
}

/** A poster on the shelf; tapping it opens the store to claim. */
@Composable
private fun ShelfGame(gift: Giveaway, onClaim: () -> Unit, modifier: Modifier) {
    Column(modifier.clickable(onClickLabel = if (gift.limited) "Play" else "Claim", role = Role.Button, onClick = onClaim)) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))) { Art(gift, 0.75f, small = true) }
        Text(gift.title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp))
        Price(gift, small = true)
        timeLeft(gift.endDate)?.let { Text(it, color = Muted, fontSize = 11.sp) }
    }
}

@Composable
private fun Badge(text: String, background: Color, content: Color, modifier: Modifier) {
    Text(text, color = content, fontWeight = FontWeight.Bold, fontSize = 13.sp,
        modifier = modifier.clip(CircleShape).background(background).padding(horizontal = 12.dp, vertical = 6.dp))
}
