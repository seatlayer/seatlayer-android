package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the seat card says: where the seat is, its name, its number, and the app's own lines. */
class PickerSeatCardWordsTest {
    private val strings = SeatLayerPickerStrings()

    @Test
    fun aSeatIsItsNameWithItsPlaceOverIt() {
        val names = names(seat("Stalls D", "D", "3"))

        assertEquals("Stalls D · Standard", names.place)
        assertEquals("Row D, seat 3", names.title)
    }

    @Test
    fun aFactThePageLeftEmptyIsLeftOut() {
        assertEquals("Seat 12", names(seat("Stalls", "  ", "12")).title)
        assertEquals("Standard", names(seat(null, "A", "4")).place)
        assertEquals("", names(seat(null, "A", "4"), category = null).place)
        // A seat with no number is called what the chart calls it.
        assertEquals("Box 7", names(seat("Stalls", "A", null).copy(displayLabel = "Box 7")).title)
        assertEquals("A-1", names(seat("Stalls", null, "  ")).title)
    }

    @Test
    fun aCategoryNamedLikeItsSectionIsSaidOnce() {
        assertEquals("Stalls", names(seat("Stalls", "A", "4"), category = "STALLS").place)
    }

    @Test
    fun aTicketInTheCartSaysItsTypeWhereThereWasOneToChoose() {
        val ticket = evidenceCardSeat().let { it.copy(tierId = it.tiers.last().id) }
        val type = ticket.tiers.last().name

        assertTrue(names(ticket, inCart = true).place.endsWith(" \u00b7 $type"))
        assertTrue(type !in names(ticket).place)
        val alone = ticket.copy(tiers = ticket.tiers.takeLast(1))
        assertEquals(names(alone).place, names(alone, inCart = true).place)
    }

    @Test
    fun theRowIsSaidWithoutTheSectionInIt() {
        assertEquals("Row H, seat 4", names(seat("Gallery", "GALL-H", "4")).title)
    }

    @Test
    fun aChartsOwnWordForARowStandsInItsPlace() {
        val bench = seat("Terrace", "4", "2").copy(displayType = "bench")
        val title = names(bench).title

        assertTrue(title, title.contains("4") && title.contains("2"))
        assertTrue(title, seatLayerRowWord(bench, strings) in title)
        assertEquals(1, Regex(seatLayerRowWord(bench, strings)).findAll(title).count())
    }

    @Test
    fun severalSeatsAreOneName() {
        val row = listOf("3", "4", "5").map { seat("Stalls D", "D", it).copy(id = it) }

        assertEquals("Row D, seats 3 and 4", names(row[0], row[1]).title)
        // The pressed seat comes first, the numbers in the order of the row.
        assertEquals("Row D, seats 3 to 5", names(row[1], row[0], row[2]).title)
        assertEquals("Seats 3 and 4", names(row[0].copy(rowLabel = null), row[1]).title)
    }

    @Test
    fun theNumbersAreARangeWhereTheRowCountsInOnes() {
        assertEquals("", pickerSeatNumbers(emptyList(), strings))
        assertEquals("3", pickerSeatNumbers(listOf("3"), strings))
        assertEquals("3 and 4", pickerSeatNumbers(listOf("4", "3"), strings))
        assertEquals("9 to 11", pickerSeatNumbers(listOf("9", "10", "11"), strings))
        assertEquals("A to C", pickerSeatNumbers(listOf("C", "A", "B"), strings))
    }

    @Test
    fun theNumbersAreAListWhereItDoesNot() {
        assertEquals("1, 3, and 5", pickerSeatNumbers(listOf("1", "3", "5"), strings))
        assertEquals("2, 4, 6, and 8", pickerSeatNumbers(listOf("8", "2", "6", "4"), strings))
        // What counts nothing keeps the order it came in.
        assertEquals("12A, 12B, and 14", pickerSeatNumbers(listOf("12A", "12B", "14"), strings))
    }

    @Test
    fun aBoothIsCalledByItsOwnName() {
        val booth = seat("Hall 2", "B12", "3").copy(objectType = "booth")

        assertEquals("B12", names(booth).title)
        assertEquals("Corner stand", names(booth.copy(displayLabel = "Corner stand")).title)
    }

    @Test
    fun aWholeTableNamesItsGuestsAndItsName() {
        assertEquals("Gallery · Standard · Guests 4", names(table(section = "Gallery")).place)
        assertEquals("Table T2", names(table(section = "Gallery")).title)
        assertEquals("Standard · Guests 4", names(table()).place)
        // A table with no capacity still says which table it is.
        assertEquals("Standard", names(table().copy(capacity = null)).place)
        assertEquals("Table T2", names(table().copy(capacity = null)).title)
    }

