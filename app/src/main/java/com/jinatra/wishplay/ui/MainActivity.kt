package com.jinatra.wishplay.ui

import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.isSystemInDarkTheme
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jinatra.wishplay.data.local.prefs.UserPreferences
import com.jinatra.wishplay.ui.custom.CustomGameScreen
import com.jinatra.wishplay.ui.custom.CustomGameViewModel
import com.jinatra.wishplay.ui.details.GameDetailsScreen
import com.jinatra.wishplay.ui.details.GameDetailsViewModel
import com.jinatra.wishplay.ui.navigation.Screen
import com.jinatra.wishplay.ui.theme.LauncherIcon
import com.jinatra.wishplay.ui.theme.ThemeFamily
import com.jinatra.wishplay.ui.theme.WishPlayTheme
import com.jinatra.wishplay.ui.welcome.WelcomeScreen
import com.jinatra.wishplay.ui.welcome.WelcomeViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var userPreferences: UserPreferences

    @Inject
    lateinit var wishlist: com.jinatra.wishplay.data.repository.WishlistRepository

    private var iconFamily: ThemeFamily? = null

    /** Swapped on the way out: changing the launcher entry while the app is on screen can close it. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) iconFamily?.let { LauncherIcon.apply(this, it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        // A notification's destination is used once; a rotation restores the pages already open.
        val openGameId = intent?.getStringExtra("extra_game_id").takeIf { savedInstanceState == null }
        val openPage = intent?.getStringExtra("extra_open").takeIf { savedInstanceState == null }

        setContent {
            val isOnboardingDone by userPreferences.isOnboardingDone.collectAsState(initial = null)

            val familyKey by userPreferences.themeFamily.collectAsState(initial = null)
            val mode by userPreferences.themeMode.collectAsState(initial = "system")
            val family = ThemeFamily.fromKey(familyKey)
            if (familyKey != null) androidx.compose.runtime.SideEffect { iconFamily = family }

            WishPlayTheme(
                darkTheme = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() },
                family = family
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val onboardingDone = isOnboardingDone
                    if (onboardingDone == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    } else {
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                        WishPlayApp(
                            isOnboardingDone = onboardingDone,
                            extraGameId = openGameId,
                            openFree = openPage == "free"
                        )
                        UndoRemoval(wishlist, Modifier.align(Alignment.BottomCenter))
                    }
                    }
                }
            }
        }
    }
}

/** Offers to put a removed game back, whichever page the player is on by then. */
@Composable
private fun UndoRemoval(wishlist: com.jinatra.wishplay.data.repository.WishlistRepository, modifier: Modifier) {
    val removed by wishlist.removed.collectAsState()
    val host = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(removed) {
        val last = removed ?: return@LaunchedEffect
        val result = host.showSnackbar("${last.title} removed from your wishlist", "Undo",
            duration = androidx.compose.material3.SnackbarDuration.Long)
        if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) scope.launch { wishlist.undoRemove() }
        else wishlist.removed.compareAndSet(last, null)
    }
    // Above the buttons that sit at the foot of the pages.
    androidx.compose.material3.SnackbarHost(host, modifier.safeDrawingPadding().padding(bottom = 88.dp))
}

