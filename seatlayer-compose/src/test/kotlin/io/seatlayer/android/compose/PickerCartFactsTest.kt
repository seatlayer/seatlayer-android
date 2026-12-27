package io.seatlayer.android.compose

import androidx.compose.ui.text.SpanStyle
import io.seatlayer.android.SeatLayerPickerCartLine
import io.seatlayer.android.SeatLayerPickerCategoryTier
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the cart says about a ticket, whatever was sold. */
class PickerCartFactsTest {
    private val strings = SeatLayerPickerStrings()

    @Test
    fun aSeatSaysItsRowAndItsNumber() {
        val words = words(evidenceTicketLine("A-12", "Section 102", "A", "12"))

        assertEquals("Section 102", words.name)
        assertEquals(listOf("Row A", "Seat 12"), words.facts.map(PickerCartFact::text))
    }

    @Test
    fun theRowIsTheShortWord_notTheQualifiedOne() {
        val words = words(evidenceTicketLine("211-Q-12", "211", "211-Q", "12"))

        assertEquals("211", words.name)
        assertEquals("Row Q", words.facts.first().text)
    }

    @Test
    fun aSeatNumberedLikeItsSectionSaysItsNumber() {
        val words = words(evidenceTicketLine("6-A-6", "6", "A", "6"))

        assertEquals(listOf("Row A", "Seat 6"), words.facts.map(PickerCartFact::text))
    }

    @Test
    fun theTicketTypeEndsTheLineWhereTheBuyerHadOneToChoose() {
        val line = evidenceTicketLine("A-12", "Section 102", "A", "12").copy(tierId = "child")
        val seat = seat()

        assertEquals("Child", words(line, seat).facts.last().text)
        assertFalse(
            "one ticket type is no choice, so it is not told",
            words(line, seat.copy(tiers = seat.tiers.take(1))).facts.any { it.text == "Adult" },
        )
    }

    @Test
    fun aWholeTableSaysItsNameAndItsGuests() {
        val line = evidenceTicketLine("table-7", "Terrace", "7", "").copy(
            objectType = "table",
            quantity = 4,
            seatNumber = null,
        )

        val words = words(line, seat().copy(objectType = "table", bookingMode = "whole", tiers = emptyList()))

        assertEquals("Table 7", words.name)
        assertEquals(listOf("4 guests"), words.facts.map(PickerCartFact::text))
    }

    @Test
    fun theLineUnderTheCountCallsATableATable() {
        val table = evidenceTicketLine("table-7", "Terrace", "7", "").copy(objectType = "table", seatNumber = null)
        val behind = seat().copy(
            id = requireNotNull(table.seatId),
            objectType = "table",
            bookingMode = "whole",
            tiers = emptyList(),
        )
        val snapshot = requireNotNull(
            pickerEvidenceScope(PickerEvidenceScenario.SectionFocus, SeatLayerPickerThemeMode.Light).state.snapshot,
        )
        fun said(selection: List<SeatLayerPickerSelectedSeat>) =
            pickerCartSeatLine(listOf(table), snapshot.copy(selection = selection), strings)

        assertEquals("Terrace · Table 7", said(listOf(behind)))
        // Where the table is sold by the chair, that is its row.
        assertEquals("Terrace · 7", said(listOf(behind.copy(bookingMode = null))))
    }

    @Test
    fun aTableWhoseNameHasTheWordAlreadyIsNotCalledTableTwice() {
        fun name(row: String) = words(
            evidenceTicketLine("table-7", "Terrace", row, "").copy(objectType = "table", seatNumber = null),
            seat().copy(objectType = "table", bookingMode = "variable", rowLabel = row, tiers = emptyList()),
        ).name

        assertEquals("Table 7", name("Table 7"))
        assertEquals("table 7", name("table 7"))
        assertEquals("Table Tablet", name("Tablet"))
    }

    @Test
    fun aStandingAreaSaysHowManyTicketsItHolds() {
        val line = evidenceTicketLine("ga-floor", "", "", "").copy(
            objectType = "ga",
            displayLabel = "Standing floor",
            quantity = 3,
            sectionLabel = null,
            rowLabel = null,
            seatNumber = null,
        )

        val words = words(line)

        assertEquals("Standing floor", words.name)
        assertEquals(listOf(strings.ticketCount(3)), words.facts.map(PickerCartFact::text))
    }

    @Test
    fun aLabelThatIsNotANumberStandsWithoutTheWordForASeat() {
        val line = evidenceTicketLine("Lounge chair", "Section 102", "", "").copy(
            rowLabel = null,
            seatNumber = null,
        )

        assertEquals(listOf("Lounge chair"), words(line).facts.map(PickerCartFact::text))
    }

    @Test
    fun theLineBreaksBetweenTwoFactsAndNeverInsideOne() {
        val facts = listOf(PickerCartFact("Row", "D"), PickerCartFact("Seat", "6"))

        val text = pickerCartText("Stalls", facts, ink = SpanStyle()).text

        assertEquals("Stalls\u00a0· Row\u00a0D\u00a0· Seat\u00a06", text)
        assertEquals("two places to break", 2, text.count { it == ' ' })
    }

    @Test
    fun theOffersMarkStandsBehindTheNameOrBehindTheFactsWhereThereIsNone() {
        val seat = listOf(PickerCartFact("Seat", "6"))
        fun text(name: String) =
            pickerCartText(name, seat, ink = SpanStyle()) { append(" %") }.text

        assertEquals("Stalls %\u00a0· Seat\u00a06", text("Stalls"))
        assertEquals("Seat\u00a06 %", text(""))
    }

    @Test
    fun theCardIsReadOutAsOneSentenceWithoutSayingTheCategoryTwice() {
        val words = words(evidenceTicketLine("A-12", "Section 102", "A", "12"))

        val spoken = pickerCartSpokenLabel(words, "Standard", "USD 78.00", emptyList(), strings)

        assertEquals("Standard, Section 102 · Row A · Seat 12, USD 78.00", spoken)
        assertTrue(
            pickerCartSpokenLabel(words, "section 102", "", emptyList(), strings)
                .startsWith("Section 102 · Row A"),
        )
    }

    private fun words(line: SeatLayerPickerCartLine, seat: SeatLayerPickerSelectedSeat? = null) =
        pickerCartWords(line, seat, snapshot = null, strings = strings)

    private fun seat() = evidenceSuiteSeat().copy(
        id = "seat-A-12",
        sectionLabel = "Section 102",
        suite = null,
        tierId = "adult",
        tiers = listOf(tier("adult", "Adult"), tier("child", "Child")),
    )

    private fun tier(id: String, name: String) = SeatLayerPickerCategoryTier(
        id = id,
        name = name,
        price = 40.0,
        currency = "USD",
        restriction = null,
        buyerMessage = null,
    )
}
