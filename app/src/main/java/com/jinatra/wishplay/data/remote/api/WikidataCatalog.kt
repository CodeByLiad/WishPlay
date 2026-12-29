package com.jinatra.wishplay.data.remote.api

import com.jinatra.wishplay.data.remote.dto.GameDto
import com.jinatra.wishplay.domain.model.ReleaseEvidence
import okhttp3.OkHttpClient
import org.json.JSONObject
import java.net.URLEncoder
import java.time.LocalDate

/**
 * Wikidata's free game database. It lists announced games for every platform, including mobile
 * ones that the store catalogs only show once they can be downloaded.
 */
internal class WikidataCatalog(private val client: OkHttpClient) {
    private val platformIds = mapOf(
        "PC" to "Q1406", "PS5" to "Q63184502", "PS4" to "Q5014725", "Xbox Series" to "Q98973368",
        "Switch" to "Q19610114", "Switch 2" to "Q122761124", "Android" to "Q94", "iOS" to "Q48493"
    )
    /** A released video game, or one Wikidata still files as in development. */
    private val isGame = "VALUES ?type { wd:Q7889 wd:Q64170203 } ?g wdt:P31 ?type"
    private val platformNames = platformIds.entries.associate { it.value to it.key }

    suspend fun search(query: String, platform: String): List<GameDto> {
        val term = query.trim().replace("\\", " ").replace("\"", " ")
        if (term.length < 2) return emptyList()
        return games(
            "SERVICE wikibase:mwapi { bd:serviceParam wikibase:endpoint \"www.wikidata.org\"; " +
                "wikibase:api \"EntitySearch\"; mwapi:search \"$term\"; mwapi:language \"en\". " +
                "?g wikibase:apiOutputItem mwapi:item. } $isGame.",
            platform
        )
    }

    /** Games with a release date from today onwards, soonest first. */
    suspend fun upcoming(platform: String): List<GameDto> {
        val today = LocalDate.now()
        val wanted = platformIds[platform]?.let { "?g wdt:P400 wd:$it." }.orEmpty()
        return games(
            "{ SELECT DISTINCT ?g WHERE { $isGame. ?g wdt:P577 ?d. $wanted " +
                "FILTER(?d >= \"${today}T00:00:00Z\"^^xsd:dateTime && ?d < \"${today.plusYears(3)}T00:00:00Z\"^^xsd:dateTime) } LIMIT 80 }",
            platform
        ).sortedBy { it.platforms.values.filterNotNull().filter { day -> day >= today.toString() }.minOrNull() ?: "9999" }
    }

    suspend fun details(id: String): GameDto? {
        val item = id.removePrefix("wd_").takeIf { Regex("Q[0-9]+").matches(it) } ?: return null
        return games("VALUES ?g { wd:$item }", "All").firstOrNull()
    }

    private suspend fun games(filter: String, platform: String): List<GameDto> {
        val sparql = "SELECT ?g ?gLabel ?p ?only ?date ?precision ?image WHERE { $filter " +
            "OPTIONAL { ?g wdt:P400 ?p. } " +
            "OPTIONAL { ?g p:P577 ?s. ?s psv:P577 ?v. ?v wikibase:timeValue ?date; wikibase:timePrecision ?precision. " +
            "OPTIONAL { ?s pq:P400 ?only. } } " +
            "OPTIONAL { ?g wdt:P18 ?image. } " +
            "SERVICE wikibase:label { bd:serviceParam wikibase:language \"en,mul\". } } LIMIT 1500"
        val json = client.catalogJson(
            "https://query.wikidata.org/sparql?format=json&query=${URLEncoder.encode(sparql, "UTF-8")}",
            mapOf("Accept" to "application/sparql-results+json")
        )
        return parse(json, platform)
    }

    internal fun parse(json: JSONObject, platform: String): List<GameDto> {
        val rows = json.getJSONObject("results").getJSONArray("bindings")
        return (0 until rows.length()).map { rows.getJSONObject(it) }
            .groupBy { it.value("g").orEmpty().substringAfterLast('/') }
            .mapNotNull { (id, entries) ->
                val title = entries.first().value("gLabel")?.takeUnless { it == id || it.isBlank() } ?: return@mapNotNull null
                val platforms = entries.mapNotNull { platformNames[it.value("p")?.substringAfterLast('/')] }.distinct()
                if (platforms.isEmpty() || (platform != "All" && platform !in platforms)) return@mapNotNull null
                // A date tied to a platform wins; otherwise the general date applies. Only exact days count.
                val dates = platforms.associateWith { name ->
                    val own = entries.filter { platformNames[it.value("only")?.substringAfterLast('/')] == name }
                    own.ifEmpty { entries.filter { it.value("only") == null } }
                        .filter { (it.value("precision")?.toIntOrNull() ?: 0) >= 11 }
                        .mapNotNull { it.value("date")?.take(10) }.minOrNull()
                }
                val url = "https://www.wikidata.org/wiki/$id"
                GameDto(
                    id = "wd_$id", title = title,
                    coverUrl = entries.firstNotNullOfOrNull { it.value("image") }?.replace("http://", "https://")?.let { "$it?width=600" },
                    platforms = dates,
                    releaseEvidence = dates.mapValues { (_, date) -> listOf(ReleaseEvidence("Wikidata", date, url)) }
                )
            }
    }

    private fun JSONObject.value(name: String): String? = optJSONObject(name)?.optString("value")?.takeIf { it.isNotBlank() }
}
