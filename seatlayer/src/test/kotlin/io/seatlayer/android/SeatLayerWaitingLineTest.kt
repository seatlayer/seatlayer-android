package io.seatlayer.android

import app.cash.turbine.test
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlinx.serialization.json.JsonNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** `waiting-line-v1`: the page runs the line, the picker says what it says. */
class SeatLayerWaitingLineTest {
    private val before = RecordedPayloads["snapshot-line-before"]
    private val waiting = RecordedPayloads["snapshot-line-waiting"]

    @Test
    fun theSnapshotCarriesTheButtonAndTheNote() {
        val line = requireNotNull(RecordedPayloads.snapshot("snapshot-line-before").line)

        assertEquals("Opens in 1:59:54", line.button?.words)
        assertNull(line.button?.fill)
        assertFalse(line.button!!.joins)
        assertEquals("Keep this page open. It opens by itself.", line.note?.sentence)
        assertTrue(line.note!!.heading.startsWith("Tickets go on sale today at"))
        assertNull(line.turn)
        assertTrue(line.speaks)
    }

    @Test
    fun theTurnHasWordsAndAnEndAndLeavesTheButtonToTheBuyer() {
        val line = requireNotNull(
            decodeSeatLayerWaitingLine(RecordedPayloads["evt-picker-line-turn"]["line"]),
        )

        assertEquals(SeatLayerWaitingLineTurn("Your turn", 1_798_039_347_811.0), line.turn)
        assertFalse(line.speaks)
    }

