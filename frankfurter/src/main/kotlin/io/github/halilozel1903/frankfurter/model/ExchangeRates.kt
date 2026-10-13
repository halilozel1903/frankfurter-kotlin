package io.github.halilozel1903.frankfurter.model

import io.github.halilozel1903.frankfurter.Currencies
import io.github.halilozel1903.frankfurter.money.Money
import io.github.halilozel1903.frankfurter.money.Rounding
import java.math.BigDecimal
import java.math.MathContext
import java.time.LocalDate

/**
 * Rates of one day: how much of each currency in [rates] buys [amount] of [base] on [date].
 *
 * Rates are exact decimals, parsed straight from the JSON text, never through `Double`. For a weekend or a holiday
 * Frankfurter answers with the last working day before it, so [date] can be earlier than the date you asked for.
 */
public data class ExchangeRates(
    /** The amount of [base] the rates are for; `1` unless you passed `amount`. */
    val amount: BigDecimal,
    /** The base currency, for example `EUR`. */
    val base: String,
    /** The working day the rates were published for. */
    val date: LocalDate,
    /** Quote currency code to the amount of it that buys [amount] [base], sorted by code. */
    val rates: Map<String, BigDecimal>,
) {
    /** The quote currencies, sorted. */
    val currencies: Set<String> get() = rates.keys

    /** True when this response has a rate for [code] ([base] always counts). */
    public operator fun contains(code: String): Boolean = code.uppercase().let { it == base || it in rates }

    /** The rate for one unit of [base] in [code]: `1` for [base] itself, `null` when [code] is missing. */
    public fun rate(code: String): BigDecimal? {
        val upper = code.uppercase()
        if (upper == base) return BigDecimal.ONE
        val value = rates[upper] ?: return null
        return if (amount.compareTo(BigDecimal.ONE) == 0) value else value.divide(amount, MathContext.DECIMAL64)
    }

    /** Like [rate], but throws [NoSuchElementException] when [code] is missing. */
    public fun requireRate(code: String): BigDecimal =
        rate(code) ?: throw NoSuchElementException("No $code rate in these $base rates (${rates.keys.joinToString()})")

    /**
     * How much of [to] one unit of [from] buys, computed through [base] when neither is the base: `rate(to) / rate(from)`.
     * Both currencies must be in [rates] or be [base]. The result has [MathContext.DECIMAL64] precision.
     */
    public fun crossRate(from: String, to: String): BigDecimal {
        val fromRate = requireRate(from)
        val toRate = requireRate(to)
        if (fromRate.compareTo(BigDecimal.ONE) == 0) return toRate
        return toRate.divide(fromRate, MathContext.DECIMAL64)
    }

    /**
     * Converts [value] of [from] to [to] with [crossRate], rounded to [to]'s minor units (2 for USD, 0 for JPY)
     * unless you pass [scale]. Rounds half-even (banker's rounding) by default.
     */
    public fun convert(
        value: BigDecimal,
        from: String,
        to: String,
        scale: Int? = null,
        rounding: Rounding = Rounding.HalfEven,
    ): Money {
        val target = to.uppercase()
        val raw = value.multiply(crossRate(from, target), MathContext.DECIMAL64)
        return Money(raw.setScale(scale ?: Money.fractionDigits(target), rounding.mode), target)
    }

    /** Converts [money] to [to]. See [convert]. */
    public fun convert(money: Money, to: String, scale: Int? = null, rounding: Rounding = Rounding.HalfEven): Money =
        convert(money.amount, money.currency, to, scale, rounding)

    /**
     * The same rates against another base currency, computed as cross rates. The old base is added as a quote, and
     * [newBase] is removed. Precision is [MathContext.DECIMAL64]; values are not rounded.
     */
    public fun rebase(newBase: String): ExchangeRates {
        val target = Currencies.normalize(newBase)
        if (target == base) return this
        val divisor = requireRate(target)
        val quotes = sortedMapOf<String, BigDecimal>()
        quotes[base] = BigDecimal.ONE.divide(divisor, MathContext.DECIMAL64)
        for ((code, _) in rates) {
            if (code == target) continue
            quotes[code] = requireRate(code).divide(divisor, MathContext.DECIMAL64)
        }
        return ExchangeRates(BigDecimal.ONE, target, date, quotes)
    }
}
