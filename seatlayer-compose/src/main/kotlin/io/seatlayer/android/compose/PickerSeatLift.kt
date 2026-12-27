package io.seatlayer.android.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.seatlayer.android.seatOverCard3D
import kotlinx.coroutines.delay

/*
 * How the map gets out from under a card.
 *
 * The card has ONE home, the foot, at the same place for every seat, and nothing about
 * the pressed seat is read when it is placed. Keeping the seat and its card together is
 * then the map's job, done by a pan.
 *
 * The card used to move to the seat instead. On a tall phone that read badly:
 * the seat is a small ring inside a small hole in the glass, the card is at the
 * foot of the map, and the two halves of one question could be most of a screen
 * apart — so the buyer hunted for the seat they had just tapped, and the buttons
 * moved out from under the thumb that had just used them.
 */

/** How far the seat is asked to sit into the band the card leaves clear. */
internal const val SEATLAYER_SHEET_LIFT_FRACTION: Double = 0.48

/** Where the map is put back to when the card leaves. */
internal const val SEATLAYER_SHEET_RESTORE_FRACTION: Double = 0.5

/**
 * Pans the map until the seat [seatId] stands clear of a card that covers [band] of the
 * map from its foot.
 *
 * Re-asked the frame after the card is measured, again shortly after (the map
 * surface resizes a frame or two after layout), and after every snapshot the
 * runtime publishes, so a glide that lands with the card up is followed. A map the
 * buyer has dragged since stays where they put it. [onMoved] hears each pan, in dp.
 * In the scene ([immersive]) there is no map to pan: the view itself hears what the
 * card covers, and brings the seat out over it or looks from it at what stays free. It
 * is told anew when the buyer goes to the view from a seat or comes back from it.
 */
@Composable
internal fun PickerLiftOverCard(
    seatId: String,
    band: Dp,
    mapHeight: Dp,
    topInset: Dp,
    bottomInset: Dp,
    immersive: Boolean,
    onMoved: (Float) -> Unit = {},
) {
    val scope = LocalSeatLayerPickerScope.current
    val looking = scope.state.snapshot?.map?.view3DTargetSeatId != null
    LaunchedEffect(seatId, band, mapHeight, immersive, looking) {
        if (!immersive || band <= 0.dp) return@LaunchedEffect
        // Both hold still first.
        delay(SETTLED)
        // A view that stays where it is takes nothing from the buyer.
        runCatching { scope.controller.seatOverCard3D(seatId, band.value.toDouble()) }
    }
    LaunchedEffect(seatId, band, mapHeight, scope.state.snapshot?.revision, immersive) {
        if (immersive) return@LaunchedEffect
        val fraction = pickerCardLiftFraction(mapHeight, topInset, bottomInset, band)
            ?: return@LaunchedEffect
        listOf(0L, RE_ASK_EARLY, RE_ASK_LATE).forEach { wait ->
            if (wait > 0) delay(wait)
            val before = scope.state.presentation.seatLift?.dy ?: 0.0
            val after = runCatching {
                scope.controller.liftSeat(seatId, fraction)
            }.getOrNull() ?: return@forEach
            // `dy: 0` is the runtime saying the seat is already in place. It is
            // a normal answer, never an error.
            onMoved((after.dy - before).toFloat())
        }
    }
}

private const val SETTLED = 50L
private const val RE_ASK_EARLY = 350L
private const val RE_ASK_LATE = 450L

/**
 * Crossfaded to nothing and inert while a card is up.
 *
 * Faded rather than unmounted: a control that leaves the tree takes its space
 * with it, and the chrome around the map should not reflow because a question
 * was asked about one seat. Every touch is taken on the initial pass, so a
 * thumb already travelling towards a disc cannot press one on the way out.
 *
 * Under the card of a suite without a price the map stays live, so there the
 * touches go on to it and the controls take no more of them once they have faded.
 */
@Composable
internal fun Modifier.pickerFadeUnderCard(cardUp: Boolean): Modifier {
    val mapLive = LocalSeatLayerPickerScope.current.suiteOnCard != null
    val reducedMotion = pickerReducedMotion()
    val alpha by animateFloatAsState(
        targetValue = if (cardUp) 0f else 1f,
        // A buyer who has turned animations off, and a capture, both get the
        // settled end of the fade rather than a frame from the middle of it.
        animationSpec = if (reducedMotion) snap() else tween(SeatLayerMotionTokens.CROSSFADE),
        label = "seatlayer-map-controls-fade",
    )
    if (!mapLive) return this.alpha(alpha).pickerSwallowTouches(cardUp)
    return this.alpha(alpha).layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            if (alpha > 0f) placeable.place(0, 0)
        }
    }
}