@Composable
fun WishPlayApp(
    isOnboardingDone: Boolean,
    extraGameId: String? = null,
    openFree: Boolean = false
) {
    val navController = rememberNavController()
    // Finishing onboarding updates DataStore before navigation. Keep the initial graph stable
    // so that update cannot create two main entries and interrupt the permission sheet.
    val startDestination = androidx.compose.runtime.saveable.rememberSaveable {
        if (isOnboardingDone) Screen.Main.route else Screen.Welcome.route
    }

    androidx.compose.runtime.LaunchedEffect(extraGameId, openFree) {
        if (openFree) navController.navigate(Screen.Free.route)
        if (!extraGameId.isNullOrBlank()) {
            navController.navigate(Screen.Details.createRoute(extraGameId))
        }
    }

    val openGame = { gameId: String -> navController.navigate(Screen.Details.createRoute(gameId)) }

    NavHost(
        modifier = Modifier.fillMaxSize()
            .run {
                val route = navController.currentBackStackEntryAsState().value?.destination?.route
                val ground = com.jinatra.wishplay.ui.road.Ground
                val tinted = route == Screen.Welcome.route || route == Screen.Main.route || route == "details/{gameId}"
                val top = if (tinted) com.jinatra.wishplay.ui.road.edgeTint ?: ground else ground
                // Dark icons only where the bar sits on a light ground, never on a full-colour screen.
                val view = androidx.compose.ui.platform.LocalView.current
                val light = ground.luminance() > .5f
                androidx.compose.runtime.SideEffect {
                    (view.context as? android.app.Activity)?.window?.let { window ->
                        androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
                            isAppearanceLightStatusBars = light && !tinted
                            isAppearanceLightNavigationBars = light && !tinted
                        }
                    }
                }
                background(top)
            }
            .safeDrawingPadding().imePadding(),
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Screen.Welcome.route) {
            val welcomeViewModel: WelcomeViewModel = hiltViewModel()
            WelcomeScreen(
                viewModel = welcomeViewModel,
                onNavigateToWishlist = {
                    navController.navigate(Screen.Main.route) {
                        popUpTo(Screen.Welcome.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Main.route) {
            val wishlist: com.jinatra.wishplay.ui.wishlist.WishlistViewModel = hiltViewModel()
            val alerts: com.jinatra.wishplay.ui.alerts.AlertsViewModel = hiltViewModel()
            val alertState by alerts.uiState.collectAsState()
            com.jinatra.wishplay.ui.road.RoadScreen(
                viewModel = wishlist,
                // Updates from the last week stay in view on the home screen.
                changeCount = alertState.recentAlerts.count { System.currentTimeMillis() - it.timestamp < 7 * 86_400_000L },
                onOpenGame = openGame,
                onAddGame = { navController.navigate(Screen.Search.route) },
                onMyGames = { navController.navigate(Screen.Library.route) },
                onFree = { navController.navigate(Screen.Free.route) },
                onChanges = { navController.navigate(Screen.Updates.route) },
                onSettings = { navController.navigate(Screen.Settings.route) },
                onCalendar = { navController.navigate(Screen.Calendar.route) }
            )
        }

        composable(Screen.Search.route) {
            val search: com.jinatra.wishplay.ui.search.SearchViewModel = hiltViewModel()
            com.jinatra.wishplay.ui.search.SearchScreen(
                viewModel = search,
                onNavigateToDetails = openGame,
                onNavigateToCustom = { navController.navigate(Screen.CustomGame.createRoute()) }
            )
        }

        composable(Screen.Library.route) {
            val library: com.jinatra.wishplay.ui.library.LibraryViewModel = hiltViewModel()
            val games by library.games.collectAsState()
            val store: com.jinatra.wishplay.ui.store.StoreViewModel = hiltViewModel()
            val sales by store.sales.collectAsState()
            LaunchedEffect(games.size) { store.loadSales() }
            com.jinatra.wishplay.ui.library.MyGamesScreen(
                onSale = sales.items?.takeUnless { sales.failed }?.size,
                games = games,
                onBack = { navController.popBackStack() },
                onOpenGame = openGame,
                onAddGame = { navController.navigate(Screen.Search.route) },
                onStats = { navController.navigate(Screen.Stats.route) },
                onDeals = { navController.navigate(Screen.Deals.route) }
            )
        }

        composable(Screen.Stats.route) {
            val library: com.jinatra.wishplay.ui.library.LibraryViewModel = hiltViewModel()
            val games by library.games.collectAsState()
            com.jinatra.wishplay.ui.library.StatsScreen(games, onBack = { navController.popBackStack() })
        }

        composable(Screen.Deals.route) {
            com.jinatra.wishplay.ui.store.DealsScreen(hiltViewModel(), onBack = { navController.popBackStack() }, onOpenGame = openGame)
        }

        composable(Screen.Free.route) {
            com.jinatra.wishplay.ui.store.FreeScreen(hiltViewModel(), onBack = { navController.popBackStack() })
        }

        composable(Screen.Updates.route) {
            com.jinatra.wishplay.ui.main.UpdatesScreen(onBack = { navController.popBackStack() }, onOpenGame = openGame)
        }

        composable(Screen.Settings.route) {
            com.jinatra.wishplay.ui.profile.ProfileScreen(
                viewModel = hiltViewModel(),
                alerts = hiltViewModel(),
                settings = hiltViewModel(),
                onUpdates = { navController.navigate(Screen.Updates.route) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.CustomGame.route,
            arguments = listOf(navArgument("gameId") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) {
            val customViewModel: CustomGameViewModel = hiltViewModel()
            CustomGameScreen(
                viewModel = customViewModel,
                onBack = { navController.popBackStack() },
                onGameSaved = { gameId ->
                    // After an edit the game's page is already underneath.
                    if (customViewModel.isEditing) navController.popBackStack()
                    else navController.navigate(Screen.Details.createRoute(gameId)) {
                        popUpTo(Screen.CustomGame.route) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = Screen.Details("").route,
            arguments = listOf(navArgument("gameId") { type = NavType.StringType })
        ) {
            val detailsViewModel: GameDetailsViewModel = hiltViewModel()
            GameDetailsScreen(
                viewModel = detailsViewModel,
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate(Screen.CustomGame.createRoute(it)) },
                store = hiltViewModel()
            )
        }

        composable(Screen.Calendar.route) {
            val alertsViewModel: com.jinatra.wishplay.ui.alerts.AlertsViewModel = hiltViewModel()
            val wishlistViewModel: com.jinatra.wishplay.ui.wishlist.WishlistViewModel = hiltViewModel()
            val wishlistState by wishlistViewModel.uiState.collectAsState()

            com.jinatra.wishplay.ui.alerts.CalendarScreen(
                viewModel = alertsViewModel,
                wishlistGames = wishlistState.games,
                onBack = { navController.popBackStack() },
                onNavigateToDetails = { gameId ->
                    navController.navigate(Screen.Details.createRoute(gameId))
                }
            )
        }


    }

    if (startDestination == Screen.Main.route || navController.currentBackStackEntryAsState().value?.destination?.route != Screen.Welcome.route) {
        com.jinatra.wishplay.ui.store.PurchaseQuestion(hiltViewModel())
    }
}
