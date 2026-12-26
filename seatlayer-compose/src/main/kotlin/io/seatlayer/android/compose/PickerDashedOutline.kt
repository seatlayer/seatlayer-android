package io.seatlayer.android.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/*
 * The dashed hairline of a ticket that nobody keeps for the buyer yet.
 */

/** A dashed hairline inside the edge of a box with corners of [radius]. */
internal fun Modifier.pickerDashedOutline(color: Color, radius: Dp): Modifier = drawWithCache {
    val line = 1.dp.toPx()
    val outline = Path().apply {
        addRoundRect(
            RoundRect(
                Rect(Offset(line / 2, line / 2), Size(size.width - line, size.height - line)),
                CornerRadius(radius.toPx() - line / 2),
            ),
        )
    }
    val length = PathMeasure().apply { setPath(outline, true) }.length
    val stroke = Stroke(line, pathEffect = pickerDashes(length))
    onDrawWithContent {
        drawContent()
        drawPath(outline, color, style = stroke)
    }
}

/** A dashed hairline from side to side. */
@Composable
internal fun PickerDashedLine(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(1.dp)) {
        val middle = size.height / 2
        drawLine(
            color = color,
            start = Offset(0f, middle),
            end = Offset(size.width, middle),
            strokeWidth = size.height,
            pathEffect = pickerDashes(size.width),
        )
    }
}

/**
 * Whole dashes along a line of [length], so that round a box the last one and
 * the first one do not meet in the middle of a dash.
 */
private fun Density.pickerDashes(length: Float): PathEffect {
    val step = (DASH + GAP).dp.toPx()
    val fitted = length / (length / step).roundToInt().coerceAtLeast(1)
    val dash = fitted * DASH / (DASH + GAP)
    return PathEffect.dashPathEffect(floatArrayOf(dash, fitted - dash))
}

/** A dash and the gap after it, in points. */
private const val DASH = 3f
private const val GAP = 2f
