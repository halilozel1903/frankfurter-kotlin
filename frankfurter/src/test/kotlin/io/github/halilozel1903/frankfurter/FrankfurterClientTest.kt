package io.github.halilozel1903.frankfurter

import io.github.halilozel1903.frankfurter.cache.CachePolicy
import io.github.halilozel1903.frankfurter.money.Money
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

class FrankfurterClientTest {

    @Test
    fun latestParsesEveryRateExactly() = runTest {
        MockFrankfurter().use { api ->
            val rates = api.client.latest()
            assertEquals("EUR", rates.base)
            assertEquals(LocalDate.of(2026, 10, 9), rates.date)
            assertEquals(30, rates.rates.size)
            // Exactly the JSON text, not a Double approximation.
            assertEquals(BigDecimal("1.1659"), rates.rates["USD"])
            assertEquals(BigDecimal("0.86935"), rates.rates["GBP"])
            assertEquals("https://api.frankfurter.dev/v1/latest?base=EUR", api.requests.single())
        }
    }

    @Test
    fun symbolsAreNormalizedSortedAndWithoutTheBase() = runTest {
        MockFrankfurter().use { api ->
            val rates = api.client.latest(base = "eur", symbols = listOf("usd", " GBP", "EUR", "USD"), amount = BigDecimal("100"))
            assertEquals(BigDecimal("100.0"), rates.amount)
            assertEquals(
                "https://api.frankfurter.dev/v1/latest?amount=100&base=EUR&symbols=GBP,USD",
                api.requests.single(),
            )
            // Rates of an amount are divided back to one unit.
            assertEquals(0, BigDecimal("1.1659").compareTo(rates.rate("USD")))
        }
    }

    @Test
    fun invalidCodesFailBeforeAnyRequest() = runTest {
        MockFrankfurter().use { api ->
            assertFailsWith<IllegalArgumentException> { api.client.latest(base = "EURO") }
            assertFailsWith<IllegalArgumentException> { api.client.latest(symbols = listOf("U$")) }
            assertTrue(api.requests.isEmpty())
        }
    }

    @Test
    fun historicalDateOnAWeekendAnswersWithTheWorkingDayBefore() = runTest {
        MockFrankfurter().use { api ->
            val saturday = LocalDate.of(2026, 10, 3)
            val rates = api.client.historical(saturday, symbols = listOf("USD"))
            assertEquals(LocalDate.of(2026, 10, 2), rates.date)
            assertEquals(BigDecimal("1.1649"), rates.rates["USD"])
        }
    }

    @Test
    fun historicalRatesOf2024() = runTest {
        MockFrankfurter().use { api ->
            val rates = api.client.historical(LocalDate.of(2024, 1, 2))
            assertEquals(BigDecimal("32.543"), rates.rates["TRY"])
            assertEquals("https://api.frankfurter.dev/v1/2024-01-02?base=EUR", api.requests.single())
        }
    }

    @Test
    fun timeSeriesOfARange() = runTest {
        MockFrankfurter().use { api ->
            val series = api.client.timeSeries(
                LocalDate.of(2026, 9, 9)..LocalDate.of(2026, 10, 9),
                symbols = listOf("USD", "GBP"),
            )
            assertEquals(23, series.rates.size)
            assertEquals(LocalDate.of(2026, 9, 9), series.dates.first())
            assertEquals(LocalDate.of(2026, 10, 9), series.dates.last())
            // Weekends have no rates.
            assertNull(series[LocalDate.of(2026, 9, 12)])
            assertEquals(BigDecimal("1.1659"), series.latest()?.rates?.get("USD"))
        }
    }

    @Test
    fun lastDaysAsksForAnOpenRangeFromTheClock() = runTest {
        MockFrankfurter().use { api ->
            // The clock says 2026-10-10; 31 days back is 2026-09-09.
            val series = api.client.lastDays(31, symbols = listOf("USD", "GBP"))
            assertEquals("https://api.frankfurter.dev/v1/2026-09-09..?base=EUR&symbols=GBP,USD", api.requests.single())
            val change = requireNotNull(series.change("USD"))
            assertEquals(BigDecimal("1.1683"), change.first.rate)
            assertEquals(BigDecimal("1.1659"), change.last.rate)
            assertEquals(BigDecimal("-0.2054"), change.percent)
        }
    }

    @Test
    fun rangesMustNotEndBeforeTheyStart() = runTest {
        MockFrankfurter().use { api ->
            assertFailsWith<IllegalArgumentException> {
                api.client.timeSeries(LocalDate.of(2026, 10, 9), LocalDate.of(2026, 10, 1))
            }
        }
    }

