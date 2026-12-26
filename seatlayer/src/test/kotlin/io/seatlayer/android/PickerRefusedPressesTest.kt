package io.seatlayer.android

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Presses on places that cannot be bought now: no card, nothing in the cart, and the reason once. */
class PickerRefusedPressesTest {
    @Test
    fun aPressWhileSalesAreClosedIsGivenBack() = runTest {
        for (confirm in listOf(true, false)) {
            val page = page(confirm, answers = false).ready(document(1))
            page.holder.refusedPresses.test {
                page.snapshot(document(2, seats = listOf(seat("A-1"))))

                assertEquals(SeatLayerPickerRefusedPress.SalesClosed, awaitItem())
                page.waitForGivenBack("A-1")
                // The page still has the seat until it answers: no other word for one press.
                page.snapshot(document(3, seats = listOf(seat("A-1"))))
                expectNoEvents()
            }
            assertNull(page.presentation.candidateSeat)
            assertTrue(page.cart.isEmpty())
            assertTrue(page.controller.snapshot!!.selection.isEmpty())
            assertEquals(0, page.controller.snapshot!!.ticketCount)
        }
    }

    @Test
    fun theSameSeatPressedAgainIsGivenBackAgain() = runTest {
        val page = page().ready(document(1))
        page.holder.refusedPresses.test {
            page.snapshot(document(2, seats = listOf(seat("A-1"))))
            awaitItem()
            page.waitForGivenBack("A-1")
            page.snapshot(document(3))

            page.snapshot(document(4, seats = listOf(seat("A-1"))))
            awaitItem()
            page.waitForGivenBack("A-1", "A-1")
        }
    }

    @Test
    fun aSecondPressBeforeThePageHasTakenItBackAsksNothingEither() = runTest {
        val page = page(answers = false).ready(document(1))
        page.holder.refusedPresses.test {
            page.snapshot(document(2, seats = listOf(seat("A-1"))))
            awaitItem()

            page.event("seat.retap", json("""{"seat":${seat("A-1")}}"""))
            awaitItem()
        }
        assertNull(page.presentation.candidateSeat)
    }

    @Test
    fun aTableIsGivenBackToo() = runTest {
        val page = page().ready(document(1))

        page.snapshot(document(2, seats = listOf(TABLE)))

        page.waitForGivenBack("V6")
        assertNull(page.presentation.pendingTable)
        assertNull(page.presentation.activePrompt)
    }

