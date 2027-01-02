package com.jinatra.wishplay.data.remote.api

import android.content.Context
import android.telephony.TelephonyManager
import com.jinatra.wishplay.domain.model.Game
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** One place to buy a game. [local] is true when the price is for the phone's own country. */
data class StoreOffer(val store: String, val price: String, val amount: Double, val discount: Int, val url: String, val local: Boolean,
    /** The price in US dollars, the only currency every shop can be compared in. */
    val usd: Double? = null,
    val currency: String = "USD",
    /** The normal price, while the offer is discounted. */
    val was: String? = null)

/** The price to watch. Where Steam sells in dollars, that is the cheapest shop of all; elsewhere the
 *  shops cannot be compared with the local price, so it is Steam's. */
fun bestPrice(offers: List<StoreOffer>): com.jinatra.wishplay.domain.model.GamePrice? {
    val local = offers.firstOrNull { it.local && it.amount > 0 }
    val pick = if (local != null && local.currency != "USD") local
        else offers.filter { it.usd != null && it.usd > 0 }.minByOrNull { it.usd!! } ?: local
    return pick?.let { com.jinatra.wishplay.domain.model.GamePrice(it.store, it.price, it.was, it.amount, it.currency) }
}

/** A store trailer that plays inside the app. */
data class Trailer(val url: String, val thumbnail: String?)

data class Giveaway(
    val id: Int, val title: String, val store: String, val worth: String?,
    val endDate: String?, val imageUrl: String?, val claimUrl: String,
    /** True when the game is only playable for free for a while, not yours to keep. */
    val limited: Boolean = false
) {
    /** The normal price in dollars, or 0 when the source gives none. */
    val value: Double get() = worth?.removePrefix("$")?.toDoubleOrNull() ?: 0.0
}

private val LIMITED_PLAY = Regex("free[ -]weekend|play (it )?(for )?free (until|for|this)|free[ -]to[ -]try|free trial", RegexOption.IGNORE_CASE)

internal fun parseGiveaways(text: String): List<Giveaway> {
    val list = JSONArray(text)
    return (0 until list.length()).map(list::getJSONObject).mapNotNull { item ->
        val url = item.optString("open_giveaway_url")
        if (!url.startsWith("https://")) return@mapNotNull null
        val platforms = item.optString("platforms")
        val store = listOf("Epic" to "Epic Games", "Steam" to "Steam", "GOG" to "GOG", "Itch" to "itch.io",
            "Android" to "Google Play", "iOS" to "App Store", "Playstation" to "PlayStation", "Xbox" to "Xbox", "Switch" to "Nintendo")
            .firstOrNull { platforms.contains(it.first, ignoreCase = true) }?.second ?: platforms.substringBefore(",").trim()
        Giveaway(
            item.optInt("id"), item.optString("title").removeSuffix(" Giveaway").replace(Regex("""\s*\((Epic Games|Steam|GOG|itch\.io|IndieGala)\)$"""), ""), store,
            item.optString("worth").takeIf { it.startsWith("$") },
            item.optString("end_date").take(10).takeIf { it.length == 10 && it[4] == '-' },
            item.optString("image").takeIf { it.startsWith("https://") }, url,
            limited = LIMITED_PLAY.containsMatchIn(item.optString("title") + " " + item.optString("description"))
        )
    }
}

/** Only offers running now at no cost; upcoming ones and ordinary discounts are left out. */
internal fun parseEpicFree(text: String): List<Giveaway> {
    val list = JSONObject(text).getJSONObject("data").getJSONObject("Catalog").getJSONObject("searchStore").getJSONArray("elements")
    return (0 until list.length()).map(list::getJSONObject).mapNotNull { game ->
        val price = game.optJSONObject("price")?.optJSONObject("totalPrice") ?: return@mapNotNull null
        if (price.optInt("discountPrice", -1) != 0) return@mapNotNull null
        val current = game.optJSONObject("promotions")?.optJSONArray("promotionalOffers")?.optJSONObject(0)
            ?.optJSONArray("promotionalOffers") ?: return@mapNotNull null
        // Epic writes the share of the price still to pay, so 0 means free.
        val offer = (0 until current.length()).map(current::getJSONObject)
            .firstOrNull { it.optJSONObject("discountSetting")?.optInt("discountPercentage", -1) == 0 } ?: return@mapNotNull null
        val slug = listOfNotNull(
            game.optJSONArray("offerMappings")?.optJSONObject(0)?.optString("pageSlug"),
            game.optString("productSlug").removeSuffix("/home")
        ).firstOrNull { it.isNotBlank() && it != "null" && it != "[]" }
        val images = game.optJSONArray("keyImages")?.let { all -> (0 until all.length()).map(all::getJSONObject) }.orEmpty()
        val worth = price.optInt("originalPrice")
        Giveaway(
            game.optString("id").hashCode(), game.optString("title"), "Epic Games",
            if (worth > 0) "$" + String.format(Locale.US, "%.2f", worth / 100.0) else null,
            offer.optString("endDate").take(10).takeIf { it.length == 10 },
            (images.firstOrNull { it.optString("type") == "OfferImageWide" } ?: images.firstOrNull())
                ?.optString("url")?.takeIf { it.startsWith("https://") },
            if (slug == null) "https://store.epicgames.com/en-US/free-games" else "https://store.epicgames.com/en-US/p/$slug"
        )
    }
}

