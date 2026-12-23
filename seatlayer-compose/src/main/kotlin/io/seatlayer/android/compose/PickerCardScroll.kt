package io.seatlayer.android.compose

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.min

/** Whether what [scroll] moves is taller than its room. False until it is measured. */
internal fun pickerOverflows(scroll: ScrollState): Boolean =
    scroll.maxValue in 1 until Int.MAX_VALUE

/** How tall the fade is at the foot of a list [height] tall, where a full one is [full]. */
internal fun pickerScrollFade(height: Float, full: Float): Float = min(full, height * FADE_SHARE)

/**
 * A seat card's notes and ticket types: whole where they fit, else a list that
 * scrolls and fades into [ground], the card's own colour, for as long as more
 * follows. Without the fade a list cut exactly between two rows looks complete.
 */
@Composable
internal fun PickerCardScroll(
    scroll: ScrollState,
    ground: Color,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .drawWithContent {
                drawContent()
                if (!pickerOverflows(scroll) || !scroll.canScrollForward) return@drawWithContent
                val fade = pickerScrollFade(size.height, FADE_HEIGHT.toPx())
                val top = size.height - fade
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(ground.copy(alpha = 0f), ground),
                        startY = top,
                        endY = size.height,
                    ),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, fade),
                )
            }
            .verticalScroll(scroll),
        content = content,
    )
}

private val FADE_HEIGHT = 18.dp

/** The most of a very short list the fade may take, so its last row stays readable. */
private const val FADE_SHARE = 0.3f
