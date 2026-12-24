package io.seatlayer.android.compose

import io.seatlayer.android.EventMode
import io.seatlayer.android.SeatLayerPickerEventDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The arithmetic of the parts that give way when there is little room. */
class PickerRoomRulesTest {
    @Test
    fun aChipWithAWordGivesWayBeforeTheRowScrolls() {
        val wide = pickerDeckWordRoom(width = 700f, glyphs = 3, words = 2)
        val narrow = pickerDeckWordRoom(width = 420f, glyphs = 3, words = 2)

        assertTrue("$narrow is under $wide", narrow < wide)
        val chips = narrow * 2 + 3 * SeatLayerSizeTokens.MINIMUM_HIT_TARGET +
            4 * SeatLayerSizeTokens.MAP_ANCHOR_GAP
        assertTrue("the row is $chips wide", chips <= 420f || narrow == 112f)
    }

    @Test
    fun aWordIsNeverMadeTooSmallToRead() {
        assertEquals(112f, pickerDeckWordRoom(width = 240f, glyphs = 3, words = 2), 0f)
        assertEquals(300f, pickerDeckWordRoom(width = 300f, glyphs = 3, words = 0), 0f)
    }

    @Test
    fun theFadeNeverTakesMostOfAShortList() {
        assertEquals(18f, pickerScrollFade(height = 200f, full = 18f), 0f)
        assertEquals(12f, pickerScrollFade(height = 40f, full = 18f), 0.001f)
    }

    @Test
    fun theHeadersSecondLineIsWhatThePageSent() {
        assertEquals("Fri, 14 May, 19:30 \u00b7 North Hall", pickerEventDetails(event("Fri, 14 May, 19:30", "North Hall")))
        assertEquals("North Hall", pickerEventDetails(event(null, "North Hall")))
        assertEquals("Fri, 14 May, 19:30", pickerEventDetails(event("Fri, 14 May, 19:30", " ")))
        assertNull(pickerEventDetails(event(null, null)))
        assertNull(pickerEventDetails(null))
    }

    private fun event(date: String?, venue: String?) = SeatLayerPickerEventDetails(
        key = "ev_1",
        name = "Opening night",
        mode = EventMode.Live,
        currency = "EUR",
        venue = venue,
        // An instant alone is never written on the phone.
        startsAt = 1_800_000_000_000.0,
        timezone = "Europe/Berlin",
        locale = "en",
        posterUrl = null,
        salesClosed = false,
        startsAtLabel = date,
    )
}
