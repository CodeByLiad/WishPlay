package com.jinatra.wishplay

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextClearance
import com.jinatra.wishplay.domain.model.Game
import com.jinatra.wishplay.ui.library.MyGamesScreen
import com.jinatra.wishplay.ui.theme.WishPlayTheme
import org.junit.Rule
import org.junit.Test

class MyGamesFilterTest {
    @get:Rule val compose = createComposeRule()

    private val games = listOf(
        Game("c_1", "Alpha Quest", isCustom = true, platforms = mapOf("PC" to "2027-03-01")),
        Game("c_2", "Beta Racer", isCustom = true, platforms = mapOf("PS5" to "2027-04-01"))
    )

    @Test fun searchAndPlatformNarrowTheList() {
        compose.setContent { WishPlayTheme { MyGamesScreen(games, {}, {}, {}, {}, {}) } }
        compose.onNode(hasSetTextAction()).performTextInput("beta")
        compose.onNodeWithText("Alpha Quest").assertDoesNotExist()
        compose.onNodeWithText("Beta Racer").assertExists()
        compose.onNode(hasSetTextAction()).performTextClearance()
        compose.onNodeWithTag("Platform").performClick()
        compose.onNodeWithTag("option:PC").performClick()
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("Alpha Quest").assertExists()
        compose.onNodeWithText("Beta Racer").assertDoesNotExist()
    }
}
