package com.jinatra.wishplay.ui.library

import com.jinatra.wishplay.ui.components.Dropdown
import androidx.compose.material3.MaterialTheme
import com.jinatra.wishplay.ui.road.Ink
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinatra.wishplay.domain.model.GAME_STORES
import com.jinatra.wishplay.domain.model.Game
import com.jinatra.wishplay.domain.model.PlayStatus
import com.jinatra.wishplay.ui.road.*

internal enum class GameSort(val label: String) {
    OLDEST("Oldest added"), NEWEST("Recently added"), RELEASE("Release date"), NAME("Name A to Z"), RATING("My rating")
}

internal fun List<Game>.sortedFor(sort: GameSort): List<Game> = when (sort) {
    GameSort.OLDEST -> sortedBy { it.orderIndex }
    GameSort.NEWEST -> sortedByDescending { it.orderIndex }
    // Games still coming first, soonest first; then those without a date; then what is already out.
    GameSort.RELEASE -> sortedWith(compareBy<Game>({ val days = it.daysUntilRelease(); if (days == null) 1 else if (days >= 0) 0 else 2 },
        { val days = it.daysUntilRelease() ?: 0; if (days >= 0) days else -days }))
    GameSort.NAME -> sortedBy { it.title.lowercase() }
    GameSort.RATING -> sortedByDescending { it.rating }
}

private fun note(game: Game) = listOfNotNull(
    game.playStatus.label,
    game.timesBeaten.takeIf { it > 0 }?.let { "beaten ${it}×" },
    game.ownedOn.takeIf { it.isNotEmpty() }?.joinToString(", ")
).joinToString(" · ")

/** A pill that is picked or not; [multi] when several may be picked together. */
@Composable
fun Choice(text: String, selected: Boolean, multi: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).background(if (selected) MaterialTheme.colorScheme.primary else Raised)
            .then(if (multi) Modifier.toggleable(selected, role = Role.Checkbox) { onClick() }
                else Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick))
            .heightIn(min = 48.dp).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = if (selected) MaterialTheme.colorScheme.onPrimary else Ink, fontWeight = FontWeight.Bold) }
}

@Composable
fun MyGamesScreen(
    games: List<Game>,
    onBack: () -> Unit,
    onOpenGame: (String) -> Unit,
    onAddGame: () -> Unit,
    onStats: () -> Unit,
    onDeals: () -> Unit,
    /** How many of these games are on sale today; null while that is unknown. */
    onSale: Int? = null
) {
    var grid by rememberSaveable { mutableStateOf(true) }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var picked by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(GameSort.OLDEST) }
    val platforms = games.flatMap { it.platforms.keys }.distinct().sortedWith(String.CASE_INSENSITIVE_ORDER)
    // A platform that no saved game has any more stops filtering.
    val chosen = picked.split('\n').filter { it in platforms }
    val shown = games.filter { game ->
        (filter == null || game.playStatus.name == filter) &&
            (chosen.isEmpty() || game.platforms.keys.any { it in chosen }) &&
            game.title.contains(query.trim(), ignoreCase = true)
    }.sortedFor(sort)

    RoadPage("My games", onBack, action = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            var sorting by remember { mutableStateOf(false) }
            Box {
                FilledIconButton(onClick = { sorting = true }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort, now ${sort.label}")
                }
                DropdownMenu(expanded = sorting, onDismissRequest = { sorting = false }) {
                    GameSort.entries.forEach { option ->
                        DropdownMenuItem(text = { Text(option.label) }, onClick = { sort = option; sorting = false },
                            trailingIcon = if (option == sort) { { Icon(Icons.Default.Check, contentDescription = "Selected") } } else null)
                    }
                }
            }
            FilledIconButton(onClick = { grid = !grid }, modifier = Modifier.size(48.dp)) {
                Icon(if (grid) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                    contentDescription = if (grid) "List view" else "Grid view")
            }
        }
    }, floating = { Pill("Add a game", onAddGame) }, side = 24.dp, gap = 16.dp) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SummaryCard(onSale?.toString() ?: "–", "on sale now", Color(0xFF0F6B4C), onDeals, Modifier.weight(1f))
                val beaten = games.count { it.timesBeaten > 0 }
                SummaryCard("$beaten", if (beaten == 1) "game beaten" else "games beaten", Color(0xFF5B3FA8), onStats, Modifier.weight(1f))
            }
        }
        item {
            val statuses = listOf<Pair<String?, String>>(null to "All ${games.size}") +
                PlayStatus.entries.map { status -> status.name to "${status.label} ${games.count { it.playStatus == status }}" }
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                TextField(
                    value = query, onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.extraLarge,
                    placeholder = { Text("Search my games") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = if (query.isEmpty()) null else {
                        { IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "Clear search") } }
                    },
                    colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Dropdown(
                        label = "Show",
                        value = statuses.first { it.first == filter }.second,
                        options = statuses,
                        isSelected = { it == filter },
                        onPick = { filter = it },
                        modifier = Modifier.weight(1f),
                        tint = Color(0xFF5B3FA8)
                    )
                    Dropdown(
                        label = "Platform",
                        value = when (chosen.size) { 0 -> "All"; 1 -> chosen[0]; else -> "${chosen.size} selected" },
                        options = listOf<Pair<String?, String>>(null to "All") + platforms.map { it to it },
                        isSelected = { if (it == null) chosen.isEmpty() else it in chosen },
                        onPick = { pick ->
                            picked = if (pick == null) "" else (if (pick in chosen) chosen - pick else chosen + pick).joinToString("\n")
                        },
                        modifier = Modifier.weight(1f),
                        multi = true,
                        tint = Color(0xFF0F6B4C)
                    )
                }
            }
        }
        if (shown.isEmpty()) item {
            Text(if (games.isEmpty()) "No games yet. Add the first one." else "No games match your search and filters.", color = Muted, modifier = Modifier.padding(vertical = 40.dp))
        } else if (grid) {
            items(shown.chunked(3)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { game ->
                        Column(Modifier.weight(1f).clickable(role = Role.Button) { onOpenGame(game.id) }) {
                            Cover(game, Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp)))
                            Text(game.title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(game.playStatus.label + if (game.timesBeaten > 0) " · ${game.timesBeaten}×" else "", color = Muted, fontSize = 12.sp)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        } else {
            items(shown, key = { it.id }) { game -> GameLine(game, note(game), { onOpenGame(game.id) }) }
        }
    }
}

