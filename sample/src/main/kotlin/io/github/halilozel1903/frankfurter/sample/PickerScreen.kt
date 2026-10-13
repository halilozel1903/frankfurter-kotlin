package io.github.halilozel1903.frankfurter.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListSubHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import io.github.halilozel1903.frankfurter.FrankfurterClient
import io.github.halilozel1903.frankfurter.compose.CurrencyFlag
import io.github.halilozel1903.frankfurter.compose.rememberCurrencies

/** Currencies offered at the top of the picker. */
val PopularCurrencies: List<String> = listOf("EUR", "USD", "TRY", "GBP", "JPY", "CHF")

/**
 * Picks the "from" or "to" currency of the converter from Frankfurter's live currency list: popular ones first,
 * then all of them by code. The current choice is highlighted.
 */
@Composable
fun PickerScreen(client: FrankfurterClient, target: PickerTarget, selected: String, onPicked: (String) -> Unit) {
    val currencies = rememberCurrencies(client)
    Loaded(currencies.state, onRetry = currencies::retry, detail = { "${it.size} currencies" }) { names ->
        val popular = PopularCurrencies.filter { it in names }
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
                        Text(if (target == PickerTarget.From) "Convert from" else "Convert to")
                    }
                }
                items(popular, key = { "popular-$it" }) { code ->
                    CurrencyChoice(
                        code = code,
                        name = names.getValue(code),
                        selected = code == selected,
                        onClick = { onPicked(code) },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                    )
                }
                item {
                    ListSubHeader(
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                        label = { Text("All ${names.size} currencies") },
                    )
                }
                items(names.keys.toList(), key = { "all-$it" }) { code ->
                    CurrencyChoice(
                        code = code,
                        name = names.getValue(code),
                        selected = code == selected,
                        onClick = { onPicked(code) },
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
                        transformation = SurfaceTransformation(spec),
                    )
                }
            }
        }
    }
}

@Composable
private fun CurrencyChoice(
    code: String,
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    transformation: SurfaceTransformation,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        transformation = transformation,
        colors = if (selected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
        icon = { CurrencyFlag(code, size = 24.dp) },
        label = { Text(code) },
        secondaryLabel = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    )
}
