package com.jinatra.wishplay.data.repository

import com.jinatra.wishplay.data.remote.dto.GameSearchPage
import kotlinx.coroutines.flow.combine
import com.jinatra.wishplay.data.local.dao.WishlistDao
import com.jinatra.wishplay.data.local.prefs.UserPreferences
import com.jinatra.wishplay.data.remote.api.WishPlayApiService
import com.jinatra.wishplay.data.remote.dto.GameDto
import com.jinatra.wishplay.domain.model.Game
import com.jinatra.wishplay.domain.model.GamePrice
import com.jinatra.wishplay.domain.model.RequirementsLevel
import com.jinatra.wishplay.domain.model.SystemRequirements
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

data class SearchPageResult(
    val games: List<Game>,
    val hasMore: Boolean,
    val warnings: List<String>,
    val isComplete: Boolean = true
)

@Singleton
class SearchRepository @Inject constructor(
    private val apiService: WishPlayApiService,
    private val wishlistRepository: WishlistRepository,
    private val wishlistDao: WishlistDao,
    private val userPreferences: UserPreferences
) {

    val recentSearches: Flow<List<String>> = userPreferences.recentSearches

    suspend fun addRecentSearch(query: String) {
        userPreferences.addRecentSearch(query)
    }

    suspend fun removeRecentSearch(query: String) {
        userPreferences.removeRecentSearch(query)
    }

    suspend fun clearRecentSearches() {
        userPreferences.clearRecentSearches()
    }

    suspend fun searchGames(query: String, platform: String): List<Game> {
        val dtos = apiService.searchGames(query, platform)
        return dtos.map { dto ->
            dto.toDomainModel(inWishlist = false)
        }
    }

    suspend fun searchGamesPage(query: String, platform: String, page: Int): SearchPageResult {
        val response = apiService.searchGamesPage(query, platform, page)
        return SearchPageResult(
            games = response.games.map { it.toDomainModel() },
            hasMore = response.hasMore,
            warnings = response.warnings
        )
    }

    // [platform] may list several ("PC,PS5"): each is searched on its own and the results are joined.
    fun cachedSearchPage(query: String, platform: String, page: Int): SearchPageResult? {
        val pages = platform.split(",").map { apiService.cachedSearchPage(query, it, page) ?: return null }
        return pages.joined()
    }

    fun invalidateSearchPage(query: String, platform: String, page: Int) =
        platform.split(",").forEach { apiService.invalidateSearchPage(query, it, page) }

    fun searchGamesUpdates(query: String, platform: String, page: Int): Flow<SearchPageResult> =
        combine(platform.split(",").map { apiService.searchGamesUpdates(query, it, page) }) { it.toList().joined() }

    private fun List<GameSearchPage>.joined() = SearchPageResult(
        games = flatMap { it.games }.distinctBy { it.id }.map { it.toDomainModel() },
        hasMore = any { it.hasMore },
        warnings = flatMap { it.warnings }.distinct(),
        isComplete = all { it.isComplete }
    )

    /**
     * Games the platform filter excluded. Issued separately from [searchGamesPage] so a slow
     * catalog response costs a late section rather than a late screen.
     */
    suspend fun searchOtherPlatforms(query: String, platform: String, shown: List<Game>): List<Game> =
        apiService.searchOtherPlatforms(query, platform, shown.map { it.toCoverageDto() }).map { it.toDomainModel() }

    /** Only the three fields the cross-platform dedupe reads; not a general domain-to-DTO mapping. */
    private fun Game.toCoverageDto() = GameDto(id = id, title = title, platforms = platforms)

    suspend fun addGameToWishlist(game: Game): Result<Unit> {
        // 1. Save game entity to Room
        cacheSummary(game)
        // The selected result is already sufficient to track. Details refresh when opened;
        // a remote provider must never delay saving a game that is already on screen.
        return wishlistRepository.addGameToWishlist(game.id)
    }

    /** Search results often carry no date. Fetch it afterwards so the game takes its place on the road. */
    suspend fun fillDates(game: Game) {
        if (game.isCustom || game.platforms.values.any { it != null }) return
        val details = apiService.getGameDetails(game.id, game.title)?.toDomainModel() ?: return
        if (details.platforms.values.all { it == null }) return
        wishlistRepository.saveGame(details.copy(id = game.id))
        // Saving the tracked platforms again schedules reminders for the new dates.
        wishlistRepository.setTrackedPlatforms(game.id, null)
    }

    /** A handful of current best sellers; empty when Steam does not answer. */
    suspend fun popular(): List<Game> = try {
        apiService.popular().take(3).map { it.toDomainModel() }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        emptyList()
    }

    suspend fun cacheSummary(game: Game) {
        if (wishlistDao.getGameById(game.id) == null) wishlistRepository.saveGame(game)
    }
}

fun GameDto.toDomainModel(inWishlist: Boolean = false): Game {
    val req = requirements?.let { r ->
        SystemRequirements(
            min = r.min?.let { RequirementsLevel(it.os, it.cpu, it.gpu, it.ram) },
            rec = r.rec?.let { RequirementsLevel(it.os, it.cpu, it.gpu, it.ram) }
        )
    }

    val pr = price?.let {
        GamePrice(store = it.store, now = it.now, was = it.was)
    }

    return Game(
        id = id,
        title = title,
        developer = developer,
        hueHex = hueHex,
        shapeKey = shapeKey,
        coverUrl = coverUrl,
        logoUrl = logoUrl,
        platforms = platforms,
        storageSizes = storageSizes,
        about = about,
        isCustom = false,
        customNotes = null,
        hasTrailer = hasTrailer,
        trailerYoutubeId = trailerYoutubeId,
        requirements = req,
        price = pr,
        movedFromDate = movedFromDate,
        expectedYear = expectedYear,
        progress = progress,
        igdbId = igdbId,
        inWishlist = inWishlist,
        alertEnabled = true,
        priceAlertEnabled = false,
        releaseEvidence = releaseEvidence
    )
}
