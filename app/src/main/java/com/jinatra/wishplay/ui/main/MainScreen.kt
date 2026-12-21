package com.jinatra.wishplay.ui.main

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.jinatra.wishplay.ui.navigation.NavigationTab
import com.jinatra.wishplay.ui.theme.WishPlayMotion
import com.jinatra.wishplay.ui.theme.WishPlayThemeColors
import com.jinatra.wishplay.ui.wishlist.WishlistScreen
import com.jinatra.wishplay.ui.wishlist.WishlistViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainScreen(
    onNavigateToDetails: (String) -> Unit,
    onNavigateToCustom: () -> Unit,
    onNavigateToCalendar: () -> Unit,
) {
    var selectedTab by rememberSaveable { mutableStateOf(NavigationTab.WISHLIST) }
    val wishlistViewModel: WishlistViewModel = hiltViewModel()
    val searchViewModel: com.jinatra.wishplay.ui.search.SearchViewModel = hiltViewModel()
    val alertsViewModel: com.jinatra.wishplay.ui.alerts.AlertsViewModel = hiltViewModel()
    val profileViewModel: com.jinatra.wishplay.ui.profile.ProfileViewModel = hiltViewModel()

    val tabStateHolder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    androidx.activity.compose.BackHandler(enabled = selectedTab != NavigationTab.WISHLIST) {
        selectedTab = NavigationTab.WISHLIST
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Box(Modifier.fillMaxSize()) {
            tabStateHolder.SaveableStateProvider(selectedTab.route) {
                when (selectedTab) {
                    NavigationTab.WISHLIST -> WishlistScreen(
                        viewModel = wishlistViewModel,
                        onNavigateToDetails = onNavigateToDetails,
                        onNavigateToSearch = { selectedTab = NavigationTab.SEARCH },
                        onNavigateToCustom = onNavigateToCustom,
                        onNavigateToProfile = { selectedTab = NavigationTab.PROFILE }
                    )
                    NavigationTab.SEARCH -> com.jinatra.wishplay.ui.search.SearchScreen(
                        viewModel = searchViewModel,
                        onNavigateToDetails = onNavigateToDetails,
                        onNavigateToCustom = onNavigateToCustom
                    )
                    NavigationTab.ALERTS -> com.jinatra.wishplay.ui.alerts.AlertsScreen(
                        viewModel = alertsViewModel,
                        onNavigateToDetails = onNavigateToDetails,
                        onNavigateToCalendar = onNavigateToCalendar,
                        onNavigateToSearch = { selectedTab = NavigationTab.SEARCH }
                    )
                    NavigationTab.PROFILE -> com.jinatra.wishplay.ui.profile.ProfileScreen(
                        viewModel = profileViewModel
                    )
                }
            }
        }
        if (!WindowInsets.isImeVisible) {
            WishPlayBottomNav(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
                modifier = Modifier.align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 12.dp)
            )
        }
    }
}

/** Floating dark pill with icon-only tabs; the selected tab glows in the accent colour. */
@Composable
fun WishPlayBottomNav(
    selectedTab: NavigationTab,
    onSelectTab: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = WishPlayThemeColors.accent
    Row(
        modifier
            .shadow(16.dp, RoundedCornerShape(32.dp), ambientColor = accent, spotColor = accent)
            .clip(RoundedCornerShape(32.dp))
            .background(Color(0xFA0B0A17))
            .border(1.dp, accent.copy(alpha = .35f), RoundedCornerShape(32.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavigationTab.entries.forEach { tab ->
            val icon = when (tab) {
                NavigationTab.WISHLIST -> Icons.Default.List
                NavigationTab.SEARCH -> Icons.Default.Search
                NavigationTab.ALERTS -> Icons.Default.Notifications
                NavigationTab.PROFILE -> Icons.Default.Person
            }
            val selected = selectedTab == tab
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(if (selected) accent.copy(alpha = .2f) else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelectTab(tab) })
                    .semantics { contentDescription = tab.title },
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = if (selected) accent else Color(0xFFC3BED7))
            }
        }
    }
}
