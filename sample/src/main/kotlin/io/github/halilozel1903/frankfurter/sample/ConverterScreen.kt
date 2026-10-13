package io.github.halilozel1903.frankfurter.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.FilledTonalIconButton
import androidx.wear.compose.material3.LocalContentColor
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import io.github.halilozel1903.frankfurter.FrankfurterClient
import io.github.halilozel1903.frankfurter.compose.CurrencyFlag
import io.github.halilozel1903.frankfurter.compose.rememberLoad
import io.github.halilozel1903.frankfurter.money.CurrencySymbol
import io.github.halilozel1903.frankfurter.money.Money
import io.github.halilozel1903.frankfurter.money.MoneyFormat
import java.util.Locale

/**
 * The converter: the amount in the "from" currency, the - / swap / + controls and the result in the "to"
 * currency with the rate it used, then links to the chart and the rates list. Tapping a currency opens the picker.
 * The pair's rate is loaded once; changing the amount converts locally with exact decimals.
 */
@Composable
fun ConverterScreen(
    client: FrankfurterClient,
    state: ConverterState,
    names: Map<String, String>,
    onPick: (PickerTarget) -> Unit,
    onOpen: (Screen) -> Unit,
) {
    val from = state.from
    val to = state.to
    val rates = rememberLoad(client, from, to) { client.latest(base = from, symbols = listOf(to)) }
    Loaded(rates.state, onRetry = rates::retry, detail = { "rates of ${it.date}" }) { latest ->
        val locale = Locale.getDefault()
        val source = Money(state.amount, from)
        val result = latest.convert(source, to)
        val rate = latest.crossRate(from, to)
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
                    CurrencyButton(
                        code = from,
                        detail = names[from]?.let { "$from · $it" } ?: from,
                        value = MoneyFormat.format(source, locale, CurrencySymbol.Narrow),
                        filled = false,
                        onClick = { onPick(PickerTarget.From) },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                    )
                }
                item {
                    AmountControls(state)
                }
                item {
                    CurrencyButton(
                        code = to,
                        // The rate sits under the result, so the first screen holds the whole conversion.
                        detail = "1 $from = ${MoneyFormat.formatRate(rate, locale)} $to",
                        value = MoneyFormat.format(result, locale, CurrencySymbol.Narrow),
                        filled = true,
                        onClick = { onPick(PickerTarget.To) },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                    )
                }
                item {
                    Button(
                        onClick = { onOpen(Screen.Chart(from, to)) },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        icon = { ChartIcon(LocalContentColor.current, Modifier.size(20.dp)) },
                        label = { Text("30-day chart") },
                        secondaryLabel = { Text("$from → $to") },
                    )
                }
                item {
                    Button(
                        onClick = { onOpen(Screen.Rates(from)) },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        icon = { ListIcon(LocalContentColor.current, Modifier.size(20.dp)) },
                        label = { Text("All rates") },
                        secondaryLabel = { Text("Today's $from rates") },
                    )
                }
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "Rates of ${shortDate(latest.date, locale)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            "by Frankfurter",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

/** A currency with its flag, an amount in it and a detail line. */
@Composable
private fun CurrencyButton(
    code: String,
    detail: String,
    value: String,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    transformation: SurfaceTransformation,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        transformation = transformation,
        colors = if (filled) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
        icon = { CurrencyFlag(code, size = 26.dp) },
        label = {
            Text(
                value,
                // Long results (rupiah, won) get a smaller size instead of being cut off.
                style = if (value.length > 11) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        secondaryLabel = {
            Text(
                detail,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

/** - (smaller amount), swap and + (larger amount). */
@Composable
private fun AmountControls(state: ConverterState) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalIconButton(
            onClick = state::decrease,
            enabled = state.canDecrease,
            modifier = Modifier.size(40.dp).semantics { contentDescription = "Smaller amount" },
        ) {
            MinusIcon(LocalContentColor.current, Modifier.size(18.dp))
        }
        FilledIconButton(
            onClick = state::swap,
            modifier = Modifier.size(46.dp).semantics { contentDescription = "Swap currencies" },
        ) {
            SwapIcon(LocalContentColor.current, Modifier.size(22.dp))
        }
        FilledTonalIconButton(
            onClick = state::increase,
            enabled = state.canIncrease,
            modifier = Modifier.size(40.dp).semantics { contentDescription = "Larger amount" },
        ) {
            PlusIcon(LocalContentColor.current, Modifier.size(18.dp))
        }
    }
}
