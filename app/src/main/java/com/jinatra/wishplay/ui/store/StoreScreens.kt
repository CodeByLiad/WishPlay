package com.jinatra.wishplay.ui.store

import com.jinatra.wishplay.ui.road.Ink
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil.compose.AsyncImage
import com.jinatra.wishplay.domain.model.GAME_STORES
import com.jinatra.wishplay.domain.model.Game
import com.jinatra.wishplay.domain.model.ReleaseStatus
import com.jinatra.wishplay.ui.road.*

/** Store search pages for places that publish no price we can read. */
private fun storePages(game: Game): List<Pair<String, String>> {
    val query = Uri.encode(game.title)
    val platforms = game.platforms.keys.joinToString(" ")
    fun has(vararg names: String) = names.any { platforms.contains(it, ignoreCase = true) }
    return buildList {
        if (has("PC")) {
            add("Epic Games" to "https://store.epicgames.com/browse?q=$query")
            add("GOG" to "https://www.gog.com/en/games?query=$query")
            add("Steam" to "https://store.steampowered.com/search/?term=$query")
        }
        if (has("PS4", "PS5", "PlayStation")) add("PlayStation" to "https://store.playstation.com/search/$query")
        if (has("Xbox")) add("Xbox" to "https://www.xbox.com/search/results/games?q=$query")
        if (has("Switch", "Nintendo")) add("Nintendo" to "https://www.nintendo.com/us/search/#q=$query")
        if (has("Android")) add("Google Play" to "https://play.google.com/store/search?q=$query&c=apps")
        if (has("iOS")) add("App Store" to "https://apps.apple.com/us/search?term=$query")
    }
}

