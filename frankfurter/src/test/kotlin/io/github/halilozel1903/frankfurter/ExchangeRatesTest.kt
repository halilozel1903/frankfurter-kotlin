package io.github.halilozel1903.frankfurter

import io.github.halilozel1903.frankfurter.money.Money
import io.github.halilozel1903.frankfurter.money.Rounding
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExchangeRatesTest {
    private val rates = FrankfurterJson.parseRates(fixture("latest.json"))

    @Test
    fun rateOfTheBaseIsOne() {
        assertEquals(BigDecimal.ONE, rates.rate("EUR"))
        assertTrue("eur" in rates)
        assertNull(rates.rate("XYZ"))
    }

    @Test
    fun crossRateGoesThroughTheBase() {
        // USD -> TRY = 48.712 / 1.1659
        val cross = rates.crossRate("USD", "TRY")
        assertEquals("41.78059868", cross.setScale(8, java.math.RoundingMode.HALF_EVEN).toPlainString())
        // The inverse of the base rate.
        assertEquals("0.857706", rates.crossRate("USD", "EUR").setScale(6, java.math.RoundingMode.HALF_EVEN).toPlainString())
    }

    @Test
    fun convertRoundsToTheTargetMinorUnits() {
        assertEquals(Money.of("116.59", "USD"), rates.convert(BigDecimal("100"), "EUR", "USD"))
        // Yen has no minor unit: 100 * 176.12 = 17612.
        assertEquals("17612", rates.convert(BigDecimal("100"), "EUR", "JPY").amount.toPlainString())
        // 10 GBP in USD = 10 * 1.1659 / 0.86935 = 13.41116...
        assertEquals(Money.of("13.41", "USD"), rates.convert(Money.of("10", "GBP"), "USD"))
        assertEquals(Money.of("13.4112", "USD"), rates.convert(BigDecimal("10"), "GBP", "USD", scale = 4))
    }

    @Test
    fun roundingModes() {
        // 0.5 EUR in JPY = 88.06 -> 88 either way; 1.5 EUR = 264.18.
        val half = rates.copy(rates = mapOf("JPY" to BigDecimal("1.5")))
        assertEquals("2", half.convert(BigDecimal("1"), "EUR", "JPY", rounding = Rounding.HalfEven).amount.toPlainString())
        assertEquals("2", half.convert(BigDecimal("1"), "EUR", "JPY", rounding = Rounding.HalfUp).amount.toPlainString())
        assertEquals("1", half.convert(BigDecimal("1"), "EUR", "JPY", rounding = Rounding.Down).amount.toPlainString())
        val twoAndHalf = rates.copy(rates = mapOf("JPY" to BigDecimal("2.5")))
        assertEquals("2", twoAndHalf.convert(BigDecimal("1"), "EUR", "JPY").amount.toPlainString())
        assertEquals("3", twoAndHalf.convert(BigDecimal("1"), "EUR", "JPY", rounding = Rounding.HalfUp).amount.toPlainString())
    }

    @Test
    fun noFloatingPointDrift() {
        // 0.1 + 0.2 style errors cannot happen: 3 * 1.1659 is exactly 3.4977.
        assertEquals(BigDecimal("3.4977"), rates.convert(BigDecimal("3"), "EUR", "USD", scale = 4).amount)
    }

    @Test
    fun rebaseKeepsEveryCurrency() {
        val usd = rates.rebase("usd")
        assertEquals("USD", usd.base)
        assertEquals(30, usd.rates.size)
        assertTrue("EUR" in usd.rates)
        assertTrue("USD" !in usd.rates)
        assertEquals(0, rates.crossRate("USD", "TRY").compareTo(usd.requireRate("TRY")))
    }

    @Test
    fun missingRateThrows() {
        assertFailsWith<NoSuchElementException> { rates.crossRate("USD", "XAU") }
    }

    @Test
    fun ratesForAnAmount() {
        val amount = FrankfurterJson.parseRates(fixture("latest-amount.json"))
        assertEquals(BigDecimal("116.59"), amount.rates["USD"])
        assertEquals(0, BigDecimal("1.1659").compareTo(amount.rate("USD")))
        assertEquals(Money.of("116.59", "USD"), amount.convert(BigDecimal("100"), "EUR", "USD"))
    }
}
