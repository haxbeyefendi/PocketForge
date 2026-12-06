package com.pocketforge.app.ui.components

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pocketforge.app.ui.icons.PocketForgeIcons
import com.pocketforge.app.ui.theme.PocketForgeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PocketForgeTopAppBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun showTopAppBar(onBack: (() -> Unit)? = {}) {
        composeRule.setContent {
            PocketForgeTheme(dynamicColor = false) {
                PocketForgeTopAppBar(
                    title = "A very long session title that should be truncated",
                    onNewChat = {},
                    onOpenSettings = {},
                    onOpenProviderSetup = {},
                    onOpenSkills = {},
                    onOpenSafety = {},
                    onOpenAccount = {},
                    onBack = onBack,
                )
            }
        }
    }

    @Test
    fun compactAppBarActionsHaveContentDescriptions() {
        showTopAppBar()

        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("New chat").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("More options").assertIsDisplayed()
    }

    @Test
    fun moreOptionsShowsSecondaryDestinations() {
        showTopAppBar()

        composeRule.onNodeWithContentDescription("More options").performClick()

        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithText("Provider setup").assertIsDisplayed()
        composeRule.onNodeWithText("Skills").assertIsDisplayed()
        composeRule.onNodeWithText("Safety settings").assertIsDisplayed()
        composeRule.onNodeWithText("Account").assertIsDisplayed()
    }
}

class PocketForgeIconTextButtonTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun iconTextButtonRendersLabelWithoutDuplicatingDescription() {
        var clickCount = 0
        composeRule.setContent {
            PocketForgeTheme(dynamicColor = false) {
                PocketForgeIconTextButton(
                    label = "Retry",
                    icon = PocketForgeIcons.Refresh,
                    onClick = { clickCount += 1 },
                )
            }
        }

        composeRule.onNodeWithText("Retry").assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription("Retry").assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(1, clickCount) }
    }

    @Test
    fun apiKeyVisibilityButtonSwapsDescription() {
        val visible = mutableStateOf(false)
        composeRule.setContent {
            PocketForgeTheme(dynamicColor = false) {
                ApiKeyVisibilityButton(
                    isVisible = visible.value,
                    onToggle = { visible.value = !visible.value },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Show API key").performClick()
        composeRule.onNodeWithContentDescription("Hide API key").assertIsDisplayed()
    }
}
