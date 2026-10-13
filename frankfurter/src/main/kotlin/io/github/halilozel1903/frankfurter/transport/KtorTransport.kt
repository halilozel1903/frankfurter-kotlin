package io.github.halilozel1903.frankfurter.transport

import io.github.halilozel1903.frankfurter.FrankfurterException
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.accept
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.coroutines.cancellation.CancellationException

/** The default transport: GET requests with Ktor. Closes the client only when it created it. */
internal class KtorTransport(
    httpClient: HttpClient?,
    engine: HttpClientEngine?,
    private val userAgent: String,
    requestTimeoutMillis: Long,
    retries: Int,
) : FrankfurterTransport, AutoCloseable {

    private val ownsClient = httpClient == null
    private val client: HttpClient = httpClient ?: run {
        val setup: HttpClientConfig<*>.() -> Unit = {
            expectSuccess = false
            // Frankfurter redirects some urls (for example dates without rates); follow them.
            followRedirects = true
            install(HttpTimeout) {
                this.requestTimeoutMillis = requestTimeoutMillis
            }
            if (retries > 0) {
                install(HttpRequestRetry) {
                    retryOnServerErrors(maxRetries = retries)
                    retryOnException(maxRetries = retries, retryOnTimeout = true)
                    exponentialDelay()
                }
            }
        }
        if (engine != null) HttpClient(engine, setup) else HttpClient(CIO, setup)
    }

    override suspend fun get(url: String): String {
        try {
            val response = client.get(url) {
                header(HttpHeaders.UserAgent, userAgent)
                accept(ContentType.Application.Json)
            }
            val status = response.status
            if (!status.isSuccess()) {
                val message = apiMessage(runCatching { response.bodyAsText() }.getOrNull())
                throw when (status) {
                    HttpStatusCode.NotFound -> FrankfurterException.NotFound(url, message)
                    HttpStatusCode.BadRequest, HttpStatusCode.UnprocessableEntity ->
                        FrankfurterException.InvalidRequest(url, status.value, message)
                    else -> FrankfurterException.Http(url, status.value)
                }
            }
            return response.bodyAsText()
        } catch (e: FrankfurterException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw FrankfurterException.Network(url, e)
        }
    }

    override fun close() {
        if (ownsClient) client.close()
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** The `message` of an error body like `{"message":"not found"}`. */
        fun apiMessage(body: String?): String? {
            if (body.isNullOrBlank()) return null
            return runCatching {
                ((json.parseToJsonElement(body) as? JsonObject)?.get("message") as? JsonPrimitive)?.content
            }.getOrNull()
        }
    }
}
