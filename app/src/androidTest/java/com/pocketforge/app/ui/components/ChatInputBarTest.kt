package com.pocketforge.app.ui.components

import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.pocketforge.app.ui.theme.PocketForgeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ChatInputBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun showChatInput(
        value: String = "",
        isStreaming: Boolean = false,
        isOffline: Boolean = false,
        isQuotaExhausted: Boolean = false,
        onSend: () -> Unit = {},
        onStop: () -> Unit = {},
    ) {
        composeRule.setContent {
            PocketForgeTheme(dynamicColor = false) {
                ChatInputBar(
                    value = value,
                    onValueChange = {},
                    isStreaming = isStreaming,
                    isOffline = isOffline,
                    isQuotaExhausted = isQuotaExhausted,
                    onSend = onSend,
                    onStop = onStop,
                    onAttachFile = {},
                    onOpenCommandPalette = {},
                    onOpenModelPicker = {},
                )
            }
        }
    }

    @Test
    fun sendIsDisabledWhenDraftIsBlank() {
        showChatInput()
        composeRule.onNodeWithContentDescription("Send message").assertIsNotEnabled()
    }

    @Test
    fun sendIsDisabledWhenOffline() {
        showChatInput(value = "hello", isOffline = true)
        composeRule.onNodeWithContentDescription("Send message").assertIsNotEnabled()
    }

    @Test
    fun sendIsDisabledWhenQuotaIsExhausted() {
        showChatInput(value = "hello", isQuotaExhausted = true)
        composeRule.onNodeWithContentDescription("Send message").assertIsNotEnabled()
    }

    @Test
    fun sendIsEnabledWithTextAndInvokesCallback() {
        var sendCount = 0
        showChatInput(value = "hello", onSend = { sendCount += 1 })

        composeRule.onNodeWithContentDescription("Send message")
            .assertIsEnabled()
            .performClick()

        composeRule.runOnIdle { assertEquals(1, sendCount) }
    }

    @Test
    fun streamingReplacesSendWithStop() {
        var stopCount = 0
        showChatInput(value = "hello", isStreaming = true, onStop = { stopCount += 1 })

        composeRule.onNodeWithContentDescription("Send message").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Stop generating")
            .assertIsEnabled()
            .performClick()

        composeRule.runOnIdle { assertEquals(1, stopCount) }
    }

    @Test
    fun compactIconButtonsMeetMinimumTouchTarget() {
        showChatInput(value = "hello")
        val minimumPx = with(composeRule.density) { 48.dp.toPx() }

        listOf(
            "Attach file",
            "Open command palette",
            "Open model picker",
            "Send message",
        ).forEach { description ->
            val bounds = composeRule.onNodeWithContentDescription(description)
                .fetchSemanticsNode()
                .boundsInRoot

            assertTrue("$description width was ${bounds.width}", bounds.width >= minimumPx)
            assertTrue("$description height was ${bounds.height}", bounds.height >= minimumPx)
        }
    }
}
