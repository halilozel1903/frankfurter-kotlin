package io.github.halilozel1903.frankfurter.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import io.github.halilozel1903.frankfurter.Currencies
import io.github.halilozel1903.frankfurter.FrankfurterClient
import io.github.halilozel1903.frankfurter.compose.CurrencyFlag
import io.github.halilozel1903.frankfurter.compose.rememberLoad
import io.github.halilozel1903.frankfurter.model.ExchangeRates
import io.github.halilozel1903.frankfurter.money.MoneyFormat
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/** Currencies shown first in the rates list; the rest follow by code. */
val FeaturedCurrencies: List<String> = listOf("USD", "GBP", "TRY", "JPY", "CHF", "EUR", "CAD", "AUD")

/** One row of the rates list. */
data class RateRow(val code: String, val rate: BigDecimal, val changePercent: BigDecimal?)

/**
 * What one unit of [base] buys today in every currency, with the change since the working day before.
 * Two live requests: the latest rates and the rates of the day before them.
 */
@Composable
fun RatesScreen(client: FrankfurterClient, base: String, onOpen: (Screen) -> Unit) {
    val load = rememberLoad(client, base) {
        val latest = client.latest(base)
        // For a Monday this asks for Sunday, and Frankfurter answers with Friday: the working day before.
        val previous = client.historical(latest.date.minusDays(1), base)
        latest to previous
    }
    Loaded(load.state, onRetry = load::retry, detail = { "rates of ${it.first.date}, compared with ${it.second.date}" }) { (latest, previous) ->
        RatesList(base, latest, rows(latest, previous), onOpen)
    }
}

private fun rows(latest: ExchangeRates, previous: ExchangeRates): List<RateRow> {
    val codes = latest.rates.keys.sortedWith(
        compareBy<String> { code -> FeaturedCurrencies.indexOf(code).let { if (it < 0) Int.MAX_VALUE else it } }.thenBy { it },
    )
    return codes.map { code ->
        val now = latest.requireRate(code)
        val before = previous.rate(code)
        val change = before?.takeIf { it.signum() != 0 }?.let {
            now.subtract(it).multiply(BigDecimal(100)).divide(it, 4, RoundingMode.HALF_EVEN)
        }
        RateRow(code, now, change)
    }
}

@Composable
private fun RatesList(base: String, latest: ExchangeRates, rows: List<RateRow>, onOpen: (Screen) -> Unit) {
    val locale = Locale.getDefault()
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    ScreenScaffold(scrollState = listState) { padding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                ListHeader(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                ) {
                    Text("1 $base buys", textAlign = TextAlign.Center)
                }
            }
            item {
                Text(
                    "${mediumDate(latest.date, locale)} · vs day before",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                )
            }
            items(rows, key = { it.code }) { row ->
                Card(
                    onClick = { onOpen(Screen.Chart(base, row.code)) },
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec),
                ) {
                    RateRowContent(row, locale)
                }
            }
        }
    }
}

@Composable
private fun RateRowContent(row: RateRow, locale: Locale) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CurrencyFlag(row.code, size = 22.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(row.code, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(
                Currencies.known[row.code] ?: MoneyFormat.displayName(row.code, locale),
                style = MaterialTheme.typography.bodyExtraSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(6.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                MoneyFormat.formatRate(row.rate, locale),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
            row.changePercent?.let { change ->
                Text(
                    MoneyFormat.formatPercent(change, locale),
                    style = MaterialTheme.typography.bodyExtraSmall,
                    color = when (change.directionAt2()) {
                        1 -> RiseColor
                        -1 -> FallColor
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                )
            }
        }
    }
}
