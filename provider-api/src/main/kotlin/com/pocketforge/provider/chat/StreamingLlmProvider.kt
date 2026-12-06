package com.pocketforge.provider.chat

import com.pocketforge.core.model.ModelInfo
import com.pocketforge.core.model.ModelSource
import com.pocketforge.core.model.ModelStatus
import com.pocketforge.core.model.provider.AuthHeaderStyle
import com.pocketforge.core.model.provider.BaseUrlNormalizer
import com.pocketforge.core.model.provider.BaseUrlResult
import com.pocketforge.core.model.provider.ProviderEndpoints
import com.pocketforge.core.model.provider.ProviderError
import com.pocketforge.core.model.provider.ProviderProtocol
import com.pocketforge.provider.models.HttpModelLister
import com.pocketforge.provider.models.ModelListOutcome
import com.pocketforge.provider.models.ModelListRequest
import com.pocketforge.provider.models.ModelLister
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/**
 * Shared SSE transport for chat adapters. Subclasses only translate a request
 * into a JSON body and a server event into [ChatEvent]s; framing, auth, error
 * mapping and cancellation live here.
 */
abstract class StreamingLlmProvider(
    protected val config: ChatProviderConfig,
    private val client: OkHttpClient,
    private val modelLister: ModelLister = HttpModelLister(client),
) : LlmProvider {

    protected val json: Json = Json { ignoreUnknownKeys = true }

    private val streamingClient: OkHttpClient by lazy {
        client.newBuilder()
            // A generation can legitimately outlive any wall-clock budget; the
            // read timeout acts as the idle guard between streamed chunks.
            .callTimeout(0, TimeUnit.MILLISECONDS)
            .readTimeout(config.timeoutMillis.coerceIn(1_000L, 600_000L), TimeUnit.MILLISECONDS)
            .build()
    }

    final override val id: String
        get() = config.id

    /** Serializes [request] into the provider wire body. */
    protected abstract fun buildBody(request: ChatRequest): String

    /** Translates one server-sent event into zero or more normalized events. */
    protected abstract fun parseEvent(eventName: String?, data: String): List<ChatEvent>

    override suspend fun listModels(): List<ModelInfo> {
        val outcome = modelLister.listModels(
            ModelListRequest(
                protocol = config.protocol,
                baseUrl = config.baseUrl,
                authHeaderStyle = config.authHeaderStyle,
                authHeaderName = config.authHeaderName,
                apiKey = config.apiKey,
                customHeaders = config.customHeaders,
                timeoutMillis = config.timeoutMillis,
            ),
        )
        return when (outcome) {
            is ModelListOutcome.Success -> outcome.models.map { discovered ->
                ModelInfo(
                    id = discovered.id,
                    displayName = discovered.displayName,
                    source = ModelSource.DISCOVERED,
                    status = ModelStatus.AVAILABLE,
                    contextWindowTokens = discovered.contextWindowTokens,
                    providerMetadata = discovered.metadata,
                    lastError = null,
                    lastCheckedAt = null,
                )
            }
            is ModelListOutcome.Failure -> throw ProviderRequestException(outcome.error)
        }
    }

    /**
     * Rough prompt-size estimate (≈4 characters per token). The exact count is
     * the provider's business; this only feeds context budgeting.
     */
    override suspend fun countTokensEstimate(request: ChatRequest): Long {
        var characters = request.systemPrompt?.length ?: 0
        request.messages.forEach { characters += it.content.length }
        return ((characters + 3) / 4).toLong().coerceAtLeast(1L)
    }

    override fun stream(request: ChatRequest): Flow<ChatEvent> = channelFlow {
        val endpoint = when (val result = BaseUrlNormalizer.normalize(config.baseUrl)) {
            is BaseUrlResult.Valid -> ProviderEndpoints.chatEndpoint(config.protocol, result.url)
            is BaseUrlResult.Invalid -> {
                send(ChatEvent.Failed(ChatProviderErrors.invalidUrl()))
                return@channelFlow
            }
        }
        val url = endpoint.toHttpUrlOrNull()
        if (url == null) {
            send(ChatEvent.Failed(ChatProviderErrors.invalidUrl()))
            return@channelFlow
        }
        val httpRequest = try {
            buildRequest(url, request)
        } catch (_: IllegalArgumentException) {
            send(ChatEvent.Failed(ChatProviderErrors.invalidUrl()))
            return@channelFlow
        }

        val call = streamingClient.newCall(httpRequest)
        // Coroutine cancellation cannot interrupt a blocking socket read, so a
        // cancelled collector closes the call out from under it.
        val cancelOnCompletion = currentCoroutineContext().job.invokeOnCompletion { call.cancel() }
        try {
            call.execute().use { response -> streamResponse(response) }
        } catch (error: SocketTimeoutException) {
            failQuietly(ChatProviderErrors.timeout(error.message))
        } catch (error: InterruptedIOException) {
            failQuietly(ChatProviderErrors.timeout(error.message))
        } catch (error: UnknownHostException) {
            failQuietly(ChatProviderErrors.network(error.message))
        } catch (error: NoRouteToHostException) {
            failQuietly(ChatProviderErrors.network(error.message))
        } catch (error: ConnectException) {
            failQuietly(ChatProviderErrors.network(error.message))
        } catch (error: SSLException) {
            failQuietly(ChatProviderErrors.network(error.message))
        } catch (error: IOException) {
            failQuietly(ChatProviderErrors.network(error.message))
        } finally {
            cancelOnCompletion.dispose()
        }
    }.flowOn(Dispatchers.IO)

    private fun buildRequest(url: HttpUrl, request: ChatRequest): Request {
        val builder = Request.Builder()
            .url(url)
            .post(buildBody(request).toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "text/event-stream")

        config.customHeaders.forEach { (name, value) -> builder.header(name, value) }

        if (config.protocol == ProviderProtocol.ANTHROPIC_MESSAGES &&
            config.customHeaders.keys.none { it.equals("anthropic-version", ignoreCase = true) }
        ) {
            builder.header("anthropic-version", "2023-06-01")
        }

        val apiKey = config.apiKey?.trim().orEmpty()
        if (apiKey.isNotEmpty()) {
            when (config.authHeaderStyle) {
                AuthHeaderStyle.BEARER -> builder.header("Authorization", "Bearer $apiKey")
                AuthHeaderStyle.X_API_KEY -> builder.header("x-api-key", apiKey)
                AuthHeaderStyle.CUSTOM ->
                    config.authHeaderName?.trim()?.takeIf { it.isNotEmpty() }
                        ?.let { builder.header(it, apiKey) }
            }
        }

        return builder.build()
    }

    private suspend fun ProducerScope<ChatEvent>.streamResponse(response: Response) {
        if (!response.isSuccessful) {
            val body = ChatProviderErrors.readBoundedBody(response)
            send(ChatEvent.Failed(ChatProviderErrors.fromHttp(response.code, body)))
            return
        }
        val source = response.body?.source()
        if (source == null) {
            send(ChatEvent.Failed(ChatProviderErrors.emptyResponse()))
            return
        }

        send(ChatEvent.Started)

        var eventName: String? = null
        var terminal = false
        while (!terminal) {
            val line = source.readUtf8Line() ?: break
            if (line.isEmpty()) {
                eventName = null
                continue
            }
            if (line.startsWith(":")) continue
            if (line.startsWith("event:")) {
                eventName = line.substring(6).trim()
                continue
            }
            if (!line.startsWith("data:")) continue

            val data = line.substring(5).trim()
            if (data.isEmpty()) continue
            if (data == DONE_SENTINEL) {
                terminal = true
                break
            }
            for (event in parseEvent(eventName, data)) {
                send(event)
                if (event is ChatEvent.Completed || event is ChatEvent.Failed) {
                    terminal = true
                    break
                }
            }
            eventName = null
        }

        // A clean EOF without a terminator still ends the response.
        if (!terminal) send(ChatEvent.Completed)
    }

    private suspend fun ProducerScope<ChatEvent>.failQuietly(error: ProviderError) {
        if (isActive) send(ChatEvent.Failed(error))
    }

    private companion object {
        const val DONE_SENTINEL = "[DONE]"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
