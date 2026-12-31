package com.jinatra.wishplay.ui.details

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.jinatra.wishplay.data.remote.api.StoreOffer
import com.jinatra.wishplay.data.remote.api.Trailer
import com.jinatra.wishplay.domain.model.Game
import com.jinatra.wishplay.ui.components.Skeleton
import com.jinatra.wishplay.ui.road.Cover
import com.jinatra.wishplay.ui.road.Pill
import com.jinatra.wishplay.ui.store.Loaded
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Gold = Color(0xFFFFD166)
private val OnGold = Color(0xFF2A1700)
private val OnWhite = Color(0xFF14161C)

private fun shortDate(value: String?): String? = value?.let {
    runCatching { LocalDate.parse(it).format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())) }.getOrNull()
}

/** The trailer is the header: poster with a play button, then the video in the same place. */
@Composable
fun TrailerHeader(
    game: Game, tint: Color, trailer: Loaded<Trailer>,
    onBack: () -> Unit, onAlert: () -> Unit, onShare: () -> Unit, onWatchElsewhere: () -> Unit
) {
    var playing by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val found = trailer.items?.firstOrNull()?.takeUnless { failed }
    val youtube = game.trailerYoutubeId
    val canPlay = !game.isCustom && trailer.items != null

    Box(Modifier.fillMaxWidth().height(300.dp)) {
        val art = game.coverUrl ?: game.logoUrl ?: found?.thumbnail
        Cover(game.copy(coverUrl = art), Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(.55f to Color.Transparent, 1f to tint)))
        if (playing && found != null) {
            TrailerPlayer(found.url, Modifier.matchParentSize()) { failed = true; playing = false; onWatchElsewhere() }
        } else if (canPlay) {
            Box(
                Modifier.align(Alignment.Center).size(72.dp).clip(CircleShape).background(Color.White)
                    .clickable(role = Role.Button) { if (youtube == null && found != null) playing = true else onWatchElsewhere() }
                    .semantics { contentDescription = "Play trailer" },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.PlayArrow, contentDescription = null, tint = tint, modifier = Modifier.size(40.dp)) }
            Text(
                if (youtube == null && found != null) "Tap to play the trailer" else "Find the trailer on YouTube",
                color = Color.White, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 20.dp, vertical = 8.dp)
            )
        } else if (!game.isCustom) {
            Skeleton(Modifier.align(Alignment.Center).size(72.dp), 36.dp)
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Pill("Back", onBack, filled = false)
            Spacer(Modifier.weight(1f))
            val round = Modifier.clip(CircleShape).background(Color(0x99000000))
            if (game.inWishlist) IconButton(onAlert, round) {
                Icon(if (game.alertEnabled) Icons.Default.Notifications else Icons.Default.NotificationsOff,
                    if (game.alertEnabled) "Turn release alerts off" else "Turn release alerts on", tint = Color.White)
            }
            IconButton(onShare, round) { Icon(Icons.Default.Share, "Share", tint = Color.White) }
        }
    }
}

@Composable
private fun TrailerPlayer(url: String, modifier: Modifier, onError: () -> Unit) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(url)))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) = onError()
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player.pause() }
    AndroidView(
        { (android.view.LayoutInflater.from(it).inflate(com.jinatra.wishplay.R.layout.trailer_player, null) as PlayerView).apply { this.player = player } },
        modifier.background(Color.Black)
    )
}

/** Days left and the best price, side by side. */
@Composable
fun CountAndPrice(game: Game, days: Int?, offers: Loaded<StoreOffer>, best: StoreOffer?) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(22.dp)).background(Color.White).padding(16.dp)) {
            val big = when {
                days != null && days > 0 -> "$days"
                days != null -> "Out now"
                else -> game.expectedYear ?: "TBA"
            }
            val size = if (big.length <= 4) 46.sp else 30.sp
            Text(big, color = OnWhite, fontWeight = FontWeight.Black, fontSize = size, lineHeight = 50.sp, maxLines = 1)
            val date = shortDate(game.releaseDate)
            Text(
                when {
                    days != null && days > 0 -> (if (days == 1) "day to go" else "days to go") + date?.let { ", $it" }.orEmpty()
                    days != null -> date?.let { "since $it" } ?: "Ready to play"
                    else -> "Date not announced"
                },
                color = OnWhite, fontWeight = FontWeight.Bold
            )
            game.movedFromDate?.takeIf { it.isNotBlank() }?.let { Text("Delayed from $it", color = OnWhite, fontSize = 12.sp) }
        }
        Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(22.dp)).background(Gold).padding(16.dp)) {
            if ("PC" in game.platforms && offers.items == null && !game.isCustom) {
                Skeleton(Modifier.fillMaxWidth(.7f).height(40.dp))
                Skeleton(Modifier.padding(top = 10.dp).fillMaxWidth().height(16.dp), 8.dp)
            } else {
                val price = best?.price ?: "See stores"
                Text(price, color = OnGold, fontWeight = FontWeight.Black, fontSize = if (price.length <= 7) 36.sp else 24.sp, lineHeight = 50.sp, maxLines = 1)
                Text(best?.let { "cheapest, at ${it.store}" } ?: if (offers.failed) "Prices did not load" else "No price to compare yet",
                    color = OnGold, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Priced shops first with the cheapest on top, then the stores that publish no price. */
@Composable
fun StoreBoard(offers: Loaded<StoreOffer>, loading: Boolean, best: StoreOffer?, pages: List<Pair<String, String>>, onRetry: () -> Unit, onOpen: (String, String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (loading) repeat(2) { Skeleton(Modifier.fillMaxWidth().height(72.dp), 20.dp) }
        if (best != null) Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Gold)
                .clickable(role = Role.Button) { onOpen(best.store, best.url) }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(best.price, color = OnGold, fontWeight = FontWeight.Black, fontSize = 26.sp)
                Text("Cheapest: ${best.store}" + if (best.discount > 0) ", ${best.discount}% off" else "", color = OnGold)
            }
            Text("Get it", color = Color.White, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(CircleShape).background(OnGold).padding(horizontal = 20.dp, vertical = 12.dp))
        }
        val priced = offers.items.orEmpty().filter { it != best }.map { Triple(it.store, it.price, it.url) }
        val rest = pages.filter { page -> offers.items.orEmpty().none { it.store == page.first } }.map { Triple(it.first, null as String?, it.second) }
        (priced + rest).chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (store, price, url) ->
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(Color(0x26FFFFFF))
                            .clickable(role = Role.Button) { onOpen(store, url) }.padding(14.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (price != null) Text(price, color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp)
                        Text(store, color = Color.White, fontWeight = FontWeight.Bold)
                        if (price == null) Text("See price", color = Color.White, fontSize = 13.sp)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (offers.failed) Pill("Try prices again", onRetry, filled = false)
        if (offers.items.orEmpty().any { it.local }) Text(
            "Steam shows your country's price. Shops are compared in US dollars.", color = Color.White, fontSize = 12.sp)
    }
}
