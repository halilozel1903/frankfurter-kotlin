package io.github.halilozel1903.frankfurter.money

import io.github.halilozel1903.frankfurter.Currencies
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Currency
import java.util.Locale

/** Rounding modes that make sense for money. */
public enum class Rounding(public val mode: RoundingMode) {
    /** Banker's rounding: halves go to the even neighbour. The default, it does not drift over many conversions. */
    HalfEven(RoundingMode.HALF_EVEN),

    /** Halves round away from zero, like most receipts. */
    HalfUp(RoundingMode.HALF_UP),

    /** Always toward zero. */
    Down(RoundingMode.DOWN),

    /** Always away from zero. */
    Up(RoundingMode.UP),
}

/**
 * An exact amount of a currency. Build it from a string or a [BigDecimal], never from a `Double`:
 *
 * ```kotlin
 * val price = Money.of("19.99", "EUR")
 * val total = price * 3                 // 59.97 EUR
 * total.format(Locale.GERMANY)          // "59,97 €"
 * ```
 */
public data class Money(val amount: BigDecimal, val currency: String) : Comparable<Money> {
    init {
        require(Currencies.isValidCode(currency) && currency == currency.uppercase()) {
            "Not an upper-case currency code: \"$currency\""
        }
    }

    public operator fun plus(other: Money): Money = Money(amount.add(sameCurrency(other).amount), currency)

    public operator fun minus(other: Money): Money = Money(amount.subtract(sameCurrency(other).amount), currency)

    public operator fun times(factor: BigDecimal): Money = Money(amount.multiply(factor), currency)

    public operator fun times(factor: Int): Money = times(BigDecimal(factor))

    public operator fun unaryMinus(): Money = Money(amount.negate(), currency)

    /** This amount rounded to the currency's minor units (or [scale]). */
    public fun rounded(scale: Int = fractionDigits(currency), rounding: Rounding = Rounding.HalfEven): Money =
        Money(amount.setScale(scale, rounding.mode), currency)

    /** Formats this amount for [locale]; see [MoneyFormat]. */
    public fun format(
        locale: Locale = Locale.getDefault(),
        symbol: CurrencySymbol = CurrencySymbol.Localized,
        fractionDigits: Int? = null,
    ): String = MoneyFormat.format(amount, currency, locale, symbol, fractionDigits)

    override fun compareTo(other: Money): Int = amount.compareTo(sameCurrency(other).amount)

    /** Equal amounts with a different scale (`1.0` and `1.00`) are equal. */
    override fun equals(other: Any?): Boolean =
        other is Money && other.currency == currency && other.amount.compareTo(amount) == 0

    override fun hashCode(): Int = 31 * amount.stripTrailingZeros().hashCode() + currency.hashCode()

    override fun toString(): String = "${amount.toPlainString()} $currency"

    private fun sameCurrency(other: Money): Money {
        require(other.currency == currency) { "Cannot combine $currency with ${other.currency}; convert it first" }
        return other
    }

    public companion object {
        /** Parses [amount] exactly, for example `Money.of("1234.56", "usd")`. */
        public fun of(amount: String, currency: String): Money =
            Money(BigDecimal(amount.trim()), Currencies.normalize(currency))

        /** [amount] of [currency]. */
        public fun of(amount: BigDecimal, currency: String): Money = Money(amount, Currencies.normalize(currency))

        /** A whole [amount] of [currency]. */
        public fun of(amount: Long, currency: String): Money = Money(BigDecimal.valueOf(amount), Currencies.normalize(currency))

        /** The minor units of [currency]: 2 for EUR and USD, 0 for JPY, KRW and ISK. 2 for unknown codes. */
        public fun fractionDigits(currency: String): Int = try {
            Currency.getInstance(currency.uppercase()).defaultFractionDigits.takeIf { it >= 0 } ?: 2
        } catch (_: IllegalArgumentException) {
            2
        }
    }
}