    @Test
    fun whatTheBuyerHasStaysAndCanStillBeRemoved() = runTest {
        val held = seat("A-1", ""","status":"held"""")
        val page = page().ready(document(1, closed = false, hold = "picker", seats = listOf(held)))

        page.snapshot(document(2, hold = "picker", seats = listOf(held)))
        assertEquals(listOf("A-1"), page.cart)

        page.snapshot(document(3, hold = "picker", seats = listOf(held, seat("A-2"))))
        page.waitForGivenBack("A-2")
        assertEquals(listOf("A-1"), page.cart)
        assertNull(page.presentation.candidateSeat)

        page.event("seat.retap", json("""{"seat":$held}"""))
        assertEquals("A-1", page.presentation.seatAwaitingRemoval?.label)
        page.waitForGivenBack("A-2")
    }

    @Test
    fun whenSalesCloseTheCartStaysAndAnOpenQuestionGoes() = runTest {
        val page = page().ready(document(1, closed = false))
        page.snapshot(document(2, closed = false, seats = listOf(seat("A-1"))))
        page.controller.confirmPending()
        page.snapshot(document(3, closed = false, seats = listOf(seat("A-1"), seat("A-2"))))
        assertEquals("A-2", page.presentation.candidateSeat?.label)

        page.snapshot(document(4, seats = listOf(seat("A-1"), seat("A-2"))))

        page.waitForGivenBack("A-2")
        assertNull(page.presentation.candidateSeat)
        assertEquals(listOf("A-1"), page.cart)
    }

    @Test
    fun aHoldThatComesBackBringsItsSeats() {
        val page = page(confirm = false).ready(document(1))

        page.snapshot(document(2, hold = "host", seats = listOf(seat("A-1"))))

        assertEquals(listOf("A-1"), page.cart)
        assertTrue(page.commands.none { it.first == "picker.deselectObjects" })
    }

    @Test
    fun beforeASaleOpensItsPageSaysClosedAndSeatsCanBeChosen() {
        val page = page().ready(document(1, line = WAITING))

        page.snapshot(document(2, line = WAITING, seats = listOf(seat("A-1"))))

        assertEquals("A-1", page.presentation.candidateSeat?.label)
    }

    @Test
    fun aStandingAreaThatCannotBeSoldSaysWhy() = runTest {
        val page = page().ready(document(1))
        fun press() = page.event("ga.click", json("""{"area":{"id":"lawn"}}"""))
        page.holder.refusedPresses.test {
            press()
            assertEquals(SeatLayerPickerRefusedPress.SalesClosed, awaitItem())

            page.snapshot(document(2, closed = false, free = 0))
            press()
            press()
            assertEquals(SeatLayerPickerRefusedPress.SoldOut, awaitItem())
            assertEquals(SeatLayerPickerRefusedPress.SoldOut, awaitItem())

            // The page adds no standing places to a hold that the app has taken to its checkout.
            page.snapshot(document(3, closed = false, hold = "host", seats = listOf(seat("A-1"))))
            press()
            expectNoEvents()
        }
        val refusal = page.presentation.lastActionError as SeatLayerException.Bridge
        assertEquals(SeatLayerPickerErrorCodes.HOLD_OWNED_BY_HOST, refusal.details.code)
        assertNull(page.presentation.activePrompt)

        page.snapshot(document(4, closed = false, hold = "picker", seats = listOf(seat("A-1"))))
        press()
        assertTrue(page.presentation.activePrompt is SeatLayerPickerPrompt.GeneralAdmission)
    }

    private fun page(confirm: Boolean = true, answers: Boolean = true) = RecordedPage(
        behavior = SeatLayerPickerBehavior(confirmSelection = confirm),
        answer = { _, _ -> RecordedPage.Answer.Res().takeIf { answers } },
    )

    private val RecordedPage.cart: List<String>
        get() = presentation.confirmedCart(controller.snapshot).items.map { it.label }

    private fun RecordedPage.waitForGivenBack(vararg seats: String) {
        fun given() = synchronized(commands) { commands.toList() }
            .filter { it.first == "picker.deselectObjects" }
            .flatMap { (_, payload) -> payload?.get("objects") as JsonArray }
            .map { (it as JsonPrimitive).content }
        val until = System.nanoTime() + 5_000_000_000
        while (given() != seats.toList() && System.nanoTime() < until) Thread.sleep(5)
        assertEquals(seats.toList(), given())
    }

    private fun seat(label: String, more: String = "") =
        """{"id":"id-$label","label":"$label","objectType":"seat"$more}"""

    private fun document(
        revision: Int,
        closed: Boolean = true,
        seats: List<String> = emptyList(),
        hold: String? = null,
        free: Int = 5,
        line: String = "null",
    ): JsonElement = json(
        """{"schema":"$SEATLAYER_PICKER_SNAPSHOT_SCHEMA","sessionId":"s","revision":$revision,
            "event":{"key":"ev_demo","salesClosed":$closed},
            "selection":{"seats":[${seats.joinToString()}],"maxSelection":10},
            "catalog":{"gaAreas":[{"id":"lawn","available":$free}]},
            "hold":{"active":${hold != null},"ownership":"${hold.orEmpty()}"},"line":$line}""",
    )

    private companion object {
        const val WAITING = """{"button":{"words":"Opens in 12:05"}}"""
        const val TABLE = """{"id":"t6","label":"V6","objectType":"table",
            "bookingMode":"variable","minOccupancy":2,"maxOccupancy":6}"""
    }
}
