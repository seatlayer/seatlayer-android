package io.seatlayer.android

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/*
 * Where the focused seat is on screen, as the runtime reports it.
 *
 * `selection[].screenPoint` is computed when a snapshot is built, and the page
 * moves its map without building one: the card's own lift, a re-frame after a
 * resize or new insets, a glide still under way. A runtime with
 * `seat-focus-point-v1` reports where the seat `picker.setSelectionFocus` names
 * is, as `picker.focusPoint { seatId, x, y }`, in the space of `screenPoint`:
 * once when the focus is set, then on every camera frame while it stays set,
 * whoever moved the camera. Nothing is sent once the focus is cleared or the
 * seat has left the selection.
 */

/** The capability under which the runtime reports where the focused seat is. */
internal const val SEAT_FOCUS_POINT_CAPABILITY: String = "seat-focus-point-v1"

/** The runtime's report of where the focused seat is. */
internal const val FOCUS_POINT_EVENT: String = "picker.focusPoint"

/**
 * Where the seat a card asks about is on screen, reported on every camera frame.
 *
 * [point] is in the map's CSS pixels, the space of
 * [SeatLayerPickerSelectedSeat.screenPoint]: density-independent pixels here.
 */
public data class SeatLayerPickerFocusPoint(
    val seatId: String,
    val point: SeatLayerPickerScreenPoint,
)

/**
 * A `picker.focusPoint` payload, or null.
 *
 * Null for anything that is not a seat id and a whole, finite point: half a
 * point would aim the spotlight at the map's top-left corner.
 */
internal fun decodeSeatLayerPickerFocusPoint(value: JsonElement?): SeatLayerPickerFocusPoint? {
    val root = value as? JsonObject ?: return null
    val seatId = root.string("seatId")?.takeIf(String::isNotEmpty) ?: return null
    val x = finitePickerDouble(root["x"]) ?: return null
    val y = finitePickerDouble(root["y"]) ?: return null
    return SeatLayerPickerFocusPoint(seatId, SeatLayerPickerScreenPoint(x, y))
}

/**
 * The newest point heard for the focused seat.
 *
 * Its own flow, apart from the picker state, so a point a frame redraws the
 * glass behind the card and nothing else.
 */
internal class SeatLayerPickerFocusPoints {
    private val lock = Any()
    private var seatId: String? = null
    private val mutablePoint = MutableStateFlow<SeatLayerPickerFocusPoint?>(null)

    val point: StateFlow<SeatLayerPickerFocusPoint?> = mutablePoint.asStateFlow()

    /**
     * [seatId] is now focused, or nothing is.
     *
     * Naming the seat already focused keeps its point: the card asks for the
     * same focus more than once while it is up. A seat named after a clear
     * drops the point first, since an earlier card may have stood over this
     * same seat before the map moved. A clear keeps the last point, so the
     * glass leaving with its card stays where it was.
     */
    fun focus(seatId: String?) = synchronized(lock) {
        if (seatId == this.seatId) return@synchronized
        this.seatId = seatId
        if (seatId != null) mutablePoint.value = null
    }

    /**
     * A card has just been raised over [seatId].
     *
     * Whatever point is held belongs to an earlier card, even one over this
     * same seat: a clear keeps its card's last point, and the map has moved
     * since. It is dropped here, as the card is published, because the card's
     * own [focus] runs after the card is first drawn.
     */
    fun present(seatId: String) = synchronized(lock) {
        this.seatId = seatId
        mutablePoint.value = null
    }

    /** A `picker.focusPoint` payload; one for another seat is ignored. */
    fun hear(value: JsonElement?) {
        val heard = decodeSeatLayerPickerFocusPoint(value) ?: return
        synchronized(lock) {
            if (heard.seatId == seatId) mutablePoint.value = heard
        }
    }

    /** A new page: nothing it reports can be about the old one. */
    fun reset() = synchronized(lock) {
        seatId = null
        mutablePoint.value = null
    }
}
