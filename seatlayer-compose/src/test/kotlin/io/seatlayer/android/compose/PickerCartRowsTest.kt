package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerPickerCartLine
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which tickets of the cart share a card. */
class PickerCartRowsTest {
    @Test
    fun theSeatsOfOneRowShareACardWhereTheFirstOfThemStood() {
        val lines = listOf(
            evidenceTicketLine("28-10", "215", "28", "10"),
            evidenceTicketLine("C-1", "Circle", "C", "1"),
            evidenceTicketLine("28-6", "215", "28", "6"),
            // The same row's name in another section is another row.
            evidenceTicketLine("28-7", "216", "28", "7"),
        )

        assertEquals(
            listOf(listOf("28-6", "28-10"), listOf("C-1"), listOf("28-7")),
            cards(lines),
        )
    }

    @Test
    fun aRowAndATableWithTheSameNumberAreTwoCards() {
        val row = evidenceTicketLine("R5-1", "Terrace", "5", "1")
        val table = evidenceTicketLine("T5-1", "Terrace", "5", "1").copy(objectType = "table")

        assertEquals(
            listOf(listOf("R5-1", "R5-2"), listOf("T5-1", "T5-2")),
            cards(listOf(row, table, row.copy(label = "R5-2", seatNumber = "2"), table.copy(label = "T5-2", seatNumber = "2"))),
        )
    }

    @Test
    fun aPlaceWithoutANumberKeepsACardOfItsOwn() {
        val floor = evidenceTicketLine("ga-floor", "", "", "")
            .copy(objectType = "ga", sectionLabel = null, rowLabel = null, seatNumber = null)
        val chair = evidenceTicketLine("Lounge chair", "215", "28", "").copy(seatNumber = null)

        assertEquals(
            listOf(listOf("ga-floor"), listOf("ga-floor"), listOf("Lounge chair"), listOf("Lounge chair")),
            cards(listOf(floor, floor, chair, chair)),
        )
    }

    @Test
    fun seatsStandInTheOrderOfTheirNumbers() {
        val numbers = listOf("10A", "A2", "10", "6", "A10", "10B")

        assertEquals(
            listOf("6", "10", "10A", "10B", "A2", "A10"),
            numbers.sortedWith(::pickerCompareSeats),
        )
    }

    private fun cards(lines: List<SeatLayerPickerCartLine>): List<List<String>> =
        pickerCartCards(lines) {
            pickerCartWords(it, seat = null, snapshot = null, strings = SeatLayerPickerStrings())
        }.map { card -> card.map(SeatLayerPickerCartLine::label) }
}
