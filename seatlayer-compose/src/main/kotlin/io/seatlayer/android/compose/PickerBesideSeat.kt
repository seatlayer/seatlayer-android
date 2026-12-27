package io.seatlayer.android.compose

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.DpSize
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

/** How far from the middle of a seat, or of a [table] of that size, its card stands: [clear] from the chairs. */
private fun pickerSeatGap(table: IntSize?, gap: Int, clear: Int): IntSize = IntSize(
    width = max(gap, (table?.width ?: 0) / 2 + clear),
    height = max(gap, (table?.height ?: 0) / 2 + clear),
)

/**
 * Where a card of [card]'s size belongs on a [map] beside the seat [at].
 *
 * Over the seat, else under it, else at the side with more room and level with it:
 * [gap] from its centre and never nearer than [edge] to the map's own edge. The
 * middle of the map where nothing has room, and where the seat is not in the
 * picture at all.
 *
 * [table] is what a table takes of the map round [at]. Its card leaves the chairs free
 * as well, where the map has the room for that.
 */
internal fun pickerBesideSeat(
    card: IntSize,
    map: IntSize,
    at: Offset?,
    gap: Int,
    edge: Int,
    table: IntSize? = null,
): IntOffset {
    val middle = IntOffset(
        x = (map.width - card.width) / 2,
        y = max(0, (map.height - card.height) / 2),
    )
    if (at == null || !pickerPointInside(at, map)) return middle
    return pickerPlaceClearOf(card, map, at, pickerSeatGap(table, gap, edge), edge)
        // A table that fills the map: the card comes nearer to its chairs and to the
        // map's edge, and then only its middle is kept free.
        ?: table?.let { pickerPlaceClearOf(card, map, at, pickerSeatGap(it, gap, edge / 3), edge / 3) }
        ?: table?.let { pickerPlaceClearOf(card, map, at, IntSize(gap, gap), edge) }
        ?: middle
}

/** The place of [card] that leaves [clear] round [at] free, or null where the [map] has none. */
private fun pickerPlaceClearOf(card: IntSize, map: IntSize, at: Offset, clear: IntSize, edge: Int): IntOffset? {
    val left = max(edge, min((at.x - card.width / 2f).roundToInt(), map.width - edge - card.width))
    val over = (at.y - clear.height).roundToInt() - card.height
    if (over >= edge) return IntOffset(left, over)
    val under = (at.y + clear.height).roundToInt()
    if (under + card.height <= map.height - edge) return IntOffset(left, under)
    val aside = if (at.x <= map.width / 2f) at.x + clear.width else at.x - clear.width - card.width
    val side = aside.roundToInt()
    if (side < edge || side + card.width > map.width - edge) return null
    val level = min((at.y - card.height / 2f).roundToInt(), map.height - edge - card.height)
    return IntOffset(side, max(edge, level))
}

/**
 * How tall a card may be on a map [height] tall beside a seat [at] this point:
 * the larger of the rooms over and under the seat, so that it scrolls inside
 * rather than cover the seat. Null where that room is under [least], too little to
 * be of use, and the card keeps its own height and stands at the seat's side.
 *
 * At the side of a [table] with room for a card of [width] there, all of the map is free.
 */
internal fun pickerRoomBesideSeat(
    at: Offset?,
    map: IntSize,
    gap: Int,
    edge: Int,
    least: Int,
    table: IntSize? = null,
    width: Int = map.width,
): Int? {
    if (at == null || !pickerPointInside(at, map)) return null
    val clear = pickerSeatGap(table, gap, edge)
    if (table != null && max(at.x, map.width - at.x) - clear.width - edge >= width) {
        return map.height - edge * 2
    }
    val room = (max(at.y, map.height - at.y) - clear.height - edge).toInt()
    return when {
        room >= least -> room
        table != null -> pickerRoomBesideSeat(at, map, gap, edge, least)
        else -> null
    }
}

private fun pickerPointInside(at: Offset, map: IntSize): Boolean =
    at.x >= 0f && at.y >= 0f && at.x <= map.width && at.y <= map.height

/**
 * Places [content] beside the seat whose point [seat] gives, in the map's own
 * dp, and clear of a [table] of that size round it. The point is read while measuring and placing, so a card that follows a
 * moving map is not composed again.
 */
@Composable
internal fun PickerBesideSeat(
    seat: () -> Offset?,
    modifier: Modifier = Modifier,
    table: DpSize? = null,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier.fillMaxSize()) { measurables, constraints ->
        val edge = SeatLayerSizeTokens.CONFIRM_CARD_TOP_INSET.dp.roundToPx()
        val gap = SeatLayerSizeTokens.CONFIRM_CARD_WIDE_SEAT_GAP.dp.roundToPx()
        val map = IntSize(constraints.maxWidth, constraints.maxHeight)
        val chairs = table?.let { IntSize(it.width.roundToPx(), it.height.roundToPx()) }
        fun point() = seat()?.let { Offset(it.x.dp.toPx(), it.y.dp.toPx()) }
        val whole = max(0, constraints.maxHeight - edge * 2)
        val limit = pickerRoomBesideSeat(
            at = point(),
            map = map,
            gap = gap,
            edge = edge,
            least = SeatLayerSizeTokens.CONFIRM_CARD_WIDE_MIN_HEIGHT.dp.roundToPx(),
            table = chairs,
            width = SeatLayerSizeTokens.CONFIRM_CARD_WIDE_MAX_WIDTH.dp.roundToPx(),
        )
        val room = constraints.copy(
            minWidth = 0,
            minHeight = 0,
            maxWidth = max(0, constraints.maxWidth - edge * 2),
            maxHeight = min(whole, limit ?: whole),
        )
        val cards = measurables.map { it.measure(room) }
        layout(map.width, map.height) {
            val at = point()
            cards.forEach { card ->
                card.place(
                    pickerBesideSeat(
                        card = IntSize(card.width, card.height),
                        map = map,
                        at = at,
                        gap = gap,
                        edge = edge,
                        table = chairs,
                    ),
                )
            }
        }
    }
}
