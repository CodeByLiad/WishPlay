package com.jinatra.wishplay.domain.model

import java.util.Locale

/** A target is kept as "USD:19.99", so it is never compared with a price in another currency. */
fun priceTarget(currency: String, amount: Double): String = "$currency:${String.format(Locale.US, "%.2f", amount)}"

fun parseTarget(value: String?): Pair<String, Double>? {
    val parts = value?.split(":") ?: return null
    if (parts.size != 2) return null
    return parts[1].toDoubleOrNull()?.takeIf { it > 0 }?.let { parts[0] to it }
}

enum class PriceNews { REACHED_TARGET, DROPPED }

/** What to tell the player after a new price check; null when there is nothing new. */
fun priceNews(previous: GamePrice?, now: GamePrice, target: String?): PriceNews? {
    val amount = now.amount ?: return null
    val before = previous?.takeIf { it.currency == now.currency }?.amount
    val wanted = parseTarget(target)?.takeIf { it.first == now.currency }?.second
    // With a target set, only reaching it counts.
    if (wanted != null) return if (amount <= wanted && (before == null || before > wanted)) PriceNews.REACHED_TARGET else null
    return if (before != null && amount < before) PriceNews.DROPPED else null
}
