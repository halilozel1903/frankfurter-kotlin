package io.github.halilozel1903.frankfurter

import io.github.halilozel1903.frankfurter.cache.CachePolicy
import io.github.halilozel1903.frankfurter.cache.FrankfurterCache
import io.github.halilozel1903.frankfurter.model.Conversion
import io.github.halilozel1903.frankfurter.model.ExchangeRates
import io.github.halilozel1903.frankfurter.model.TimeSeries
import io.github.halilozel1903.frankfurter.money.Money
import io.github.halilozel1903.frankfurter.money.Rounding
import io.github.halilozel1903.frankfurter.transport.FrankfurterTransport
import io.github.halilozel1903.frankfurter.transport.KtorTransport
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration

/**
 * A coroutine client for the free [Frankfurter](https://frankfurter.dev) currency API: foreign exchange reference
 * rates published by the European Central Bank and other central banks, no API key needed.
 *
 * ```kotlin
 * val frankfurter = FrankfurterClient()
 * val today = frankfurter.latest(base = "EUR", symbols = listOf("USD", "TRY"))
 * val lira = today.convert(BigDecimal("100"), from = "EUR", to = "TRY")        // e.g. Money(4871.20, TRY)
 * val month = frankfurter.lastDays(30, base = "EUR", symbols = listOf("USD"))
 * val change = month.change("USD")?.percent                                      // e.g. -0.2054 (%)
 * ```
 *
 * Every function is main-safe and throws a [FrankfurterException] on failure. Currency codes are case-insensitive.
 * Responses are cached by url (see [FrankfurterConfig.cache]) and identical requests running at the same time share
 * one network call. Close the client when you no longer need it.
 */
public class FrankfurterClient(configure: FrankfurterConfig.() -> Unit = {}) : AutoCloseable {

    private val config = FrankfurterConfig().apply(configure)

    /** The API root, always ending with a slash. */
    public val baseUrl: String = config.baseUrl.let { if (it.endsWith('/')) it else "$it/" }

    private val transport: FrankfurterTransport = config.transport ?: KtorTransport(
        httpClient = config.httpClient,
        engine = config.engine,
        userAgent = config.userAgent,
        requestTimeoutMillis = config.requestTimeoutMillis,
        retries = config.retries,
    )
    private val cache: FrankfurterCache? = config.cache.takeIf { config.cachePolicy != CachePolicy.NetworkOnly }
    private val inFlightLock = Mutex()
    private val inFlight = HashMap<String, CompletableDeferred<String>>()

    /** Today in UTC, the time zone of Frankfurter's dates. */
    public fun today(): LocalDate = LocalDate.now(config.clock)

    // region Rates

    /**
     * `GET /latest`: the newest published rates of [base] (EUR by default) for [symbols] (every currency when empty),
     * for [amount] units of [base].
     */
    public suspend fun latest(
        base: String = Currencies.EUR,
        symbols: Collection<String> = emptyList(),
        amount: BigDecimal = BigDecimal.ONE,
    ): ExchangeRates {
        val (normalizedBase, quotes) = normalize(base, symbols)
        val url = FrankfurterRequest.url(baseUrl, FrankfurterRequest.LATEST, normalizedBase, quotes, amount)
        return load(url, config.latestTtl, FrankfurterJson::parseRates)
    }

    /**
     * `GET /{date}`: the rates of [date]. For a weekend or holiday Frankfurter returns the last working day before
     * it; check [ExchangeRates.date].
     */
    public suspend fun historical(
        date: LocalDate,
        base: String = Currencies.EUR,
        symbols: Collection<String> = emptyList(),
        amount: BigDecimal = BigDecimal.ONE,
    ): ExchangeRates {
        val (normalizedBase, quotes) = normalize(base, symbols)
        val url = FrankfurterRequest.url(baseUrl, FrankfurterRequest.datePath(date), normalizedBase, quotes, amount)
        return load(url, ttlFor(date), FrankfurterJson::parseRates)
    }

    /**
     * `GET /{start}..{end}`: the rates of every working day from [start] to [end], or up to today when [end] is
     * `null`. Pass [symbols] to keep the response small.
     */
    public suspend fun timeSeries(
        start: LocalDate,
        end: LocalDate? = null,
        base: String = Currencies.EUR,
        symbols: Collection<String> = emptyList(),
        amount: BigDecimal = BigDecimal.ONE,
    ): TimeSeries {
        require(end == null || !end.isBefore(start)) { "The range ends ($end) before it starts ($start)" }
        val (normalizedBase, quotes) = normalize(base, symbols)
        val url = FrankfurterRequest.url(baseUrl, FrankfurterRequest.rangePath(start, end), normalizedBase, quotes, amount)
        return load(url, ttlFor(end), FrankfurterJson::parseTimeSeries)
    }

    /** `GET /{start}..{end}` for [range]. */
    public suspend fun timeSeries(
        range: ClosedRange<LocalDate>,
        base: String = Currencies.EUR,
        symbols: Collection<String> = emptyList(),
        amount: BigDecimal = BigDecimal.ONE,
    ): TimeSeries = timeSeries(range.start, range.endInclusive, base, symbols, amount)

