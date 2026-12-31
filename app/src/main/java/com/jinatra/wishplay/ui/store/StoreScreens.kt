package com.jinatra.wishplay.ui.store

import androidx.compose.foundation.clickable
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
    "Xbox" to "xbox.com", "Nintendo" to "nintendo.", "Google Play" to "play.google.com"
)

/** The game's own page in each store when a release source linked it, else a search there. */
internal fun storeLinks(game: Game): List<Pair<String, String>> {
    val known = game.releaseEvidence.values.flatten().map { it.url }.filter { it.startsWith("https://") }
    val platforms = game.platforms.keys.joinToString(" ")
    fun has(vararg names: String) = names.any { platforms.contains(it, ignoreCase = true) }
    val stores = buildList {
        // Epic and GOG sell far from everything, so they show only with a real page or price.
        if (has("PC")) addAll(listOf("Steam", "Epic Games", "GOG"))
        if (has("PS4", "PS5", "PlayStation")) add("PlayStation")
        if (has("Xbox")) add("Xbox")
        if (has("Switch", "Nintendo")) add("Nintendo")
        if (has("Android")) add("Google Play")
    }
    return stores.mapNotNull { store ->
        val page = known.firstOrNull { Uri.parse(it).host.orEmpty().contains(STORE_HOSTS.getValue(store)) }
        if (page == null && (store == "Epic Games" || store == "GOG")) null else store to (page ?: storeSearch(store, game.title))
    }
}

/** A search for the title in a store that has no page we know. */
internal fun storeSearch(store: String, title: String): String {
    val query = Uri.encode(title)
    return when (store) {
        "Steam" -> "https://store.steampowered.com/search/?term=$query"
        "Epic Games" -> "https://store.epicgames.com/browse?q=$query"
        "GOG" -> "https://www.gog.com/en/games?query=$query"
        "itch.io" -> "https://itch.io/search?q=$query"
        "PlayStation" -> "https://store.playstation.com/search/$query"
        "Xbox" -> "https://www.xbox.com/search/results/games?q=$query"
        "Nintendo" -> "https://www.nintendo.com/us/search/#q=$query"
        else -> "https://play.google.com/store/search?q=$query&c=apps"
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
                // We already know which store was opened, so one tap is enough.
                val visited = if (visit.store in GAME_STORES) visit.store else "Steam"
                Text(if (visit.free) "Did you claim ${visit.title}?" else "Did you get ${visit.title} on $visited?", color = Ink, style = MaterialTheme.typography.headlineMedium)
                Pill(if (visit.free) "Yes, add to My games" else "Yes", {
                    viewModel.answer(if (visit.free) visit.store else visited)
                }, Modifier.fillMaxWidth())
                Pill("No", { viewModel.answer(null) }, Modifier.fillMaxWidth(), filled = false)
                if (!visit.free) Text("I got it somewhere else  ›", color = Ink, fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().clickable { choosing = true }.padding(vertical = 12.dp))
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
