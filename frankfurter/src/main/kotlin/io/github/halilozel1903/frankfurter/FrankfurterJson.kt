package io.github.halilozel1903.frankfurter

import io.github.halilozel1903.frankfurter.model.ExchangeRates
import io.github.halilozel1903.frankfurter.model.TimeSeries
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigDecimal
import java.time.LocalDate
import java.util.SortedMap

/**
 * Parses Frankfurter's JSON. Numbers are read from their JSON text into [BigDecimal], so `1.0892` stays exactly
 * `1.0892` (a `Double` would make it 1.08919999...).
 */
public object FrankfurterJson {
    private val json = Json { ignoreUnknownKeys = true }

    /** Parses a `latest` or historical response: `{"amount":1.0,"base":"EUR","date":"...","rates":{...}}`. */
    public fun parseRates(body: String): ExchangeRates {
        val root = root(body)
        return ExchangeRates(
            amount = root.decimal("amount"),
            base = root.string("base"),
            date = LocalDate.parse(root.string("date")),
            rates = quotes(root.obj("rates")),
        )
    }

    /** Parses a time series response: `{"amount":1.0,"base":"EUR","start_date":"...","end_date":"...","rates":{"date":{...}}}`. */
    public fun parseTimeSeries(body: String): TimeSeries {
        val root = root(body)
        val days: SortedMap<LocalDate, Map<String, BigDecimal>> = sortedMapOf()
        for ((date, quotes) in root.obj("rates")) {
            days[LocalDate.parse(date)] = quotes(quotes as? JsonObject ?: error("rates.$date is not an object"))
        }
        return TimeSeries(
            amount = root.decimal("amount"),
            base = root.string("base"),
            startDate = LocalDate.parse(root.string("start_date")),
            endDate = LocalDate.parse(root.string("end_date")),
            rates = days,
        )
    }

    /** Parses the currencies response, `{"AUD":"Australian Dollar",...}`, sorted by code. */
    public fun parseCurrencies(body: String): Map<String, String> {
        val result: SortedMap<String, String> = sortedMapOf()
        for ((code, name) in root(body)) {
            result[code] = (name as? JsonPrimitive)?.content ?: error("$code has no name")
        }
        return result
    }

    private fun root(body: String): JsonObject =
        json.parseToJsonElement(body) as? JsonObject ?: error("The response is not a JSON object")

    private fun quotes(obj: JsonObject): Map<String, BigDecimal> {
        val result: SortedMap<String, BigDecimal> = sortedMapOf()
        for ((code, value) in obj) result[code] = value.toDecimal(code)
        return result
    }

    private fun JsonObject.obj(key: String): JsonObject = get(key) as? JsonObject ?: error("\"$key\" is missing")

    private fun JsonObject.string(key: String): String =
        (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content ?: error("\"$key\" is missing")

    private fun JsonObject.decimal(key: String): BigDecimal = (get(key) ?: error("\"$key\" is missing")).toDecimal(key)

    private fun JsonElement.toDecimal(name: String): BigDecimal {
        val primitive = this as? JsonPrimitive ?: error("\"$name\" is not a number")
        return primitive.content.toBigDecimalOrNull() ?: error("\"$name\" is not a number: ${primitive.content}")
    }
}
