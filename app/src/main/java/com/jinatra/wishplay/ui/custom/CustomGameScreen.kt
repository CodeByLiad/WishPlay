package com.jinatra.wishplay.ui.custom

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jinatra.wishplay.R
import com.jinatra.wishplay.domain.model.Platform
import com.jinatra.wishplay.ui.components.ButtonStyle
import com.jinatra.wishplay.ui.components.ExpressiveButton
import com.jinatra.wishplay.ui.components.ExpressiveChip
import com.jinatra.wishplay.ui.theme.WishPlayThemeColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomGameScreen(
    viewModel: CustomGameViewModel,
    onBack: () -> Unit,
    onGameSaved: (String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val customColors = WishPlayThemeColors
    var showDiscard by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val requestBack = {
        if (!viewModel.isEditing && (uiState.title.isNotBlank() || uiState.notes.isNotBlank()) || viewModel.isEditing) showDiscard = true else onBack()
    }
    androidx.activity.compose.BackHandler { if (!uiState.isSaving) requestBack() }
    if (showDiscard) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDiscard = false },
            title = { Text(if (viewModel.isEditing) "Leave without saving?" else "Discard this game?") },
            text = { Text("Anything you have not saved will be lost.") },
            confirmButton = { androidx.compose.material3.TextButton(onClick = onBack) { Text("Discard") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { showDiscard = false }) { Text("Keep editing") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (viewModel.isEditing) "Edit game" else stringResource(R.string.custom_game_title),
                        style = MaterialTheme.typography.headlineMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = requestBack, enabled = !uiState.isSaving) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                uiState.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall) }
                ExpressiveButton(onClick = { viewModel.saveCustomGame(onGameSaved) },
                    modifier = Modifier.fillMaxWidth(), style = ButtonStyle.GOLD,
                    enabled = !uiState.isSaving,
                    text = if (uiState.isSaving) "Saving…" else if (viewModel.isEditing) "Save changes" else stringResource(R.string.save_to_wishlist))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Text(
                text = stringResource(R.string.custom_game_info),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Game Name Field
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.game_name),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                OutlinedTextField(
                    value = uiState.title,
                    onValueChange = viewModel::onTitleChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.game_name_hint)) },
                    singleLine = true,
                    isError = uiState.titleError,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )

                if (uiState.titleError) {
                    Text(
                        text = stringResource(R.string.game_name_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Platforms Field
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.platforms),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Platform.entries.forEach { p ->
                        val isSelected = uiState.selectedPlatforms.contains(p.shortName)
                        ExpressiveChip(
                            selected = isSelected,
                            onClick = { viewModel.togglePlatform(p.shortName) },
                            label = p.shortName
                        )
                    }
                }
            }

            // Release Date Field
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = uiState.separateDates, onCheckedChange = viewModel::setSeparateDates)
                Text("Different release dates per platform", modifier = Modifier.weight(1f))
            }
            if (uiState.separateDates) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    uiState.selectedPlatforms.forEach { platform ->
                        com.jinatra.wishplay.ui.components.ReleaseDateField(
                            value = uiState.platformDates[platform] ?: "",
                            onValueChange = { viewModel.setPlatformDate(platform, it) },
                            label = "$platform release date"
                        )
                    }
                }
            } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                com.jinatra.wishplay.ui.components.ReleaseDateField(
                    value = uiState.releaseDate ?: "",
                    onValueChange = viewModel::onDateChange,
                    enabled = !uiState.isTba
                )

                // Quick preset chips
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveChip(
                        selected = false,
                        onClick = { viewModel.onQuickDate(30) },
                        label = stringResource(R.string.in_a_month)
                    )
                    ExpressiveChip(
                        selected = false,
                        onClick = { viewModel.onQuickDate(90) },
                        label = stringResource(R.string.in_three_months)
                    )
                    ExpressiveChip(
                        selected = false,
                        onClick = { viewModel.onQuickDate(365) },
                        label = stringResource(R.string.next_year)
                    )
                }

                // TBA Checkbox
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable { viewModel.onToggleTba(!uiState.isTba) }
                        .padding(top = 4.dp)
                ) {
                    Checkbox(
                        checked = uiState.isTba,
                        onCheckedChange = viewModel::onToggleTba,
                        colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.date_tba_checkbox),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            }

            // Notes Field
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.notes_optional),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                OutlinedTextField(
                    value = uiState.notes,
                    onValueChange = viewModel::onNotesChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    placeholder = { Text(stringResource(R.string.notes_hint)) },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }

            // Live Alert Preview
            val previewTitle = if (uiState.separateDates) {
                "${uiState.title.ifBlank { "Your game" }}: each platform uses its own release date"
            } else if (uiState.title.isNotBlank()) {
                if (uiState.releaseDate != null) {
                    try {
                        val d = LocalDate.parse(uiState.releaseDate)
                        "${uiState.title} releases on ${d.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))}"
                    } catch (e: Exception) {
                        "${uiState.title} releases on ${uiState.releaseDate}"
                    }
                } else {
                    "${uiState.title}: release date to be announced"
                }
            } else {
                "Add a game to preview its release reminder"
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(BorderStroke(1.dp, customColors.outlineVariant), RoundedCornerShape(20.dp))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(customColors.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = customColors.onAccent,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = previewTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (uiState.isTba && !uiState.separateDates) "Release reminders become available when you add a date."
                                else "With alerts enabled, we'll remind you ${uiState.reminderLead.replace(",", " and ")} before and on release day.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }


            Text(
                text = stringResource(R.string.custom_game_footer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
