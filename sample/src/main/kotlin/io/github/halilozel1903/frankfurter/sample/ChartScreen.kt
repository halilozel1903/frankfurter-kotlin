package io.github.halilozel1903.frankfurter.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import io.github.halilozel1903.frankfurter.FrankfurterClient
import io.github.halilozel1903.frankfurter.compose.LoadState
import io.github.halilozel1903.frankfurter.compose.RateChart
import io.github.halilozel1903.frankfurter.compose.RateChartStyle
import io.github.halilozel1903.frankfurter.compose.rememberLoad
import io.github.halilozel1903.frankfurter.model.RatePoint
import io.github.halilozel1903.frankfurter.model.toChange
import io.github.halilozel1903.frankfurter.money.MoneyFormat
import java.util.Locale

/** How many days the chart covers. */
const val CHART_DAYS = 30

/**
 * The last [CHART_DAYS] days of [from] -> [to]: the newest rate, the change over the period, a line chart and the
 * period's low and high. One live time series request with base [from] and symbol [to].
 *
 * The screen does not scroll, so everything is sized from the screen's diameter and kept inside the circle
 * (below the time at the top, above the bottom edge).
 */
@Composable
fun ChartScreen(client: FrankfurterClient, from: String, to: String) {
    val load = rememberLoad(client, from, to) { client.lastDays(CHART_DAYS, base = from, symbols = listOf(to)) }
    // Fewer than two days cannot make a chart: that counts as a failure (also for the screenshot script).
    val state = load.state.let { state ->
        if (state is LoadState.Success && state.value.series(to).size < 2) {
            LoadState.Failure(IllegalStateException("Not enough $from → $to rates in the last $CHART_DAYS days."))
        } else {
            state
        }
    }
    Loaded(state, onRetry = load::retry, detail = { "${it.rates.size} days, ${it.startDate}..${it.endDate}" }) { series ->
        PairChart(from, to, series.series(to))
    }
}

@Composable
private fun PairChart(from: String, to: String, points: List<RatePoint>) {
    val locale = Locale.getDefault()
    val change = requireNotNull(points.toChange())
    val low = points.minBy { it.rate }
    val high = points.maxBy { it.rate }
    val direction = change.percent.directionAt2()
    val trendColor = when (direction) {
        1 -> RiseColor
        -1 -> FallColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    ScreenScaffold {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val diameter = minOf(maxWidth, maxHeight)
            // Small round watches (about 192 dp) have no room for the low / high line.
            val compact = diameter < 210.dp
            Column(
                // The top padding keeps the title clear of the time text.
                Modifier.padding(top = diameter * 0.1f, bottom = diameter * 0.04f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    "$from → $to",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    MoneyFormat.formatRate(change.last.rate, locale),
                    style = MaterialTheme.typography.displaySmall,
                    maxLines = 1,
                )
                Text(
                    "${MoneyFormat.formatPercent(change.percent, locale)} · $CHART_DAYS days",
                    style = MaterialTheme.typography.labelSmall,
                    color = trendColor,
                )
                RateChart(
                    points = points,
                    modifier = Modifier
                        .padding(top = 6.dp, bottom = 4.dp)
                        .width(diameter * 0.68f)
                        .height(diameter * if (compact) 0.2f else 0.24f),
                    style = RateChartStyle(
                        lineColor = MaterialTheme.colorScheme.primary,
                        baselineColor = MaterialTheme.colorScheme.outline,
                        extremesColor = MaterialTheme.colorScheme.secondary,
                    ),
                    contentDescription = "$from to $to over $CHART_DAYS days, from " +
                        "${MoneyFormat.formatRate(change.first.rate, locale)} to ${MoneyFormat.formatRate(change.last.rate, locale)}",
                )
                if (!compact) {
                    Text(
                        "Low ${MoneyFormat.formatRate(low.rate, locale)} · High ${MoneyFormat.formatRate(high.rate, locale)}",
                        style = MaterialTheme.typography.bodyExtraSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
                Text(
                    "${dayMonth(change.first.date, locale)} – ${dayMonth(change.last.date, locale)}",
                    style = MaterialTheme.typography.bodyExtraSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}
