package io.github.halilozel1903.frankfurter.model

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate

/** One rate on one day. */
public data class RatePoint(val date: LocalDate, val rate: BigDecimal)

/** How a rate moved from [first] to [last]. */
public data class RateChange(val first: RatePoint, val last: RatePoint) {
    /** `last - first`. */
    val difference: BigDecimal get() = last.rate.subtract(first.rate)

    /** The change in percent, rounded to 4 decimals: `+1.2345` means 1.2345% up. */
    val percent: BigDecimal
        get() = if (first.rate.signum() == 0) {
            BigDecimal.ZERO
        } else {
            difference.multiply(HUNDRED).divide(first.rate, 4, RoundingMode.HALF_EVEN)
        }

    /** -1, 0 or 1. */
    val direction: Int get() = difference.signum()

    private companion object {
        val HUNDRED = BigDecimal(100)
    }
}

/**
 * Daily rates between [startDate] and [endDate]: only working days appear in [rates].
 * For long ranges Frankfurter may thin the data out (for example to weekly rates).
 */
public data class TimeSeries(
    /** The amount of [base] the rates are for; `1` unless you passed `amount`. */
    val amount: BigDecimal,
    /** The base currency. */
    val base: String,
    /** The first working day with rates in the range. */
    val startDate: LocalDate,
    /** The last working day with rates in the range. */
    val endDate: LocalDate,
    /** Day to that day's quotes, sorted by date. */
    val rates: Map<LocalDate, Map<String, BigDecimal>>,
) {
    /** The days with rates, in order. */
    val dates: List<LocalDate> get() = rates.keys.toList()

    /** The quote currencies that appear on any day, sorted. */
    val currencies: Set<String> get() = rates.values.flatMapTo(sortedSetOf()) { it.keys }

    /** Every day's rates as [ExchangeRates], in date order. */
    val days: List<ExchangeRates> get() = rates.map { (date, quotes) -> ExchangeRates(amount, base, date, quotes) }

    /** The rates of [date], or `null` when that day has none (a weekend or holiday). */
    public operator fun get(date: LocalDate): ExchangeRates? =
        rates[date]?.let { ExchangeRates(amount, base, date, it) }

    /** The newest day's rates, or `null` when the series is empty. */
    public fun latest(): ExchangeRates? = rates.entries.lastOrNull()?.let { ExchangeRates(amount, base, it.key, it.value) }

    /** The rate of one [base] in [code] for every day that has it, oldest first. */
    public fun series(code: String): List<RatePoint> {
        val upper = code.uppercase()
        return rates.mapNotNull { (date, quotes) ->
            val value = if (upper == base) BigDecimal.ONE else quotes[upper] ?: return@mapNotNull null
            RatePoint(date, if (amount.compareTo(BigDecimal.ONE) == 0) value else value.divide(amount, MathContext.DECIMAL64))
        }
    }

    /** The cross rate [from] -> [to] for every day that has both, oldest first. */
    public fun crossSeries(from: String, to: String): List<RatePoint> =
        days.mapNotNull { day ->
            if (from in day && to in day) RatePoint(day.date, day.crossRate(from, to)) else null
        }

    /** How the rate of [code] moved over the series, or `null` with fewer than two days. */
    public fun change(code: String): RateChange? = series(code).toChange()

    /** The lowest point of [code]'s rate. */
    public fun low(code: String): RatePoint? = series(code).minByOrNull { it.rate }

    /** The highest point of [code]'s rate. */
    public fun high(code: String): RatePoint? = series(code).maxByOrNull { it.rate }

    /** The mean of [code]'s rate, with [MathContext.DECIMAL64] precision. */
    public fun average(code: String): BigDecimal? {
        val points = series(code)
        if (points.isEmpty()) return null
        val sum = points.fold(BigDecimal.ZERO) { acc, point -> acc.add(point.rate) }
        return sum.divide(BigDecimal(points.size), MathContext.DECIMAL64)
    }
}

/** How the rate moved from the first to the last point, or `null` with fewer than two points. */
public fun List<RatePoint>.toChange(): RateChange? = if (size < 2) null else RateChange(first(), last())
