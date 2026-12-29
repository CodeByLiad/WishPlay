package com.jinatra.wishplay.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jinatra.wishplay.data.local.prefs.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(private val preferences: UserPreferences) : ViewModel() {
    val platforms = preferences.preferredPlatforms.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet<String>())
    val alertFree = preferences.alertFree.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun setPlatform(name: String, on: Boolean) {
        viewModelScope.launch { preferences.setPreferredPlatforms(if (on) platforms.value + name else platforms.value - name) }
    }

    fun setAlertFree(on: Boolean) {
        viewModelScope.launch { preferences.setAlertFree(on) }
    }
}
