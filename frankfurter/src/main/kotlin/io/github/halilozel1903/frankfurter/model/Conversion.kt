package io.github.halilozel1903.frankfurter.model

import io.github.halilozel1903.frankfurter.money.Money
import java.math.BigDecimal
import java.time.LocalDate

/** The result of [io.github.halilozel1903.frankfurter.FrankfurterClient.convert]. */
public data class Conversion(
    /** What was converted. */
    val from: Money,
    /** The result, rounded to the target currency's minor units. */
    val to: Money,
    /** One unit of [from]'s currency in [to]'s currency, unrounded. */
    val rate: BigDecimal,
    /** The working day of the rate. */
    val date: LocalDate,
)