    @Test
    fun currencies() = runTest {
        MockFrankfurter().use { api ->
            val currencies = api.client.currencies()
            assertEquals(31, currencies.size)
            assertEquals("Turkish Lira", currencies["TRY"])
            assertEquals("AUD", currencies.keys.first())
        }
    }

    @Test
    fun convertUsesTheDirectPairRate() = runTest {
        MockFrankfurter().use { api ->
            val conversion = api.client.convert(BigDecimal("250"), from = "usd", to = "try")
            assertEquals(Money.of("250", "USD"), conversion.from)
            // 250 * 41.781 = 10445.25
            assertEquals(Money.of("10445.25", "TRY"), conversion.to)
            assertEquals(BigDecimal("41.781"), conversion.rate)
            assertEquals(LocalDate.of(2026, 10, 9), conversion.date)
            assertEquals("https://api.frankfurter.dev/v1/latest?base=USD&symbols=TRY", api.requests.single())
        }
    }

    @Test
    fun convertingACurrencyIntoItselfUsesAllRates() = runTest {
        MockFrankfurter().use { api ->
            val conversion = api.client.convert(BigDecimal("12.5"), "EUR", "EUR")
            assertEquals(Money.of("12.50", "EUR"), conversion.to)
            assertEquals(BigDecimal.ONE, conversion.rate)
        }
    }

    @Test
    fun unknownCurrencyIsNotFoundWithTheApiMessage() = runTest {
        MockFrankfurter().use { api ->
            val error = assertFailsWith<FrankfurterException.NotFound> { api.client.latest(symbols = listOf("XYZ")) }
            assertEquals("not found", error.apiMessage)
        }
    }

    @Test
    fun rejectedRequestsAreInvalidRequest() = runTest {
        MockFrankfurter().use { api ->
            api.status = HttpStatusCode.UnprocessableEntity
            val error = assertFailsWith<FrankfurterException.InvalidRequest> { api.client.latest() }
            assertEquals(422, error.status)
            assertEquals("bad request", error.apiMessage)
        }
    }

    @Test
    fun serverErrorsAreHttp() = runTest {
        MockFrankfurter().use { api ->
            api.status = HttpStatusCode.ServiceUnavailable
            val error = assertFailsWith<FrankfurterException.Http> { api.client.latest() }
            assertEquals(503, error.status)
        }
    }

    @Test
    fun freshResponsesComeFromTheCache() = runTest {
        MockFrankfurter().use { api ->
            api.client.latest()
            api.clock.advance(10.minutes)
            api.client.latest()
            assertEquals(1, api.requests.size)
            api.clock.advance(6.minutes)
            api.client.latest()
            assertEquals(2, api.requests.size)
        }
    }

    @Test
    fun pastDatesStayCachedLonger() = runTest {
        MockFrankfurter().use { api ->
            val date = LocalDate.of(2024, 1, 2)
            api.client.historical(date)
            api.clock.advance(600.minutes)
            api.client.historical(date)
            assertEquals(1, api.requests.size)
        }
    }

    @Test
    fun offlineFallsBackToAnExpiredEntry() = runTest {
        MockFrankfurter().use { api ->
            val online = api.client.latest()
            api.clock.advance(60.minutes)
            api.offline = true
            assertEquals(online, api.client.latest())
            assertEquals(2, api.requests.size)
        }
    }

    @Test
    fun freshOnlyFailsWhenOfflineWithAnExpiredEntry() = runTest {
        MockFrankfurter(cachePolicy = CachePolicy.FreshOnly).use { api ->
            api.client.latest()
            api.clock.advance(60.minutes)
            api.offline = true
            assertFailsWith<FrankfurterException.Network> { api.client.latest() }
        }
    }

    @Test
    fun networkOnlyNeverCaches() = runTest {
        MockFrankfurter(cachePolicy = CachePolicy.NetworkOnly).use { api ->
            api.client.latest()
            api.client.latest()
            assertEquals(2, api.requests.size)
        }
    }

    @Test
    fun noCacheMeansEveryCallRequests() = runTest {
        MockFrankfurter(cache = null).use { api ->
            api.client.currencies()
            api.client.currencies()
            assertEquals(2, api.requests.size)
        }
    }

    @Test
    fun concurrentIdenticalRequestsShareOneCall() = runTest {
        MockFrankfurter(cache = null).use { api ->
            val results = List(5) { async { api.client.latest() } }.awaitAll()
            assertTrue(results.all { it == results.first() })
            assertTrue(api.requests.size in 1..5)
        }
    }

    @Test
    fun legacyDomainUsesTheSamePaths() = runTest {
        MockFrankfurter(baseUrl = FrankfurterClient.LEGACY_BASE_URL).use { api ->
            api.client.latest(base = "USD", symbols = listOf("TRY"))
            assertEquals("https://api.frankfurter.app/latest?base=USD&symbols=TRY", api.requests.single())
        }
    }
}
