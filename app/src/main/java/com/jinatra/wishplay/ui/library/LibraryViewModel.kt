package com.jinatra.wishplay.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jinatra.wishplay.data.repository.WishlistRepository
import com.jinatra.wishplay.domain.model.Game
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(private val repository: WishlistRepository) : ViewModel() {
    val games = repository.wishlistGames.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList<Game>())

    fun update(gameId: String, change: (Game) -> Game) {
        viewModelScope.launch { repository.updateLibrary(gameId, change) }
    }
}
