package io.github.halilozel1903.frankfurter.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.halilozel1903.frankfurter.Currencies

/**
 * The flag of [currency] as an emoji (the EU flag for EUR), centered in a [size] box. Codes without a country flag
 * (like `XAU`) show the code in a circle of [fallbackColor] instead. Decorative: screen readers skip it, so put
 * the currency's name or code next to it.
 */
@Composable
public fun CurrencyFlag(
    currency: String,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    fallbackColor: Color = Color(0xFF39445A),
    fallbackTextColor: Color = Color.White,
) {
    val flag = Currencies.flag(currency)
    // Sized from the box in dp, so large font settings do not push the emoji out of it.
    val (flagSize, codeSize) = with(LocalDensity.current) { (size * 0.78f).toSp() to (size * 0.3f).toSp() }
    Box(modifier.size(size).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        if (flag.isNotEmpty()) {
            BasicText(
                text = flag,
                style = TextStyle(fontSize = flagSize, lineHeight = flagSize, textAlign = TextAlign.Center),
                maxLines = 1,
            )
        } else {
            Box(Modifier.size(size).background(fallbackColor, CircleShape), contentAlignment = Alignment.Center) {
                BasicText(
                    text = currency.uppercase().take(3),
                    style = TextStyle(
                        color = fallbackTextColor,
                        fontSize = codeSize,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}
