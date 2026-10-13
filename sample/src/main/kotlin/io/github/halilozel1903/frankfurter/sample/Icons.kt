package io.github.halilozel1903.frankfurter.sample

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap

/** Small drawn icons, so the sample needs no icon library. */
@Composable
fun SwapIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val stroke = s * 0.1f
        // Down arrow on the left, up arrow on the right.
        drawLine(color, Offset(s * 0.34f, s * 0.18f), Offset(s * 0.34f, s * 0.82f), stroke, StrokeCap.Round)
        drawLine(color, Offset(s * 0.34f, s * 0.82f), Offset(s * 0.16f, s * 0.62f), stroke, StrokeCap.Round)
        drawLine(color, Offset(s * 0.34f, s * 0.82f), Offset(s * 0.52f, s * 0.62f), stroke, StrokeCap.Round)
        drawLine(color, Offset(s * 0.66f, s * 0.82f), Offset(s * 0.66f, s * 0.18f), stroke, StrokeCap.Round)
        drawLine(color, Offset(s * 0.66f, s * 0.18f), Offset(s * 0.48f, s * 0.38f), stroke, StrokeCap.Round)
        drawLine(color, Offset(s * 0.66f, s * 0.18f), Offset(s * 0.84f, s * 0.38f), stroke, StrokeCap.Round)
    }
}

@Composable
fun MinusIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        drawLine(color, Offset(s * 0.2f, s * 0.5f), Offset(s * 0.8f, s * 0.5f), s * 0.12f, StrokeCap.Round)
    }
}

@Composable
fun PlusIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        drawLine(color, Offset(s * 0.2f, s * 0.5f), Offset(s * 0.8f, s * 0.5f), s * 0.12f, StrokeCap.Round)
        drawLine(color, Offset(s * 0.5f, s * 0.2f), Offset(s * 0.5f, s * 0.8f), s * 0.12f, StrokeCap.Round)
    }
}

@Composable
fun ChartIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val stroke = s * 0.1f
        val points = listOf(
            Offset(s * 0.12f, s * 0.72f),
            Offset(s * 0.38f, s * 0.46f),
            Offset(s * 0.58f, s * 0.62f),
            Offset(s * 0.88f, s * 0.26f),
        )
        points.zipWithNext { a, b -> drawLine(color, a, b, stroke, StrokeCap.Round) }
    }
}

@Composable
fun ListIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val stroke = s * 0.1f
        for (y in listOf(0.26f, 0.5f, 0.74f)) {
            drawCircle(color, radius = stroke * 0.7f, center = Offset(s * 0.18f, s * y))
            drawLine(color, Offset(s * 0.36f, s * y), Offset(s * 0.86f, s * y), stroke, StrokeCap.Round)
        }
    }
}
