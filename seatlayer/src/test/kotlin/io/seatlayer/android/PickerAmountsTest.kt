package io.seatlayer.android

import app.cash.turbine.test
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** How many places of a standing area or a table one answer can ask for, and what a press on it asks. */
class PickerAmountsTest {
    @Test
    fun anAreaSaysItsOwnNameItsKindAndItsWayIn() {
        val area = snapshot(
            area = """"displayLabel":"Dance floor","displayType":"Standing","entrance":" Door 4 ",
                "bookingMode":"variable","minOccupancy":2,"maxOccupancy":8,
                "wheelchairPlaces":4,"wheelchairAvailable":3""",
        ).generalAdmissionAreas.single()

        assertEquals("Dance floor", area.displayLabel)
        assertEquals("Standing", area.displayType)
        assertEquals("Door 4", area.entrance)
        assertEquals("variable", area.bookingMode)
        assertEquals(listOf(2, 8, 4, 3), listOf(area.minOccupancy, area.maxOccupancy, area.wheelchairPlaces, area.wheelchairAvailable))
    }

    @Test
    fun oneByOneItIsAnyNumberThatIsFreeAndLeftInTheOrder() {
        assertEquals(SeatLayerPickerAmounts(1, 6, 40), amounts(""""available":40""", inCart = 4))
        assertEquals(SeatLayerPickerAmounts(1, 3, 3), amounts(""""available":3"""))
        assertEquals(SeatLayerPickerAmounts(1, 10, null), amounts(""""label":"Lawn""""))
        assertNull(amounts(""""available":0"""))
        assertNull(amounts(""""available":40""", inCart = 10))
    }

    @Test
    fun aPartyTakesAllOfItOrANumberInsideItsRange() {
        val whole = """"bookingMode":"whole","capacity":8,"available":8"""
        assertEquals(SeatLayerPickerAmounts(8, 8, 8), amounts(whole))
        // Never a part of it.
        assertNull(amounts(whole, inCart = 3))
        val range = """"bookingMode":"variable","minOccupancy":2,"maxOccupancy":8,"available":8"""
        assertEquals(SeatLayerPickerAmounts(2, 8, 8), amounts(range))
        assertEquals(SeatLayerPickerAmounts(2, 5, 8), amounts(range, inCart = 5))
        assertNull(amounts(range, inCart = 9))
    }

    @Test
    fun withTheWheelchairFilterItOffersItsWheelchairSpaces() {
        fun wheelchairs(area: String) = amounts(area, filter = "wheelchair")
        assertEquals(2, wheelchairs(""""available":40,"wheelchairPlaces":4,"wheelchairAvailable":2""")?.most)
        assertNull(wheelchairs(""""available":40"""))
        val party = """"bookingMode":"whole","capacity":8,"available":8"""
        assertNull(wheelchairs(party))
        assertEquals(8, wheelchairs("""$party,"wheelchairPlaces":1""")?.most)
    }

    @Test
    fun aWholeSuiteIsOneOfTheTicketsOfTheOrder() {
        val suite = snapshot(""""available":40""").copy(
            ticketCount = 13,
            cartLines = List(12) { line("S-$it").copy(suiteId = "s") } + line("A-1"),
        )

        assertEquals(8, suite.amountsOf(suite.generalAdmissionAreas.single())?.most)
    }

    @Test
    fun aTableTakesItsGuestsAsFarAsTheOrderHasRoom() {
        fun guests(inCart: Int, more: String = """"minOccupancy":2,"maxOccupancy":6""", own: Int = 0) =
            snapshot(""""available":1""", inCart).let { page ->
                val lines = if (own > 0) page.cartLines + line("V6").copy(quantity = own) else page.cartLines
                page.copy(cartLines = lines, ticketCount = inCart + own).amountsOf(table(more))
            }

        assertEquals(SeatLayerPickerAmounts(2, 6, 6), guests(inCart = 0))
        // Ten to the order: seven are in the cart, and three can come.
        assertEquals(SeatLayerPickerAmounts(2, 3, 6), guests(inCart = 7))
        // The guests it is in the cart for make room for themselves.
        assertEquals(SeatLayerPickerAmounts(2, 5, 6), guests(inCart = 5, own = 4))
        // What it takes at least is asked for also where the order is full: the page says why not.
        assertEquals(SeatLayerPickerAmounts(2, 2, 6), guests(inCart = 10))
        assertEquals(SeatLayerPickerAmounts(1, 8, 8), guests(inCart = 0, more = """"capacity":8"""))
        assertNull(guests(inCart = 0, more = """"capacity":8,"bookingMode":"whole""""))
    }

    @Test
    fun aPressAsksAboutTheAreaAsThePageLastCountedIt() {
        val page = RecordedPage().ready(document(1, """"available":12,"displayLabel":"Lawn""""))

        page.event("ga.click", json("""{"area":{"id":"lawn"}}"""))
        assertEquals(12, page.areaAskedAbout?.available)

        page.snapshot(document(2, """"available":7"""))
        assertEquals(7, page.areaAskedAbout?.available)

        // The last places went to other buyers.
        page.snapshot(document(3, """"available":0"""))
        assertNull(page.presentation.activePrompt)
    }

    @Test
    fun aPressAtTheLimitOfTheOrderIsAnsweredAsForASeat() = runTest {
        val page = RecordedPage().ready(document(1, """"available":12""", inCart = 10))
        page.holder.selectionLimits.test {
            page.event("ga.click", json("""{"area":{"id":"lawn"}}"""))
            assertEquals(10, awaitItem())

            // Sold out is another reason; see PickerRefusedPressesTest.
            page.snapshot(document(2, """"available":0""", inCart = 10))
            page.event("ga.click", json("""{"area":{"id":"lawn"}}"""))
            expectNoEvents()
        }
        assertNull(page.presentation.activePrompt)
    }

    @Test
    fun placesThatThePageDidNotTakeAreARefusal() = runTest {
        val page = RecordedPage(answer = { _, _ -> RecordedPage.Answer.Res(json("""{"held":false}""")) })
            .ready(document(1, """"available":12"""))
        page.event("ga.click", json("""{"area":{"id":"lawn"}}"""))

        val refusal = runCatching { page.controller.setGeneralAdmissionQuantity("lawn", 2) }

        val error = refusal.exceptionOrNull() as SeatLayerException.Bridge
        assertEquals(SeatLayerPickerErrorCodes.HOLD_UNAVAILABLE, error.details.code)
        assertEquals("picker.holdGA", page.presentation.lastActionFailure?.command)
        assertTrue(page.presentation.activePrompt is SeatLayerPickerPrompt.GeneralAdmission)
    }

    @Test
    fun theCardOfAnAreaStaysUntilItsOwnAnswerIsThere() = runTest {
        val page = RecordedPage(answer = { _, _ -> null }).ready(document(1, """"available":2"""))
        page.event("ga.click", json("""{"area":{"id":"lawn"}}"""))

        val answer = async { runCatching { page.controller.setGeneralAdmissionQuantity("lawn", 2) } }
        runCurrent()
        // The hold took the last two places, and the page has not answered yet.
        page.snapshot(document(2, """"available":0""", inCart = 2))
        assertEquals("lawn", page.areaAskedAbout?.id)
        page.controller.back()
        assertEquals("lawn", page.areaAskedAbout?.id)

        page.answerLast("""{"held":true}""")
        assertTrue(answer.await().isSuccess)
        assertNull(page.presentation.activePrompt)
    }

    @Test
    fun anAreaThatWasSoldOutUnderTheAnswerIsAskedAboutNoLonger() = runTest {
        val page = RecordedPage(answer = { _, _ -> null }).ready(document(1, """"available":2"""))
        page.event("ga.click", json("""{"area":{"id":"lawn"}}"""))

        val answer = async { runCatching { page.controller.setGeneralAdmissionQuantity("lawn", 2) } }
        runCurrent()
        page.snapshot(document(2, """"available":0"""))
        page.answerLast("""{"held":false}""")

        assertTrue(answer.await().isFailure)
        assertNull(page.presentation.activePrompt)
    }

    @Test
    fun anAnswerForOneAreaLeavesTheCardOfAnother() = runTest {
        val page = RecordedPage().ready(document(1, """"available":2"""))
        page.event("ga.click", json("""{"area":{"id":"lawn"}}"""))

        page.controller.setGeneralAdmissionQuantity("floor", 1)

        assertEquals("lawn", page.areaAskedAbout?.id)
    }

    private val RecordedPage.areaAskedAbout: SeatLayerPickerGeneralAdmissionArea?
        get() = (presentation.activePrompt as? SeatLayerPickerPrompt.GeneralAdmission)?.area

    private fun amounts(area: String, inCart: Int = 0, filter: String? = null): SeatLayerPickerAmounts? =
        snapshot(area, inCart, filter).let { it.amountsOf(it.generalAdmissionAreas.single()) }

    private fun table(more: String): SeatLayerPickerSelectedSeat {
        val mode = if ("bookingMode" in more) "" else """"bookingMode":"variable","""
        val seat = """{"id":"t6","label":"V6","objectType":"table",$mode$more}"""
        val page = """{"schema":"$SEATLAYER_PICKER_SNAPSHOT_SCHEMA","sessionId":"s","revision":1,
            "event":{"key":"ev_demo"},"selection":{"seats":[$seat]}}"""
        return requireNotNull(decodeSeatLayerPickerSnapshot(json(page))).selection.single()
    }

    private fun snapshot(area: String, inCart: Int = 0, filter: String? = null) =
        requireNotNull(decodeSeatLayerPickerSnapshot(document(1, area, inCart, filter)))

    private fun line(label: String) = requireNotNull(
        decodeSeatLayerPickerSnapshot(document(1, """"available":1""", inCart = 1)),
    ).cartLines.single().copy(label = label)

    private fun document(
        revision: Int,
        area: String,
        inCart: Int = 0,
        filter: String? = null,
    ): JsonElement {
        val lines = (1..inCart).joinToString(",") {
            """{"label":"A-$it","objectType":"seat","unitPrice":25,"currency":"EUR","quantity":1}"""
        }
        val filters = filter?.let { "\"$it\"" }.orEmpty()
        return json(
            """{"schema":"$SEATLAYER_PICKER_SNAPSHOT_SCHEMA","sessionId":"s","revision":$revision,
                "event":{"key":"ev_demo"},"selection":{"seats":[],"maxSelection":10},
                "catalog":{"gaAreas":[{"id":"lawn",$area}]},
                "map":{"accessibilityFilter":[$filters]},
                "cart":{"currency":"EUR","quantity":$inCart,"items":[$lines]}}""",
        )
    }
}
