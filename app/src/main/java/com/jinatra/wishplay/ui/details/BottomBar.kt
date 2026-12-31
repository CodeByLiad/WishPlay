@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.jinatra.wishplay.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jinatra.wishplay.data.remote.api.StoreOffer
import com.jinatra.wishplay.ui.components.Skeleton
import com.jinatra.wishplay.ui.road.Ink
import com.jinatra.wishplay.ui.road.Muted
import com.jinatra.wishplay.ui.road.Pill
import com.jinatra.wishplay.ui.road.Raised
import com.jinatra.wishplay.ui.store.Loaded

/** A folded section: its name, and the content when it is open. */
@Composable
fun Fold(title: String, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 24.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0x40000000))) {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { open = !open }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(if (open) "▴" else "▾", color = Color.White)
        }
        if (open) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
    }
}

/** The two buttons that stay under the thumb. */
@Composable
fun DetailsBar(tint: Color, left: String, onLeft: () -> Unit, main: String?, onMain: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(tint).navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
    ) {
        Pill(left, onLeft, Modifier.weight(1f).heightIn(min = 56.dp), filled = false)
        if (main != null) Pill(main, onMain, Modifier.weight(1f).heightIn(min = 56.dp))
    }
}

@Composable
fun DetailsSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Raised, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** One place to get the game. [price] is null when the store publishes none we can read. */
data class Choice(val store: String, val url: String, val price: String? = null, val note: String? = null)

/** Google Play first as it plays on this phone, then the priced shops, cheapest first, then the rest. */
fun choices(offers: List<StoreOffer>, pages: List<Pair<String, String>>, best: StoreOffer?): List<Choice> {
    val priced = offers.sortedBy { it.usd ?: Double.MAX_VALUE }.map {
        Choice(it.store, it.url, it.price, listOfNotNull(if (it == best && offers.size > 1) "Cheapest" else null,
            if (it.discount > 0) "${it.discount}% off" else null).joinToString(", ").ifEmpty { null })
    }
    val rest = pages.filter { page -> offers.none { it.store == page.first } }.map {
        Choice(it.first, it.second, note = if (it.first == "Google Play") "Plays on this phone" else null)
    }
    return (priced + rest).sortedBy { if (it.store == "Google Play") 0 else 1 }
}

@Composable
fun ColumnScope.StoreChooser(title: String, offers: Loaded<StoreOffer>, loading: Boolean, stores: List<Choice>, onRetry: () -> Unit, onOpen: (Choice) -> Unit) {
    Text("Get $title from", color = Ink, style = MaterialTheme.typography.headlineMedium)
    if (loading) Skeleton(Modifier.fillMaxWidth().height(68.dp), 18.dp)
    stores.forEach { choice ->
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable(role = Role.Button) { onOpen(choice) }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(choice.store, color = Ink, fontWeight = FontWeight.Bold)
                listOfNotNull(choice.price, choice.note).joinToString(" · ").ifEmpty { null }?.let { Text(it, color = Muted) }
            }
            Text("›", color = Ink, style = MaterialTheme.typography.headlineMedium)
        }
    }
    if (offers.failed) Pill("Try prices again", onRetry, Modifier.fillMaxWidth(), filled = false)
    if (offers.items.orEmpty().any { it.local }) Text("Steam shows your country's price. Shops are compared in US dollars.",
        color = Muted, style = MaterialTheme.typography.bodySmall)
}
