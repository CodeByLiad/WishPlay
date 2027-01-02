package com.jinatra.wishplay.ui.store

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jinatra.wishplay.data.local.prefs.UserPreferences
import com.jinatra.wishplay.data.remote.api.Giveaway
import com.jinatra.wishplay.data.remote.api.StoreDeals
import com.jinatra.wishplay.data.remote.api.StoreOffer
import com.jinatra.wishplay.data.remote.api.Trailer
import com.jinatra.wishplay.data.repository.WishlistRepository
import com.jinatra.wishplay.domain.model.Game
import com.jinatra.wishplay.domain.model.PlayStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import javax.inject.Inject

/** What Free games says when the full list did not come. Null leaves the "check your connection" message. */
internal fun sourceDownNote(online: Boolean, saved: Boolean, epic: Boolean): String? {
    if (!online) return if (saved) "You seem to be offline. Showing the last saved list." else null
    val down = "GamerPower, the free games source, is down right now."
    return when {
        saved -> "$down Showing the last saved list."
        epic -> "$down Only Epic Games for now."
        else -> "$down Try again later."
    }
}

/** A visit to a store that we ask about when the player comes back. */
@Serializable
data class PendingVisit(val free: Boolean, val title: String, val store: String, val gameId: String? = null, val imageUrl: String? = null)

/** Null list while loading; [failed] when the source did not answer. [note] says when the list is only partly there. */
data class Loaded<T>(val items: List<T>? = null, val failed: Boolean = false, val note: String? = null)

@HiltViewModel
class StoreViewModel @Inject constructor(
    private val deals: StoreDeals,
    private val repository: WishlistRepository,
    private val preferences: UserPreferences
) : ViewModel() {
    val games = repository.wishlistGames.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList<Game>())

    private val _offers = MutableStateFlow(Loaded<StoreOffer>())
    val offers = _offers.asStateFlow()
    private val _giveaways = MutableStateFlow(Loaded<Giveaway>())
    val giveaways = _giveaways.asStateFlow()
    private val _sales = MutableStateFlow(Loaded<Pair<Game, StoreOffer>>())
    val sales = _sales.asStateFlow()
    private val _question = MutableStateFlow<PendingVisit?>(null)
    val question = _question.asStateFlow()

    fun game(id: String): Flow<Game?> = repository.observeGameById(id)

    private fun <T> load(into: MutableStateFlow<Loaded<T>>, block: suspend () -> List<T>?) {
        into.value = Loaded()
        viewModelScope.launch {
            val result = block()
            into.value = Loaded(result.orEmpty(), failed = result == null)
        }
    }

    fun loadOffers(game: Game) = load(_offers) { deals.offers(game) }
    private val _trailer = MutableStateFlow(Loaded<Trailer>())
    val trailer = _trailer.asStateFlow()
    fun loadTrailer(game: Game) = load(_trailer) { listOfNotNull(deals.trailer(game)) }

    private var giveawayJob: Job? = null

    /** Shows what is already known at once, then replaces it with the full list when that arrives. */
    fun loadGiveaways() {
        giveawayJob?.cancel()
        _giveaways.value = Loaded()
        giveawayJob = viewModelScope.launch {
            val saved = deals.savedGiveaways()
            if (saved != null) _giveaways.value = Loaded(saved)
            val epic = if (saved == null) async { deals.epicGiveaways() } else null
            val early = launch {
                epic?.await()?.takeIf { it.isNotEmpty() }
                    ?.let { _giveaways.value = Loaded(it, note = "Epic Games so far. Checking other stores\u2026") }
            }
            val full = deals.giveaways()
            early.cancel()
            if (full != null) {
                _giveaways.value = Loaded(full)
                return@launch
            }
            // Epic answering means the phone is online, so it is GamerPower that is down.
            val probe = if (epic != null) epic.await() else deals.epicGiveaways()
            val fallback = saved ?: probe?.takeIf { it.isNotEmpty() }
            _giveaways.value = Loaded(
                fallback.orEmpty(), failed = fallback == null,
                note = sourceDownNote(online = probe != null, saved = saved != null, epic = fallback != null)
            )
        }
    }

    fun loadSales() = load(_sales) { deals.steamSales(repository.wishlistGames.first()) }

    /** Saved before the store opens, so the question survives the app being closed. */
    fun remember(visit: PendingVisit, open: () -> Unit) {
        viewModelScope.launch {
            preferences.setPendingPurchase(Json.encodeToString(visit))
            open()
        }
    }

    fun askIfPending() {
        viewModelScope.launch {
            _question.value = preferences.pendingPurchase.first()
                ?.let { runCatching { Json.decodeFromString<PendingVisit>(it) }.getOrNull() }
        }
    }

    /** [store] is null when the player did not get the game. */
    fun answer(store: String?) {
        val visit = _question.value ?: return
        _question.value = null
        viewModelScope.launch {
            preferences.setPendingPurchase(null)
            if (store == null) return@launch
            val id = visit.gameId
                ?: repository.wishlistGames.first().firstOrNull { it.title.equals(visit.title, ignoreCase = true) }?.id
                ?: addClaimed(visit)
            repository.updateLibrary(id) {
                it.copy(
                    ownedOn = it.ownedOn + store,
                    playStatus = if (it.playStatus == PlayStatus.WISHLIST) PlayStatus.BACKLOG else it.playStatus
                )
            }
        }
    }

    private suspend fun addClaimed(visit: PendingVisit): String {
        val platform = when (visit.store) {
            "Google Play" -> "Android"
            "App Store" -> "iOS"
            "PlayStation" -> "PS5"
            "Xbox" -> "Xbox"
            "Nintendo" -> "Switch"
            else -> "PC"
        }
        val game = Game(
            id = "c" + System.currentTimeMillis(), title = visit.title.take(200), isCustom = true,
            coverUrl = visit.imageUrl, alertEnabled = false,
            platforms = mapOf(platform to LocalDate.now().minusDays(1).toString())
        )
        repository.saveGame(game)
        repository.addGameToWishlist(game.id)
        return game.id
    }
}
