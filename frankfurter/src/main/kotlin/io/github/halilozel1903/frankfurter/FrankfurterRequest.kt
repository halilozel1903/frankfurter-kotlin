package io.github.halilozel1903.frankfurter

import java.math.BigDecimal
import java.net.URLEncoder
import java.time.LocalDate

/**
 * Builds Frankfurter urls. Paths follow the v1 API, which `api.frankfurter.dev/v1/` and `api.frankfurter.app/` both serve:
 *
 * | Request | Path |
 * | --- | --- |
 * | Latest rates | `latest` |
 * | Rates of a day | `2024-01-02` |
 * | Time series | `2024-01-01..2024-01-31`, or `2024-01-01..` up to today |
 * | Currencies | `currencies` |
 *
 * All rate requests take `base` (default EUR), `symbols` (comma separated) and `amount`.
 */
public object FrankfurterRequest {

    /** The url of [path] under [baseUrl] with the rate parameters. Parameters with default values are left out. */
    public fun url(
        baseUrl: String,
        path: String,
        base: String? = null,
        symbols: Collection<String> = emptyList(),
        amount: BigDecimal? = null,
    ): String {
        val root = if (baseUrl.endsWith('/')) baseUrl else "$baseUrl/"
        val params = buildList<Pair<String, String>> {
            if (amount != null && amount.compareTo(BigDecimal.ONE) != 0) add("amount" to amount.stripTrailingZeros().toPlainString())
            if (base != null) add("base" to base)
            if (symbols.isNotEmpty()) add("symbols" to symbols.joinToString(","))
        }
        if (params.isEmpty()) return root + path
        return root + path + "?" + params.joinToString("&") { (key, value) -> "$key=${encode(value)}" }
    }

    /** `latest`. */
    public const val LATEST: String = "latest"

    /** `currencies`. */
    public const val CURRENCIES: String = "currencies"

    /** The path of one day: `2024-01-02`. */
    public fun datePath(date: LocalDate): String = date.toString()

    /** The path of a range: `2024-01-01..2024-01-31`, or `2024-01-01..` when [end] is `null` (up to today). */
    public fun rangePath(start: LocalDate, end: LocalDate?): String = "$start..${end ?: ""}"

    // The String overload: URLEncoder.encode(String, Charset) needs Android API 33.
    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("%2C", ",")
}
