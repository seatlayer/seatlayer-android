package io.seatlayer.android.compose

import androidx.compose.ui.geometry.Offset
import io.seatlayer.android.SeatLayerPickerFocusPoint
import io.seatlayer.android.SeatLayerPickerScreenPoint
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Where the glass behind the seat card cuts its hole.
 *
 * The runtime's own report of where the seat is wins; the snapshot's point plus
 * the pan standing over it is what a runtime without `seat-focus-point-v1`
 * gets, and what any runtime gets until its first report.
 */
class PickerSpotlightCentreTest {
    @Test
    fun theRuntimesPointForThisSeatWinsOverTheSnapshotAndThePan() {
        val centre = seatLayerSpotlightCentre(
            seat(screenPoint = SeatLayerPickerScreenPoint(100.0, 300.0)),
            anchorDy = -95f,
            focusPoint = SeatLayerPickerFocusPoint("seat-1", SeatLayerPickerScreenPoint(100.0, 210.0)),
        )

        assertEquals(Offset(100f, 210f), centre)
    }

    @Test
    fun withoutAPointTheSnapshotAndThePanStand() {
        val centre = seatLayerSpotlightCentre(
            seat(screenPoint = SeatLayerPickerScreenPoint(100.0, 300.0)),
            anchorDy = -95f,
            focusPoint = null,
        )

        assertEquals(Offset(100f, 205f), centre)
    }

    @Test
    fun anotherSeatsPointIsAnotherCards() {
        val centre = seatLayerSpotlightCentre(
            seat(screenPoint = SeatLayerPickerScreenPoint(100.0, 300.0)),
            anchorDy = 0f,
            focusPoint = SeatLayerPickerFocusPoint("seat-2", SeatLayerPickerScreenPoint(40.0, 40.0)),
        )

        assertEquals(Offset(100f, 300f), centre)
    }

    @Test
    fun theRuntimesPointAloneIsEnoughWhenTheSnapshotHasNone() {
        // A second tap's card is raised from an event that carries no screen point.
        val centre = seatLayerSpotlightCentre(
            seat(screenPoint = null),
            anchorDy = -95f,
            focusPoint = SeatLayerPickerFocusPoint("seat-1", SeatLayerPickerScreenPoint(100.0, 210.0)),
        )

        assertEquals(Offset(100f, 210f), centre)
    }

    @Test
    fun noPointAnywhereIsFlatGlass() {
        assertNull(seatLayerSpotlightCentre(seat(screenPoint = null), anchorDy = -95f, focusPoint = null))
    }

    private fun seat(screenPoint: SeatLayerPickerScreenPoint?) = SeatLayerPickerSelectedSeat(
        id = "seat-1",
        label = "A-1",
        displayLabel = null,
        displayType = null,
        objectId = null,
        objectType = "seat",
        bookingMode = null,
        sectionLabel = null,
        rowLabel = "A",
        seatNumber = "1",
        categoryKey = "standard",
        price = 54.0,
        currency = "USD",
        tiers = emptyList(),
        tierId = null,
        accessibility = emptyList(),
        wheelchairSpaceType = null,
        quantity = null,
        capacity = null,
        minOccupancy = null,
        maxOccupancy = null,
        screenPoint = screenPoint,
    )
}
