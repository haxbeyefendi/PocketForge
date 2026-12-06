package com.pocketforge.provider.chat

import com.pocketforge.core.model.chat.MessageRole
import com.pocketforge.core.model.chat.ReasoningEffort
import com.pocketforge.core.model.provider.AuthHeaderStyle
import com.pocketforge.core.model.provider.ProviderErrorKind
import com.pocketforge.core.model.provider.ProviderProtocol
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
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

class OpenAiCompatibleProviderTest {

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
    fun streamsDeltasUsageAndCompletion() = runTest {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody(
                    """
                    data: {"choices":[{"delta":{"content":"Hel"}}]}
                    data: {"choices":[{"delta":{"content":"lo"}}]}
                    data: {"usage":{"prompt_tokens":3,"completion_tokens":2}}
                    data: [DONE]
                    """.trimIndent(),
                ),
        )

        val events = provider().stream(
            ChatRequest(
                modelId = "test-model",
                messages = listOf(ChatRequestMessage(MessageRole.USER, "Hi")),
                systemPrompt = "Be brief.",
                effort = ReasoningEffort.HIGH,
            ),
        ).toList()

        assertEquals(ChatEvent.Started, events.first())
        assertEquals(listOf("Hel", "lo"), events.filterIsInstance<ChatEvent.TextDelta>().map { it.text })
        assertEquals(ChatEvent.Usage(3L, 2L), events.filterIsInstance<ChatEvent.Usage>().single())
        assertEquals(ChatEvent.Completed, events.last())

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/v1/chat/completions", recorded.path)
        assertEquals("text/event-stream", recorded.getHeader("Accept"))
        assertEquals("Bearer sk-test-key", recorded.getHeader("Authorization"))

        val body = Json.parseToJsonElement(recorded.body.readUtf8()).jsonObject
        assertEquals("test-model", body["model"]!!.jsonPrimitive.content)
        assertTrue(body["stream"]!!.jsonPrimitive.content.toBoolean())
        assertEquals(
            "high",
            body["reasoning"]!!.jsonObject["effort"]!!.jsonPrimitive.content,
        )
        val messages = body["messages"]!!.jsonArray
        assertEquals(2, messages.size)
        assertEquals("system", messages[0].jsonObject["role"]!!.jsonPrimitive.content)
        assertEquals("Be brief.", messages[0].jsonObject["content"]!!.jsonPrimitive.content)
        assertEquals("user", messages[1].jsonObject["role"]!!.jsonPrimitive.content)
        assertEquals("Hi", messages[1].jsonObject["content"]!!.jsonPrimitive.content)
        assertNull(body["max_tokens"])
    }

    @Test
    fun httpErrorBecomesNormalizedFailure() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"error":{"type":"invalid_api_key"}}"""),
        )

        val events = provider().stream(
            ChatRequest(
                modelId = "test-model",
                messages = listOf(ChatRequestMessage(MessageRole.USER, "Hi")),
            ),
        ).toList()

        assertFalse(events.any { it is ChatEvent.Started })
        val failure = events.single() as ChatEvent.Failed
        assertEquals(ProviderErrorKind.INVALID_API_KEY, failure.error.kind)
        assertEquals(401, failure.error.httpStatus)
        assertEquals(false, failure.error.retryable)
    }

    private fun provider(): OpenAiCompatibleProvider = OpenAiCompatibleProvider(
        config = ChatProviderConfig(
            id = "openai-test",
            protocol = ProviderProtocol.OPENAI_COMPATIBLE,
            baseUrl = server.url("/v1").toString(),
            apiKey = "sk-test-key",
            authHeaderStyle = AuthHeaderStyle.BEARER,
            authHeaderName = null,
            customHeaders = emptyMap(),
            timeoutMillis = 5_000,
        ),
        client = OkHttpClient(),
    )
}
