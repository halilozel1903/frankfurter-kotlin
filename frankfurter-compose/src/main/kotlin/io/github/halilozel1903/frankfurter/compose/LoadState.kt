package io.github.halilozel1903.frankfurter.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import io.github.halilozel1903.frankfurter.FrankfurterClient
import io.github.halilozel1903.frankfurter.model.Conversion
import io.github.halilozel1903.frankfurter.model.ExchangeRates
import io.github.halilozel1903.frankfurter.model.TimeSeries
import java.math.BigDecimal
import kotlin.coroutines.cancellation.CancellationException

/** Where a load is: running, done with a value, or failed. */
public sealed interface LoadState<out T> {
    /** The request is running. */
    public data object Loading : LoadState<Nothing>

    /** The request finished with [value]. */
    public data class Success<out T>(val value: T) : LoadState<T>

    /** The request failed; [error] is usually a [io.github.halilozel1903.frankfurter.FrankfurterException]. */
    public data class Failure(val error: Throwable) : LoadState<Nothing>

    /** The value, or `null` while loading or after a failure. */
    public val valueOrNull: T? get() = (this as? Success<T>)?.value
}

/** A load started from composition. Read [state]; call [retry] to run it again (after a [LoadState.Failure]). */
@Stable
public class FrankfurterLoad<out T> internal constructor(
    private val current: State<LoadState<T>>,
    private val onRetry: () -> Unit,
) {
    /** The current state; reading it in composition recomposes when it changes. */
    public val state: LoadState<T> get() = current.value

    /** Runs the load again. */
    public fun retry() {
        onRetry()
    }
}

/**
 * Runs [load] when this enters composition and again whenever one of [keys] changes, and keeps its result.
 * Leaving composition cancels it.
 *
 * ```kotlin
 * val rates = rememberLoad(base) { client.latest(base) }
 * when (val state = rates.state) {
 *     LoadState.Loading -> Spinner()
 *     is LoadState.Success -> RatesList(state.value)
 *     is LoadState.Failure -> ErrorMessage(state.error, onRetry = rates::retry)
 * }
 * ```
 */
@Composable
public fun <T> rememberLoad(vararg keys: Any?, load: suspend () -> T): FrankfurterLoad<T> {
    val latestLoad by rememberUpdatedState(load)
    var attempt by remember(*keys) { mutableIntStateOf(0) }
    val state = produceState<LoadState<T>>(LoadState.Loading, *keys, attempt) {
        value = LoadState.Loading
        value = try {
            LoadState.Success(latestLoad())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LoadState.Failure(e)
        }
    }
    return remember(state) { FrankfurterLoad(state) { attempt++ } }
}

/** [FrankfurterClient.latest] of [base] for [symbols], reloaded when they change. */
@Composable
public fun rememberLatestRates(
    client: FrankfurterClient,
    base: String,
    symbols: List<String> = emptyList(),
): FrankfurterLoad<ExchangeRates> = rememberLoad(client, base, symbols) { client.latest(base, symbols) }

/** [FrankfurterClient.lastDays]: the last [days] days of [base] in [symbols]. */
@Composable
public fun rememberTimeSeries(
    client: FrankfurterClient,
    days: Int,
    base: String,
    symbols: List<String>,
): FrankfurterLoad<TimeSeries> = rememberLoad(client, days, base, symbols) { client.lastDays(days, base, symbols) }

/** [FrankfurterClient.currencies]. */
@Composable
public fun rememberCurrencies(client: FrankfurterClient): FrankfurterLoad<Map<String, String>> =
    rememberLoad(client) { client.currencies() }

/** [FrankfurterClient.convert] of [amount] [from] into [to] at the latest rate. */
@Composable
public fun rememberConversion(
    client: FrankfurterClient,
    amount: BigDecimal,
    from: String,
    to: String,
): FrankfurterLoad<Conversion> = rememberLoad(client, amount, from, to) { client.convert(amount, from, to) }
