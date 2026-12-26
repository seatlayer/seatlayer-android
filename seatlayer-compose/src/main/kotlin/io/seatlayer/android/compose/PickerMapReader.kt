package io.seatlayer.android.compose

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.seatlayer.android.SeatLayerException

/**
 * The page's own buttons over the map, for a screen reader.
 *
 * The page puts one over every section, standing area and free seat when it is
 * told that a screen reader is on. Until it says that they are there, and
 * wherever it has none, the map stays the one named region of
 * [pickerVenueMapRegion].
 */
@Stable
internal class PickerMapReader {
    /** The page has its buttons up. */
    var told: Boolean by mutableStateOf(false)

    /** The surface they are in. */
    var surface: View? by mutableStateOf(null)
}

/** The ready-made picker's, so that what stands around the map can follow it. */
internal val LocalPickerMapReader = compositionLocalOf<PickerMapReader?> { null }

/**
 * Whether a screen reader goes into the map now. The list of seats has buttons without
 * being told of one; 3D and the view from a seat have no places in them.
 */
@Composable
internal fun pickerMapReadable(reader: PickerMapReader?): Boolean {
    val state = LocalSeatLayerPickerScope.current.state
    val map = state.snapshot?.map
    return (reader?.told == true || map?.isList == true) && state.seatView == null &&
        map?.isVenue3D != true
}

/** Tells the page about the screen reader: when the page is ready, and when the reader goes on or off. */
@Composable
internal fun PickerMapReaderEffect(reader: PickerMapReader) {
    val scope = LocalSeatLayerPickerScope.current
    val controller = scope.controller
    val on = pickerScreenReaderOn()
    val ready = scope.state.isReady
    // A page that was never told of one has nothing to take away.
    val spoken = remember(controller, ready) { booleanArrayOf(false) }
    LaunchedEffect(controller, ready, on) {
        reader.told = false
        if (!ready || !controller.supportsScreenReader || (!on && !spoken[0])) return@LaunchedEffect
        spoken[0] = true
        try {
            controller.setScreenReaderEnabled(on)
            reader.told = on
        } catch (_: SeatLayerException) {
            // The map stays one named region: nothing a buyer or an app has to act on.
        }
    }
}
