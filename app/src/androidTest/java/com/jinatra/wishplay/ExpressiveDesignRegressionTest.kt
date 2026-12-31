package com.jinatra.wishplay

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.jinatra.wishplay.data.local.prefs.UserPreferences
import com.jinatra.wishplay.data.remote.api.StoreCatalog
import com.jinatra.wishplay.data.remote.api.WishPlayApiServiceImpl
import com.jinatra.wishplay.data.repository.WishlistRepository
import com.jinatra.wishplay.data.repository.toDomainModel
import com.jinatra.wishplay.alerts.BootReceiverEntryPoint
import com.jinatra.wishplay.ui.MainActivity
import com.jinatra.wishplay.ui.theme.*
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class ExpressiveDesignRegressionTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    @Test fun steamRequirementsHandleMarkupAndMissingValuesHonestly() {
        val parser = StoreCatalog(OkHttpClient())
        val (level, storage) = parser.parseRequirements("<strong>Minimum:</strong><ul><li><strong>OS *:</strong> Windows 10 &amp; 11</li><li><strong>Processor:</strong> Intel Core i5<br>or AMD Ryzen 5</li><li><strong>Memory:</strong> 8 GB RAM</li><li><strong>Graphics:</strong> NVIDIA GTX 1060</li><li><strong>Storage:</strong> 25 GB available space</li></ul>")
        assertEquals("Windows 10 & 11", level!!.os)
        assertEquals("Intel Core i5 or AMD Ryzen 5", level.cpu)
        assertEquals("8 GB RAM", level.ram)
        assertEquals("NVIDIA GTX 1060", level.gpu)
        assertEquals("25 GB available space", storage)
        assertNull(parser.parseRequirements("").first)
        assertNull(parser.parseRequirements("<p>Requires a 64-bit processor.</p>").first)
    }

    @Test fun liveWorldSeekerHasMinimumRecommendedAndStorage() = runBlocking {
        val game = requireNotNull(WishPlayApiServiceImpl(OkHttpClient()).getGameDetails("steam_755500"))
        assertTrue(game.title.contains("WORLD SEEKER", true))
        assertTrue(requireNotNull(game.requirements?.min?.os).contains("Windows", true))
        assertFalse(game.requirements?.min?.cpu.isNullOrBlank())
        assertFalse(game.requirements?.rec?.gpu.isNullOrBlank())
        assertTrue(requireNotNull(game.storageSizes["PC"]).contains("GB"))
    }

    @Test fun gamePageShowsRealMinimumAndRecommendedRequirements() {
        val entry = EntryPointAccessors.fromApplication(context.applicationContext, BootReceiverEntryPoint::class.java)
        val repository = WishlistRepository(entry.wishlistDao(), entry.alertScheduler(), entry.userPreferences())
        val id = "steam_755500"
        val previous = runBlocking { repository.observeGameById(id).first()?.inWishlist == true }
        runBlocking {
            val prefs = UserPreferences(context)
            prefs.setOnboardingDone(true); prefs.setNotificationsAsked(true)
            repository.saveGame(requireNotNull(WishPlayApiServiceImpl(OkHttpClient()).getGameDetails(id)).toDomainModel())
        }
        try {
            val intent = android.content.Intent(context, MainActivity::class.java).putExtra("extra_game_id", id)
            ActivityScenario.launch<MainActivity>(intent).use {
                compose.waitUntil(20000) { compose.onAllNodesWithText("System requirements").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText("System requirements").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
                compose.onNodeWithText("Minimum").performScrollTo().performClick()
                compose.onNodeWithText("Windows 7 64-bit SP1").assertExists()
                compose.onNodeWithText("Space needed").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
                compose.onNodeWithText("25 GB available space").performScrollTo()
                screenshot("requirements-minimum")
                compose.onNodeWithText("Recommended").performScrollTo().performClick()
                compose.onNodeWithText("Windows 10").assertExists()
                screenshot("requirements-recommended")
            }
        } finally { if (!previous) runBlocking { repository.removeGameFromWishlist(id) } }
    }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        assertTrue("System overlay blocks visual verification", instrumentation.uiAutomation.rootInActiveWindow?.findAccessibilityNodeInfosByText("isn't responding").isNullOrEmpty())
        val output = File(context.getExternalFilesDir(null), "expressive/$name.png")
        output.parentFile!!.mkdirs()
        output.outputStream().use { instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
