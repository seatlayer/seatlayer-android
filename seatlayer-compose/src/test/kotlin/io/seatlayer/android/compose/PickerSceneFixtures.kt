package io.seatlayer.android.compose

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performTouchInput
import io.seatlayer.android.SeatLayerPickerFloorInfo
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPickerVenueArea
import io.seatlayer.android.SeatLayerPickerVenuePlaces

/** Two levels, and two zones with what they start at. */
internal fun evidencePlaces(): SeatLayerPickerVenuePlaces = SeatLayerPickerVenuePlaces(
    floors = listOf(
        SeatLayerPickerFloorInfo("floor-1", "Lower", 1),
        SeatLayerPickerFloorInfo("floor-2", "Upper", 2),
    ),
    areas = listOf(
        SeatLayerPickerVenueArea("north", "zone", "North stand", note = "From €60"),
        SeatLayerPickerVenueArea("south", "zone", "South stand", note = "From €45"),
    ),
)

/** The 3D view of the whole venue, with no seat as the target. */
internal fun SeatLayerPickerSnapshot.inTheScene(
    places: SeatLayerPickerVenuePlaces? = evidencePlaces(),
): SeatLayerPickerSnapshot = copy(
    map = map.copy(
        view3DTargetSeatId = null,
        view3DTargetSeat = null,
        view3DPreviousSeatId = null,
        view3DNextSeatId = null,
        view3DFocusedSectionId = null,
        view3DPlaces = places,
    ),
)

/** A press outside the list, which is a window of its own. */
internal fun ComposeContentTestRule.pressBesideTheList() {
    onAllNodes(isRoot()).onLast().performTouchInput {
        down(Offset(-20f, -20f))
        up()
    }
    waitForIdle()
}
