package io.github.halilozel1903.frankfurter.compose

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.halilozel1903.frankfurter.model.RatePoint

/** Colors and sizes of a [RateChart]. */
@Immutable
public data class RateChartStyle(
    /** The rate line. */
    val lineColor: Color = Color(0xFF7FD4FF),
    /** The area under the line fades from this color at the line to transparent at the bottom. */
    val fillColor: Color = lineColor.copy(alpha = 0.35f),
    /** Width of the rate line. */
    val lineWidth: Dp = 2.dp,
    /** A dot on the newest rate; `Color.Unspecified` hides it. */
    val lastPointColor: Color = lineColor,
    /** Radius of the dot on the newest rate. */
    val lastPointRadius: Dp = 3.5.dp,
    /** A dashed line at the first rate, to see the change at a glance; `Color.Unspecified` hides it. */
    val baselineColor: Color = Color.Unspecified,
    /** Small dots on the lowest and highest rate; `Color.Unspecified` hides them. */
    val extremesColor: Color = Color.Unspecified,
    /** Empty space above the highest and below the lowest rate, as a share of the range. */
    val verticalPadding: Float = 0.12f,
)

/**
 * A line chart of [points] (from [io.github.halilozel1903.frankfurter.model.TimeSeries.series] or
 * [io.github.halilozel1903.frankfurter.model.TimeSeries.crossSeries]), oldest on the left. Working days are spaced
 * evenly, so weekends do not leave gaps. Sized by [modifier]; give it a height.
 *
 * ```kotlin
 * val usd = series.series("USD")
 * RateChart(usd, Modifier.fillMaxWidth().height(72.dp), contentDescription = "EUR to USD, last 30 days")
 * ```
 */
@Composable
public fun RateChart(
    points: List<RatePoint>,
    modifier: Modifier = Modifier,
    style: RateChartStyle = RateChartStyle(),
    contentDescription: String? = null,
) {
    // Doubles are fine for drawing; the data itself stays exact.
    val values = remember(points) { points.map { it.rate.toDouble() } }
    val semantics = if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier
    Canvas(modifier.then(semantics)) {
        if (values.isEmpty()) return@Canvas
        val geometry = ChartGeometry(values, size.width, size.height, style.verticalPadding, style.lastPointRadius.toPx() + style.lineWidth.toPx())
        val offsets = values.indices.map { geometry.offset(it) }

        if (offsets.size >= 2) {
            val line = Path().apply {
                moveTo(offsets.first().x, offsets.first().y)
                for (offset in offsets.drop(1)) lineTo(offset.x, offset.y)
            }
            if (style.fillColor != Color.Unspecified) {
                val area = Path().apply {
                    addPath(line)
                    lineTo(offsets.last().x, size.height)
                    lineTo(offsets.first().x, size.height)
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(style.fillColor, style.fillColor.copy(alpha = 0f))))
            }
            if (style.baselineColor != Color.Unspecified) {
                val y = offsets.first().y
                drawLine(
                    color = style.baselineColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
                )
            }
            drawPath(
                line,
                color = style.lineColor,
                style = Stroke(width = style.lineWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            if (style.extremesColor != Color.Unspecified) {
                drawDot(offsets[values.indexOf(values.max())], style.extremesColor, 2.5.dp.toPx())
                drawDot(offsets[values.indexOf(values.min())], style.extremesColor, 2.5.dp.toPx())
            }
        }
        if (style.lastPointColor != Color.Unspecified) {
            val last = offsets.last()
            drawDot(last, style.lastPointColor.copy(alpha = 0.3f), style.lastPointRadius.toPx() * 2f)
            drawDot(last, style.lastPointColor, style.lastPointRadius.toPx())
        }
    }
}

private fun DrawScope.drawDot(center: Offset, color: Color, radius: Float) {
    drawCircle(color = color, radius = radius, center = center)
}

/** Maps rate indices and values to pixels: evenly spaced on x, min..max (with padding) on y. */
internal class ChartGeometry(
    private val values: List<Double>,
    private val width: Float,
    private val height: Float,
    verticalPadding: Float,
    /** Keeps the line and the end dot inside the canvas. */
    private val inset: Float,
) {
    private val min = values.min()
    private val max = values.max()
    private val span = (max - min).takeIf { it > 0.0 } ?: 1.0
    private val low = min - span * verticalPadding
    private val high = max + span * verticalPadding

    fun x(index: Int): Float {
        if (values.size < 2) return width / 2f
        val usable = (width - 2 * inset).coerceAtLeast(1f)
        return inset + usable * index / (values.size - 1)
    }

    fun y(value: Double): Float {
        if (max == min) return height / 2f
        val usable = (height - 2 * inset).coerceAtLeast(1f)
        return inset + usable * (1f - ((value - low) / (high - low)).toFloat())
    }

    fun offset(index: Int): Offset = Offset(x(index), y(values[index]))
}
