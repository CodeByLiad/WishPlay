package com.jinatra.wishplay.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import com.jinatra.wishplay.ui.alerts.AlertsViewModel
import com.jinatra.wishplay.ui.road.*

/** Release updates the app has already told the player about, newest first. */
@Composable
fun UpdatesScreen(
    onBack: () -> Unit,
    onOpenGame: (String) -> Unit,
    viewModel: AlertsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    RoadPage("What changed", onBack) {
        if (state.recentAlerts.isEmpty()) item { Text("Nothing has changed yet.", color = Muted) }
        else item {
            CardBox {
                state.recentAlerts.forEach { alert ->
                    LineRow(alert.title, note = alert.subtitle, onClick = { onOpenGame(alert.gameId) })
                }
            }
        }
    }
}
