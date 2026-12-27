package io.seatlayer.android

import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** `cart-lines-remove-v1`: several lines leave the cart in one command. */
class PickerCartLinesTest {
    private val removal = "picker.removeCartLine"

    @Test
    fun severalLinesLeaveWithOneCommandWhereThePageTakesThem() = runTest {
        val page = page(setOf(CART_LINES_REMOVE_CAPABILITY))

        page.controller.removeCartLines(listOf("ga-1", "ga-2"))
        page.controller.removeCartLines(listOf("A-1"))

        assertEquals(
            listOf<Pair<String, JsonElement?>>(
                removal to json("""{"labels":["ga-1","ga-2"]}"""),
                removal to json("""{"label":"A-1"}"""),
            ),
            page.commands,
        )
    }

    @Test
    fun theyLeaveOneAfterTheOtherWhereItDoesNot() = runTest {
        val page = page(emptySet())

        page.controller.removeCartLines(listOf("ga-1", "ga-2"))

        assertEquals(
            listOf<Pair<String, JsonElement?>>(
                removal to json("""{"label":"ga-1"}"""),
                removal to json("""{"label":"ga-2"}"""),
            ),
            page.commands,
        )
    }

    @Test
    fun aNameWithoutLettersIsSentToNobody() = runTest {
        val page = page(setOf(CART_LINES_REMOVE_CAPABILITY))

        val refusal = runCatching { page.controller.removeCartLines(listOf("ga-1", " ")) }

        assertTrue(refusal.exceptionOrNull() is SeatLayerException.Bridge)
        assertTrue(page.commands.isEmpty())
    }

    @Test
    fun standingTicketsAreMarkedWhileTheyLeaveAndNotOfferedBack() = runTest {
        val page = page(setOf(CART_LINES_REMOVE_CAPABILITY)) { _, _ -> null }
        val lines = page.controller.snapshot!!.cartLines

        val removed = async { page.controller.removeTogether(lines) }
        runCurrent()
        assertTrue(page.presentation.actionInFlight)
        assertEquals("ga-1", page.presentation.removalUndo?.line?.label)
        assertEquals(SeatLayerPickerRemovalPhase.AwaitingRemove, page.presentation.removalUndo?.phase)

        page.answerLast("{}")
        assertTrue(removed.await())
        assertNull(page.presentation.removalUndo)
        assertFalse(page.presentation.actionInFlight)
    }

    @Test
    fun aRefusalNamesTheTicketsTheBuyerSees() = runTest {
        val page = page(setOf(CART_LINES_REMOVE_CAPABILITY)) { _, _ ->
            RecordedPage.Answer.Err(json("""{"code":"conflict","message":"no"}"""))
        }

        assertFalse(page.controller.removeTogether(page.controller.snapshot!!.cartLines))

        assertEquals("Lawn", page.presentation.lastActionFailure?.label)
        assertNull(page.presentation.removalUndo)
    }

    @Test
    fun aSecondTicketWaitsItsTurn() = runTest {
        val page = page(emptySet()) { _, _ -> null }
        val (first, second) = page.controller.snapshot!!.cartLines

        val removals = listOf(first, second, first, second)
            .map { async { page.controller.removeWithUndo(it) } }
        runCurrent()
        assertEquals(1, page.commands.size)
        page.answerLast("{}")
        runCurrent()
        assertEquals("ga-2", page.presentation.removalUndo?.line?.label)
        page.answerLast("{}")

        // A second press on the same ticket is no other removal.
        assertEquals(listOf(true, true, false, false), removals.map { it.await() })
        assertEquals(
            listOf<Pair<String, JsonElement?>>(
                removal to json("""{"label":"ga-1"}"""),
                removal to json("""{"label":"ga-2"}"""),
            ),
            page.commands,
        )
    }

    @Test
    fun aTicketThatLeftWithTheOneBeforeItIsNotRemovedAgain() = runTest {
        val page = page(emptySet()) { _, _ -> null }
        val (first, second) = page.controller.snapshot!!.cartLines

        val removals = listOf(first, second).map { async { page.controller.removeWithUndo(it) } }
        runCurrent()
        page.snapshot(
            json(
                """{"schema":"$SEATLAYER_PICKER_SNAPSHOT_SCHEMA","sessionId":"s","revision":2,
                    "event":{"key":"ev_demo"},"selection":{"seats":[]}}""",
            ),
        )
        page.answerLast("{}")

        assertEquals(listOf(true, false), removals.map { it.await() })
        assertEquals(1, page.commands.size)
    }

    private fun page(
        capabilities: Set<String>,
        answer: (String, JsonElement?) -> RecordedPage.Answer? = { _, _ -> RecordedPage.Answer.Res() },
    ) = RecordedPage(capabilities, answer = answer).ready(
        json(
            """{"schema":"$SEATLAYER_PICKER_SNAPSHOT_SCHEMA","sessionId":"s","revision":1,
                "event":{"key":"ev_demo"},"selection":{"seats":[],"maxSelection":10},
                "cart":{"currency":"EUR","quantity":2,"items":[${ticket(1)},${ticket(2)}]}}""",
        ),
    )

    private fun ticket(number: Int) =
        """{"label":"ga-$number","displayLabel":"Lawn","objectId":"lawn","objectType":"ga",
            "unitPrice":25,"currency":"EUR","quantity":1}"""
}
