package io.seatlayer.android.compose

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * Where the wide layout's seat card stands: beside the seat it asks about, so the
 * seat, its row and the card are read together and the seat is never covered.
 */

/**
 * Where a card of [card]'s size belongs on a [map] beside the seat [at].
 *
 * Over the seat, else under it, [gap] from its centre and never nearer than
 * [edge] to the map's own edge. The middle of the map where neither has room, and
 * where the seat is not in the picture at all.
 */
internal fun pickerBesideSeat(
    card: IntSize,
    map: IntSize,
    at: Offset?,
    gap: Int,
    edge: Int,
): IntOffset {
    val middle = IntOffset(
        x = (map.width - card.width) / 2,
        y = max(0, (map.height - card.height) / 2),
    )
    if (at == null || !pickerPointInside(at, map)) return middle
    val left = max(edge, min((at.x - card.width / 2f).roundToInt(), map.width - edge - card.width))
    val over = (at.y - gap).roundToInt() - card.height
    if (over >= edge) return IntOffset(left, over)
    val under = (at.y + gap).roundToInt()
    if (under + card.height <= map.height - edge) return IntOffset(left, under)
    return middle
}

private fun pickerPointInside(at: Offset, map: IntSize): Boolean =
    at.x >= 0f && at.y >= 0f && at.x <= map.width && at.y <= map.height

/**
 * Places [content] beside the seat whose point [seat] gives, in the map's own
 * dp. The point is read while placing, so a card that follows a moving map is
 * moved and not composed again.
 */
@Composable
internal fun PickerBesideSeat(
    seat: () -> Offset?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier.fillMaxSize()) { measurables, constraints ->
        val edge = SeatLayerSizeTokens.CONFIRM_CARD_TOP_INSET.dp.roundToPx()
        val room = constraints.copy(
            minWidth = 0,
            minHeight = 0,
            maxWidth = max(0, constraints.maxWidth - edge * 2),
            maxHeight = max(0, constraints.maxHeight - edge * 2),
        )
        val cards = measurables.map { it.measure(room) }
        val map = IntSize(constraints.maxWidth, constraints.maxHeight)
        layout(map.width, map.height) {
            val at = seat()?.let { Offset(it.x.dp.toPx(), it.y.dp.toPx()) }
            cards.forEach { card ->
                card.place(
                    pickerBesideSeat(
                        card = IntSize(card.width, card.height),
                        map = map,
                        at = at,
                        gap = SeatLayerSizeTokens.CONFIRM_CARD_WIDE_SEAT_GAP.dp.roundToPx(),
                        edge = edge,
                    ),
                )
            }
        }
    }
}
