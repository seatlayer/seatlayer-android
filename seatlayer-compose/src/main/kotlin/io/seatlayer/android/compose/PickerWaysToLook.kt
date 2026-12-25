package io.seatlayer.android.compose

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/*
 * The ways to look at a place before answering its card. A card offers one of them.
 */

/** Whether this event shows the view from a seat, and the app lets it. */
internal val SeatLayerPickerScope.offersSeatView: Boolean
    get() = options.enableSeatView && controller.supportsSeatView &&
        state.snapshot?.capabilities?.contains("seatView") == true

/** Whether this event can be seen in 3D, and the app lets it. */
internal val SeatLayerPickerScope.offersVenue3D: Boolean
    get() = options.enable3D && controller.supportsVenue3D &&
        state.snapshot?.capabilities?.contains("venue3d") == true

/** Flies to the seat [seatId] in 3D. */
internal fun SeatLayerPickerScope.lookAround(seatId: String, coroutineScope: CoroutineScope) {
    coroutineScope.launch { performAction { controller.showSeatIn3D(seatId) } }
}

/** Opens the view from the seat [seatId]. */
internal fun SeatLayerPickerScope.lookFrom(seatId: String, coroutineScope: CoroutineScope) {
    coroutineScope.launch {
        if (performActionResult { controller.openSeatView(seatId) }) callbacks.onSeatViewOpened(seatId)
    }
}

/** "Look around", which goes to the seat in 3D. A null [onClick] is a busy picker. */
internal fun SeatLayerPickerStrings.aroundLook(onClick: (() -> Unit)?): PickerCardLook =
    PickerCardLook(
        glyph = SeatLayerPickerGlyph.Cube,
        label = lookAround,
        spoken = lookAround,
        onClick = onClick,
    )

/** "View from here", which opens the view from the seat. A null [onClick] is a busy picker. */
internal fun SeatLayerPickerStrings.fromHereLook(onClick: (() -> Unit)?): PickerCardLook =
    PickerCardLook(
        glyph = SeatLayerPickerGlyph.Eye,
        label = viewFromHere,
        spoken = viewFromThisSeat,
        onClick = onClick,
    )
