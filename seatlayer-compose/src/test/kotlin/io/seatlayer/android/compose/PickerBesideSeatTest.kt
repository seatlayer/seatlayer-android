package io.seatlayer.android.compose

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The wide layout's card beside its seat. */
class PickerBesideSeatTest {
    @Test
    fun theCardStandsOverItsSeat() {
        val at = place(Offset(400f, 500f))

        assertEquals("centred on the seat", 400, at.x + CARD.width / 2)
        assertEquals("clear of the seat", 500 - GAP, at.y + CARD.height)
    }

    @Test
    fun theCardStandsUnderASeatWithNoRoomOverIt() {
        val at = place(Offset(400f, 120f))

        assertEquals(120 + GAP, at.y)
    }

    @Test
    fun theCardStaysInsideTheMapBesideASeatAtItsEdge() {
        assertEquals(EDGE, place(Offset(20f, 500f)).x)
        assertEquals(MAP.width - EDGE - CARD.width, place(Offset(790f, 500f)).x)
    }

    @Test
    fun theCardStandsInTheMiddleWhereTheSeatIsNotInThePicture() {
        val middle = IntOffset((MAP.width - CARD.width) / 2, (MAP.height - CARD.height) / 2)

        assertEquals(middle, place(null))
        assertEquals(middle, place(Offset(-40f, 300f)))
        assertEquals(middle, place(Offset(400f, 700f)))
    }

    @Test
    fun theCardNeverCoversTheSeatItAsksAbout() {
        for (x in 0..MAP.width step 40) {
            for (y in 0..MAP.height step 40) {
                val at = place(Offset(x.toFloat(), y.toFloat()))
                val covered = x in at.x..at.x + CARD.width && y in at.y..at.y + CARD.height
                assertTrue("the card at $at covers the seat at $x, $y", !covered)
            }
        }
    }

    private fun place(seat: Offset?) = pickerBesideSeat(CARD, MAP, seat, GAP, EDGE)

    private companion object {
        val CARD = IntSize(372, 160)
        val MAP = IntSize(800, 600)
        const val GAP = 56
        const val EDGE = 16
    }
}
