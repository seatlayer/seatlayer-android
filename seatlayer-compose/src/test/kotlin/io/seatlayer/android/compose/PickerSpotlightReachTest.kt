package io.seatlayer.android.compose

import androidx.compose.ui.geometry.Offset
import io.seatlayer.android.SeatLayerPickerScreenPoint
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The light over all the seats a card asks about: how far its middle is from the pressed
 * seat, and how much wider it is than over that seat alone.
 */
class PickerSpotlightReachTest {
    @Test
    fun oneSeatHasTheLightOfOneSeat() {
        assertEquals(ONE_SEAT, seatLayerSpotlightReach(at(100.3, 300.7), listOf(at(100.3, 300.7))))
        assertEquals(ONE_SEAT, seatLayerSpotlightReach(at(100.3, 300.7), emptyList()))
    }

    @Test
    fun theLightIsOverTheMiddleOfTheRowAndReachesBothEnds() {
        val row = listOf(at(100.0, 300.0), at(120.0, 300.0), at(140.0, 300.0), at(160.0, 300.0))

        assertEquals(reach(30f, 0f, 30f), seatLayerSpotlightReach(row.first(), row))
        assertEquals(reach(-10f, 0f, 30f), seatLayerSpotlightReach(row[2], row))
        assertEquals(reach(-30f, 0f, 30f), seatLayerSpotlightReach(row.last(), row))
    }

    @Test
    fun seatsThatAreNotInOneLineAreAllInTheLight() {
        val pressed = at(130.0, 340.0)

        // The box around them is 30 by 40, so its corners are 25 from its middle.
        assertEquals(
            reach(-15f, -20f, 25f),
            seatLayerSpotlightReach(pressed, listOf(at(100.0, 300.0), at(110.0, 320.0), pressed)),
        )
    }

    @Test
    fun theOrderOfTheSeatsMakesNoDifference() {
        val seats = listOf(at(160.0, 310.0), at(100.0, 300.0), at(130.0, 304.0))
        val expected = seatLayerSpotlightReach(seats[2], seats)

        assertEquals(expected, seatLayerSpotlightReach(seats[2], seats.reversed()))
    }

    @Test
    fun aSeatWithoutAPointIsLeftOut() {
        val pressed = at(100.0, 300.0)

        assertEquals(ONE_SEAT, seatLayerSpotlightReach(pressed, listOf(pressed, null, null)))
        assertEquals(
            reach(20f, 0f, 20f),
            seatLayerSpotlightReach(pressed, listOf(pressed, null, at(140.0, 300.0))),
        )
    }

    @Test
    fun aTableSoldAsOneIsLitWithItsChairs() {
        val table = at(100.0, 300.0)

        assertEquals(
            reach(0f, 0f, SeatLayerSizeTokens.CONFIRM_TABLE_LIGHT),
            seatLayerSpotlightReach(table, listOf(table), table = true),
        )
        assertEquals(ONE_SEAT, seatLayerSpotlightReach(null, listOf(null), table = true))
    }

    @Test
    fun withoutThePressedSeatsPointThereIsNothingToMeasureFrom() {
        assertEquals(
            ONE_SEAT,
            seatLayerSpotlightReach(null, listOf(null, at(120.0, 300.0), at(140.0, 300.0))),
        )
    }

    private fun at(x: Double, y: Double) = SeatLayerPickerScreenPoint(x, y)

    private fun reach(x: Float, y: Float, spread: Float) = PickerSpotlightReach(Offset(x, y), spread)

    private companion object {
        val ONE_SEAT = PickerSpotlightReach(Offset.Zero, 0f)
    }
}
