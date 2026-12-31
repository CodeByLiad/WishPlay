@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.jinatra.wishplay.ui.details

import com.jinatra.wishplay.ui.components.Dropdown
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jinatra.wishplay.R
import com.jinatra.wishplay.ui.components.ButtonStyle
import com.jinatra.wishplay.ui.components.CookieShapeType
import com.jinatra.wishplay.ui.components.ExpressiveButton
import com.jinatra.wishplay.ui.components.ExpressiveChip
import com.jinatra.wishplay.ui.components.GameLogo
import com.jinatra.wishplay.ui.components.WavyProgressIndicator
import com.jinatra.wishplay.ui.theme.BodyFontFamily
import com.jinatra.wishplay.ui.theme.DisplayFontFamily
import com.jinatra.wishplay.ui.theme.WishPlayThemeColors
import java.time.LocalDate

@Composable
fun GameDetailsScreen(
    viewModel: GameDetailsViewModel,
    onBack: () -> Unit,
    store: com.jinatra.wishplay.ui.store.StoreViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val customColors = WishPlayThemeColors
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    var showRemove by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val game = uiState.game
    if (game == null) {
        Column(modifier = Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            if (uiState.isLoading) DetailsSkeleton()
            else {
                Text(uiState.error ?: "Game details are unavailable.")
                ExpressiveButton(onClick = viewModel::refresh, text = "Try again")
            }
        }
        return
    }

    if (showRemove) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showRemove = false },
            title = { Text("Remove from wishlist?") },
            text = { Text("${game.title} will leave your wishlist and its release reminders will stop.") },
            confirmButton = { androidx.compose.material3.TextButton(onClick = {
                showRemove = false
                // A toast, not the page's snackbar: the page is closing.
                viewModel.toggleWishlist { message ->
                    android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
                    onBack()
                }
            }) { Text("Remove") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { showRemove = false }) { Text("Keep game") } }
        )
    }
    val tint = com.jinatra.wishplay.ui.road.gameTint(com.jinatra.wishplay.ui.road.posterHex(game))
    androidx.compose.runtime.SideEffect { com.jinatra.wishplay.ui.road.edgeTint = tint }
    val offers by store.offers.collectAsState()
    val trailer by store.trailer.collectAsState()
    val hasPc = "PC" in game.platforms && !game.isCustom
    LaunchedEffect(game.id, hasPc) { if (hasPc) store.loadOffers(game) }
    LaunchedEffect(game.id) { if (!game.isCustom) store.loadTrailer(game) }
    val shown = if (hasPc) offers else com.jinatra.wishplay.ui.store.Loaded(emptyList())
    val best = shown.items.orEmpty().filter { it.usd != null }.minByOrNull { it.usd!! }
    fun open(url: String) { runCatching { uriHandler.openUri(url) } }
    fun visit(name: String, url: String) {
        // Only a saved game gets the "did you buy it?" question afterwards.
        if (game.inWishlist) store.remember(com.jinatra.wishplay.ui.store.PendingVisit(false, game.title, name, game.id)) { open(url) }
        else open(url)
    }
    com.jinatra.wishplay.ui.theme.OnColour {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = tint,
        contentColor = Color.White,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // Inside the scroll, so the page reaches the bottom edge of the screen.
                .padding(bottom = paddingValues.calculateBottomPadding() + 40.dp)
        ) {
            TrailerHeader(game, tint, trailer, onBack = onBack, onAlert = viewModel::toggleAlert,
                onShare = {
                    val sendIntent = Intent().apply {
                        action = Intent.ACTION_SEND
                        putExtra(Intent.EXTRA_TEXT, "Follow ${game.title} on WishPlay!")
                        type = "text/plain"
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Share game"))
                },
                onWatchElsewhere = {
                    open(game.trailerYoutubeId?.let { "https://www.youtube.com/watch?v=$it" }
                        ?: "https://www.youtube.com/results?search_query=${Uri.encode("${game.title} official trailer")}")
                })

            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(game.title, fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.Black, color = Color.White,
                    modifier = Modifier.padding(top = 8.dp))
                Text(
                    listOfNotNull(if (game.isCustom) "Custom game · You added this yourself" else game.developer,
                        game.platforms.keys.joinToString(", ").ifEmpty { null }).joinToString(" · "),
                    color = Color.White
                )
                uiState.error?.let { Text(it, color = Color.White, modifier = Modifier.clickable { viewModel.refresh() }) }
                CountAndPrice(game, game.daysUntilRelease(), shown, best)
                if (!game.inWishlist) com.jinatra.wishplay.ui.road.Pill(
                    if (uiState.isUpdating) "Updating…" else "Add to wishlist",
                    { viewModel.toggleWishlist() }, Modifier.fillMaxWidth()
                )
                Text("Where to get it", style = MaterialTheme.typography.headlineMedium, color = Color.White, modifier = Modifier.padding(top = 10.dp))
                StoreBoard(shown, loading = hasPc && offers.items == null, best = best,
                    pages = com.jinatra.wishplay.ui.store.storeLinks(game), onRetry = { store.loadOffers(game) }, onOpen = ::visit)
                if (game.inWishlist) {
                    Text("Your copy", style = MaterialTheme.typography.headlineMedium, color = Color.White, modifier = Modifier.padding(top = 10.dp))
                    com.jinatra.wishplay.ui.library.YoursCard(game, viewModel::updateLibrary)
                }
                if (game.platforms.isNotEmpty()) Text("Release dates", style = MaterialTheme.typography.headlineMedium,
                    color = Color.White, modifier = Modifier.padding(top = 10.dp))
            }
            Spacer(Modifier.height(10.dp))

            // 5. Platform switcher
            if (game.platforms.size > 1) Dropdown(
                label = "Platform",
                value = uiState.selectedPlatform ?: "Choose",
                options = game.platforms.keys.map { it to it },
                isSelected = { it == uiState.selectedPlatform },
                onPick = viewModel::selectPlatform,
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (game.platforms.isNotEmpty()) Column(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Panel).padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                game.platforms.forEach { (platform, date) ->
                    Row(modifier = Modifier.fillMaxWidth().clickable { viewModel.selectPlatform(platform) }.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(platform, modifier = Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold)
                        Text(readable(date), color = Color.White)
                    }
                    val evidence = game.releaseEvidence[platform].orEmpty()
                    if (evidence.map { it.date }.distinct().size > 1) Text("Sources differ · linked store date shown above",
                        style = MaterialTheme.typography.bodySmall, color = Color.White)
                    evidence.forEach { source ->
                        Text("${source.source}: ${readable(source.date)}  ›",
                            style = MaterialTheme.typography.bodySmall, color = Color.White,
                            modifier = Modifier.clickable { open(source.url) }.padding(vertical = 8.dp))
                    }
                }
            }
            // With one platform there is nothing to switch between.
            if (game.platforms.size > 1) Dropdown(
                label = "Platform",
                value = uiState.selectedPlatform ?: "Choose",
                options = game.platforms.keys.map { it to it },
                isSelected = { it == uiState.selectedPlatform },
                onPick = viewModel::selectPlatform,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp),
                tint = Color(0xFF5B3FA8)
            )
            if (game.inWishlist) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Platforms to track", style = MaterialTheme.typography.headlineMedium)
                    Text("Only selected platforms send reminders.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Dropdown(
                        label = "Remind me for",
                        value = game.trackedPlatforms?.let { if (it.size > 2) "${it.size} selected" else it.joinToString(", ") } ?: "All platforms",
                        options = listOf<Pair<String?, String>>(null to "All platforms") + game.platforms.keys.map { it to it },
                        isSelected = { if (it == null) game.trackedPlatforms == null else game.trackedPlatforms?.contains(it) == true },
                        onPick = viewModel::trackPlatforms,
                        multi = true
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            // 7. Notes Section for Custom Game
            if (game.isCustom) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Your notes",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (!game.customNotes.isNullOrBlank()) game.customNotes else "No notes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "WishPlay can't fetch covers, trailers or requirements for custom games. Your alerts still work.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            } else {
                // 9. About Section
                if (!game.about.isNullOrBlank()) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "About",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = androidx.core.text.HtmlCompat.fromHtml(game.about, androidx.core.text.HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // 10. System Requirements Section
                val activePlatform = uiState.selectedPlatform ?: "PC"
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (activePlatform == "PC") "System requirements" else "Requirements",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    when (activePlatform) {
                        "PC" -> {
                            androidx.compose.material3.SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                listOf("min" to "Minimum", "rec" to "Recommended").forEachIndexed { index, (mode, label) ->
                                    SegmentedButton(selected = uiState.reqMode == mode, onClick = { viewModel.setReqMode(mode) },
                                        shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(index, 2), colors = androidx.compose.material3.SegmentedButtonDefaults.colors(
                                            activeContainerColor = Color.White, activeContentColor = Color.Black, activeBorderColor = Color.White,
                                            inactiveContainerColor = Panel, inactiveContentColor = Color.White, inactiveBorderColor = Color.White)) { Text(label) }
                                }
                            }

                            val level = if (uiState.reqMode == "min") game.requirements?.min else game.requirements?.rec
                            val keys = listOf("OS", "CPU", "GPU", "RAM")

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Panel)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                keys.forEach { k ->
                                    val v = when (k) {
                                        "OS" -> level?.os
                                        "CPU" -> level?.cpu
                                        "GPU" -> level?.gpu
                                        "RAM" -> level?.ram
                                        else -> null
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = k,
                                            fontFamily = BodyFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = v ?: "Not provided by source",
                                            modifier = Modifier.weight(1f).padding(start = 20.dp),
                                            fontFamily = BodyFontFamily,
                                            fontWeight = if (v != null) FontWeight.Medium else FontWeight.Normal,
                                            fontSize = 14.sp,
                                            color = if (v != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        "Android" -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Panel)
                                    .padding(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Android",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Check compatibility on Google Play",
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        "iOS" -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Panel)
                                    .padding(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "iOS",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Check compatibility on the App Store",
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        else -> {
                            // Consoles: "Runs on any PS5. No extra hardware needed."
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Panel)
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = "Check the $activePlatform store listing for edition and hardware compatibility.",
                                    fontFamily = BodyFontFamily,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // 11. Space needed section
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Space needed",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val size = uiState.selectedPlatform?.let { game.storageSizes[it] }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Panel)
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storage,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = size ?: "Storage size unavailable",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = if (size != null) FontWeight.ExtraBold else FontWeight.Normal,
                                    fontSize = if (size != null) 22.sp else 15.sp,
                                    color = if (size != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "On ${uiState.selectedPlatform ?: "selected platform"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // 12. Price section (PC & game.price != null)
                if (activePlatform == "PC" && game.price != null) {
                    Spacer(modifier = Modifier.height(24.dp))
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Price on ${game.price.store}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(Panel)
                                .padding(18.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = game.price.now,
                                        fontFamily = DisplayFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 32.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!game.price.was.isNullOrBlank()) {
                                        Text(
                                            text = game.price.was,
                                            fontFamily = BodyFontFamily,
                                            fontSize = 16.sp,
                                            textDecoration = TextDecoration.LineThrough,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(customColors.successContainer)
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "20% off",
                                                fontFamily = BodyFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = customColors.success
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (game.inWishlist) "Alert me when the price drops" else "Add to wishlist to enable price alerts",
                                        fontFamily = BodyFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    ExpressiveButton(
                                        onClick = viewModel::togglePriceAlert,
                                        style = ButtonStyle.GOLD,
                                        enabled = !uiState.isUpdating && game.inWishlist,
                                        text = if (game.priceAlertEnabled) "Turn off" else "Turn on"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // 13. Remove Game Button
            if (game.inWishlist) Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                ExpressiveButton(
                    onClick = { showRemove = true },
                    enabled = !uiState.isUpdating,
                    modifier = Modifier.fillMaxWidth(),
                    style = ButtonStyle.DANGER,
                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                    text = "Remove from wishlist"
                )
            }
        }
    }
    }
}

private val Panel = Color(0x40000000)

/** The page's own shape while the game loads. */
@Composable
private fun DetailsSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        com.jinatra.wishplay.ui.components.Skeleton(Modifier.fillMaxWidth().height(230.dp), 26.dp)
        com.jinatra.wishplay.ui.components.Skeleton(Modifier.fillMaxWidth(.7f).height(36.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(2) { com.jinatra.wishplay.ui.components.Skeleton(Modifier.weight(1f).height(110.dp), 22.dp) }
        }
        repeat(2) { com.jinatra.wishplay.ui.components.Skeleton(Modifier.fillMaxWidth().height(72.dp), 20.dp) }
    }
}

private fun readable(date: String?): String = date?.let {
    runCatching { LocalDate.parse(it).format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy")) }.getOrDefault(it)
} ?: "Date TBA"