/** The phone's country for store prices: SIM or network first, because many phones keep an en-US locale. */
fun storeCountry(context: Context): String {
    val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    return listOf(telephony?.networkCountryIso, telephony?.simCountryIso, Locale.getDefault().country)
        .firstOrNull { it?.length == 2 }?.lowercase(Locale.ROOT) ?: "us"
}

@Singleton
class StoreDeals @Inject constructor(
    private val client: OkHttpClient,
    @ApplicationContext private val context: Context
) {
    private suspend fun <T> orNull(block: suspend () -> T): T? = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private suspend fun steamAppId(game: Game): String? {
        if (game.id.startsWith("steam_")) return game.id.removePrefix("steam_")
        val items = client.catalogJson("https://store.steampowered.com/api/storesearch/?term=${encode(game.title)}&l=english&cc=us")
            .optJSONArray("items") ?: return null
        return (0 until items.length()).map(items::getJSONObject)
            .firstOrNull { it.optString("name").equals(game.title, ignoreCase = true) }?.optString("id")
    }

    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")

    private suspend fun steamPrice(appId: String, country: String) =
        client.catalogJson("https://store.steampowered.com/api/appdetails?appids=$appId&cc=$country&filters=price_overview")
            .optJSONObject(appId)?.optJSONObject("data")?.optJSONObject("price_overview")

    /** A free-to-play game has no price on Steam, only a flag. */
    private suspend fun freeOffer(appId: String): StoreOffer? {
        val free = client.catalogJson("https://store.steampowered.com/api/appdetails?appids=$appId&filters=basic")
            .optJSONObject(appId)?.optJSONObject("data")?.optBoolean("is_free") == true
        return if (!free) null else StoreOffer("Steam", "Free", 0.0, 0, "https://store.steampowered.com/app/$appId/", local = false, usd = 0.0)
    }

    private suspend fun steamOffer(appId: String): StoreOffer? {
        val country = storeCountry(context)
        val price = steamPrice(appId, country) ?: return freeOffer(appId)
        val usd = if (country == "us") price else orNull { steamPrice(appId, "us") }
        return StoreOffer(
            "Steam", price.optString("final_formatted"), price.optInt("final") / 100.0,
            price.optInt("discount_percent"), "https://store.steampowered.com/app/$appId/", local = true,
            usd = usd?.let { it.optInt("final") / 100.0 },
            currency = price.optString("currency").ifEmpty { "USD" },
            was = price.optString("initial_formatted").takeIf { price.optInt("discount_percent") > 0 && it.isNotEmpty() }
        )
    }

    /** The store's own trailer, or null when Steam has none for this title. */
    suspend fun trailer(game: Game): Trailer? = orNull {
        val appId = steamAppId(game) ?: return@orNull null
        val movies = client.catalogJson("https://store.steampowered.com/api/appdetails?appids=$appId&filters=movies")
            .optJSONObject(appId)?.optJSONObject("data")?.optJSONArray("movies") ?: return@orNull null
        val all = (0 until movies.length()).map(movies::getJSONObject)
        val movie = all.firstOrNull { it.optBoolean("highlight") } ?: all.firstOrNull() ?: return@orNull null
        val url = movie.optString("hls_h264").takeIf { it.startsWith("https://") } ?: return@orNull null
        Trailer(url, movie.optString("thumbnail").takeIf { it.startsWith("https://") })
    }

    private suspend fun otherShops(appId: String): List<StoreOffer> {
        val found = JSONArray(client.catalogText("https://www.cheapshark.com/api/1.0/games?steamAppID=$appId", "application/json"))
        val gameId = found.optJSONObject(0)?.optString("gameID") ?: return emptyList()
        val stores = JSONArray(client.catalogText("https://www.cheapshark.com/api/1.0/stores", "application/json"))
        val names = (0 until stores.length()).map(stores::getJSONObject)
            .filter { it.optInt("isActive") == 1 }.associate { it.optString("storeID") to it.optString("storeName") }
        val deals = client.catalogJson("https://www.cheapshark.com/api/1.0/games?id=$gameId").optJSONArray("deals") ?: return emptyList()
        return (0 until deals.length()).map(deals::getJSONObject).mapNotNull { deal ->
            val name = names[deal.optString("storeID")]?.let { if (it == "Epic Games Store") "Epic Games" else it }
                ?: return@mapNotNull null
            if (name == "Steam") return@mapNotNull null
            val amount = deal.optString("price").toDoubleOrNull() ?: return@mapNotNull null
            // CheapShark asks that buyers go through its redirect. The deal ID arrives already URL-encoded.
            StoreOffer(
                name, "$" + String.format(Locale.US, "%.2f", amount), amount, deal.optString("savings").toDoubleOrNull()?.toInt() ?: 0,
                "https://www.cheapshark.com/redirect?dealID=" + deal.optString("dealID"), local = false, usd = amount
            )
        }
    }

    /** Local Steam price first, then other PC shops. Null means the sources did not answer;
     *  empty means they did and none of them sells this game. */
    suspend fun offers(game: Game): List<StoreOffer>? {
        val found = orNull { listOf(steamAppId(game)) } ?: return null
        val appId = found.single() ?: return emptyList()
        val steam = orNull { steamOffer(appId) }
        val others = orNull { otherShops(appId) }
        if (steam == null && others == null) return null
        return listOfNotNull(steam) + others.orEmpty().sortedBy { it.amount }
    }

    /** Current Steam discounts among the given games, biggest first. */
    suspend fun steamSales(games: List<Game>): List<Pair<Game, StoreOffer>>? = orNull {
        val byApp = games.filter { it.id.startsWith("steam_") }.associateBy { it.id.removePrefix("steam_") }
        byApp.keys.chunked(50).flatMap { ids ->
            val json = client.catalogJson("https://store.steampowered.com/api/appdetails?appids=${ids.joinToString(",")}&cc=${storeCountry(context)}&filters=price_overview")
            ids.mapNotNull { id ->
                val price = (json.optJSONObject(id)?.opt("data") as? JSONObject)?.optJSONObject("price_overview") ?: return@mapNotNull null
                val discount = price.optInt("discount_percent")
                if (discount <= 0) null else byApp.getValue(id) to StoreOffer(
                    "Steam", price.optString("final_formatted"), price.optInt("final") / 100.0, discount,
                    "https://store.steampowered.com/app/$id/", local = true
                )
            }
        }.sortedByDescending { it.second.discount }
    }

    /** GamerPower can hang for half a minute, so the wait is capped. A short connect limit with retry on,
     *  so one unreachable address does not use up the wait before the next one is tried. */
    private val quick by lazy { client.newBuilder().connectTimeout(4, TimeUnit.SECONDS).callTimeout(12, TimeUnit.SECONDS).build() }
    private val savedList get() = File(context.cacheDir, "free_games.json")

    /** Free games on offer: to claim and keep, or to play free for a while. Null when the source did not answer. */
    suspend fun giveaways(): List<Giveaway>? = orNull {
        val text = quick.catalogText("https://www.gamerpower.com/api/giveaways?type=game", "application/json")
        parseGiveaways(text).also { withContext(Dispatchers.IO) { runCatching { savedList.writeText(text) } } }
    }

    /** The last list that did load, without offers that have ended since. */
    suspend fun savedGiveaways(): List<Giveaway>? = orNull {
        withContext(Dispatchers.IO) { savedList.takeIf { it.exists() }?.readText() }
            ?.let { text -> parseGiveaways(text).filter { it.endDate == null || it.endDate >= LocalDate.now().toString() } }
            ?.takeIf { it.isNotEmpty() }
    }

    /** Epic's own free games: only one store, but it answers when the full list does not. */
    suspend fun epicGiveaways(): List<Giveaway>? = orNull {
        parseEpicFree(quick.catalogText(
            "https://store-site-backend-static.ak.epicgames.com/freeGamesPromotions?locale=en-US&country=US&allowCountries=US",
            "application/json"
        ))
    }
}
