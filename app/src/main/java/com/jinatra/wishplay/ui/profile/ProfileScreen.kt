package com.jinatra.wishplay.ui.profile

import com.jinatra.wishplay.ui.road.Ink
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.jinatra.wishplay.ui.library.Choice
import com.jinatra.wishplay.ui.road.*
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Redeem
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.SegmentedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jinatra.wishplay.R
import com.jinatra.wishplay.domain.model.Game
import com.jinatra.wishplay.domain.model.SyncState
import com.jinatra.wishplay.ui.alerts.sheets.BackgroundWorkSheet
import com.jinatra.wishplay.ui.alerts.sheets.NotificationPrimingSheet
import com.jinatra.wishplay.ui.components.ButtonStyle
import com.jinatra.wishplay.ui.components.CookieShape
import com.jinatra.wishplay.ui.components.CookieShapeType
import com.jinatra.wishplay.ui.components.ExpressiveButton
import com.jinatra.wishplay.ui.components.GameLogo
import com.jinatra.wishplay.ui.theme.WishPlayThemeColors

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    alerts: com.jinatra.wishplay.ui.alerts.AlertsViewModel,
    settings: com.jinatra.wishplay.ui.settings.SettingsViewModel,
    onUpdates: () -> Unit = {},
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val alertState by alerts.uiState.collectAsState()
    val platforms by settings.platforms.collectAsState()
    val alertFree by settings.alertFree.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var page by rememberSaveable { mutableStateOf("") }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshNotificationStatus()
                alerts.refreshNotificationStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshNotificationStatus()
        alerts.refreshNotificationStatus()
    }
    LaunchedEffect(uiState.snackMessage) {
        uiState.snackMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissSnack()
        }
    }
    BackHandler(enabled = page.isNotEmpty()) { page = "" }

    Box(Modifier.fillMaxSize()) {
        when (page) {
            "appearance" -> RoadPage("Appearance", { page = "" }) {
                item { AppearanceSection(uiState.themeFamily, uiState.themeMode, viewModel::setFamily, viewModel::setTheme) }
            }
            "notifications" -> RoadPage("Notifications", { page = "" }) {
                if (!uiState.isNotificationsAllowed) item {
                    CardBox {
                        LineRow("Notifications are off", note = "Tap to allow them", onClick = {
                            if (android.os.Build.VERSION.SDK_INT >= 33) viewModel.openPrimingSheet()
                            else context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                        })
                    }
                }
                item {
                    CardBox {
                        SwitchRow("A game comes out", alertState.alertRelease, alerts::onToggleRelease)
                        SwitchRow("A release date moves", alertState.alertChanges, alerts::onToggleChanges)
                        SwitchRow("A price drops", alertState.alertPrice, alerts::onTogglePrice)
                        SwitchRow("A game is free to claim", alertFree, settings::setAlertFree, note = "Checked once a day")
                        SwitchRow("Remind me before release", alertState.alertCountdown, alerts::onToggleCountdown, note = "Pick one or more below")
                    }
                }
                if (alertState.alertCountdown) item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val chosen = com.jinatra.wishplay.domain.model.reminderLeads(alertState.alertLead).map { it.first }
                        com.jinatra.wishplay.domain.model.REMINDER_LEADS.forEach { (lead, _) ->
                            Choice(lead, lead in chosen, multi = true) {
                                alerts.onSelectLead(com.jinatra.wishplay.domain.model.toggleReminderLead(alertState.alertLead, lead))
                            }
                        }
                    }
                }
                item {
                    CardBox { LineRow("Alerts arriving late?", note = "Stop your phone limiting WishPlay", onClick = viewModel::openBatterySheet) }
                }
            }
            "games" -> RoadPage("Games and stores", { page = "" }) {
                item { Text("Consoles you play", color = Ink, style = MaterialTheme.typography.headlineMedium) }
                item {
                    CardBox {
                        com.jinatra.wishplay.domain.model.Platform.entries.forEach { platform ->
                            SwitchRow(platform.displayName, platform.shortName in platforms, { settings.setPlatform(platform.shortName, it) })
                        }
                    }
                }
                item { Text("When you add a game, its reminders follow the consoles switched on here.", color = Muted) }
                item { Text("To record which store you own a game on, open the game and choose Own it on.", color = Muted) }
            }
            "data" -> RoadPage("Your data", { page = "" }) {
                item { WishlistBackupSection(viewModel) }
                item {
                    CardBox {
                        LineRow("Share your wishlist", note = "Sends the game titles as text", onClick = {
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_SUBJECT, "My WishPlay wishlist")
                                .putExtra(Intent.EXTRA_TEXT, "My WishPlay wishlist\n\n" + uiState.wishlistGames.joinToString("\n") { it.title })
                            context.startActivity(Intent.createChooser(send, "Share your wishlist"))
                        })
                        LineRow("Privacy", note = "What we store and what we never collect", onClick = viewModel::openPrivacySheet)
                        if (!uiState.user.isGuest) LineRow("Delete account", note = "Cannot be undone", onClick = viewModel::openDeleteSheet)
                    }
                }
            }
            "about" -> RoadPage("About WishPlay", { page = "" }) {
                item {
                    CardBox {
                        LineRow("Check for updates", note = "Version ${com.jinatra.wishplay.BuildConfig.VERSION_NAME}", onClick = { viewModel.checkForUpdates(isManual = true) })
                        LineRow("Home screen widget", note = "Your next release, on your home screen", onClick = {
                            val manager = android.appwidget.AppWidgetManager.getInstance(context)
                            if (manager.isRequestPinAppWidgetSupported) manager.requestPinAppWidget(
                                android.content.ComponentName(context, com.jinatra.wishplay.widget.NextDropWidgetReceiver::class.java), null, null)
                            else android.widget.Toast.makeText(context, "Touch and hold your home screen, then choose Widgets and WishPlay.", android.widget.Toast.LENGTH_LONG).show()
                        })
                    }
                }
                item { Text("Support the app", color = Ink, style = MaterialTheme.typography.headlineMedium) }
                item { DonationSection() }
            }
            else -> RoadPage("Settings", onBack) {
                item {
                    CardBox {
                        if (uiState.user.isGuest) {
                            LineRow("Guest", note = "Your list is only on this phone")
                            Pill("Sign in with Google", viewModel::openSignInSheet, Modifier.fillMaxWidth().padding(bottom = 12.dp))
                        } else {
                            LineRow(uiState.user.name, note = uiState.user.email)
                            LineRow("Sync now", note = if (uiState.syncState == SyncState.SYNCING) "Syncing…" else "Wishlist backed up to your account", onClick = viewModel::triggerSync)
                            LineRow("Sign out", onClick = viewModel::signOut)
                        }
                    }
                }
                item {
                    CardBox {
                        LineRow("Appearance", note = "${com.jinatra.wishplay.ui.theme.ThemeFamily.fromKey(uiState.themeFamily).label} theme, light or dark", onClick = { page = "appearance" })
                        LineRow("What changed", note = "Moved dates, price drops and releases", onClick = onUpdates)
                        LineRow("Notifications", note = "What we tell you, and when", onClick = { page = "notifications" })
                        LineRow("Games and stores", note = "Consoles you play", onClick = { page = "games" })
                        LineRow("Your data", note = "Back up, import, privacy", onClick = { page = "data" })
                        LineRow("About WishPlay", note = "Updates, widget, support", onClick = { page = "about" })
                    }
                }
            }
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp))
    }

    if (uiState.isDeleteSheetOpen) DeleteAccountSheet(onDismiss = viewModel::closeDeleteSheet, onConfirmDelete = { viewModel.deleteAccount(context) })
    if (uiState.isSignInSheetOpen) GoogleSignInSheet(onDismiss = viewModel::closeSignInSheet, onSignIn = { viewModel.signInWithGoogle(context) })
    if (uiState.isPrivacySheetOpen) PrivacyPolicySheet(onDismiss = viewModel::closePrivacySheet)
    if (uiState.isBatterySheetOpen) BackgroundWorkSheet(onDismiss = viewModel::closeBatterySheet)
    if (uiState.isPrimingSheetOpen) NotificationPrimingSheet(
        onDismiss = viewModel::closePrimingSheet,
        onAllowClicked = {
            viewModel.closePrimingSheet()
            if (android.os.Build.VERSION.SDK_INT >= 33) permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    )
    if (uiState.isUpdateSheetOpen && uiState.updateManifest != null) UpdateSheet(
        manifest = uiState.updateManifest!!,
        isForced = uiState.isUpdateForced,
        status = uiState.updateStatus,
        onDismiss = viewModel::closeUpdateSheet,
        onDownloadAndInstall = viewModel::downloadAndInstallUpdate
    )
}