@Composable
private fun SummaryCard(number: String, label: String, colour: Color, onClick: () -> Unit, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(colour).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(number, color = Color.White, fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.Black)
        Text("$label  ›", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
fun StatsScreen(games: List<Game>, onBack: () -> Unit) {
    val year = java.time.LocalDate.now().year
    fun yearOf(millis: Long) = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).year
    RoadPage("Your stats", onBack) {
        // The year so far, and the one just gone while it is still fresh.
        listOf(year, year - 1).forEach { shown ->
            val beaten = games.filter { game -> game.beatenAt?.let { yearOf(it) == shown } == true }
            if (shown == year || beaten.isNotEmpty()) item {
                CardBox {
                    Text("Your $shown", color = Ink, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 16.dp))
                    if (beaten.isEmpty()) Text("Games you mark as beaten this year show up here.", color = Muted, modifier = Modifier.padding(vertical = 16.dp))
                    else {
                        LineRow(if (beaten.size == 1) "Game beaten" else "Games beaten") { Text("${beaten.size}", color = Ink, style = MaterialTheme.typography.headlineMedium) }
                        LineRow("Hours in those games") { Text("${beaten.sumOf { it.hoursPlayed }}", color = Ink, style = MaterialTheme.typography.headlineMedium) }
                        val rated = beaten.filter { it.rating > 0 }
                        if (rated.isNotEmpty()) LineRow("Your average rating") { Text("%.1f ★".format(rated.map { it.rating }.average()), color = Ink, style = MaterialTheme.typography.headlineMedium) }
                        beaten.sortedByDescending { it.beatenAt }.forEach { LineRow(it.title, note = if (it.rating > 0) "★".repeat(it.rating) else null) {} }
                    }
                }
            }
        }
        item { Text("All time", color = Ink, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 16.dp)) }
        item {
            CardBox {
                listOf(
                    "Games beaten" to games.count { it.timesBeaten > 0 },
                    "Finishes in total" to games.sumOf { it.timesBeaten },
                    "Hours played" to games.sumOf { it.hoursPlayed },
                    "Games you own" to games.count { it.ownedOn.isNotEmpty() }
                ).forEach { (label, value) -> LineRow(label) { Text("$value", color = Ink, style = MaterialTheme.typography.headlineMedium) } }
            }
        }
        val stores = GAME_STORES.map { store -> store to games.count { store in it.ownedOn } }.filter { it.second > 0 }
        if (stores.isNotEmpty()) item { CardBox { stores.forEach { (store, count) -> LineRow(store) { Text("$count", color = Muted) } } } }
    }
}

