package io.github.halilozel1903.frankfurter.money

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** Which symbol [MoneyFormat] writes. */
public enum class CurrencySymbol {
    /** What the locale uses: `$` for USD in the US, `US$` in Australia, `TRY` for lira in the US. */
    Localized,

    /** The short symbol people use at home: `₺` for TRY, `zł` for PLN, `$` for every dollar. */
    Narrow,

    /** The ISO code: `USD 1,234.56`. */
    Code,

    /** Just the number, with the currency's minor units. */
    None,
}

/**
 * Formats money and rates with the locale's digits, separators and symbol position.
 *
 * ```kotlin
 * MoneyFormat.format(BigDecimal("1234.5"), "EUR", Locale.GERMANY)                // "1.234,50 €"
 * MoneyFormat.format(BigDecimal("1234.5"), "TRY", Locale.US, CurrencySymbol.Narrow) // "₺1,234.50"
 * MoneyFormat.formatRate(BigDecimal("0.0061312"), Locale.US)                      // "0.0061312"
 * ```
 */
public object MoneyFormat {

    /** Narrow symbols of the currencies Frankfurter publishes. Other codes fall back to the locale's symbol. */
    private val narrowSymbols: Map<String, String> = mapOf(
        "AUD" to "$", "BGN" to "лв", "BRL" to "R$", "CAD" to "$", "CHF" to "CHF", "CNY" to "¥",
        "CZK" to "Kč", "DKK" to "kr", "EUR" to "€", "GBP" to "£", "HKD" to "$", "HUF" to "Ft",
        "IDR" to "Rp", "ILS" to "₪", "INR" to "₹", "ISK" to "kr", "JPY" to "¥", "KRW" to "₩",
        "MXN" to "$", "MYR" to "RM", "NOK" to "kr", "NZD" to "$", "PHP" to "₱", "PLN" to "zł",
        "RON" to "lei", "SEK" to "kr", "SGD" to "$", "THB" to "฿", "TRY" to "₺", "USD" to "$",
        "ZAR" to "R",
    )

    /** The symbol of [currency] in [locale], in the given [style]. */
    public fun symbol(currency: String, locale: Locale = Locale.getDefault(), style: CurrencySymbol = CurrencySymbol.Localized): String {
        val code = currency.uppercase()
        return when (style) {
            CurrencySymbol.Localized -> javaCurrency(code)?.getSymbol(locale) ?: code
            CurrencySymbol.Narrow -> narrowSymbols[code] ?: javaCurrency(code)?.getSymbol(locale) ?: code
            CurrencySymbol.Code -> code
            CurrencySymbol.None -> ""
        }
    }

    /** The name of [currency] in [locale] (`"Turkish Lira"`, `"Türk Lirası"`), or the code when unknown. */
    public fun displayName(currency: String, locale: Locale = Locale.getDefault()): String =
        javaCurrency(currency.uppercase())?.getDisplayName(locale) ?: currency.uppercase()

    /**
     * Formats [amount] of [currency] for [locale], rounded half-even to [fractionDigits] (the currency's minor
     * units by default, 0 for JPY).
     */
    public fun format(
        amount: BigDecimal,
        currency: String,
        locale: Locale = Locale.getDefault(),
        symbol: CurrencySymbol = CurrencySymbol.Localized,
        fractionDigits: Int? = null,
    ): String {
        val code = currency.uppercase()
        val digits = fractionDigits ?: Money.fractionDigits(code)
        val format = NumberFormat.getCurrencyInstance(locale) as? DecimalFormat
            ?: return fallback(amount, code, locale, digits)
        javaCurrency(code)?.let { format.currency = it }
        val symbols = DecimalFormatSymbols.getInstance(locale)
        javaCurrency(code)?.let { symbols.currency = it }
        val text = symbol(code, locale, symbol)
        symbols.currencySymbol = text
        format.decimalFormatSymbols = symbols
        format.minimumFractionDigits = digits
        format.maximumFractionDigits = digits
        format.roundingMode = RoundingMode.HALF_EVEN
        val formatted = format.format(amount.setScale(digits, RoundingMode.HALF_EVEN))
        if (symbol == CurrencySymbol.None || text.isEmpty()) return formatted.trim().trim('\u00A0', '\u202F')
        return spaceAlphabeticSymbol(formatted, text)
    }

