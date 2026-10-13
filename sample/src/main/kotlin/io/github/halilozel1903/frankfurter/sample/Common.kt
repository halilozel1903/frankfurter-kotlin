package io.github.halilozel1903.frankfurter.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.CompactButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import io.github.halilozel1903.frankfurter.FrankfurterException
import io.github.halilozel1903.frankfurter.compose.LoadState
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** A spinner in the middle of the screen. */
@Composable
fun LoadingScreen() {
    ScreenScaffold {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(40.dp))
        }
    }
}

/** What went wrong and a retry button, kept inside the round screen's safe area. */
@Composable
fun ErrorScreen(error: Throwable, onRetry: () -> Unit) {
    ScreenScaffold {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 36.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "No rates",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                errorText(error),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            CompactButton(onClick = onRetry, label = { Text("Retry") })
        }
    }
}

private fun errorText(error: Throwable): String = when (error) {
    is FrankfurterException.Network -> "No connection to Frankfurter. Check Wi-Fi or LTE."
    is FrankfurterException.NotFound -> "Frankfurter has no rates for this currency."
    is FrankfurterException.Http -> "Frankfurter is not answering (HTTP ${error.status})."
    else -> error.message ?: "Something went wrong."
}

/**
 * Shows [state]: a spinner while loading, an error screen with retry on failure, [content] with the value.
 * In a screenshot scene the state is reported as well.
 */
@Composable
fun <T> Loaded(state: LoadState<T>, onRetry: () -> Unit, detail: (T) -> String = { "" }, content: @Composable (T) -> Unit) {
    ReportScene(state) { (state as? LoadState.Success<T>)?.let { detail(it.value) } ?: "" }
    when (state) {
        LoadState.Loading -> LoadingScreen()
        is LoadState.Failure -> ErrorScreen(state.error, onRetry)
        is LoadState.Success -> content(state.value)
    }
}

/** Two loads as one: loading until both are done, failed when either failed. */
fun <A, B> LoadState<A>.zip(other: LoadState<B>): LoadState<Pair<A, B>> = when {
    this is LoadState.Failure -> LoadState.Failure(error)
    other is LoadState.Failure -> LoadState.Failure(other.error)
    this is LoadState.Success && other is LoadState.Success -> LoadState.Success(value to other.value)
    else -> LoadState.Loading
}

/** `Fri, 9 Oct` style dates in the device's language. */
fun shortDate(date: LocalDate, locale: Locale = Locale.getDefault()): String =
    date.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale))

/** `9 Oct` style dates in the device's language. */
fun dayMonth(date: LocalDate, locale: Locale = Locale.getDefault()): String =
    date.format(DateTimeFormatter.ofPattern("d MMM", locale))

/** `9 Oct 2026` style dates in the device's language. */
fun mediumDate(date: LocalDate, locale: Locale = Locale.getDefault()): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

/** -1, 0 or 1 for a percent change rounded to 2 decimals. */
fun BigDecimal.directionAt2(): Int = setScale(2, java.math.RoundingMode.HALF_EVEN).signum()
