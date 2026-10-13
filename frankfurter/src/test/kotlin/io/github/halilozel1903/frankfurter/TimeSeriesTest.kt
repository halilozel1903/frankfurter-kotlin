package io.github.halilozel1903.frankfurter

import io.github.halilozel1903.frankfurter.model.RatePoint
import io.github.halilozel1903.frankfurter.model.toChange
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TimeSeriesTest {
    private val series = FrankfurterJson.parseTimeSeries(fixture("timeseries-eur-gbp-usd.json"))

    @Test
    fun parsesDaysInOrder() {
        assertEquals("EUR", series.base)
        assertEquals(LocalDate.of(2026, 9, 9), series.startDate)
        assertEquals(LocalDate.of(2026, 10, 9), series.endDate)
        assertEquals(series.dates.sorted(), series.dates)
        assertEquals(setOf("GBP", "USD"), series.currencies)
    }

    @Test
    fun seriesOfOneCurrency() {
        val usd = series.series("usd")
        assertEquals(23, usd.size)
        assertEquals(RatePoint(LocalDate.of(2026, 9, 9), BigDecimal("1.1683")), usd.first())
        assertEquals(RatePoint(LocalDate.of(2026, 9, 22), BigDecimal("1.1761")), series.high("USD"))
        assertEquals(RatePoint(LocalDate.of(2026, 10, 5), BigDecimal("1.1638")), series.low("USD"))
        assertEquals("1.17", series.average("USD")!!.setScale(2, RoundingMode.HALF_EVEN).toPlainString())
    }

    @Test
    fun baseSeriesIsAlwaysOne() {
        assertEquals(BigDecimal.ONE, series.series("EUR").first().rate)
    }

    @Test
    fun crossSeriesOfAPair() {
        val gbpUsd = series.crossSeries("GBP", "USD")
        assertEquals(23, gbpUsd.size)
        // 1.1683 / 0.8652
        assertEquals("1.3503", gbpUsd.first().rate.setScale(4, RoundingMode.HALF_EVEN).toPlainString())
    }

    @Test
    fun change() {
        val change = series.change("USD")!!
        assertEquals(BigDecimal("-0.0024"), change.difference)
        assertEquals(-1, change.direction)
        assertNull(listOf(RatePoint(LocalDate.of(2026, 1, 2), BigDecimal.ONE)).toChange())
        assertNull(series.change("JPY"))
    }
}