    /** `USD1.00` reads badly: puts a no-break space between a symbol made of letters and the digits next to it. */
    private fun spaceAlphabeticSymbol(formatted: String, symbol: String): String {
        val index = formatted.indexOf(symbol)
        if (index < 0) return formatted
        val end = index + symbol.length
        return when {
            symbol.last().isLetter() && end < formatted.length && formatted[end].isDigit() ->
                formatted.substring(0, end) + '\u00A0' + formatted.substring(end)
            symbol.first().isLetter() && index > 0 && formatted[index - 1].isDigit() ->
                formatted.substring(0, index) + '\u00A0' + formatted.substring(index)
            else -> formatted
        }
    }

    /** Formats [money]; see [format]. */
    public fun format(
        money: Money,
        locale: Locale = Locale.getDefault(),
        symbol: CurrencySymbol = CurrencySymbol.Localized,
        fractionDigits: Int? = null,
    ): String = format(money.amount, money.currency, locale, symbol, fractionDigits)

    /**
     * Formats an exchange rate with enough digits to be useful: [significantDigits] significant digits, at least
     * [minFractionDigits] and at most [maxFractionDigits] decimals. `1.08923` stays `1.0892` (5 significant digits),
     * `163.1234` becomes `163.12` and `0.00613124` becomes `0.0061312`.
     */
    public fun formatRate(
        rate: BigDecimal,
        locale: Locale = Locale.getDefault(),
        significantDigits: Int = 5,
        minFractionDigits: Int = 2,
        maxFractionDigits: Int = 8,
    ): String {
        require(significantDigits > 0) { "significantDigits must be positive" }
        val decimals = rateDecimals(rate, significantDigits).coerceIn(minFractionDigits, maxOf(minFractionDigits, maxFractionDigits))
        val format = NumberFormat.getNumberInstance(locale) as DecimalFormat
        format.minimumFractionDigits = decimals
        format.maximumFractionDigits = decimals
        format.roundingMode = RoundingMode.HALF_EVEN
        return format.format(rate.setScale(decimals, RoundingMode.HALF_EVEN))
    }

    /** Formats a percent change like `+1.23%` or `-0.40%`, with the locale's decimal separator. */
    public fun formatPercent(percent: BigDecimal, locale: Locale = Locale.getDefault(), fractionDigits: Int = 2): String {
        val format = NumberFormat.getNumberInstance(locale) as DecimalFormat
        format.minimumFractionDigits = fractionDigits
        format.maximumFractionDigits = fractionDigits
        format.roundingMode = RoundingMode.HALF_EVEN
        val rounded = percent.setScale(fractionDigits, RoundingMode.HALF_EVEN)
        // 0.00% has no sign; a rise gets a plus sign.
        if (rounded.signum() > 0) format.positivePrefix = "+"
        return format.format(rounded) + "%"
    }

    /** The decimals that give [significant] significant digits for [rate]. */
    internal fun rateDecimals(rate: BigDecimal, significant: Int): Int {
        val value = rate.abs().stripTrailingZeros()
        if (value.signum() == 0) return 0
        // Digits before the decimal point (positive), or leading zeros after it (negative or zero).
        val magnitude = value.precision() - value.scale()
        return significant - magnitude
    }

    private fun javaCurrency(code: String): Currency? = try {
        Currency.getInstance(code)
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun fallback(amount: BigDecimal, code: String, locale: Locale, digits: Int): String {
        val format = NumberFormat.getNumberInstance(locale)
        format.minimumFractionDigits = digits
        format.maximumFractionDigits = digits
        return "$code ${format.format(amount.setScale(digits, RoundingMode.HALF_EVEN))}"
    }
}
