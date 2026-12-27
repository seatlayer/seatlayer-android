package io.seatlayer.android.compose

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun onAMapTooShortForBothTheCardStandsAtTheSideWithMoreRoom() {
        val low = IntSize(800, 260)
        val left = pickerBesideSeat(CARD, low, Offset(300f, 130f), GAP, EDGE)
        val right = pickerBesideSeat(CARD, low, Offset(500f, 130f), GAP, EDGE)

        assertEquals(IntOffset(300 + GAP, 50), left)
        assertEquals(IntOffset(500 - GAP - CARD.width, 50), right)
        val lower = IntSize(800, 200)
        assertEquals("inside the map", EDGE, pickerBesideSeat(CARD, lower, Offset(300f, 5f), GAP, EDGE).y)
    }

    @Test
    fun theCardStandsInTheMiddleWhereNothingHasRoom() {
        val small = IntSize(420, 260)

        assertEquals(IntOffset(24, 50), pickerBesideSeat(CARD, small, Offset(210f, 130f), GAP, EDGE))
    }

    @Test
    fun aTallCardIsAsTallAsTheLargerRoomBesideItsSeat() {
        assertEquals(500 - GAP - EDGE, room(Offset(400f, 500f)))
        assertEquals(500 - GAP - EDGE, room(Offset(400f, 100f)))
        val limited = IntSize(CARD.width, room(Offset(400f, 420f))!!)
        assertEquals("clear of the seat", EDGE, pickerBesideSeat(limited, MAP, Offset(400f, 420f), GAP, EDGE).y)
    }

    @Test
    fun aCardKeepsItsHeightWhereTheRoomIsTooLittleOrTheSeatIsAway() {
        assertNull(pickerRoomBesideSeat(Offset(400f, 150f), IntSize(800, 300), GAP, EDGE, LEAST))
        assertNull(room(null))
        assertNull(room(Offset(400f, 700f)))
    }

    @Test
    fun theCardOfATableLeavesItsChairsFree() {
        val table = IntSize(214, 214)
        val at = Offset(300f, 300f)
        fun place(card: IntSize, table: IntSize) = pickerBesideSeat(card, MAP, at, GAP, EDGE, table)

        assertEquals("over it", 300 - 107 - EDGE, place(CARD, table).y + CARD.height)
        val tall = IntSize(330, 420)
        assertEquals("at its side", 300 + 107 + EDGE, place(tall, table).x)
        assertEquals(
            "with the whole height of the map",
            MAP.height - EDGE * 2,
            pickerRoomBesideSeat(at, MAP, GAP, EDGE, LEAST, table, width = 330),
        )
        val high = IntSize(560, 2 * (300 - CARD.height - 2 * (EDGE / 3)))
        assertEquals("a little nearer without more room, to the map's edge too", EDGE / 3, place(CARD, high).y)
        val all = IntSize(780, 580)
        assertEquals("a table that fills the map", pickerBesideSeat(CARD, MAP, at, GAP, EDGE), place(CARD, all))
        assertEquals(LEAST, pickerRoomBesideSeat(Offset(300f, 312f), MAP, GAP, EDGE, LEAST, all, width = 330))
    }

    private fun room(seat: Offset?) = pickerRoomBesideSeat(seat, MAP, GAP, EDGE, LEAST)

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
        const val LEAST = 240
    }
}
