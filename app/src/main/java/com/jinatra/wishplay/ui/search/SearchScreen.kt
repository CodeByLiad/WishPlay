@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.jinatra.wishplay.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.TextFieldLineLimits
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.jinatra.wishplay.domain.model.forPlatform
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinatra.wishplay.domain.model.Game
import com.jinatra.wishplay.ui.components.ButtonStyle
import com.jinatra.wishplay.ui.components.CookieShapeType
import com.jinatra.wishplay.ui.components.ExpressiveButton
import com.jinatra.wishplay.ui.components.ExpressiveChip
import com.jinatra.wishplay.ui.components.GameLogo
import com.jinatra.wishplay.ui.theme.BodyFontFamily
import com.jinatra.wishplay.ui.theme.DisplayFontFamily
import com.jinatra.wishplay.ui.theme.WishPlayMotion
import com.jinatra.wishplay.ui.theme.WishPlayThemeColors

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onNavigateToDetails: (String) -> Unit,
    onNavigateToCustom: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val customColors = WishPlayThemeColors
    val snackbarHostState = remember { SnackbarHostState() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val uriHandler = LocalUriHandler.current
    // Text edits must be reflected synchronously. Feeding the field through the combined
    // asynchronous results state can replay an older value and drop fast IME keystrokes.
    val inputState = rememberTextFieldState(initialText = uiState.query)
    LaunchedEffect(inputState) {
        snapshotFlow { inputState.text.toString() }.distinctUntilChanged().collect(viewModel::onQueryChanged)
    }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    val platforms = listOf("All", "Android", "PC", "PS5", "PS4", "Xbox Series", "Switch", "Switch 2", "iOS")
    val platformShortNames = mapOf(
        "All" to "All",
        "PC" to "PC",
        "PS5" to "PS5",
        "PS4" to "PS4",
        "Xbox Series" to "Xbox",
        "Switch" to "Switch",
        "Switch 2" to "Switch 2",
        "Android" to "Android",
        "iOS" to "iOS"
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = com.jinatra.wishplay.ui.road.Ground
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Screen Header
            Text(
                text = "Add a game",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
            )

            androidx.compose.material3.TextField(
                state = inputState,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = MaterialTheme.shapes.extraLarge, lineLimits = TextFieldLineLimits.SingleLine,
                placeholder = { Text("Search games") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = if (inputState.text.isNotEmpty()) {
                    { IconButton(onClick = { inputState.clearText() }) { Icon(Icons.Default.Close, "Clear search") } }
                } else null,
                colors = androidx.compose.material3.TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface, unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant, unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    focusedLeadingIconColor = customColors.accent, unfocusedLeadingIconColor = customColors.accent,
                    focusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    cursorColor = customColors.accent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                onKeyboardAction = { viewModel.onSubmitSearch(); keyboardController?.hide() }
            )

            // Platform Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                platforms.forEach { p ->
                    val isSelected = uiState.selectedPlatform == p
                    ExpressiveChip(
                        selected = isSelected,
                        onClick = { viewModel.onPlatformSelected(p) },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        label = platformShortNames[p] ?: p
                    )
                }
            }

            // Main Content Area
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Before typing: Recent searches and Popular right now
                if (uiState.query.isBlank()) {
                    if (uiState.recentSearches.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Recent searches",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Clear all",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = customColors.accent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { viewModel.onClearRecent() }
                                            .padding(horizontal = 12.dp, vertical = 14.dp)
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    uiState.recentSearches.forEach { r ->
                                        RecentSearchChip(
                                            query = r,
                                            onSelect = { inputState.setTextAndPlaceCursorAtEnd(r); viewModel.onSelectRecent(r) },
                                            onRemove = { viewModel.onRemoveRecent(r) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Popular right now
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Try a search",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                uiState.popularQueries.forEach { p ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainer)
                                            .clickable { inputState.setTextAndPlaceCursorAtEnd(p); viewModel.onSelectRecent(p) }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = null,
                                                tint = customColors.accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = p,
                                                fontFamily = BodyFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Section Title. Suppressed when every hit landed in the cross-platform section,
                // which would otherwise read "Results" followed by nothing.
                if (uiState.results.isNotEmpty() ||
                    (uiState.otherPlatformResults.isEmpty() && !uiState.isOtherPlatformsLoading)) item {
                    val title = when {
                        uiState.query.isNotBlank() -> "Results"
                        uiState.selectedPlatform == "All" -> "Explore all platforms"
                        else -> "Explore ${platformShortNames[uiState.selectedPlatform]} games"
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                // Loading State
                if (uiState.isLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.material3.LoadingIndicator(
                                color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(52.dp))
                        }
                    }
                }

                // Empty State (Query has no matches)
                // Also waits on the cross-platform fetch: offering "Add as a custom game" while it
                // is still in flight invites a duplicate entry for a game the catalog does have.
                if (!uiState.isLoading && !uiState.isOtherPlatformsLoading && uiState.error == null &&
                    uiState.results.isEmpty() && uiState.otherPlatformResults.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(customColors.surfaceContainer)
                                .padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = if (uiState.query.isBlank()) "No games to explore yet" else "No match for “${uiState.query}”",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "If it's too new or too niche for the database, add it yourself and set the date.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            ExpressiveButton(
                                onClick = onNavigateToCustom,
                                style = ButtonStyle.GOLD,
                                leadingIcon = {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                },
                                text = "Add as a custom game"
                            )
                        }
                    }
                }

                // Results list
                uiState.sourceNotice?.let { notice ->
                    item { Text(notice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(uiState.results, key = { it.id }) { game ->
                    SearchResultRow(
                        game = game,
                        selectedPlatform = uiState.selectedPlatform,
                        isUpdating = game.id in uiState.busyGameIds,
                        onClick = { viewModel.openDetails(game, onNavigateToDetails) },
                        onToggleWishlist = { viewModel.toggleWishlist(game) }
                    )
                }

                if (uiState.isOtherPlatformsLoading && uiState.query.isNotBlank()) {
                    item {
                        Text(
                            text = "Checking other platforms…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }

                if (uiState.otherPlatformResults.isNotEmpty()) {
                    item {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            Text(
                                text = "On other platforms",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val label = platformShortNames[uiState.selectedPlatform] ?: uiState.selectedPlatform
                            Text(
                                text = "Not listed on $label yet — these match your search on other platforms.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(uiState.otherPlatformResults, key = { "other_${it.id}" }) { game ->
                        SearchResultRow(
                            game = game,
                            selectedPlatform = "All",
                            isUpdating = game.id in uiState.busyGameIds,
                            onClick = { viewModel.openDetails(game, onNavigateToDetails) },
                            onToggleWishlist = { viewModel.toggleWishlist(game) }
                        )
                    }
                }

                if (uiState.error != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(uiState.error!!, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            ExpressiveButton(onClick = viewModel::retry, text = "Try again")
                        }
                    }
                } else if (uiState.hasMore && !uiState.isLoading) {
                    item { ExpressiveButton(onClick = viewModel::loadMore, text = "Load more games") }
                }
                item {
                    Column {
                        Text("Sources · US stores and Nintendo Europe", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            listOf(
                                "Google Play" to "https://play.google.com/store/apps/category/GAME",
                                "RAWG" to "https://rawg.io",
                                "Steam" to "https://store.steampowered.com",
                                "App Store" to "https://apps.apple.com",
                                "Nintendo" to "https://www.nintendo.com/en-gb/Games/",
                                "PlayStation" to "https://store.playstation.com",
                                "Microsoft" to "https://www.xbox.com/games",
                                "Epic" to "https://store.epicgames.com"
                            ).forEach { (name, url) ->
                                Text(name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { uriHandler.openUri(url) }.padding(vertical = 12.dp))
                            }
                        }
                    }
                }

                // Bottom note
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Can't find a game? ",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Add it yourself",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = customColors.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { onNavigateToCustom() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RecentSearchChip(
    query: String,
    onSelect: () -> Unit,
    onRemove: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = query,
                fontFamily = BodyFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.clickable { onSelect() }.padding(vertical = 12.dp)
            )
            IconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Remove $query",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun SearchResultRow(
    game: Game,
    selectedPlatform: String = "All",
    isUpdating: Boolean = false,
    onClick: () -> Unit,
    onToggleWishlist: () -> Unit
) {
    val customColors = WishPlayThemeColors
    val gameColor = try {
        Color(android.graphics.Color.parseColor(game.hueHex))
    } catch (_: Exception) {
        customColors.accent
    }

    val releaseGame = game.forPlatform(selectedPlatform)
    val daysUntil = releaseGame.daysUntilRelease()
    val releaseLabel = when {
        daysUntil == null -> if (game.expectedYear != null) "TBA ${game.expectedYear}" else "Date not listed"
        daysUntil < 0 -> "Out now"
        daysUntil == 0 -> "Today"
        daysUntil == 1 -> "Tomorrow"
        daysUntil <= 14 -> "In $daysUntil days"
        else -> releaseGame.releaseDate ?: "Upcoming"
    }

    val sourceTag = when {
        game.id.startsWith("play_") -> "Google Play"
        game.id.startsWith("steam_") -> "Steam"
        game.id.startsWith("apple_") -> "App Store"
        game.id.startsWith("nintendo_") -> "Nintendo"
        game.id.startsWith("microsoft_") -> "Microsoft Store"
        game.id.startsWith("ps_") -> "PlayStation Store"
        game.id.startsWith("epic_") -> "Epic Games Store"
        else -> "RAWG"
    }
    val platformsText = if (selectedPlatform == "All") game.platforms.keys.joinToString(", ") else selectedPlatform

    val buttonCornerRadius by animateDpAsState(
        targetValue = if (game.inWishlist) 24.dp else 16.dp,
        animationSpec = WishPlayMotion.expressiveSpring(),
        label = "btn_radius"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            com.jinatra.wishplay.ui.road.Cover(
                game.copy(coverUrl = game.coverUrl ?: game.logoUrl),
                Modifier.width(56.dp).height(76.dp).clip(RoundedCornerShape(12.dp))
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = game.title,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                // Platforms and date on separate lines, so a long platform list never hides the date.
                listOf("$sourceTag · $platformsText" to 2, releaseLabel to 1).forEach { (line, lines) ->
                    Text(line, fontFamily = BodyFontFamily, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = lines, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Add button (Prototype .addbtn: 48dp, spring corner radius, checkmark when done)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(buttonCornerRadius))
                    .background(
                        if (game.inWishlist) customColors.accent
                        else MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                    .clickable(
                        enabled = !isUpdating,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = androidx.compose.material3.ripple(),
                        onClick = onToggleWishlist
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isUpdating) CircularProgressIndicator(modifier = Modifier.size(22.dp), color = customColors.onAccent, strokeWidth = 2.dp)
                else {
                Icon(
                    imageVector = if (game.inWishlist) Icons.Default.Check else Icons.Default.Add,
                    contentDescription = if (game.inWishlist) "Remove ${game.title} from wishlist" else "Add ${game.title} to wishlist",
                    tint = if (game.inWishlist) customColors.onAccent else customColors.accent,
                    modifier = Modifier.size(22.dp)
                )
                }
            }
        }
    }
}
