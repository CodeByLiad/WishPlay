package com.jinatra.wishplay.data.remote.api

import com.jinatra.wishplay.data.remote.dto.GameDto
import com.jinatra.wishplay.data.remote.dto.GameSearchPage
import com.jinatra.wishplay.domain.model.ReleaseEvidence
import com.jinatra.wishplay.domain.model.storeReleaseDate
import okhttp3.OkHttpClient
import org.json.JSONObject
import java.net.URLEncoder
import java.time.OffsetDateTime
import android.text.Html
import com.jinatra.wishplay.data.remote.dto.RequirementsLevelDto
import com.jinatra.wishplay.data.remote.dto.SystemRequirementsDto

/** Public store catalogs. Store identifiers are kept separate from RAWG identifiers. */
internal class StoreCatalog(client: OkHttpClient) {
    private val client = client.newBuilder().callTimeout(8, java.util.concurrent.TimeUnit.SECONDS).build()
    private val cache = object : LinkedHashMap<String, Pair<Long, JSONObject>>(32, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, JSONObject>>?) = size > 20
    }
    private suspend fun json(url: String): JSONObject {
        synchronized(cache) { cache[url]?.takeIf { System.currentTimeMillis() - it.first < 600_000 }?.let { return it.second } }
        val value = client.catalogJson(url)
        synchronized(cache) { cache[url] = System.currentTimeMillis() to value }
        return value
    }

    /** Full search is paginated separately from Steam's small, fast suggestion response. */
    suspend fun searchSteamPage(query: String, page: Int): GameSearchPage {
        val start = (page.coerceAtLeast(1) - 1) * 50
        return parseSteamPage(json("https://store.steampowered.com/search/results/?term=${URLEncoder.encode(query.trim(), "UTF-8")}&start=$start&count=50&category1=998&infinite=1&json=1&l=english&cc=us"))
    }

    /** Steam's "popular upcoming" list. */
    suspend fun upcomingSteamPage(page: Int): GameSearchPage {
        val start = (page.coerceAtLeast(1) - 1) * 50
        return parseSteamPage(json("https://store.steampowered.com/search/results/?filter=popularcomingsoon&start=$start&count=50&category1=998&infinite=1&json=1&l=english&cc=us"))
    }

    internal fun parseSteamPage(json: JSONObject): GameSearchPage {
        if (json.optInt("success") != 1) throw java.io.IOException("Steam search is unavailable")
        val html = json.getString("results_html")
        val rows = Regex("(?is)<a\\b([^>]*class=\"[^\"]*search_result_row[^\"]*\"[^>]*)>(.*?)</a>").findAll(html).toList()
        if (html.contains("search_result_row") && rows.isEmpty()) throw java.io.IOException("Steam search could not be read")
        val games = rows.mapNotNull { row ->
            val id = Regex("data-ds-appid=\"([0-9]+)\"").find(row.groupValues[1])?.groupValues?.get(1)?.toLongOrNull() ?: return@mapNotNull null
            val body = row.groupValues[2]
            val name = Regex("(?is)<span[^>]*class=\"title\"[^>]*>(.*?)</span>").find(body)?.groupValues?.get(1) ?: return@mapNotNull null
            val title = Html.fromHtml(name, Html.FROM_HTML_MODE_LEGACY).toString().trim().takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val date = Regex("(?is)<div[^>]*class=\"[^\"]*search_released[^\"]*\"[^>]*>(.*?)</div>").find(body)?.groupValues?.get(1)
                ?.let { storeReleaseDate(Html.fromHtml(it, Html.FROM_HTML_MODE_LEGACY).toString().trim()) }
            val image = Regex("<img[^>]*src=\"([^\"]+)\"").find(body)?.groupValues?.get(1)?.takeIf { it.startsWith("https://") }
            GameDto(id = "steam_$id", title = title, coverUrl = image, platforms = mapOf("PC" to date),
                releaseEvidence = mapOf("PC" to listOf(ReleaseEvidence("Steam (US)", date, "https://store.steampowered.com/app/$id/"))))
        }
        return GameSearchPage(games, hasMore = rows.isNotEmpty() && json.optInt("start") + rows.size < json.getInt("total_count"))
    }

    suspend fun searchSteam(query: String): List<GameDto> {
        if (query.isBlank()) return browseSteam()
        val items = json("https://store.steampowered.com/api/storesearch/?term=${URLEncoder.encode(query, "UTF-8")}&l=english&cc=us").optJSONArray("items")
            ?: return emptyList()
        return (0 until items.length()).mapNotNull { index ->
            val item = items.getJSONObject(index)
            if (item.optString("type") != "app") return@mapNotNull null
            val id = item.optLong("id")
            if (id <= 0) return@mapNotNull null
            GameDto(id = "steam_$id", title = item.getString("name"),
                coverUrl = item.optString("tiny_image").takeIf { it.startsWith("https://") },
                platforms = mapOf("PC" to null),
                releaseEvidence = mapOf("PC" to listOf(ReleaseEvidence("Steam (US)", null, "https://store.steampowered.com/app/$id/"))))
        }
    }

    /** What is selling on Steam right now. Valve's own hardware is sold in the same list and is left out. */
    suspend fun steamTopSellers(): List<GameDto> {
        val items = json("https://store.steampowered.com/api/featuredcategories/?cc=us&l=english")
            .optJSONObject("top_sellers")?.optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { index ->
            val item = items.getJSONObject(index)
            val id = item.optLong("id")
            val title = item.optString("name")
            if (id <= 0 || item.optInt("type") != 0 || title.isBlank() || title.startsWith("Steam ")) return@mapNotNull null
            GameDto(id = "steam_$id", title = title,
                coverUrl = item.optString("header_image").takeIf { it.startsWith("https://") },
                platforms = mapOf("PC" to null), releaseEvidence = mapOf("PC" to listOf(
                    ReleaseEvidence("Steam (US)", null, "https://store.steampowered.com/app/$id/"))))
        }.distinctBy { it.id }
    }

    private suspend fun browseSteam(): List<GameDto> {
        val page = json("https://store.steampowered.com/api/featuredcategories/?cc=us&l=english")
        return listOf("top_sellers", "new_releases", "coming_soon", "specials").flatMap { section ->
            val items = page.optJSONObject(section)?.optJSONArray("items") ?: return@flatMap emptyList()
            (0 until items.length()).mapNotNull { index ->
                val item = items.getJSONObject(index)
                val id = item.optLong("id")
                if (id <= 0 || item.optInt("type") != 0) return@mapNotNull null
                GameDto(id = "steam_$id", title = item.getString("name"),
                    coverUrl = item.optString("header_image").takeIf { it.startsWith("https://") },
                    platforms = mapOf("PC" to null), releaseEvidence = mapOf("PC" to listOf(
                        ReleaseEvidence("Steam (US)", null, "https://store.steampowered.com/app/$id/"))))
            }
        }.distinctBy { it.id }.take(40)
    }

    suspend fun steamDetails(id: Long): GameDto? {
        val response = json("https://store.steampowered.com/api/appdetails?appids=$id&l=english&cc=us").optJSONObject(id.toString()) ?: return null
        if (!response.optBoolean("success")) return null
        val data = response.getJSONObject("data")
        if (data.optString("type") != "game") return null
        val date = storeReleaseDate(data.optJSONObject("release_date")?.optString("date"))
        val pc = data.optJSONObject("pc_requirements")
        val minimum = parseRequirements(pc?.optString("minimum").orEmpty())
        val recommended = parseRequirements(pc?.optString("recommended").orEmpty())
        return GameDto(id = "steam_$id", title = data.getString("name"),
            developer = data.optJSONArray("developers")?.optString(0),
            coverUrl = data.optString("header_image").takeIf { it.startsWith("https://") },
            about = data.optString("short_description").replace(Regex("<[^>]*>"), " "),
            requirements = if (minimum.first != null || recommended.first != null)
                SystemRequirementsDto(minimum.first, recommended.first) else null,
            storageSizes = mapOf("PC" to (recommended.second ?: minimum.second)),
            platforms = mapOf("PC" to date),
            releaseEvidence = mapOf("PC" to listOf(ReleaseEvidence("Steam (US)", date, "https://store.steampowered.com/app/$id/"))))
    }

    /** Store HTML contains labelled list items, sometimes with nested markup and entities. */
    internal fun parseRequirements(html: String): Pair<RequirementsLevelDto?, String?> {
        val text = Html.fromHtml(html.replace(Regex("(?i)<br\\s*/?>|</li>"), "\n"), Html.FROM_HTML_MODE_LEGACY)
            .toString().replace('\u00a0', ' ')
        fun field(vararg names: String): String? {
            val labels = "OS|Processor|Memory|Graphics|Storage|DirectX|Sound Card|Additional Notes|Network|Minimum|Recommended"
            val pattern = Regex("(?is)(?:^|\\n)\\s*(?:${names.joinToString("|") { Regex.escape(it) }})\\s*\\*?\\s*:\\s*(.*?)(?=\\n\\s*(?:$labels)\\s*\\*?\\s*:|$)")
            return pattern.find(text)?.groupValues?.get(1)?.replace(Regex("\\s+"), " ")?.trim()?.takeIf { it.isNotBlank() }
        }
        val level = RequirementsLevelDto(field("OS"), field("Processor"), field("Graphics"), field("Memory"))
        return level.takeIf { listOf(it.os, it.cpu, it.gpu, it.ram).any { value -> value != null } } to field("Storage")
    }

    suspend fun searchApple(query: String): List<GameDto> {
        val items = json("https://itunes.apple.com/search?term=${URLEncoder.encode(query.ifBlank { "games" }, "UTF-8")}&entity=software&country=us&limit=100").optJSONArray("results")
            ?: return emptyList()
        return (0 until items.length()).mapNotNull { mapApple(items.getJSONObject(it)) }
    }

    suspend fun appleDetails(id: Long): GameDto? {
        val items = json("https://itunes.apple.com/lookup?id=$id&country=us&entity=software").optJSONArray("results")
        return items?.optJSONObject(0)?.let(::mapApple)
    }

    private fun mapApple(item: JSONObject): GameDto? {
        val genres = item.optJSONArray("genreIds")
        if (item.optInt("primaryGenreId") != 6014 && (genres == null || (0 until genres.length()).none { genres.optString(it) == "6014" })) return null
        val id = item.optLong("trackId")
        if (id <= 0) return null
        val date = runCatching { OffsetDateTime.parse(item.getString("releaseDate")).toLocalDate().toString() }.getOrNull()
        val url = item.optString("trackViewUrl").takeIf { it.startsWith("https://apps.apple.com/") } ?: "https://apps.apple.com/us/app/id$id"
        return GameDto(id = "apple_$id", title = item.getString("trackName"),
            developer = item.optString("sellerName").ifBlank { null },
            coverUrl = item.optString("artworkUrl512").ifBlank { item.optString("artworkUrl100") }.takeIf { it.startsWith("https://") },
            about = item.optString("description").ifBlank { null }, platforms = mapOf("iOS" to date),
            releaseEvidence = mapOf("iOS" to listOf(ReleaseEvidence("App Store (US)", date, url))))
    }
}