    @Test
    fun aPartWithoutItsWordsIsLeftOut() {
        val line = decodeSeatLayerWaitingLine(
            json(
                """{"button":{"words":" ","fill":20},"note":{"heading":7},
                    "turn":{"words":"Your turn","endsAt":"soon"}}""",
            ),
        )

        assertEquals(SeatLayerWaitingLine(), line)
        assertNull(decodeSeatLayerWaitingLine(json(""""later"""")))
        assertNull(decodeSeatLayerWaitingLine(JsonNull))
        assertNull(decodeSeatLayerWaitingLine(null))
    }

    @Test
    fun theFillStaysBetweenNoneAndAll() {
        fun fill(raw: String) = decodeSeatLayerWaitingLine(
            json("""{"button":{"words":"Wait","fill":$raw,"joins":1}}"""),
        )?.button

        assertEquals(42.5, fill("42.5")?.fill)
        assertEquals(100.0, fill("250")?.fill)
        assertEquals(0.0, fill("-3")?.fill)
        assertNull(fill("\"42\"")?.fill)
        assertFalse(fill("42")!!.joins)
    }

    @Test
    fun theLastOfAnEventAndASnapshotCounts() {
        val page = RecordedPage().ready(before)
        assertEquals("Opens in 1:59:54", page.holder.waitingLine.value?.button?.words)

        page.event("picker.line", RecordedPayloads["evt-picker-line-before"])
        assertEquals("Opens in 1:59:55", page.holder.waitingLine.value?.button?.words)

        page.snapshot(before.revised(8, "line" to JsonNull))
        assertNull(page.holder.waitingLine.value)

        page.event("picker.line", RecordedPayloads["evt-picker-line-turn"])
        assertEquals("Your turn", page.holder.waitingLine.value?.turn?.words)
        page.event("picker.line", json("""{"line":null}"""))
        assertNull(page.holder.waitingLine.value)
    }

    @Test
    fun aTickOfTheCountdownLeavesThePickerStateAlone() {
        val page = RecordedPage().ready(before)
        val state = page.holder.state.value

        page.event("picker.line", RecordedPayloads["evt-picker-line-before"])

        assertSame(state, page.holder.state.value)
    }

    @Test
    fun anEventWithoutALineInItChangesNothing() {
        val page = RecordedPage().ready(before)

        page.event("picker.line", json("{}"))
        page.event("picker.line", json("""{"line":"soon"}"""))

        assertEquals("Opens in 1:59:54", page.holder.waitingLine.value?.button?.words)
    }

    @Test
    fun aPageThatDoesNotNameTheCapabilityHasNoLine() = runTest {
        val page = RecordedPage(capabilities = emptySet()).ready(before)
        page.event("picker.line", RecordedPayloads["evt-picker-line-before"])

        assertNull(page.holder.waitingLine.value)
        assertNull(page.controller.snapshot?.line)
        assertFalse(page.controller.joinLine())
        assertTrue(page.commands.isEmpty())
        // Closed is then closed, as on every event before the line existed.
        assertTrue(SeatLayerPickerProjections.isProvenEmpty(page.controller.snapshot))
    }

    @Test
    fun aSaleThatHasNotOpenedIsNotAnEmptyVenue() {
        val snapshot = RecordedPayloads.snapshot("snapshot-line-before")

        assertTrue(snapshot.event.salesClosed)
        assertFalse(SeatLayerPickerProjections.isProvenEmpty(snapshot))
        assertTrue(SeatLayerPickerProjections.isProvenEmpty(snapshot, null))
    }

    @Test
    fun twoPressesOnTheLineAreOneRequestAndOneAnswer() = runTest {
        val page = RecordedPage { command, _ ->
            if (command == JOIN_LINE_COMMAND) null else RecordedPage.Answer.Res()
        }.ready(before)

        val first = async { page.controller.joinLine() }
        val second = async { page.controller.joinLine() }
        yield()
        assertTrue(page.holder.joiningLine.value)
        assertEquals(1, page.commands.count { it.first == JOIN_LINE_COMMAND })
        page.answerLast("""{"joined":true}""")

        assertTrue(first.await())
        assertTrue(second.await())
        assertFalse(page.holder.joiningLine.value)
        assertEquals(1, page.commands.size)
    }

    @Test
    fun aFailedJoinIsSaidOnceAndNeverSentAgain() = runTest {
        val page = RecordedPage { _, _ ->
            RecordedPage.Answer.Err(json("""{"code":"command_failed","message":"no"}"""))
        }.ready(before)

        try {
            page.controller.joinLine()
            fail("Expected the refusal")
        } catch (error: SeatLayerException.Bridge) {
            assertSame(error, page.presentation.lastActionError)
        }

        assertEquals(JOIN_LINE_COMMAND, page.presentation.lastActionFailure?.command)
        assertEquals(1, page.commands.size)
        assertFalse(page.holder.joiningLine.value)
    }

    @Test
    fun aReadOnlyPickerJoinsNoLine() = runTest {
        val page = RecordedPage(behavior = SeatLayerPickerBehavior(readOnly = true)).ready(before)

        assertFalse(page.controller.joinLine())
        assertTrue(page.commands.isEmpty())
    }

    @Test
    fun aNoticeKeepsItsToneAndAnUnknownOneIsNeutral() = runTest {
        val page = RecordedPage().ready(waiting)
        page.holder.notices.test {
            page.event("picker.notice", RecordedPayloads["evt-picker-notice"])
            assertEquals(
                SeatLayerPickerNotice("It’s your turn", SeatLayerPickerNoticeTone.Success),
                awaitItem(),
            )
            page.event("picker.notice", json("""{"message":"Back in line","tone":"warning"}"""))
            assertEquals(SeatLayerPickerNoticeTone.Warning, awaitItem().tone)
            page.event("picker.notice", json("""{"message":"Hello","tone":"loud"}"""))
            assertEquals(SeatLayerPickerNoticeTone.Neutral, awaitItem().tone)
            page.event("picker.notice", json("""{"tone":"success"}"""))
            expectNoEvents()
        }
    }

    @Test
    fun aTapPastTheLimitSaysTheLimitAndNothingWithoutOne() = runTest {
        val page = RecordedPage(capabilities = emptySet()).ready(waiting)
        page.holder.selectionLimits.test {
            page.event("selection.limit", json("""{"maxSelection":4}"""))
            assertEquals(4, awaitItem())
            page.event("selection.limit", json("{}"))
            page.event("selection.limit", json("""{"maxSelection":0}"""))
            page.event("selection.limit", json("""{"maxSelection":"4"}"""))
            expectNoEvents()
        }
    }

    @Test
    fun aHoldOutsideTheTurnIsRefusedOnceInThePagesWordsAndTheCartStays() = runTest {
        val page = RecordedPage { command, _ ->
            if (command == "picker.continue") {
                RecordedPage.Answer.Err(RecordedPayloads["err-line-waiting"])
            } else {
                RecordedPage.Answer.Res()
            }
        }.ready(waiting)
        page.controller.confirmPending()

        try {
            page.controller.handoffCheckout { fail("Nothing was held") }
            fail("Expected the refusal")
        } catch (error: SeatLayerException.Bridge) {
            assertEquals(SeatLayerPickerErrorCodes.LINE_WAITING, error.code)
            assertEquals("320 ahead of you", error.buyerMessage)
        }

        assertEquals(listOf("picker.continue"), page.commands.map { it.first })
        assertEquals("picker.continue", page.presentation.lastActionFailure?.command)
        assertEquals(1, page.presentation.confirmedCart(page.controller.snapshot).items.size)
        assertTrue(page.controller.canCheckout)
    }

    @Test
    fun aNewLoadForgetsTheLine() {
        val page = RecordedPage().ready(before)

        page.holder.beginLoading()

        assertNull(page.holder.waitingLine.value)
    }
}