@Composable
private fun Stepper(value: Int, label: String, onChange: (Int) -> Unit, ink: Color = Ink) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onChange(-1) }, enabled = value > 0, modifier = Modifier.semantics { contentDescription = "One fewer: $label" }) { Text("−", fontSize = 24.sp, color = ink.copy(alpha = if (value > 0) 1f else .3f)) }
        Text("$value", color = ink, style = MaterialTheme.typography.headlineMedium)
        TextButton(onClick = { onChange(1) }, modifier = Modifier.semantics { contentDescription = "One more: $label" }) { Text("+", fontSize = 24.sp, color = ink.copy(alpha = if (true) 1f else .3f)) }
    }
}

@Composable
private fun Choice(label: String, value: String, colour: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(colour).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(label, color = Color.White, fontSize = 11.sp)
        Text("$value  ▾", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

private enum class Panel { STATUS, HISTORY, OWNED }

/** The player's own details for one game: status, finishes, history and where the copy lives. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YoursCard(game: Game, update: ((Game) -> Game) -> Unit) {
    var panel by rememberSaveable { mutableStateOf<Panel?>(null) }
    fun beat(delta: Int) = update {
        val times = (it.timesBeaten + delta).coerceAtLeast(0)
        val status = if (delta > 0 && it.playStatus in listOf(PlayStatus.WISHLIST, PlayStatus.BACKLOG)) PlayStatus.PLAYED else it.playStatus
        it.copy(timesBeaten = times, playStatus = status)
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("Status", game.playStatus.label, Color(0xFF5B3FA8), Modifier.weight(1f)) { panel = Panel.STATUS }
            Choice("I own it on", game.ownedOn.joinToString(", ").ifEmpty { "Not yet" }, Color(0xFF0F6B4C), Modifier.weight(1f)) { panel = Panel.OWNED }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Times beaten", color = Color(0xFF14161C), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Stepper(game.timesBeaten, "times beaten", ::beat, ink = Color(0xFF14161C))
        }
        Text("Play history and rating  ›", color = Color(0xFF5B3FA8), fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { panel = Panel.HISTORY }.padding(vertical = 16.dp))
    }
    val open = panel ?: return
    ModalBottomSheet(onDismissRequest = { panel = null }, containerColor = Raised) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, bottom = 28.dp)) {
            when (open) {
                Panel.STATUS -> {
                    Text("Status of ${game.title}", color = Ink, style = MaterialTheme.typography.headlineMedium)
                    PlayStatus.entries.forEach { status ->
                        LineRow(status.label, onClick = { update { it.copy(playStatus = status) }; panel = null }) {
                            if (game.playStatus == status) Text("✓", color = Ink)
                        }
                    }
                }
                Panel.HISTORY -> {
                    var hours by rememberSaveable { mutableStateOf(game.hoursPlayed.takeIf { it > 0 }?.toString().orEmpty()) }
                    var notes by rememberSaveable { mutableStateOf(game.playNotes) }
                    var rating by rememberSaveable { mutableIntStateOf(game.rating) }
                    Text("Play history", color = Ink, style = MaterialTheme.typography.headlineMedium)
                    LineRow("Times beaten") { Stepper(game.timesBeaten, "times beaten", ::beat) }
                    Row {
                        (1..5).forEach { star ->
                            TextButton(onClick = { rating = if (rating == star) 0 else star }, modifier = Modifier.weight(1f).semantics { contentDescription = if (star == 1) "1 star" else "$star stars"; selected = star == rating }) {
                                Text("★", fontSize = 30.sp, color = if (star <= rating) Color(0xFFFFD34D) else MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                    OutlinedTextField(hours, { value -> hours = value.filter(Char::isDigit).take(6) }, label = { Text("Hours played") }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                    OutlinedTextField(notes, { notes = it.take(20_000) }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), minLines = 3)
                    Pill("Save", {
                        update { it.copy(hoursPlayed = hours.toIntOrNull() ?: 0, playNotes = notes, rating = rating) }
                        panel = null
                    }, Modifier.fillMaxWidth().padding(top = 14.dp))
                }
                Panel.OWNED -> {
                    Text("Where you own it", color = Ink, style = MaterialTheme.typography.headlineMedium)
                    (GAME_STORES + (game.ownedOn - GAME_STORES.toSet())).forEach { store ->
                        SwitchRow(store, store in game.ownedOn, { on -> update { it.copy(ownedOn = if (on) it.ownedOn + store else it.ownedOn - store) } })
                    }
                    Pill("Done", { panel = null }, Modifier.fillMaxWidth().padding(top = 10.dp))
                }
            }
        }
    }
}
