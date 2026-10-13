package io.github.halilozel1903.frankfurter

import io.github.halilozel1903.frankfurter.cache.CachePolicy
import io.github.halilozel1903.frankfurter.cache.FrankfurterCache
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** Reads `src/test/resources/fixtures/<name>`. */
internal fun fixture(name: String): String =
    requireNotNull(Fixtures::class.java.getResource("/fixtures/$name")) { "No fixture $name" }.readText()

internal object Fixtures {
    /** Request (path and query after the API root) to fixture file. */
    val routes: Map<String, String> = mapOf(
        "latest" to "latest.json",
        "latest?base=EUR" to "latest.json",
        "latest?base=USD&symbols=TRY" to "latest-usd-try.json",
        "latest?amount=100&base=EUR&symbols=GBP,USD" to "latest-amount.json",
        "2024-01-02?base=EUR" to "historical-2024-01-02.json",
        "2026-10-03?base=EUR&symbols=USD" to "historical-2026-10-03.json",
        "2026-09-09..2026-10-09?base=EUR&symbols=GBP,USD" to "timeseries-eur-gbp-usd.json",
        "2026-09-09..?base=EUR&symbols=GBP,USD" to "timeseries-eur-gbp-usd.json",
        "currencies" to "currencies.json",
    )
}

/** A clock the tests move by hand. Starts on Saturday 2026-10-10 at noon UTC. */
internal class TestClock(var instant: Instant = Instant.parse("2026-10-10T12:00:00Z")) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId?): Clock = this
    override fun instant(): Instant = instant

    fun advance(duration: Duration) {
        instant = instant.plusMillis(duration.inWholeMilliseconds)
    }
}

/**
 * A client on a Ktor [MockEngine] that serves the JSON fixtures by [Fixtures.routes], answers 404 with Frankfurter's
 * error body for anything else, and fails every request while [offline] is set.
 */
internal class MockFrankfurter(
    cache: FrankfurterCache? = FrankfurterCache.memory(),
    cachePolicy: CachePolicy = CachePolicy.CacheFirst,
    baseUrl: String = FrankfurterClient.DEFAULT_BASE_URL,
    latestTtl: Duration = 15.minutes,
) : AutoCloseable {
    val clock = TestClock()
    val requests: MutableList<String> = CopyOnWriteArrayList()
    var offline = false
    var status: HttpStatusCode? = null

    private val root = if (baseUrl.endsWith('/')) baseUrl else "$baseUrl/"

    val engine = MockEngine { request ->
        val url = request.url.toString()
        requests += url
        if (offline) throw java.io.IOException("offline")
        status?.let { return@MockEngine respondError(it, """{"message":"bad request"}""") }
        val relative = url.removePrefix(root)
        val name = Fixtures.routes[relative]
        if (name == null) {
            respond(fixture("error-not-found.json"), HttpStatusCode.NotFound, headersOf(HttpHeaders.ContentType, "application/json"))
        } else {
            respond(fixture(name), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        }
    }

    val client = FrankfurterClient {
        engine = this@MockFrankfurter.engine
        this.cache = cache
        this.cachePolicy = cachePolicy
        this.baseUrl = baseUrl
        this.latestTtl = latestTtl
        clock = this@MockFrankfurter.clock
        retries = 0
    }

    override fun close() {
        client.close()
        engine.close()
    }
}
