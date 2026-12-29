package com.jinatra.wishplay.domain.model

import java.time.LocalDate

fun validReleaseDate(value: String?): String? = value?.let {
    runCatching { LocalDate.parse(it).takeIf { day -> day.year in 1950..LocalDate.now().year + 6 }?.toString() }.getOrNull()
}

/** A missing port date is unknown, even if another edition has already shipped. */
fun Map<String, String?>.nextReleaseDate(today: String = LocalDate.now().toString()): String? =
    values.mapNotNull(::validReleaseDate).filter { it >= today }.minOrNull()

fun Map<String, String?>.displayReleaseDate(today: String = LocalDate.now().toString()): String? =
    nextReleaseDate(today) ?: if (values.any { validReleaseDate(it) == null }) null
    else values.mapNotNull(::validReleaseDate).minOrNull()

fun Game.forPlatform(platform: String): Game = if (platform == "All") this else
    platform.split(",").let { wanted ->
        copy(platforms = platforms.filterKeys { key -> wanted.any { it.equals(key, ignoreCase = true) } }, trackedPlatforms = null)
    }

fun Map<String, String?>.releaseGroups(): Map<String, List<String>> = entries
    .filter { validReleaseDate(it.value) != null }
    .groupBy({ it.value!! }, { it.key }).toSortedMap()
