package com.pocketforge.provider.models

import com.pocketforge.core.model.provider.AuthHeaderStyle
import com.pocketforge.core.model.provider.BaseUrlNormalizer
import com.pocketforge.core.model.provider.BaseUrlResult
import com.pocketforge.core.model.provider.ProviderEndpoints
import com.pocketforge.core.model.provider.ProviderError
import com.pocketforge.core.model.provider.ProviderProtocol
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class HttpModelLister(
    private val client: OkHttpClient = defaultClient(),
) : ModelLister {

    override suspend fun listModels(request: ModelListRequest): ModelListOutcome {
        val normalizedBaseUrl = when (val result = BaseUrlNormalizer.normalize(request.baseUrl)) {
            is BaseUrlResult.Valid -> result.url
            is BaseUrlResult.Invalid -> return ModelListOutcome.Failure(ModelListErrors.invalidUrl(result.error))
        }

        val endpoint = ProviderEndpoints.modelsEndpoint(request.protocol, normalizedBaseUrl)
        val url = endpoint.toHttpUrlOrNull()
            ?: return ModelListOutcome.Failure(ModelListErrors.unexpectedResponse("Unparseable endpoint"))

        val httpRequest = try {
            buildRequest(request, url)
        } catch (error: IllegalArgumentException) {
            return ModelListOutcome.Failure(ModelListErrors.unexpectedResponse(error.message))
        }

        val timeoutMillis = request.timeoutMillis.coerceIn(1_000L, 600_000L)
        val call = client.newBuilder()
            .callTimeout(timeoutMillis, TimeUnit.MILLISECONDS)
            .build()
            .newCall(httpRequest)

        return try {
            call.awaitResponse().use { response ->
                if (response.isSuccessful) {
                    val body = readBoundedBody(response)
                        ?: return ModelListOutcome.Failure(
                            ModelListErrors.unexpectedResponse("Response body exceeds limit"),
                        )
                    val models = ModelListParser.parse(body)
                        ?: return ModelListOutcome.Failure(
                            ModelListErrors.unexpectedResponse("Unrecognized model list JSON"),
                        )
                    ModelListOutcome.Success(models)
                } else {
                    val retryAfterSeconds = response.header("Retry-After")?.trim()?.toLongOrNull()
                    ModelListOutcome.Failure(
                        ModelListErrors.fromHttp(response.code, retryAfterSeconds),
                    )
                }
            }
        } catch (error: SocketTimeoutException) {
            failure(ModelListErrors.timeout(error.message))
        } catch (error: InterruptedIOException) {
            failure(ModelListErrors.timeout(error.message))
        } catch (error: UnknownHostException) {
            failure(ModelListErrors.network(error.message))
        } catch (error: NoRouteToHostException) {
            failure(ModelListErrors.network(error.message))
        } catch (error: ConnectException) {
            failure(ModelListErrors.network(error.message))
        } catch (error: SSLException) {
            failure(ModelListErrors.network(error.message))
        } catch (error: IOException) {
            failure(ModelListErrors.network(error.message))
        }
    }

    private fun failure(error: ProviderError) = ModelListOutcome.Failure(error)

    private fun buildRequest(request: ModelListRequest, url: HttpUrl): Request {
        val builder = Request.Builder().url(url).get()

        request.customHeaders.forEach { (name, value) ->
            builder.header(name, value)
        }

        if (request.protocol == ProviderProtocol.ANTHROPIC_MESSAGES &&
            request.customHeaders.keys.none { it.equals("anthropic-version", ignoreCase = true) }
        ) {
            builder.header("anthropic-version", "2023-06-01")
        }

        val apiKey = request.apiKey?.trim().orEmpty()
        if (apiKey.isNotEmpty()) {
            when (request.authHeaderStyle) {
                AuthHeaderStyle.BEARER -> builder.header("Authorization", "Bearer $apiKey")
                AuthHeaderStyle.X_API_KEY -> builder.header("x-api-key", apiKey)
                AuthHeaderStyle.CUSTOM -> {
                    val headerName = request.authHeaderName?.trim().orEmpty()
                    if (headerName.isNotEmpty()) builder.header(headerName, apiKey)
                }
            }
        }

        return builder.build()
    }

    /**
     * Reads at most [MAX_BODY_BYTES]; larger bodies are rejected instead of
     * being buffered. Requesting one byte past the limit tells us whether
     * more data exists.
     */
    private fun readBoundedBody(response: Response): String? {
        val source = response.body?.source() ?: return ""
        if (source.request(MAX_BODY_BYTES + 1)) return null
        return source.buffer.readUtf8()
    }

    private suspend fun Call.awaitResponse(): Response =
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { cancel() }
            enqueue(
                object : Callback {
                    override fun onFailure(call: Call, error: IOException) {
                        if (continuation.isActive) continuation.resumeWithException(error)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        if (continuation.isActive) {
                            continuation.resume(response)
                        } else {
                            response.close()
                        }
                    }
                },
            )
        }

    companion object {
        private const val MAX_BODY_BYTES = 1L shl 20

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }
}
