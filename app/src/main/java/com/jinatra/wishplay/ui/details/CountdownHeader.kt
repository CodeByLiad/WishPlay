package com.jinatra.wishplay.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinatra.wishplay.domain.model.Game
import com.jinatra.wishplay.ui.road.Cover
import com.jinatra.wishplay.ui.road.Pill
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun longDate(value: String?): String? = value?.let {
    runCatching { LocalDate.parse(it).format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault())) }.getOrNull()
}

/** One stop on the little road under the countdown. */
private data class Step(val title: String, val note: String, val reached: Boolean)

/** Artwork, the days left as the hero, then the road from today to release and after. */
@Composable
fun CountdownHeader(game: Game, tint: Color, days: Int?, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(360.dp)) {
            Cover(game.copy(coverUrl = game.coverUrl ?: game.logoUrl), Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(.45f to Color.Transparent, 1f to tint)))
            Pill("Back", onBack, Modifier.padding(16.dp), filled = false)
            val big = when {
                days != null && days > 0 -> "$days"
                days != null -> "Out now"
                else -> game.expectedYear ?: "TBA"
            }
            Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 20.dp)) {
                Text(big, color = Color.White, fontWeight = FontWeight.Black,
                    fontSize = if (big.length <= 3) 108.sp else 68.sp, lineHeight = if (big.length <= 3) 108.sp else 72.sp)
                Text(
                    when {
                        days == 1 -> "day to go"
                        days != null && days > 0 -> "days to go"
                        days != null -> "Ready to play"
                        game.expectedYear != null -> "Expected, day not announced"
                        else -> "Release date to be announced"
                    },
                    color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold
                )
            }
        }
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(game.title, style = MaterialTheme.typography.headlineLarge, color = Color.White, modifier = Modifier.padding(top = 12.dp))
            Text(
                if (game.isCustom) "Custom game · You added this yourself" else game.developer ?: "Unknown developer",
                color = Color.White
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                game.platforms.keys.forEach {
                    Text(it, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = .18f)).padding(horizontal = 14.dp, vertical = 8.dp))
                }
            }
            Road(game, days)
        }
    }
}

@Composable
private fun Road(game: Game, days: Int?) {
    val released = days != null && days <= 0
    val date = longDate(game.releaseDate)
    val steps = buildList {
        add(Step("Today", if (game.inWishlist) "On your wishlist" else "Not saved yet", reached = true))
        if (!released) add(Step("Reminders", if (game.inWishlist && game.alertEnabled) "On, before release day" else "Off", reached = false))
        add(Step(date ?: game.expectedYear ?: "To be announced", if (released) "Released" else "Release day", reached = released))
        add(Step("After release", "Your status, times beaten and rating", reached = false))
    }
    Column(Modifier.padding(top = 8.dp)) {
        steps.forEachIndexed { index, step ->
            Column(
                Modifier.fillMaxWidth().drawBehind {
                    val x = 9.dp.toPx()
                    val dot = Offset(x, 11.dp.toPx())
                    if (index < steps.lastIndex) drawRoundRect(Color.White.copy(alpha = .25f), Offset(x - 3.dp.toPx(), dot.y),
                        Size(6.dp.toPx(), size.height), CornerRadius(3.dp.toPx()))
                    drawCircle(if (step.reached) Color.White else Color(0xFF8F8F98), 9.dp.toPx(), dot)
                }.padding(start = 32.dp, bottom = 16.dp)
            ) {
                Text(step.title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                Text(step.note, color = Color.White, fontSize = 14.sp)
            }
        }
    }
}
