package com.jinatra.wishplay.data.remote.api

import com.jinatra.wishplay.data.remote.dto.GameDto
import com.jinatra.wishplay.domain.model.ReleaseEvidence
import okhttp3.OkHttpClient
import org.json.JSONObject
import java.net.URLEncoder
import java.time.LocalDate

/**
 * Wikipedia's video game articles. They usually exist as soon as a game is announced, long before
 * a store lists it, and their infobox names the platforms and the release date or year.
 */
internal class WikipediaCatalog(private val client: OkHttpClient) {

    suspend fun search(query: String, platform: String): List<GameDto> {
        val term = query.trim().replace("\"", " ")
        if (term.length < 2) return emptyList()
        val search = URLEncoder.encode("$term hastemplate:\"Infobox video game\"", "UTF-8")
        val words = words(term)
        return pages("generator=search&gsrlimit=8&gsrsearch=$search")
            // The first hit may be found through a redirect ("GTA 6"); the rest must name every word.
            .filter { page -> page.optInt("index") == 1 || words(page.optString("title")).joinToString(" ").let { title -> words.all { it in title } } }
            .mapNotNull { toGame(it, platform) }
    }

    suspend fun details(id: String): GameDto? {
        val page = id.removePrefix("wp_").toLongOrNull() ?: return null
        return pages("pageids=$page").firstNotNullOfOrNull { toGame(it, "All") }
    }

    private fun words(text: String) = text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotBlank() }

    private suspend fun pages(selector: String): List<JSONObject> {
        val json = client.catalogJson(
            "https://en.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&$selector" +
                "&prop=revisions%7Cpageimages%7Cextracts&rvprop=content&rvslots=main&rvsection=0" +
                "&piprop=thumbnail&pithumbsize=600&pilicense=any&exintro=1&explaintext=1&exlimit=20",
            mapOf("User-Agent" to "WishPlay/1.7 (Android game tracker)")
        )
        val array = json.optJSONObject("query")?.optJSONArray("pages") ?: return emptyList()
        return (0 until array.length()).map { array.getJSONObject(it) }.sortedBy { it.optInt("index") }
    }

    private fun toGame(page: JSONObject, platform: String): GameDto? {
        val text = page.optJSONArray("revisions")?.optJSONObject(0)?.optJSONObject("slots")
            ?.optJSONObject("main")?.optString("content") ?: return null
        if (!text.contains("Infobox video game", ignoreCase = true)) return null
        val platforms = platformsOf(field(text, "platforms?"))
        if (platform != "All" && platform !in platforms) return null
        val (date, year) = releaseOf(field(text, "released?"), LocalDate.now())
        // Some are announced before their platforms are; keep those only if a release is named.
        if (platforms.isEmpty() && date == null && year == null) return null
        val pageId = page.getLong("pageid")
        val url = "https://en.wikipedia.org/?curid=$pageId"
        return GameDto(
            id = "wp_$pageId",
            title = page.getString("title").replace(Regex("\\s*\\([^)]*video game\\)$"), ""),
            coverUrl = page.optJSONObject("thumbnail")?.optString("source")?.takeIf { it.isNotBlank() },
            about = page.optString("extract").takeIf { it.isNotBlank() },
            platforms = platforms.associateWith { date },
            expectedYear = year,
            releaseEvidence = if (date == null) emptyMap()
                else platforms.associateWith { listOf(ReleaseEvidence("Wikipedia", date, url)) }
        )
    }

    /** The text of one infobox field, without footnotes and comments. */
    internal fun field(wikitext: String, name: String): String =
        Regex("(?ms)^[ \\t]*\\|[ \\t]*$name[ \\t]*=(.*?)(?=^[ \\t]*\\|[ \\t]*[a-z_ ]+=|^\\}\\})")
            .find(wikitext)?.groupValues?.get(1).orEmpty()
            .replace(Regex("(?s)<!--.*?-->|<ref[^>]*/>|<ref[^>]*>.*?</ref>"), " ")

    internal fun platformsOf(field: String): List<String> = listOf(
        "PC" to "Windows|Microsoft Windows",
        "PS5" to "PlayStation 5",
        "PS4" to "PlayStation 4",
        "Xbox Series" to "Xbox Series",
        "Switch" to "Nintendo Switch(?![ _]2)",
        "Switch 2" to "Nintendo Switch 2",
        "Android" to "Android",
        "iOS" to "\\biOS\\b"
    ).filter { (_, pattern) -> Regex(pattern).containsMatchIn(field) }.map { it.first }

    /** An exact day when the field gives one clear date, otherwise a single upcoming year. */
    internal fun releaseOf(field: String, today: LocalDate): Pair<String?, String?> {
        val months = listOf("January", "February", "March", "April", "May", "June", "July",
            "August", "September", "October", "November", "December")
        val month = months.joinToString("|")
        fun day(y: String, m: Int, d: String) = runCatching { LocalDate.of(y.toInt(), m, d.toInt()) }.getOrNull()
        val dates = (
            Regex("\\b(\\d{1,2}) ($month) (20\\d\\d)").findAll(field)
                .mapNotNull { day(it.groupValues[3], months.indexOf(it.groupValues[2]) + 1, it.groupValues[1]) } +
            Regex("($month) (\\d{1,2}), (20\\d\\d)").findAll(field)
                .mapNotNull { day(it.groupValues[3], months.indexOf(it.groupValues[1]) + 1, it.groupValues[2]) } +
            Regex("(?i)\\{\\{start date\\|(20\\d\\d)\\|(\\d{1,2})\\|(\\d{1,2})").findAll(field)
                .mapNotNull { day(it.groupValues[1], it.groupValues[2].toInt(), it.groupValues[3]) }
            ).toSortedSet()
        if (dates.isNotEmpty()) {
            val ahead = dates.filter { !it.isBefore(today) }
            val pick = when (ahead.size) { 0 -> dates.first(); 1 -> ahead.first(); else -> null }
            return pick?.toString() to null
        }
        val year = Regex("\\b20\\d\\d\\b").findAll(field).map { it.value }.toSet().singleOrNull()
        return null to year?.takeIf { it.toInt() >= today.year }
    }
}
