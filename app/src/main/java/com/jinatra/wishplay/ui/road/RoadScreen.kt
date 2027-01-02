package com.jinatra.wishplay.ui.road

import com.jinatra.wishplay.ui.theme.OnColour
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinatra.wishplay.domain.model.Game
import com.jinatra.wishplay.domain.model.ReleaseStatus
import com.jinatra.wishplay.ui.wishlist.WishlistViewModel
import java.time.LocalDate
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private data class Stop(val game: Game, val date: LocalDate?, val days: Int?, val quietDays: Int, val released: Boolean = false)

private val shortDate = DateTimeFormatter.ofPattern("MMM\nd", Locale.getDefault())
private val longDate = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
private val releasedOn = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
private val releasedStamp = DateTimeFormatter.ofPattern("MMM\nyyyy", Locale.getDefault())

/** Games already out, newest first. They follow the upcoming ones on the road. */
private fun releasedStops(games: List<Game>): List<Stop> = games.filter { it.status() == ReleaseStatus.OUT_NOW }
    .map { game -> Stop(game, game.releaseDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }, null, 0, released = true) }
    .sortedByDescending { it.date ?: LocalDate.MIN }

private fun stopsFor(games: List<Game>, today: LocalDate): Pair<List<Stop>, List<Stop>> {
    var previous = today
    val dated = games.mapNotNull { game -> game.nextReleaseDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.let { game to it } }
        .filter { !it.second.isBefore(today) }
        .sortedBy { it.second }
        .map { (game, date) ->
            val quiet = ChronoUnit.DAYS.between(previous, date).toInt()
            previous = date
            Stop(game, date, ChronoUnit.DAYS.between(today, date).toInt(), quiet)
        }
    val unknown = games.filter { it.status() == ReleaseStatus.TBA }.map { Stop(it, null, null, 0) }
    return dated to unknown
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoadScreen(
    viewModel: WishlistViewModel,
    changeCount: Int,
    onOpenGame: (String) -> Unit,
    onAddGame: () -> Unit,
    onMyGames: () -> Unit,
    onFree: () -> Unit,
    onChanges: () -> Unit,
    onSettings: () -> Unit,
    onCalendar: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.onNotificationPermissionResult(it) }
    val today = LocalDate.now()
    val (dated, unknown) = remember(state.games, today) { stopsFor(state.games, today) }
    val released = remember(state.games) { releasedStops(state.games) }
    var filter by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("All") }
    // A game out today counts as both; listing it twice would repeat a list key.
    val stops = when (filter) {
        "Upcoming" -> dated + unknown
        "Released" -> released
        else -> dated + unknown + released.filter { out -> dated.none { it.game.id == out.game.id } }
    }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // The header follows whichever stop sits closest to the upper third of the road.
    val focused by remember(stops) {
        derivedStateOf {
            val info = list.layoutInfo
            val line = info.viewportStartOffset + (info.viewportEndOffset - info.viewportStartOffset) * .28f
            val visible = info.visibleItemsInfo.filter { it.key is String }
            val key = if (!list.canScrollBackward) stops.firstOrNull()?.game?.id
            else if (!list.canScrollForward) stops.lastOrNull()?.game?.id
            else visible.minByOrNull { kotlin.math.abs(it.offset + it.size / 2 - line) }?.key as? String
            stops.firstOrNull { it.game.id == key } ?: stops.firstOrNull()
        }
    }
    val tint by animateColorAsState(gameTint(focused?.game?.let { posterHex(it) } ?: "#1D3B8F"), label = "tint")
    // Read here, not inside the effect, so the bars follow every change of colour.
    val barColour = tint
    SideEffect { edgeTint = barColour }

    OnColour {
    Box(Modifier.fillMaxSize().background(tint)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 16.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    focused?.let { stop ->
                        if (stop.released) Text("Out now", color = Color.White, fontSize = 52.sp, lineHeight = 74.sp, fontWeight = FontWeight.ExtraBold)
                        else Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(stop.days?.toString() ?: "?", color = Color.White, fontSize = 72.sp, lineHeight = 74.sp, fontWeight = FontWeight.ExtraBold)
                            Text(
                                if (stop.days == 1) "day\nto go" else "days\nto go",
                                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 20.sp,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                        }
                        Text(
                            when {
                                stop.released -> stop.game.title + stop.date?.let { ", ${it.format(releasedOn)}" }.orEmpty()
                                stop.date != null -> "until ${stop.game.title}, ${stop.date.format(longDate)}"
                                else -> "${stop.game.title}: date not announced"
                            },
                            color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (changeCount > 0) Pill(if (changeCount == 1) "1 update" else "$changeCount updates", onChanges, Modifier.padding(end = 8.dp))
                IconButton(onSettings, Modifier.clip(CircleShape).background(Color(0x2EFFFFFF))) {
                    Icon(Icons.Default.Tune, contentDescription = "Settings", tint = Color.White)
                }
            }

            if (state.games.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
                    Text("Your road is empty", color = Color.White, style = MaterialTheme.typography.headlineLarge)
                    Text("Add the game you are waiting for and it takes its place by date.", color = Color.White, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp))
                    Pill("Add your first game", onAddGame, Modifier.fillMaxWidth())
                }
            } else {
                FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    listOf("All", "Upcoming", "Released").forEach { Pill(it, { filter = it; scope.launch { list.scrollToItem(0) } }, filled = filter == it, selected = filter == it) }
                }
                LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 16.dp, bottom = 136.dp)) {
                    stops.forEach { stop ->
                        // The heading only divides the two kinds; under the Released filter it would repeat the filter.
                        val heading = filter == "All" && stop.released && stop == stops.first { it.released }
                        if (heading) item {
                            Text("Ready to play", color = Color.White, style = MaterialTheme.typography.headlineMedium,
                                modifier = Modifier.padding(start = 24.dp, top = 32.dp, bottom = 8.dp))
                        }
                        // The road starts again below a heading, clear of its letters.
                        if (heading) item { Spacer(Modifier.height(8.dp)) }
                        else if (stop.date != null && !stop.released) item {
                            Box(Modifier.fillMaxWidth().height((16 + stop.quietDays * 2).coerceAtMost(144).dp)) {
                                RoadLine()
                                if (stop.quietDays > 9) Text("${stop.quietDays} days of nothing", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 72.dp))
                            }
                        } else item { Box(Modifier.fillMaxWidth().height(16.dp)) { RoadLine() } }
                        item(key = stop.game.id) { StopRow(stop, stop.game.id == focused?.game?.id) { onOpenGame(stop.game.id) } }
                    }
                    if (filter == "Released" && released.isEmpty()) item {
                        Text("None of your games is out yet.", color = Color.White, modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp))
                    }
                    if (filter != "Released" && dated.isEmpty() && unknown.isEmpty()) item {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
                            Text("Nothing on the way. Add a game that is not out yet to start a countdown.", color = Color.White, modifier = Modifier.padding(bottom = 12.dp))
                            Pill("Find upcoming games", onAddGame, Modifier.fillMaxWidth())
                        }
                    }
                    item { Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) { Pill("Open calendar", onCalendar, filled = false) } }
                }
            }
        }
        FlowRow(Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("My games", onMyGames, filled = false)
            Pill("Free", onFree, filled = false)
            Pill("Add a game", onAddGame)
        }
    }
    }

    if (state.showNotifPrimingSheet) {
        com.jinatra.wishplay.ui.alerts.sheets.NotificationPrimingSheet(
            onDismiss = viewModel::onDenyNotifications,
            onAllowClicked = {
                if (android.os.Build.VERSION.SDK_INT >= 33) permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                else viewModel.onDenyNotifications()
            }
        )
    }
}

