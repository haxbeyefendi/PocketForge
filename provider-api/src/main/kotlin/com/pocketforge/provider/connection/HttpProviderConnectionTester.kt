package com.pocketforge.provider.connection

import com.pocketforge.core.model.provider.AuthHeaderStyle
import com.pocketforge.core.model.provider.BaseUrlNormalizer
import com.pocketforge.core.model.provider.BaseUrlResult
import com.pocketforge.core.model.provider.ProviderEndpoints
import com.pocketforge.core.model.provider.ProviderProtocol
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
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

class HttpProviderConnectionTester(
    private val client: OkHttpClient = defaultClient(),
) : ProviderConnectionTester {

    override suspend fun test(request: ConnectionTestRequest): ConnectionTestOutcome {
        val normalizedBaseUrl = when (val result = BaseUrlNormalizer.normalize(request.baseUrl)) {
            is BaseUrlResult.Valid -> result.url
            is BaseUrlResult.Invalid -> return ConnectionTestOutcome.InvalidUrl
        }

        val endpoint = ProviderEndpoints.testEndpoint(request.protocol, normalizedBaseUrl)
        val url = endpoint.toHttpUrlOrNull() ?: return ConnectionTestOutcome.InvalidUrl

        val httpRequest = try {
            buildRequest(request, url)
        } catch (error: IllegalArgumentException) {
            return ConnectionTestOutcome.Unexpected(error.message)
        }

        val timeoutMillis = request.timeoutMillis.coerceIn(1_000L, 600_000L)
        val call = client.newBuilder()
            .callTimeout(timeoutMillis, TimeUnit.MILLISECONDS)
            .build()
            .newCall(httpRequest)

        val startedAt = System.nanoTime()
        return try {
            call.awaitResponse().use { response ->
                val latencyMillis = (System.nanoTime() - startedAt) / 1_000_000
                if (response.isSuccessful) {
                    ConnectionTestOutcome.Success(latencyMillis)
                } else {
                    ConnectionTestOutcome.HttpError(
                        statusCode = response.code,
                        detail = responseDetail(response),
                    )
                }
            }
        } catch (error: SocketTimeoutException) {
            ConnectionTestOutcome.Timeout(error.message)
        } catch (error: InterruptedIOException) {
            ConnectionTestOutcome.Timeout(error.message)
        } catch (error: SSLException) {
            ConnectionTestOutcome.Unexpected(error.message)
        } catch (error: UnknownHostException) {
            ConnectionTestOutcome.NetworkUnavailable(error.message)
        } catch (error: NoRouteToHostException) {
            ConnectionTestOutcome.NetworkUnavailable(error.message)
        } catch (error: ConnectException) {
            ConnectionTestOutcome.NetworkUnavailable(error.message)
        } catch (error: IOException) {
            ConnectionTestOutcome.NetworkUnavailable(error.message)
        } catch (error: IllegalStateException) {
            ConnectionTestOutcome.Unexpected(error.message)
        }
    }

    private fun buildRequest(request: ConnectionTestRequest, url: okhttp3.HttpUrl): Request {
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

    private fun responseDetail(response: Response): String? {
        val body = runCatching { response.body?.string() }.getOrNull()
            ?.trim()
            ?.take(512)
            ?.takeIf { it.isNotEmpty() }
        if (body != null) return body
        return response.message.takeIf { it.isNotBlank() }?.let { "HTTP ${response.code} $it" }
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
        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }
}
