package io.github.halilozel1903.frankfurter

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CurrenciesTest {
    @Test
    fun normalize() {
        assertEquals("TRY", Currencies.normalize(" try "))
        assertFailsWith<IllegalArgumentException> { Currencies.normalize("TL") }
        assertFailsWith<IllegalArgumentException> { Currencies.normalize("US1") }
        assertTrue(Currencies.isValidCode("jpy"))
        assertFalse(Currencies.isValidCode("JPYY"))
    }

    @Test
    fun flags() {
        assertEquals("🇪🇺", Currencies.flag("EUR"))
        assertEquals("🇺🇸", Currencies.flag("USD"))
        assertEquals("🇹🇷", Currencies.flag("try"))
        assertEquals("", Currencies.flag("XAU"))
    }

    @Test
    fun knownCurrenciesMatchTheApiList() {
        val live = FrankfurterJson.parseCurrencies(fixture("currencies.json"))
        assertEquals(live, Currencies.known)
    }

    @Test
    fun urls() {
        assertEquals(
            "https://api.frankfurter.dev/v1/2024-01-01..?amount=2.5&base=USD&symbols=EUR,TRY",
            FrankfurterRequest.url(
                FrankfurterClient.DEFAULT_BASE_URL,
                FrankfurterRequest.rangePath(java.time.LocalDate.of(2024, 1, 1), null),
                base = "USD",
                symbols = listOf("EUR", "TRY"),
                amount = BigDecimal("2.50"),
            ),
        )
        assertEquals("https://example.com/latest", FrankfurterRequest.url("https://example.com", FrankfurterRequest.LATEST))
    }
}
