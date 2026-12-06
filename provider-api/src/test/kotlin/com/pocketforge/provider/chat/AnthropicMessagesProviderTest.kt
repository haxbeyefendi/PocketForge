package com.pocketforge.provider.chat

import com.pocketforge.core.model.chat.MessageRole
import com.pocketforge.core.model.chat.ReasoningEffort
import com.pocketforge.core.model.provider.AuthHeaderStyle
import com.pocketforge.core.model.provider.ProviderErrorKind
import com.pocketforge.core.model.provider.ProviderProtocol
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AnthropicMessagesProviderTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun streamsMessageEventsAndMergesSameRoleTurns() = runTest {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody(
                    """
                    event: message_start
                    data: {"type":"message_start","message":{"usage":{"input_tokens":10,"output_tokens":1}}}

                    event: content_block_delta
                    data: {"type":"content_block_delta","delta":{"type":"text_delta","text":"Hi"}}

                    event: message_delta
                    data: {"type":"message_delta","usage":{"output_tokens":5}}

                    event: message_stop
                    data: {"type":"message_stop"}
                    """.trimIndent(),
                ),
        )

        val events = provider().stream(
            ChatRequest(
                modelId = "claude-test",
                messages = listOf(
                    ChatRequestMessage(MessageRole.USER, "one"),
                    ChatRequestMessage(MessageRole.USER, "two"),
                ),
                systemPrompt = "sys",
                effort = ReasoningEffort.XHIGH,
            ),
        ).toList()

        assertEquals(ChatEvent.Started, events.first())
        assertEquals(listOf("Hi"), events.filterIsInstance<ChatEvent.TextDelta>().map { it.text })
        assertEquals(
            listOf(ChatEvent.Usage(10L, 1L), ChatEvent.Usage(null, 5L)),
            events.filterIsInstance<ChatEvent.Usage>(),
        )
        assertEquals(ChatEvent.Completed, events.last())

        val recorded = server.takeRequest()
        assertEquals("/v1/messages", recorded.path)
        assertEquals("sk-ant-test", recorded.getHeader("x-api-key"))
        assertEquals("2023-06-01", recorded.getHeader("anthropic-version"))
        assertNull(recorded.getHeader("Authorization"))

        val body = Json.parseToJsonElement(recorded.body.readUtf8()).jsonObject
        assertEquals("claude-test", body["model"]!!.jsonPrimitive.content)
        assertEquals(4096, body["max_tokens"]!!.jsonPrimitive.int)
        assertTrue(body["stream"]!!.jsonPrimitive.content.toBoolean())
        assertEquals("sys", body["system"]!!.jsonPrimitive.content)
        assertEquals(
            "xhigh",
            body["output_config"]!!.jsonObject["effort"]!!.jsonPrimitive.content,
        )
        val messages = body["messages"]!!.jsonArray
        assertEquals(1, messages.size)
        assertEquals("user", messages[0].jsonObject["role"]!!.jsonPrimitive.content)
        assertEquals("one\n\ntwo", messages[0].jsonObject["content"]!!.jsonPrimitive.content)
    }

    @Test
    fun httpErrorBecomesNormalizedFailure() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"type":"error","error":{"type":"authentication_error"}}"""),
        )

        val events = provider().stream(
            ChatRequest(
                modelId = "claude-test",
                messages = listOf(ChatRequestMessage(MessageRole.USER, "Hi")),
            ),
        ).toList()

        assertFalse(events.any { it is ChatEvent.Started })
        val failure = events.single() as ChatEvent.Failed
        assertEquals(ProviderErrorKind.INVALID_API_KEY, failure.error.kind)
        assertEquals(401, failure.error.httpStatus)
        assertFalse(failure.error.retryable)
    }

    private fun provider(): AnthropicMessagesProvider = AnthropicMessagesProvider(
        config = ChatProviderConfig(
            id = "anthropic-test",
            protocol = ProviderProtocol.ANTHROPIC_MESSAGES,
            baseUrl = server.url("/v1").toString(),
            apiKey = "sk-ant-test",
            authHeaderStyle = AuthHeaderStyle.X_API_KEY,
            authHeaderName = null,
            customHeaders = emptyMap(),
            timeoutMillis = 5_000,
        ),
        client = OkHttpClient(),
    )
}
