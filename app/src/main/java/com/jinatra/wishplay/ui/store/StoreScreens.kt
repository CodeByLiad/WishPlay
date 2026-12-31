package com.jinatra.wishplay.ui.store

import com.jinatra.wishplay.ui.road.Ink
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.jinatra.wishplay.domain.model.GAME_STORES
import com.jinatra.wishplay.domain.model.Game
import com.jinatra.wishplay.domain.model.ReleaseStatus
import com.jinatra.wishplay.ui.road.*

private val STORE_HOSTS = mapOf(
    "Steam" to "steampowered.com", "Epic Games" to "epicgames.com", "GOG" to "gog.com", "PlayStation" to "playstation.com",
    "Xbox" to "xbox.com", "Nintendo" to "nintendo.", "Google Play" to "play.google.com", "App Store" to "apps.apple.com"
)

/** The game's own page in each store when a release source linked it, else a search there. */
internal fun storeLinks(game: Game): List<Pair<String, String>> {
    val known = game.releaseEvidence.values.flatten().map { it.url }.filter { it.startsWith("https://") }
    return storePages(game).map { (store, search) ->
        store to (known.firstOrNull { Uri.parse(it).host.orEmpty().contains(STORE_HOSTS.getValue(store)) } ?: search)
    }
}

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
fun DealsScreen(viewModel: StoreViewModel, onBack: () -> Unit, onOpenGame: (String) -> Unit) {
    val sales by viewModel.sales.collectAsState()
    LaunchedEffect(Unit) { viewModel.loadSales() }
    RoadPage("Deals on your games", onBack) {
        val items = sales.items
        if (items == null) items(5) { com.jinatra.wishplay.ui.components.SkeletonRow() }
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
