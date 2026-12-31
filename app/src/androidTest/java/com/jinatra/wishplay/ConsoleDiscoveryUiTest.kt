package com.jinatra.wishplay

import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.jinatra.wishplay.data.local.prefs.UserPreferences
import com.jinatra.wishplay.ui.MainActivity
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class ConsoleDiscoveryUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun playStationAndSwitch2SearchOpenRealDetails() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        runBlocking {
            UserPreferences(instrumentation.targetContext).apply {
                setOnboardingDone(true); setNotificationsAsked(true); setPreferredPlatforms(emptySet())
            }
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(20000) { compose.onAllNodesWithText("Add a game").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Add a game").performClick()
            compose.onNodeWithTag("Platform").performClick()
            compose.onNodeWithTag("option:PS5").performClick()
            compose.onNodeWithText("Done").performClick()
            compose.onNode(hasSetTextAction()).performTextInput("Astro Bot")
            compose.waitUntil(20000) { compose.onAllNodesWithText("ASTRO BOT").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("ASTRO BOT").performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithText("Sep 6, 2024", substring = true).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Back").performClick()
            compose.onNodeWithTag("Platform").performClick()
            compose.onNodeWithTag("option:All").performClick()
            compose.onNodeWithTag("option:Switch 2").performClick()
            compose.onNodeWithText("Done").performClick()
            compose.onNode(hasSetTextAction()).performTextReplacement("Mario Kart World")
            compose.waitUntil(20000) { compose.onAllNodesWithText("Mario Kart World", useUnmergedTree = false).fetchSemanticsNodes().size > 1 }
            compose.onAllNodesWithText("Mario Kart World").filter(!hasSetTextAction()).onFirst().performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithText("Jun 5, 2025", substring = true).fetchSemanticsNodes().isNotEmpty() }
        }
    }
}
