package io.seatlayer.android.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import io.seatlayer.android.SeatLayerPickerFocusPoint
import io.seatlayer.android.SeatLayerPickerScreenPoint
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import kotlin.math.hypot

/*
 * The map behind glass, with a hole in it.
 *
 * The card rests over a map that was otherwise fully legible, so the moment of
 * decision competed with several thousand other seats. The veil quiets the map;
 * the hole is what makes it a spotlight rather than a curtain — the buyer is
 * being asked about ONE seat, or a few beside each other, and can still see
 * them. The feather is what stops the hole reading as a drawn circle.
 */

/**
 * The glass over the map while a card is up.
 *
 * The hole is cut at the seat's reported screen point PLUS the pan standing
 * over that snapshot, and that second half is easy to lose: the point is
 * computed when the runtime BUILDS a snapshot, and a camera pan publishes none,
 * so the reported point is where the seat sat BEFORE the lift. Cutting at the
 * reported point alone lands the hole one band below the seat, showing its
 * neighbours while the seat itself stays under the veil.
 *
 * A runtime with `seat-focus-point-v1` reports where the focused seat is on
 * every camera frame, whoever moved the camera, and the hole is cut there; the
 * sum above stands until its first point, and on runtimes without it.
 *
 * With more than one seat in [asked] the hole is one circle over all of them:
 * its middle moves off [seat], and it grows by what they spread. The camera only
 * pans while a card is up, so what the snapshot says of the seats' places beside
 * each other holds while the point above moves.
 *
 * A runtime that reports no screen point gets the same card over flat glass,
 * which is a correct state rather than a degraded one.
 */
@Composable
internal fun SeatLayerSpotlightGlass(
    seat: SeatLayerPickerSelectedSeat,
    asked: List<SeatLayerPickerSelectedSeat>,
    anchorDy: Float,
    modifier: Modifier = Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    val density = LocalDensity.current
    val veil = scope.cardVeil()
    // Read only while drawing: a point every camera frame redraws the glass
    // and recomposes nothing.
    val focusPoint = scope.stateHolder.focusPoint.collectAsState()
    // The light of another seat's card starts at that seat, not on its way from this one.
    val reach = key(seat.id) {
        rememberSpotlightReach(
            seatLayerSpotlightReach(
                pressed = asked.firstOrNull { it.id == seat.id }?.screenPoint,
                asked = asked.map { it.screenPoint },
                table = seat.isTableSoldAsOne,
            ),
        )
    }
    Canvas(
        modifier
            .clearAndSetSemantics { }
            // The hole is punched out of the veil rather than painted over it,
            // so what shows through is the map itself at full strength.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        drawRect(veil)
        val point = seatLayerSpotlightCentre(seat, anchorDy, focusPoint.value) ?: return@Canvas
        val (offset, spread) = reach()
        // Both radii grow by the same, so the soft edge keeps its width.
        val clear = with(density) {
            (SeatLayerSizeTokens.CONFIRM_SCRIM_CLEAR_RADIUS + spread).dp.toPx()
        }
        val feather = with(density) {
            (SeatLayerSizeTokens.CONFIRM_SCRIM_FEATHER_RADIUS + spread).dp.toPx()
        }
        // The seats' points arrive in the map's own CSS pixels, which are this
        // platform's density-independent pixels.
        val middle = point + offset
        val centre = with(density) { Offset(middle.x.dp.toPx(), middle.y.dp.toPx()) }
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to Color.Black,
                    (clear / feather).coerceIn(0f, 1f) to Color.Black,
                    1f to Color.Transparent,
                ),
                center = centre,
                radius = feather,
            ),
            radius = feather,
            center = centre,
            blendMode = BlendMode.DstOut,
        )
    }
}

/**
 * The colour of the veil behind a card on a phone.
 *
 * A host that wants a flat wash over the whole map names its own colour. The map is a
 * web view that nothing here can blur, so the veil takes the strength the design source
 * gives a veil that stands alone.
 */
internal fun SeatLayerPickerScope.cardVeil(): Color =
    styles.scrimColor ?: Color.Black.copy(alpha = SeatLayerOpacityTokens.CONFIRM_SCRIM_FLAT)

/** How the light over all the asked seats differs from the one over the pressed seat alone. */
internal data class PickerSpotlightReach(
    /** From the pressed seat to the middle of the light, in the map's CSS pixels. */
    val offset: Offset,
    /** How much wider the light is on every side, in the same pixels. */
    val spread: Float,
)

/**
 * The light over the seats that stand at [asked], one of them the [pressed] one.
 *
 * Its middle is that of the box around them, and it reaches the farthest of them. A seat
 * without a point is left out; without the pressed seat's there is nothing to measure
 * from, and the light stays that of one seat. A [table] that is sold as one stands round
 * its point, with its chairs.
 */
internal fun seatLayerSpotlightReach(
    pressed: SeatLayerPickerScreenPoint?,
    asked: List<SeatLayerPickerScreenPoint?>,
    table: Boolean = false,
): PickerSpotlightReach {
    if (pressed == null) return PickerSpotlightReach(Offset.Zero, 0f)
    if (table) return PickerSpotlightReach(Offset.Zero, SeatLayerSizeTokens.CONFIRM_TABLE_LIGHT)
    val points = asked.filterNotNull() + pressed
    val middleX = (points.minOf { it.x } + points.maxOf { it.x }) / 2
    val middleY = (points.minOf { it.y } + points.maxOf { it.y }) / 2
    return PickerSpotlightReach(
        offset = Offset((middleX - pressed.x).toFloat(), (middleY - pressed.y).toFloat()),
        spread = points.maxOf { hypot(it.x - middleX, it.y - middleY) }.toFloat(),
    )
}

/**
 * [reach], and after a change the way there from the one before. It is read while drawing,
 * so the way there recomposes nothing.
 */
@Composable
private fun rememberSpotlightReach(reach: PickerSpotlightReach): () -> PickerSpotlightReach {
    val motion = if (pickerReducedMotion()) snap<Float>() else tween<Float>(SeatLayerMotionTokens.POP)
    val x = animateFloatAsState(reach.offset.x, motion, label = "seatlayer-spotlight-x")
    val y = animateFloatAsState(reach.offset.y, motion, label = "seatlayer-spotlight-y")
    val spread = animateFloatAsState(reach.spread, motion, label = "seatlayer-spotlight-spread")
    return { PickerSpotlightReach(Offset(x.value, y.value), spread.value) }
}

/**
 * Where the hole of one seat goes, in the map's CSS pixels, or null for flat glass.
 *
 * The runtime's newest point for this seat, else the seat's snapshot point plus
 * the pan standing over that snapshot. A point for another seat is another
 * card's.
 */
internal fun seatLayerSpotlightCentre(
    seat: SeatLayerPickerSelectedSeat,
    anchorDy: Float,
    focusPoint: SeatLayerPickerFocusPoint?,
): Offset? {
    focusPoint?.takeIf { it.seatId == seat.id }?.let {
        return Offset(it.point.x.toFloat(), it.point.y.toFloat())
    }
    val point = seat.screenPoint ?: return null
    return Offset(point.x.toFloat(), point.y.toFloat() + anchorDy)
}
