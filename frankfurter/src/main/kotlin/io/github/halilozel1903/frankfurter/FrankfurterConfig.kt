package io.github.halilozel1903.frankfurter

import io.github.halilozel1903.frankfurter.cache.CachePolicy
import io.github.halilozel1903.frankfurter.cache.FrankfurterCache
import io.github.halilozel1903.frankfurter.transport.FrankfurterTransport
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import java.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

/** Settings for [FrankfurterClient], set in its builder block. */
public class FrankfurterConfig internal constructor() {
    /**
     * The API root: [FrankfurterClient.DEFAULT_BASE_URL] (`https://api.frankfurter.dev/v1/`),
     * [FrankfurterClient.LEGACY_BASE_URL] (`https://api.frankfurter.app/`) or a self-hosted Frankfurter.
     */
    public var baseUrl: String = FrankfurterClient.DEFAULT_BASE_URL

    /**
     * The Ktor engine. `null` uses CIO. Pass `OkHttp.create()` (add `io.ktor:ktor-client-okhttp`) to share your
     * app's OkHttp stack, or a `MockEngine` in tests. The client does not close an engine you pass.
     */
    public var engine: HttpClientEngine? = null

    /** A ready Ktor client to use as is, instead of [engine]. [requestTimeoutMillis] and [retries] then do not apply. */
    public var httpClient: HttpClient? = null

    /** Replaces HTTP entirely, for example to serve recorded responses in tests. */
    public var transport: FrankfurterTransport? = null

    /** Where responses are cached. An in-memory LRU cache by default; `null` turns caching off. */
    public var cache: FrankfurterCache? = FrankfurterCache.memory()

    /** How the cache is used. */
    public var cachePolicy: CachePolicy = CachePolicy.CacheFirst

    /**
     * How long a cached `latest` response (and a time series that reaches today) stays fresh. Frankfurter publishes
     * new rates once per working day, around 16:00 CET.
     */
    public var latestTtl: Duration = 15.minutes

    /** How long a cached response for past dates stays fresh. Published rates do not change. */
    public var historicalTtl: Duration = 30.days

    /** Today's date comes from this clock (in UTC, like Frankfurter's dates), and cache ages too. */
    public var clock: Clock = Clock.systemUTC()

    /** Sent with every request. */
    public var userAgent: String = "frankfurter-kotlin/1.1.0 (+https://github.com/halilozel1903/frankfurter-kotlin)"

    /** Timeout of one request, in milliseconds. */
    public var requestTimeoutMillis: Long = 20_000

    /** Retries on network errors and 5xx responses, with exponential backoff. */
    public var retries: Int = 2
}
