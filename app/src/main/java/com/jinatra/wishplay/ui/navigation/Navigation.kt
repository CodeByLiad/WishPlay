package com.jinatra.wishplay.ui.navigation

sealed class Screen(val route: String) {
    object Welcome : Screen("welcome")
    object Main : Screen("main")
    object CustomGame : Screen("custom_game?gameId={gameId}") {
        fun createRoute(gameId: String? = null) = if (gameId == null) "custom_game" else "custom_game?gameId=$gameId"
    }
    object Calendar : Screen("calendar")
    object Search : Screen("search")
    object Library : Screen("library")
    object Stats : Screen("stats")
    object Deals : Screen("deals")
    object Free : Screen("free")
    object Updates : Screen("updates")
    object Settings : Screen("settings")
    data class Details(val gameId: String) : Screen("details/{gameId}") {
        companion object {
            fun createRoute(gameId: String) = "details/$gameId"
        }
    }
}
