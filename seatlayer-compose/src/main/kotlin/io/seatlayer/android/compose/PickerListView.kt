package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import io.seatlayer.android.SeatLayerPickerFloorInfo
import io.seatlayer.android.SeatLayerPickerMapState
import io.seatlayer.android.supportsSeatList

/*
 * The seats as a list instead of a map. The page draws the list itself; here is what the
 * picker's own controls do while it is up.
 */

/**
 * Whether the buyer is offered the list. One that is up always is, so that they can leave
 * a list the app has opened.
 */
internal val SeatLayerPickerScope.offersList: Boolean
    get() = controller.supportsSeatList && (options.enableList || state.snapshot?.map?.isList == true)

/** Whether the buyer has more than the map to look at. */
internal val SeatLayerPickerScope.hasViews: Boolean
    get() = offersList ||
        (options.enable3D && state.snapshot?.capabilities?.contains("venue3d") == true)

/** The levels to choose from on the map. The list has the sections of all of them. */
internal val SeatLayerPickerMapState?.levelsToChoose: List<SeatLayerPickerFloorInfo>
    get() = if (this == null || isList) emptyList() else floors.pickerAuthoredFloors()

/**
 * What a wide layout's controls cover of the list, in pixels: the test chip [top] of it
 * and the rail at its [foot]. Nothing of the map, which the buyer moves under them.
 */
@Composable
internal fun PickerWideListInsets(
    isList: Boolean,
    top: Int,
    foot: Int,
    onMeasured: (top: Int, foot: Int) -> Unit,
) {
    LaunchedEffect(isList, top, foot) {
        if (isList) onMeasured(top, foot) else onMeasured(0, 0)
    }
}