@Composable
fun BuyScreen(viewModel: StoreViewModel, gameId: String, onBack: () -> Unit) {
    val game by remember(gameId) { viewModel.game(gameId) }.collectAsState(initial = null)
    val offers by viewModel.offers.collectAsState()
    val uri = LocalUriHandler.current
    val current = game
    LaunchedEffect(current?.id) { if (current != null && "PC" in current.platforms) viewModel.loadOffers(current) }

    fun visit(store: String, url: String) {
        val target = current ?: return
        viewModel.remember(PendingVisit(free = false, title = target.title, store = store, gameId = target.id)) {
            runCatching { uri.openUri(url) }
        }
    }

    RoadPage(if (current?.status() == ReleaseStatus.OUT_NOW) "Best price" else "Where to buy", onBack) {
        if (current == null) return@RoadPage
        item { Text(current.title, color = Muted) }
        val pc = "PC" in current.platforms
        if (pc && offers.items == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        val found = offers.items.orEmpty().takeIf { pc }.orEmpty()
        if (found.isNotEmpty()) {
            item {
                CardBox {
                    found.forEach { offer ->
                        LineRow(
                            offer.store,
                            note = if (offer.local) "Price in your country" + if (offer.discount > 0) " · ${offer.discount}% off" else ""
                            else "US price" + if (offer.discount > 0) " · ${offer.discount}% off" else "",
                            onClick = { visit(offer.store, offer.url) }
                        ) { Text(offer.price + "  ›", color = Ink, fontWeight = FontWeight.Bold) }
                    }
                }
            }
            item { Text("Shop prices outside your country can differ at checkout. You pay on the store's page, never in WishPlay.", color = Muted, style = MaterialTheme.typography.bodySmall) }
        } else if (pc && offers.items != null) {
            item { Text(if (offers.failed) "Prices did not load. Check your connection, or open a store below." else "No price listed yet. Open a store below.", color = Muted) }
            if (offers.failed) item { Pill("Try again", { viewModel.loadOffers(current) }, filled = false) }
        }
        val pages = storePages(current).filter { page -> found.none { it.store == page.first } }
        if (pages.isNotEmpty()) item {
            CardBox { pages.forEach { (store, url) -> LineRow(store, note = "Open the store to see the price", onClick = { visit(store, url) }) } }
        }
    }
}

@Composable
fun FreeScreen(viewModel: StoreViewModel, onBack: () -> Unit) {
    val giveaways by viewModel.giveaways.collectAsState()
    val uri = LocalUriHandler.current
    LaunchedEffect(Unit) { viewModel.loadGiveaways() }
    RoadPage("Free games", onBack) {
        item { Text("Claim once, keep forever", color = Ink, style = MaterialTheme.typography.headlineMedium) }
        val items = giveaways.items
        if (items == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        else if (items.isEmpty()) {
            item { Text(if (giveaways.failed) "The list did not load. Check your connection." else "Nothing is free to claim right now.", color = Muted) }
            if (giveaways.failed) item { Pill("Try again", viewModel::loadGiveaways, filled = false) }
        } else {
            items(items, key = { it.id }) { gift ->
                CardBox {
                    if (gift.imageUrl != null) AsyncImage(gift.imageUrl, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.padding(top = 12.dp).fillMaxWidth().aspectRatio(2.2f).clip(RoundedCornerShape(14.dp)))
                    LineRow(gift.title, note = listOfNotNull(gift.store, gift.worth?.let { "was $it" }, gift.endDate?.let { "claim by $it" }).joinToString(" · "))
                    Pill("Claim on ${gift.store}", {
                        viewModel.remember(PendingVisit(free = true, title = gift.title, store = gift.store, imageUrl = gift.imageUrl)) {
                            runCatching { uri.openUri(gift.claimUrl) }
                        }
                    }, Modifier.fillMaxWidth().padding(bottom = 12.dp))
                }
            }
        }
        item { TextButton(onClick = { runCatching { uri.openUri("https://www.gamerpower.com") } }) { Text("Giveaway data by GamerPower", color = Muted) } }
    }
}

@Composable
fun DealsScreen(viewModel: StoreViewModel, onBack: () -> Unit, onOpenGame: (String) -> Unit) {
    val sales by viewModel.sales.collectAsState()
    LaunchedEffect(Unit) { viewModel.loadSales() }
    RoadPage("Deals on your games", onBack) {
        val items = sales.items
        if (items == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        else if (items.isEmpty()) item { Text(if (sales.failed) "Deals did not load. Check your connection." else "None of your Steam games is on sale today.", color = Muted) }
        else items(items, key = { it.first.id }) { (game, offer) ->
            GameLine(game, "${offer.discount}% off on Steam", { onOpenGame(game.id) }) { Text(offer.price, color = Ink, fontWeight = FontWeight.Bold) }
        }
    }
}

/** Sits above every screen and asks about the last store visit when the app comes back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseQuestion(viewModel: StoreViewModel) {
    val question by viewModel.question.collectAsState()
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) viewModel.askIfPending() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val visit = question ?: return
    var choosing by remember(visit) { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = { viewModel.answer(null) }, containerColor = Raised) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!choosing) {
                Text(if (visit.free) "Did you claim ${visit.title}?" else "Did you buy ${visit.title}?", color = Ink, style = MaterialTheme.typography.headlineMedium)
                Pill(if (visit.free) "Yes, add to My games" else "Yes, I bought it", {
                    if (visit.free) viewModel.answer(visit.store) else choosing = true
                }, Modifier.fillMaxWidth())
                Pill("No", { viewModel.answer(null) }, Modifier.fillMaxWidth(), filled = false)
            } else {
                Text("Where did you buy it?", color = Ink, style = MaterialTheme.typography.headlineMedium)
                // A key shop sells a code that is normally used on Steam.
                val first = if (visit.store in GAME_STORES) visit.store else "Steam"
                (listOf(first) + (GAME_STORES - first)).forEach { store ->
                    LineRow(store, note = if (store == first) "Suggested" else null, onClick = { viewModel.answer(store) })
                }
            }
        }
    }
}
