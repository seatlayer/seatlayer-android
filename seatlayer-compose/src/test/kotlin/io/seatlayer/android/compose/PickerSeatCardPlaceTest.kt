package io.seatlayer.android.compose

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where a card stands, how tall it may be, and how far the map moves out of its way. */
class PickerSeatCardPlaceTest {
    @Test
    fun wordsMayStandOverTheIdleChromeAndAViewMayNot() {
        val room = pickerCardRoom(
            height = 800.dp,
            topInset = 60.dp,
            bottomInset = 0.dp,
            rest = 0.dp,
            docked = true,
            foot = 24.dp,
        )

        assertEquals(PickerCardRoom(words = 728.dp, withView = 652.dp, docked = true, foot = 24.dp), room)
    }

    @Test
    fun aTinyMapGivesNoRoomLessThanNone() {
        val room = pickerCardRoom(60.dp, 40.dp, 20.dp, 14.dp, docked = false)

        assertEquals(0.dp, room.words)
        assertEquals(0.dp, room.withView)
    }

    @Test
    fun theCardStandsOverTheChromeAtTheFoot() {
        assertEquals(486.dp, pickerCardTop(card = 260.dp, 800.dp, 60.dp, 40.dp, 14.dp))
        assertEquals(540.dp, pickerCardTop(card = 260.dp, 800.dp, 60.dp, 0.dp, 0.dp))
    }

    @Test
    fun aTallCardRisesOverTheChromeAtTheTopAndNotOffTheMap() {
        // There is room under the chrome for all of it.
        assertEquals(80.dp, pickerCardTop(card = 720.dp, 800.dp, 60.dp, 0.dp, 0.dp))
        // There is not, and it keeps its place at the foot.
        assertEquals(30.dp, pickerCardTop(card = 770.dp, 800.dp, 60.dp, 0.dp, 0.dp))
        assertEquals(12.dp, pickerCardTop(card = 900.dp, 800.dp, 60.dp, 0.dp, 0.dp))
    }

    @Test
    fun aCardTallerThanAllOfItsAreaIsDrawnSmaller() {
        assertEquals(1f, pickerCardScale(card = 260.dp, 800.dp, 0.dp, 0.dp), 0f)
        assertEquals(0.5f, pickerCardScale(card = 176.dp, 100.dp, 0.dp, 0.dp), 0.001f)
        assertEquals(1f, pickerCardScale(card = 176.dp, 10.dp, 0.dp, 0.dp), 0f)
    }

    @Test
    fun theMapIsToldOfTheCardAndTheDaylightOverIt() {
        assertEquals(272.dp, pickerCardBand(cardTop = 540.dp, mapHeight = 800.dp, topInset = 60.dp))
        // The map ends over the cart row, which the card stands on as well.
        assertEquals(212.dp, pickerCardBand(cardTop = 540.dp, mapHeight = 740.dp, topInset = 60.dp))
        assertEquals(0.dp, pickerCardBand(cardTop = 740.dp, mapHeight = 740.dp, topInset = 60.dp))
    }

    @Test
    fun aMapWithNothingLeftToFrameIntoIsLeftAlone() {
        val band = pickerCardBand(cardTop = 40.dp, mapHeight = 740.dp, topInset = 60.dp)

        assertEquals(0.dp, band)
        assertNull(pickerCardLiftFraction(740.dp, 60.dp, 0.dp, band))
        assertNull(pickerCardLiftFraction(0.dp, 0.dp, 0.dp, 260.dp))
        assertNull(pickerCardLiftFraction(200.dp, 60.dp, 0.dp, 400.dp))
    }

    @Test
    fun aLowMapBringsTheSeatRightUnderTheChromeAtItsTop() {
        // A phone held sideways: 195 dp of map, and the card from 72 dp down.
        fun fraction(topInset: Dp) = pickerCardLiftFraction(
            195.dp,
            topInset,
            0.dp,
            pickerCardBand(cardTop = 72.dp, mapHeight = 195.dp, topInset = topInset),
        )

        assertEquals(SEATLAYER_SHEET_LIFT_FRACTION * 60 / 195, fraction(0.dp)!!, 0.0001)
        assertEquals(SEATLAYER_SHEET_LIFT_FRACTION * 8 / 143, fraction(52.dp)!!, 0.0001)
        // Less than the daylight is left: as high as the page can bring it.
        assertEquals(0.0, fraction(64.dp)!!, 0.0)
        assertNull(fraction(72.dp))
    }

    @Test
    fun theSeatIsAskedToSitInWhatTheCardLeavesOfTheMap() {
        // The page frames 740 dp of an 800 dp map, and the card leaves 468 of them.
        val fraction = lift(band = 272.dp)

        assertNotNull(fraction)
        assertEquals(SEATLAYER_SHEET_LIFT_FRACTION * 468 / 740, fraction!!, 0.0001)
        assertTrue(fraction < SEATLAYER_SHEET_LIFT_FRACTION)
    }

    @Test
    fun aTallerCardAsksTheMapToMoveFurther() {
        assertTrue(lift(band = 400.dp)!! < lift(band = 272.dp)!!)
        // What the page keeps clear at its foot already is not asked for twice.
        assertTrue(lift(band = 272.dp, bottomInset = 56.dp)!! > lift(band = 272.dp)!!)
    }

    private fun lift(band: Dp, bottomInset: Dp = 0.dp) =
        pickerCardLiftFraction(800.dp, 60.dp, bottomInset, band)
}
