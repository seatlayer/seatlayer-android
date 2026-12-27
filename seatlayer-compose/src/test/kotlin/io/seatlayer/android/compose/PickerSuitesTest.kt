package io.seatlayer.android.compose

import io.seatlayer.android.BridgeErrorDetails
import io.seatlayer.android.HoldConflict
import io.seatlayer.android.SeatLayerException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** How a whole suite is read for the places that draw it, with no screen in the way. */
public class PickerSuitesTest {
    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val suite = PickerSuiteFace("suite-4", "Suite 4", 12, evidenceSuite())

    @Test
    public fun aSuiteIsNamedByItsNameAndItsGuests() {
        val names = pickerSeatCardNames(
            seats = listOf(evidenceSuiteSeat()),
            snapshot = null,
            strings = strings,
            category = null,
            suite = suite,
        )

        assertEquals("12 guests", names.place)
        assertEquals("Suite 4", names.title)
    }

    @Test
    public fun aSeatOfASuiteStandsForTheWholeOfIt() {
        // Before the page has described the suite, the seat still names it.
        val face = requireNotNull(pickerSuiteBehind(evidenceSuiteSeat(3), snapshot = null))

        assertEquals("Suite 4", face.name)
        assertEquals(12, face.guests)
        assertTrue(face.untold)
        assertEquals("${strings.guestsWord} 12", face.summary(strings))
        assertEquals(emptyList<String>(), face.notes)
        assertNull(pickerSuiteBehind(evidenceSuiteSeat().copy(suite = null), snapshot = null))
    }

    @Test
    public fun thePageSaysWhatASuiteIsAndWhatComesWithIt() {
        assertEquals("12 guests · Whole suite", suite.summary(strings))
        assertEquals(listOf("Rows A–B, seats 1–6", "Private bar and parking"), suite.notes)

        val bare = suite.copy(told = evidenceSuite().copy(placeText = null, includedText = null))
        assertEquals(emptyList<String>(), bare.notes)
    }

    @Test
    public fun theLinesOfASuiteAreOneWhereTheFirstOfThemStood() {
        val before = evidenceTicketLine("A-12", "Section 102", "A", "12")
        val after = evidenceTicketLine("A-13", "Section 102", "A", "13")
        val seats = evidenceSuiteLines()

        val shown = pickerSuitesAsOne(listOf(before, seats[0], after) + seats.drop(1))

        assertEquals(listOf(before, seats[0], after), shown)
        // Without a suite every line stands, two seats of one row included.
        assertEquals(listOf(before, after), pickerSuitesAsOne(listOf(before, after)))
    }

    @Test
    public fun theClosedCartSaysASuitesNameOnce() {
        val items = listOf(evidenceTicketLine("A-12", "Section 102", "A", "12")) +
            evidenceSuiteLines()

        assertEquals("Section 102 A-12, Suite 4", pickerCartSeatLine(items, snapshot = null, strings = strings))
    }

    @Test
    public fun aRefusalNamesTheSuiteOnceAndNoneOfItsSeats() {
        val lost = listOf("S4-A-1", "S4-A-2", "S4-A-3", "S4-A-4")
        val names = lost.associateWith { "Suite 4" }

        assertEquals(
            strings.labelNoLongerAvailable("Suite 4"),
            pickerErrorWords(taken(lost), strings, suiteNames = names).message,
        )
        assertEquals(
            strings.labelsNoLongerAvailable("Suite 4, A-12"),
            pickerErrorWords(taken(lost + "A-12"), strings, suiteNames = names).message,
        )
    }

    private fun taken(labels: List<String>) = SeatLayerException.Bridge(
        BridgeErrorDetails(
            code = "conflict",
            message = "409 seats_taken",
            retryable = false,
            conflicts = labels.map { HoldConflict(it, "held") },
            metadata = null,
        ),
    )
}
