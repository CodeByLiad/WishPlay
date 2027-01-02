package com.jinatra.wishplay.domain.model

import kotlinx.serialization.Serializable

enum class Platform(val displayName: String, val shortName: String) {
    PC("PC", "PC"),
    PS5("PlayStation 5", "PS5"),
    PS4("PlayStation 4", "PS4"),
    XBOX_SERIES("Xbox Series X/S", "Xbox Series"),
    SWITCH("Nintendo Switch", "Switch"),
    SWITCH_2("Nintendo Switch 2", "Switch 2"),
    ANDROID("Android", "Android"),
    IOS("iOS", "iOS");

    companion object {
        fun fromKey(key: String): Platform? = when (key.uppercase()) {
            "PC", "STEAM", "WINDOWS" -> PC
            "PS5", "PLAYSTATION", "PLAYSTATION 5" -> PS5
            "XBOX", "XBOX SERIES", "XBOX SERIES X/S" -> XBOX_SERIES
            "SWITCH", "NINTENDO SWITCH" -> SWITCH
            "SWITCH 2", "NINTENDO SWITCH 2" -> SWITCH_2
            "ANDROID", "PLAYSTORE", "PLAY STORE", "GOOGLE PLAY" -> ANDROID
            "IOS", "APPLE" -> IOS
            else -> entries.find { it.shortName.equals(key, ignoreCase = true) || it.name.equals(key, ignoreCase = true) }
        }
    }
}

enum class ReleaseStatus {
    UPCOMING,
    OUT_NOW,
    TBA
}

enum class PlayStatus(val label: String) {
    WISHLIST("Wishlist"),
    BACKLOG("Backlog"),
    PLAYING("Playing"),
    PLAYED("Played"),
    ON_HOLD("On hold"),
    DROPPED("Dropped")
}

/** Places a copy of a game can live. */
val GAME_STORES = listOf(
    "Steam", "Epic Games", "GOG", "itch.io", "PlayStation", "Xbox", "Nintendo",
    "Google Play", "Disc or cartridge"
)

enum class SortOption(val id: String, val title: String, val subtitle: String) {
    NEAREST_RELEASE("date", "Nearest release", "Out now goes last"),
    RECENTLY_ADDED("added", "Recently added", "Newest on your list first"),
    NAME_A_TO_Z("name", "Name A to Z", "Alphabetical")
}

enum class FilterOption(val id: String, val label: String) {
    ALL("all", "All"),
    UPCOMING("upcoming", "Upcoming"),
    OUT_NOW("out", "Out now"),
    TBA("tba", "Date TBA")
}

@Serializable
data class RequirementsLevel(
    val os: String? = null,
    val cpu: String? = null,
    val gpu: String? = null,
    val ram: String? = null
)

@Serializable
data class SystemRequirements(
    val min: RequirementsLevel? = null,
    val rec: RequirementsLevel? = null
)

@Serializable
data class GamePrice(
    val store: String,
    val now: String,
    val was: String? = null,
    val amount: Double? = null,
    val currency: String? = null
)

@Serializable
data class ReleaseEvidence(val source: String, val date: String?, val url: String)

@Serializable
data class Game(
    val id: String,
    val title: String,
    val developer: String? = null,
    val hueHex: String = "#1F7A6E",
    val shapeKey: String = "c9",
    val coverUrl: String? = null,
    val logoUrl: String? = null,
    val platforms: Map<String, String?> = emptyMap(), // platform name -> date "YYYY-MM-DD"
    val about: String? = null,
    val isCustom: Boolean = false,
    val customNotes: String? = null,
    val hasTrailer: Boolean = false,
    val trailerYoutubeId: String? = null,
    val requirements: SystemRequirements? = null,
    val price: GamePrice? = null,
    val movedFromDate: String? = null,
    val expectedYear: String? = null,
    val storageSizes: Map<String, String?> = emptyMap(),
    val progress: Float = 0.5f,
    val igdbId: Long? = null,
    // Wishlist specific fields:
    val inWishlist: Boolean = false,
    val alertEnabled: Boolean = true,
    val priceAlertEnabled: Boolean = false,
    /** "USD:19.99": tell the player only once the price is this low. */
    val targetPrice: String? = null,
    val orderIndex: Int = 0,
    val trackedPlatforms: Set<String>? = null,
    // What the player did with the game:
    val playStatus: PlayStatus = PlayStatus.WISHLIST,
    val timesBeaten: Int = 0,
    val hoursPlayed: Int = 0,
    val rating: Int = 0,
    /** When the game was last marked as beaten. */
    val beatenAt: Long? = null,
    val playNotes: String = "",
    val ownedOn: Set<String> = emptySet(),
    val releaseEvidence: Map<String, List<ReleaseEvidence>> = emptyMap()
) {
    val reminderPlatforms: Map<String, String?>
        get() = trackedPlatforms?.associateWith { platforms[it] } ?: platforms

    val earliestDate: String?
        get() = platforms.values.mapNotNull(::validReleaseDate).minOrNull()

    val releaseDate: String?
        get() = reminderPlatforms.displayReleaseDate()

    val nextReleaseDate: String?
        get() = reminderPlatforms.nextReleaseDate()

    fun status(today: String = java.time.LocalDate.now().toString()): ReleaseStatus {
        val d = reminderPlatforms.displayReleaseDate(today) ?: return ReleaseStatus.TBA
        return if (d <= today) ReleaseStatus.OUT_NOW else ReleaseStatus.UPCOMING
    }

    fun daysUntilRelease(today: String = java.time.LocalDate.now().toString()): Int? {
        val d = reminderPlatforms.displayReleaseDate(today) ?: return null
        return try {
            val target = java.time.LocalDate.parse(d)
            val current = java.time.LocalDate.parse(today)
            java.time.temporal.ChronoUnit.DAYS.between(current, target).toInt()
        } catch (e: Exception) {
            null
        }
    }
}

data class AuthUser(
    val id: String,
    val email: String,
    val name: String,
    val avatarUrl: String? = null,
    val role: String = "guest", // "guest", "free", "pro", "admin"
    val isPro: Boolean = false
) {
    val isGuest: Boolean get() = role == "guest"
    val initials: String
        get() {
            if (isGuest) return ""
            val parts = name.trim().split(" ")
            return if (parts.size >= 2) {
                "${parts[0].firstOrNull() ?: ""}${parts[1].firstOrNull() ?: ""}".uppercase()
            } else {
                name.take(2).uppercase()
            }
        }
}

enum class SyncState {
    IDLE,
    SYNCING,
    SUCCESS,
    ERROR,
    OFFLINE
}

data class SyncSummary(
    val pushedCount: Int = 0,
    val pulledCount: Int = 0,
    val deletedCount: Int = 0,
    val lastSyncedMillis: Long = System.currentTimeMillis()
)
