package com.jinatra.wishplay.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.jinatra.wishplay.domain.model.Game
import com.jinatra.wishplay.domain.model.GamePrice
import com.jinatra.wishplay.domain.model.parseTarget
import com.jinatra.wishplay.domain.model.priceTarget
import com.jinatra.wishplay.ui.components.WishPlaySwitch
import com.jinatra.wishplay.ui.road.Pill

/** The price alert for a PC game: on or off, and the price worth hearing about. */
@Composable
fun PriceAlertCard(game: Game, price: GamePrice, onChange: (Boolean, String?, GamePrice) -> Unit) {
    val currency = price.currency ?: "USD"
    val saved = parseTarget(game.targetPrice)?.takeIf { it.first == currency }?.second
    val savedText = saved?.let { if (it % 1.0 == 0.0) "${it.toLong()}" else "$it" }.orEmpty()
    var typed by remember(savedText) { mutableStateOf(savedText) }
    val amount = typed.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }

    Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(22.dp)).background(Color(0x40000000)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(game.priceAlertEnabled, role = Role.Switch) {
                onChange(it, game.targetPrice, price)
            },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text("Price alert", color = Color.White, fontWeight = FontWeight.Bold)
                Text("Now ${price.now} on ${price.store}. Checked once a day.", color = Color.White)
            }
            WishPlaySwitch(checked = game.priceAlertEnabled, onCheckedChange = null)
        }
        if (game.priceAlertEnabled) {
            TextField(
                value = typed, onValueChange = { typed = it.take(10) }, singleLine = true,
                label = { Text("Only at or below ($currency), optional") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(16.dp),
                colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth()
            )
            val changed = amount != saved && (typed.isBlank() || amount != null)
            if (changed) Pill(if (amount == null) "Tell me about any drop" else "Save target price",
                { onChange(true, amount?.let { priceTarget(currency, it) }, price) }, Modifier.fillMaxWidth())
            val now = price.amount
            if (!changed && saved != null && now != null && now <= saved) Text("It is already at your price.", color = Color.White)
        }
    }
}
