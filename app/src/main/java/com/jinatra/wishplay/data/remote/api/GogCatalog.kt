package com.jinatra.wishplay.data.remote.api

import com.jinatra.wishplay.data.remote.dto.GameDto
import com.jinatra.wishplay.domain.model.ReleaseEvidence
import okhttp3.OkHttpClient
import java.net.URLEncoder

/** GOG's public store catalog, for PC games including ones up for pre-order. */
internal class GogCatalog(private val client: OkHttpClient) {
    suspend fun search(query: String): List<GameDto> {
        val term = query.trim()
        if (term.length < 2) return emptyList()
        // GOG matches loosely, so only titles naming every searched word are kept.
        val words = term.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotBlank() }
        val products = client.catalogJson(
            "https://catalog.gog.com/v1/catalog?limit=10&order=desc%3Ascore&productType=in%3Agame%2Cpack" +
                "&query=like%3A${URLEncoder.encode(term, "UTF-8")}"
        ).optJSONArray("products") ?: return emptyList()
        return (0 until products.length()).map { products.getJSONObject(it) }.mapNotNull { product ->
            val title = product.optString("title").takeIf { name -> name.isNotBlank() && words.all { it in name.lowercase() } }
                ?: return@mapNotNull null
            val date = product.optString("releaseDate").replace('.', '-')
                .takeIf { Regex("\\d{4}-\\d{2}-\\d{2}").matches(it) }
            val url = product.optString("storeLink")
            GameDto(
                id = "gog_${product.optString("id")}", title = title,
                coverUrl = product.optString("coverHorizontal").takeIf { it.startsWith("https://") },
                platforms = mapOf("PC" to date),
                releaseEvidence = if (date == null) emptyMap() else mapOf("PC" to listOf(ReleaseEvidence("GOG", date, url)))
            )
        }
    }
}
