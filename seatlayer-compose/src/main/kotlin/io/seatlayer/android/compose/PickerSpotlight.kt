package io.seatlayer.android.compose

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import io.seatlayer.android.SeatLayerPickerSelectedSeat

/*
 * The map behind glass, with a hole in it.
 *
 * The card rests over a map that was otherwise fully legible, so the moment of
 * decision competed with several thousand other seats. The veil quiets the map;
 * the hole is what makes it a spotlight rather than a curtain — the buyer is
 * being asked about ONE seat and can still see it. The feather is what stops the
 * hole reading as a drawn circle.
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
 * A runtime that reports no screen point gets the same card over flat glass,
 * which is a correct state rather than a degraded one.
 */
@Composable
internal fun SeatLayerSpotlightGlass(
    seat: SeatLayerPickerSelectedSeat,
    anchorDy: Float,
    modifier: Modifier = Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    val density = LocalDensity.current
    // A host that wants a flat wash over the whole map names its own colour.
    // The map is a web view that nothing here can blur, so the veil takes the
    // strength the design source gives a veil that stands alone.
    val veil = scope.styles.scrimColor
        ?: Color.Black.copy(alpha = SeatLayerOpacityTokens.CONFIRM_SCRIM_FLAT)
    // Read only while drawing: a point every camera frame redraws the glass
    // and recomposes nothing.
    val focusPoint = scope.stateHolder.focusPoint.collectAsState()
    Canvas(
        modifier
            .clearAndSetSemantics { }
            // The hole is punched out of the veil rather than painted over it,
            // so what shows through is the map itself at full strength.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        drawRect(veil)
        val point = seatLayerSpotlightCentre(seat, anchorDy, focusPoint.value) ?: return@Canvas
        val clear = with(density) { SeatLayerSizeTokens.CONFIRM_SCRIM_CLEAR_RADIUS.dp.toPx() }
        val feather = with(density) {
            SeatLayerSizeTokens.CONFIRM_SCRIM_FEATHER_RADIUS.dp.toPx()
        }
        // The seat's point arrives in the map's own CSS pixels, which are this
        // platform's density-independent pixels.
        val centre = with(density) { Offset(point.x.dp.toPx(), point.y.dp.toPx()) }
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
 * Where the hole goes, in the map's CSS pixels, or null for flat glass.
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