@Composable
private fun BoxScope.RoadLine() {
    Box(Modifier.padding(start = 36.dp).width(4.dp).fillMaxHeight().background(Color(0x40FFFFFF)))
}

@Composable
private fun StopRow(stop: Stop, focused: Boolean, onClick: () -> Unit) {
    val scale by animateFloatAsState(if (focused) 1f else .94f, label = "scale")
    Box(Modifier.fillMaxWidth().height(214.dp)) {
        RoadLine()
        Text(stop.date?.format(if (stop.released) releasedStamp else shortDate) ?: if (stop.released) "Out" else stop.game.expectedYear?.let { "TBA\n$it" } ?: "TBA", color = Color.White, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 58.dp).width(76.dp))
        Box(Modifier.padding(start = 30.dp, top = 96.dp).size(16.dp).clip(CircleShape).background(Color.White))
        Box(
            Modifier.padding(start = 70.dp, end = 16.dp).fillMaxSize()
                .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (focused) 1f else .7f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, .5f) }
                .clip(RoundedCornerShape(26.dp)).clickable(role = Role.Button, onClick = onClick)
        ) {
            Cover(stop.game, Modifier.matchParentSize())
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEE000000))))
                .padding(start = 16.dp, end = 16.dp, top = 40.dp, bottom = 16.dp)) {
                Text(stop.game.title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, maxLines = 2)
                Text(stop.game.movedFromDate?.let { "Moved from $it" } ?: stop.game.reminderPlatforms.keys.joinToString(", "), color = Color.White, fontSize = 13.sp, maxLines = 1)
            }
        }
    }
}
