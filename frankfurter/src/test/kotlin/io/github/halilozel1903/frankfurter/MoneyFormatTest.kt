package io.github.halilozel1903.frankfurter

import io.github.halilozel1903.frankfurter.money.CurrencySymbol
import io.github.halilozel1903.frankfurter.money.Money
import io.github.halilozel1903.frankfurter.money.MoneyFormat
import java.math.BigDecimal
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MoneyFormatTest {
    private val turkish = Locale.forLanguageTag("tr-TR")

    /** Locale data uses no-break spaces; compare with plain ones. */
    private fun String.plain() = replace(' ', ' ').replace(' ', ' ')

    @Test
    fun localizedSymbolsAndSeparators() {
        val amount = BigDecimal("1234.5")
        assertEquals("€1,234.50", MoneyFormat.format(amount, "EUR", Locale.US))
        assertEquals("$1,234.50", MoneyFormat.format(amount, "USD", Locale.US))
        assertEquals("1.234,50 €", MoneyFormat.format(amount, "EUR", Locale.GERMANY).plain())
        assertEquals("£1,234.50", MoneyFormat.format(amount, "GBP", Locale.UK))
    }

    @Test
    fun yenHasNoDecimals() {
        // Half-even: 1234.5 rounds to the even 1234, 1235.5 to 1236.
        assertEquals("¥1,234", MoneyFormat.format(BigDecimal("1234.5"), "JPY", Locale.US))
        assertEquals("¥1,236", MoneyFormat.format(BigDecimal("1235.5"), "JPY", Locale.US))
    }

    @Test
    fun narrowSymbols() {
        assertEquals("₺1,234.50", MoneyFormat.format(BigDecimal("1234.5"), "TRY", Locale.US, CurrencySymbol.Narrow))
        assertEquals("1.234,50 zł", MoneyFormat.format(BigDecimal("1234.5"), "PLN", Locale.GERMANY, CurrencySymbol.Narrow).plain())
        assertEquals("₺", MoneyFormat.symbol("TRY", Locale.US, CurrencySymbol.Narrow))
    }

    @Test
    fun codesAreSpacedFromDigits() {
        assertEquals("USD 1,234.56", MoneyFormat.format(BigDecimal("1234.56"), "USD", Locale.US, CurrencySymbol.Code).plain())
        assertEquals("CHF 10.00", MoneyFormat.format(BigDecimal("10"), "CHF", Locale.US, CurrencySymbol.Narrow).plain())
    }

    @Test
    fun numberOnly() {
        assertEquals("1.234,50", MoneyFormat.format(BigDecimal("1234.5"), "EUR", Locale.GERMANY, CurrencySymbol.None))
        assertEquals("1,234.50", MoneyFormat.format(BigDecimal("1234.5"), "USD", Locale.US, CurrencySymbol.None))
    }

    @Test
    fun turkishLocale() {
        assertEquals("₺1.234,50", MoneyFormat.format(BigDecimal("1234.5"), "TRY", turkish).plain())
        assertEquals("Türk Lirası", MoneyFormat.displayName("TRY", turkish))
    }

    @Test
    fun rates() {
        assertEquals("1.0892", MoneyFormat.formatRate(BigDecimal("1.08923"), Locale.US))
        assertEquals("163.12", MoneyFormat.formatRate(BigDecimal("163.1234"), Locale.US))
        assertEquals("0.0061312", MoneyFormat.formatRate(BigDecimal("0.00613124"), Locale.US))
        assertEquals("19,284.00", MoneyFormat.formatRate(BigDecimal("19284"), Locale.US))
        assertEquals("48,712", MoneyFormat.formatRate(BigDecimal("48.712"), Locale.GERMANY))
    }

    @Test
    fun percents() {
        assertEquals("+1.23%", MoneyFormat.formatPercent(BigDecimal("1.2345"), Locale.US))
        assertEquals("-0.21%", MoneyFormat.formatPercent(BigDecimal("-0.2054"), Locale.US))
        assertEquals("0.00%", MoneyFormat.formatPercent(BigDecimal("0.001"), Locale.US))
        assertEquals("+0,42%", MoneyFormat.formatPercent(BigDecimal("0.42"), Locale.GERMANY))
    }

    @Test
    fun moneyArithmetic() {
        val price = Money.of("19.99", "eur")
        assertEquals(Money.of("59.97", "EUR"), price * 3)
        assertEquals(Money.of("0", "EUR"), price - price)
        assertEquals(Money.of("20.0", "EUR"), Money.of("19.995", "EUR").rounded())
        assertEquals("€59.97", (price * 3).format(Locale.US))
        assertFailsWith<IllegalArgumentException> { price + Money.of("1", "USD") }
        assertEquals(0, Money.fractionDigits("JPY"))
        assertEquals(2, Money.fractionDigits("TRY"))
    }
}
