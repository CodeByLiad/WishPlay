package com.jinatra.wishplay.ui.wishlist

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.jinatra.wishplay.domain.model.Game
import com.jinatra.wishplay.ui.components.GroupPosition
import com.jinatra.wishplay.ui.theme.SuccessGreenDark
import com.jinatra.wishplay.ui.theme.WishPlayThemeColors

/** Artwork leads the library; release information stays readable beneath it. */
@Composable
fun GameRow(game: Game, position: GroupPosition, onClick: () -> Unit, modifier: Modifier = Modifier, wide: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val days = game.daysUntilRelease()
    val status = when {
        game.releaseDate == null -> "Date unavailable"
        days == 0 -> "Out today"
        days != null && days < 0 -> "Out now"
        days == 1 -> "Tomorrow"
        days != null && days <= 14 -> "In $days days"
        else -> game.releaseDate.orEmpty()
    }
    var artwork by remember(game.coverUrl) { mutableStateOf("Loading artwork") }
    val neon = WishPlayThemeColors.accent
    val live = days != null && days < 0
    val glow = if (live) SuccessGreenDark else neon
    val shape = RoundedCornerShape(20.dp)
    Card(onClick = onClick, modifier = modifier.fillMaxWidth().border(1.dp, glow.copy(alpha = .45f), shape),
        shape = shape, colors = CardDefaults.cardColors(containerColor = Color(0xFF14112B))) {
        Box(Modifier.fillMaxWidth().aspectRatio(if (wide) 2.1f else 1.25f).background(Brush.linearGradient(listOf(Color(0xFF2A1B63), Color(0xFF14112B))))) {
            if (game.coverUrl != null || game.logoUrl != null) {
                AsyncImage(model = game.coverUrl ?: game.logoUrl, contentDescription = null,
                    modifier = Modifier.fillMaxSize().semantics { stateDescription = artwork },
                    contentScale = ContentScale.Crop, onSuccess = { artwork = "Artwork loaded" },
                    onError = { artwork = "Artwork unavailable" })
            } else Text(game.title.take(2).uppercase(), Modifier.align(androidx.compose.ui.Alignment.Center), style = MaterialTheme.typography.displayLarge, color = neon.copy(alpha = .85f))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0B0A17)), startY = 120f)))
            Surface(Modifier.padding(12.dp), shape = RoundedCornerShape(50), color = Color(0xE60B0A17),
                border = BorderStroke(1.dp, glow)) {
                Text(status.uppercase(), Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = glow)
            }
        }
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(game.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = Color.White, maxLines = 2, minLines = if (wide) 1 else 2, overflow = TextOverflow.Ellipsis)
            Text(game.platforms.keys.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                color = glow.copy(alpha = .85f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