    /** The rates of the last [days] calendar days up to today: `GET /{today - days}..`. */
    public suspend fun lastDays(
        days: Int,
        base: String = Currencies.EUR,
        symbols: Collection<String> = emptyList(),
    ): TimeSeries {
        require(days > 0) { "days must be positive, was $days" }
        return timeSeries(today().minusDays(days.toLong()), null, base, symbols)
    }

    /** `GET /currencies`: every currency code Frankfurter has rates for, with its English name, sorted by code. */
    public suspend fun currencies(): Map<String, String> {
        val url = baseUrl + FrankfurterRequest.CURRENCIES
        return load(url, config.historicalTtl, FrankfurterJson::parseCurrencies)
    }

    // endregion

    // region Conversion

    /** One unit of [from] in [to], on [date] or the latest rates when [date] is `null`. */
    public suspend fun rate(from: String, to: String, date: LocalDate? = null): BigDecimal =
        pairRates(from, to, date).crossRate(from, to)

    /**
     * Converts [amount] of [from] into [to] at the latest rate, or the rate of [date]. The result is rounded to
     * [to]'s minor units with [rounding]. Converting a currency into itself is free: no request is made unless a
     * [date] is given.
     */
    public suspend fun convert(
        amount: BigDecimal,
        from: String,
        to: String,
        date: LocalDate? = null,
        rounding: Rounding = Rounding.HalfEven,
    ): Conversion {
        val source = Money.of(amount, from)
        val rates = pairRates(source.currency, to, date)
        val result = rates.convert(amount, source.currency, to, rounding = rounding)
        return Conversion(source, result, rates.crossRate(source.currency, to), rates.date)
    }

    /** Converts [money] into [to]; see [convert]. */
    public suspend fun convert(money: Money, to: String, date: LocalDate? = null): Conversion =
        convert(money.amount, money.currency, to, date)

    private suspend fun pairRates(from: String, to: String, date: LocalDate?): ExchangeRates {
        val source = Currencies.normalize(from)
        val target = Currencies.normalize(to)
        val symbols = if (source == target) emptyList() else listOf(target)
        return if (date == null) latest(source, symbols) else historical(date, source, symbols)
    }

    // endregion

    /** Removes every cached response. */
    public suspend fun clearCache() {
        config.cache?.clear()
    }

    /** Releases the HTTP client this instance created. */
    override fun close() {
        (transport as? AutoCloseable)?.close()
    }

    private fun normalize(base: String, symbols: Collection<String>): Pair<String, List<String>> {
        val normalizedBase = Currencies.normalize(base)
        // The base is always 1, and Frankfurter rejects it as a symbol.
        val quotes = symbols.map(Currencies::normalize).distinct().filter { it != normalizedBase }.sorted()
        return normalizedBase to quotes
    }

    /** Responses that include today can still change; older ones are final. */
    private fun ttlFor(lastDay: LocalDate?): Duration =
        if (lastDay == null || !lastDay.isBefore(today())) config.latestTtl else config.historicalTtl

    private suspend fun <T> load(url: String, ttl: Duration, parse: (String) -> T): T {
        val cached = cache?.get(url)
        val now = config.clock.millis()
        if (cached != null && now - cached.storedAtMillis in 0 until ttl.inWholeMilliseconds) {
            runCatching { parse(cached.body) }.getOrNull()?.let { return it }
        }
        val body = try {
            loadShared(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FrankfurterException) {
            // Offline or the API is down: an older answer beats none. A rejected request stays rejected.
            val stale = e is FrankfurterException.Network || e is FrankfurterException.Http
            if (stale && cached != null && config.cachePolicy == CachePolicy.CacheFirst) {
                runCatching { parse(cached.body) }.getOrNull()?.let { return it }
            }
            throw e
        }
        val value = try {
            parse(body)
        } catch (e: Exception) {
            throw FrankfurterException.Decoding(url, e)
        }
        cache?.put(url, FrankfurterCache.Entry(body, config.clock.millis()))
        return value
    }

    /** Joins a request for the same url that is already running, or starts one. */
    private suspend fun loadShared(url: String): String {
        var owner = false
        val deferred = inFlightLock.withLock {
            inFlight[url] ?: CompletableDeferred<String>().also {
                inFlight[url] = it
                owner = true
            }
        }
        if (!owner) {
            return try {
                deferred.await()
            } catch (e: CancellationException) {
                // The coroutine that made the request was cancelled, not this one: try again.
                currentCoroutineContext().ensureActive()
                loadShared(url)
            }
        }
        val result = try {
            Result.success(request(url))
        } catch (e: Throwable) {
            Result.failure(e)
        }
        withContext(NonCancellable) { inFlightLock.withLock { inFlight.remove(url) } }
        result.fold(
            onSuccess = { deferred.complete(it) },
            onFailure = { deferred.completeExceptionally(it) },
        )
        return result.getOrThrow()
    }

    private suspend fun request(url: String): String = try {
        transport.get(url)
    } catch (e: CancellationException) {
        throw e
    } catch (e: FrankfurterException) {
        throw e
    } catch (e: Exception) {
        throw FrankfurterException.Network(url, e)
    }

    public companion object {
        /** `https://api.frankfurter.dev/v1/`, the current home of the v1 API. */
        public const val DEFAULT_BASE_URL: String = "https://api.frankfurter.dev/v1/"

        /** `https://api.frankfurter.app/`, the original domain; it serves the same v1 API. */
        public const val LEGACY_BASE_URL: String = "https://api.frankfurter.app/"
    }
}
