package com.jinatra.wishplay

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.jinatra.wishplay.alerts.BootReceiverEntryPoint
import com.jinatra.wishplay.data.local.prefs.UserPreferences
import com.jinatra.wishplay.data.repository.WishlistRepository
import com.jinatra.wishplay.ui.MainActivity
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

class UxFlowRegressionTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun calendarMyGamesAndRemovalHaveRecoverableFlows() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val entry = EntryPointAccessors.fromApplication(context.applicationContext, BootReceiverEntryPoint::class.java)
        val repository = WishlistRepository(entry.wishlistDao(), entry.alertScheduler(), entry.userPreferences())
        val title = "Project Aurora ${System.currentTimeMillis().toString().takeLast(4)}"
        runBlocking {
            UserPreferences(context).setOnboardingDone(true)
            UserPreferences(context).setNotificationsAsked(true)
        }
        val seed = com.jinatra.wishplay.domain.model.Game("c_ux_seed", title, isCustom = true,
            platforms = mapOf("PC" to java.time.LocalDate.now().plusDays(40).toString()))
        runBlocking {
            repository.saveGame(seed)
            repository.addGameToWishlist(seed.id).getOrThrow()
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.waitUntil(20000) { compose.onAllNodesWithText("Add a game").fetchSemanticsNodes().isNotEmpty() }
                screenshot("road")
                compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Open calendar"))
                compose.onNodeWithText("Open calendar").performClick()
                val month = YearMonth.now().format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US))
                compose.onNodeWithText(month, substring = true).assertIsDisplayed()
                compose.onNodeWithContentDescription("Next month").performClick()
                compose.onNodeWithText("This month").performClick()
                compose.onNodeWithText(month, substring = true).performClick()
                compose.onNodeWithText("Jump to a month").assertIsDisplayed()
                screenshot("calendar-jump")
                compose.onNodeWithText("Jan").performClick()
                compose.onNodeWithText("January ${YearMonth.now().year}", substring = true).assertIsDisplayed()
                compose.onNodeWithContentDescription("Back").performClick()

                compose.waitUntil(5000) { compose.onAllNodesWithText("My games").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText("My games").performClick()
                compose.waitUntil(5000) { compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty() }
                compose.onAllNodesWithText(title).onFirst().performClick()
                compose.waitUntil(15000) { compose.onAllNodesWithText("My copy").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText("My copy").performClick()
                compose.onNodeWithText("Remove from wishlist").performScrollTo().performClick()
                compose.onNodeWithText("Remove from wishlist?").assertIsDisplayed()
                compose.onNodeWithText("Keep game").performClick()
                compose.onNodeWithText("My copy").performClick()
                compose.onNodeWithText("Remove from wishlist").performScrollTo().performClick()
                compose.onNodeWithText("Remove", substring = false).performClick()
                // The page closes itself, back to My games, without the removed title.
                compose.waitUntil(5000) { compose.onAllNodesWithText("My copy").fetchSemanticsNodes().isEmpty() &&
                    compose.onAllNodesWithText(title).fetchSemanticsNodes().isEmpty() }
            }
        } finally {
            runBlocking { repository.wishlistGames.first().filter { it.title == title }.forEach {
                repository.removeGameFromWishlist(it.id)
            } }
        }
    }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        android.os.SystemClock.sleep(1000)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val file = File(instrumentation.targetContext.getExternalFilesDir(null), "qa/$name.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use { instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
