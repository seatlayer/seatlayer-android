package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerPickerSelectedSeat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The seat card's first line, and how its answers share one row. */
class PickerSeatPlaceTest {
    private val strings = SeatLayerPickerStrings()

    @Test
    fun aSeatIsNamedInOneSentence() {
        val place = place(seat(section = "Stalls", row = "A", number = "12"))

        assertEquals("Stalls", place.section)
        assertEquals("Row\u00a0A · Seat\u00a012", place.place)
        assertEquals("Stalls · Row\u00a0A · Seat\u00a012", place.sentence)
    }

    @Test
    fun aFactThePageLeftEmptyIsLeftOut() {
        assertEquals("Stalls · Seat\u00a012", place(seat("Stalls", "  ", "12")).sentence)
        assertEquals("Row\u00a0A · Seat\u00a04", place(seat(null, "A", "4")).sentence)
    }

    @Test
    fun aWordNeverPartsFromItsValueWhereALineBreaks() {
        val long = place(seat("Upper Grand Circle", "Balcony Front", "12"))

        // The section may wrap between its own words, the place only between two facts.
        assertEquals("Upper Grand Circle", long.section)
        assertEquals("Row\u00a0Balcony\u00a0Front · Seat\u00a012", long.place)
    }

    @Test
    fun aWholeTableSaysItsNameAndItsGuests() {
        val table = seat("Gallery", "T2", null).copy(
            objectType = "table",
            bookingMode = "whole",
            capacity = 4,
        )

        val place = place(table)

        assertEquals("Gallery", place.section)
        assertTrue(place.place, "Table\u00a0T2" in place.place)
        assertTrue(place.place, "Guests\u00a04" in place.place)
    }

    @Test
    fun aWordWrittenInCapitalsForAHeadingIsWrittenAsAWordInASentence() {
        assertEquals("Seat", pickerWordInSentence("SEAT"))
        assertEquals("Seat", pickerWordInSentence("Seat"))
        // A single letter and a script without capitals stay as they are.
        assertEquals("R", pickerWordInSentence("R"))
        assertEquals("座席", pickerWordInSentence("座席"))
    }

    @Test
    fun theWayToLookKeepsItsWordsWhereThePrimaryAnswerIsWholeBesideThem() {
        assertEquals(
            SeatLayerAnswerLayout(stacked = false, words = true),
            layout(available = 310f, action = 120f, primary = 60f),
        )
    }

    @Test
    fun theWayToLookIsItsGlyphAloneBeforeThePrimaryAnswerIsCut() {
        assertEquals(
            SeatLayerAnswerLayout(stacked = false, words = false),
            layout(available = 310f, action = 150f, primary = 80f),
        )
    }

    @Test
    fun theAnswersStackWhereOneRowWouldCutTheirWords() {
        val layout = layout(available = 240f, action = 150f, primary = 200f)

        assertTrue(layout.stacked)
        assertTrue("the second row has room for the words", layout.words)
        assertFalse(layout(available = 300f, action = null, primary = 100f).stacked)
        assertTrue(layout(available = 180f, action = null, primary = 200f).stacked)
    }

    private fun layout(available: Float, action: Float?, primary: Float) =
        seatLayerAnswerLayout(
            available = available,
            squares = 44f + SEATLAYER_ANSWER_GAP,
            square = 44f,
            action = action,
            primary = primary,
        )

    private fun place(seat: SeatLayerPickerSelectedSeat) =
        pickerSeatPlace(seat, snapshot = null, strings = strings)

    private fun seat(section: String?, row: String?, number: String?) =
        evidenceSuiteSeat().copy(
            id = "seat-1",
            label = "A-1",
            displayLabel = null,
            sectionLabel = section,
            rowLabel = row,
            seatNumber = number,
            suite = null,
        )
}