    @Test
    fun aPartyTableGivesItsRangeUntilItIsInTheCart() {
        val party = table().copy(
            bookingMode = "variable",
            quantity = 2,
            capacity = 6,
            minOccupancy = 2,
            maxOccupancy = 6,
        )
        fun guests(table: SeatLayerPickerSelectedSeat, inCart: Boolean = false) =
            names(table, category = null, inCart = inCart).place

        assertEquals("Guests 2\u20136", guests(party))
        assertEquals("Guests 2", guests(party, inCart = true))
        assertEquals("Guests 3", guests(party.copy(quantity = 3), inCart = true))
        // A count outside the table's own range is not a party it can carry.
        assertEquals("Guests 2\u20136", guests(party.copy(quantity = 9), inCart = true))
        assertEquals(
            "Guests 4",
            guests(party.copy(minOccupancy = 4, maxOccupancy = 4, quantity = null)),
        )
    }

    @Test
    fun aTableSoldWholeIsPaidForEachGuest() {
        assertEquals(6, seatLayerGuestsOf(table().copy(capacity = 6, quantity = 6)))
        assertEquals(4, seatLayerGuestsOf(table().copy(quantity = null)))
        assertEquals(2, seatLayerGuestsOf(table().copy(bookingMode = "variable", minOccupancy = 2, quantity = null)))
        // A chair at a table that is sold by the seat is one ticket.
        assertEquals(1, seatLayerGuestsOf(table().copy(bookingMode = null, quantity = 6)))
    }

    @Test
    fun aTableNamesItselfFromItsRowThenItsDisplayLabel() {
        val unnamed = table().copy(rowLabel = "  ", label = "table-t2")

        assertEquals("Table Window 3", names(unnamed.copy(displayLabel = "Window 3")).title)
        assertEquals("Table table-t2", names(unnamed.copy(rowLabel = null)).title)
    }

    @Test
    fun aSeatAtATableSoldBySeatKeepsItsNumber() {
        for (mode in listOf(null, "  ")) {
            val chair = table().copy(bookingMode = mode, seatNumber = "3")
            val title = names(chair).title
            assertTrue(title, "T2" in title && "3" in title)
        }
    }

    @Test
    fun aSuiteIsItsNameWithWhatIsSoldOverIt() {
        val seat = evidenceSuiteSeat()
        val told = PickerSuiteFace("suite-4", "Suite 4", 12, evidenceSuite())

        val names = pickerSeatCardNames(listOf(seat), null, strings, "Whole suite", told)
        assertEquals("Whole suite · 12 guests", names.place)
        assertEquals("Suite 4", names.title)

        // Until the page has said more, how many seats it has is what is known.
        val untold = pickerSeatCardNames(listOf(seat), null, strings, null, told.copy(told = null))
        assertEquals("Guests 12", untold.place)
        assertEquals("Suite 4", untold.title)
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
    fun theAppHasTwoLinesOfItsOwn() {
        val options = SeatLayerSeatCardOptions(
            text = { seat, intent ->
                listOf("Free drink with ${seat.label}", "  ", " $intent ", "No room for a third.")
            },
        )

        assertEquals(listOf("Free drink with A-1", "Add"), options.words())
        assertTrue(SeatLayerSeatCardOptions().words().isEmpty())
    }

    @Test
    fun wordsThatFailAreACardWithoutThem() {
        assertTrue(SeatLayerSeatCardOptions(text = { _, _ -> error("not today") }).words().isEmpty())
    }

    @Test
    fun aLineLongerThanTheCardHasRoomForIsCutBetweenTwoLetters() {
        fun line(words: String) = SeatLayerSeatCardOptions(text = { _, _ -> listOf(words) }).words().single()

        assertEquals("a".repeat(160), line("a".repeat(160)))
        assertEquals("a".repeat(159) + "…", line("a".repeat(300)))
        // A letter of two marks is one letter, and is not taken apart.
        val accented = "e\u0301"
        assertEquals(accented.repeat(160), line(accented.repeat(160)))
        assertEquals(accented.repeat(159) + "…", line(accented.repeat(161)))
    }

    @Test
    fun aTicketTypeIsSoldAtItsOwnPrice() {
        val seat = evidenceCardSeat()
        val child = seat.tiers.last()

        val sold = seat.soldAs(child.id)
        assertEquals(child.id, sold.tierId)
        assertEquals(child.price, sold.price, 0.0)
        assertEquals(seat, seat.soldAs("no-such-type"))
        assertEquals(seat, seat.soldAs(null))
        assertNull(seat.copy(tiers = emptyList(), tierId = null).soldAs(child.id).tierId)
    }

    private fun SeatLayerSeatCardOptions.words() =
        ownWords(seat("Stalls", "A", "1"), SeatLayerPickerCardIntent.Add)

    private fun names(
        vararg seats: SeatLayerPickerSelectedSeat,
        category: String? = "Standard",
        inCart: Boolean = false,
    ) = pickerSeatCardNames(seats.toList(), null, strings, category, inCart = inCart)

    private fun seat(section: String?, row: String?, number: String?) = evidenceSuiteSeat().copy(
        id = "seat-1",
        label = "A-1",
        displayLabel = null,
        sectionLabel = section,
        rowLabel = row,
        seatNumber = number,
        suite = null,
    )

    private fun table(section: String? = null) = seat(section, "T2", null).copy(
        objectType = "table",
        bookingMode = "whole",
        capacity = 4,
    )
}
