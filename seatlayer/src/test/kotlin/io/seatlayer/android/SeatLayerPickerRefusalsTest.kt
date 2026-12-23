package io.seatlayer.android

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a refused action leaves behind for the buyer to read. */
class SeatLayerPickerRefusalsTest {
    private val snapshot = RecordedPayloads["snapshot-line-waiting"]

    @Test
    fun thePagesSentenceIsReadFromTheDetails() {
        fun sentence(raw: String) = BridgeErrorDetails.decode(json(raw)).buyerMessage

        assertEquals(
            "320 ahead of you",
            BridgeErrorDetails.decode(RecordedPayloads["err-line-waiting"]).buyerMessage,
        )
        assertNull(sentence("""{"code":"conflict","message":"seat conflict"}"""))
        assertNull(sentence("""{"code":"conflict","details":{"buyerMessage":"  "}}"""))
        assertNull(sentence("""{"code":"conflict","details":{"buyerMessage":7}}"""))
        assertNull(SeatLayerException.Transport("no line").buyerMessage)
    }

    @Test
    fun aRefusalKeepsWhatTheBuyerHadAskedFor() = runTest {
        val page = refusing()

        val best = refused { page.controller.bestAvailable(quantity = 3) }
        assertSame(best, page.presentation.lastActionError)
        assertEquals(
            SeatLayerPickerActionFailure("picker.bestAvailable", quantity = 3),
            page.presentation.lastActionFailure,
        )

        val label = page.controller.snapshot!!.cartLines.single().label
        assertEquals(false, page.controller.removeWithUndo(page.controller.snapshot!!.cartLines.single()))
        assertEquals(
            SeatLayerPickerActionFailure("picker.removeCartLine", label = label),
            page.presentation.lastActionFailure,
        )
        assertEquals(2, page.commands.size)
    }

    @Test
    fun aRemovedSuiteIsCalledByItsName() = runTest {
        val page = refusing(RecordedPayloads["snapshot-suite-held"].toString())

        refused { page.controller.removeObject("D-3") }

        assertEquals("Stalls D", page.presentation.lastActionFailure?.label)
    }

    @Test
    fun theNextActionTakesTheOldSentenceAway() = runTest {
        var refuse = true
        val page = RecordedPage { _, _ ->
            if (refuse) RecordedPage.Answer.Err(RecordedPayloads["err-line-waiting"])
            else RecordedPage.Answer.Res()
        }.ready(snapshot)
        refused { page.controller.bestAvailable(quantity = 2) }

        refuse = false
        page.controller.bestAvailable(quantity = 2)

        assertNull(page.presentation.lastActionError)
        assertNull(page.presentation.lastActionFailure)
    }

    @Test
    fun aCameraMoveThatFailsIsNothingToTellTheBuyer() = runTest {
        val page = refusing()

        refused { page.controller.zoomIn() }
        refused { page.controller.extendHold() }

        assertNull(page.presentation.lastActionError)
    }

    @Test
    fun aPageThatGoesAwayUnderACommandLeavesNoSentence() = runTest {
        val holder = refusing().holder

        holder.recordActionError(SeatLayerException.Destroyed())

        assertNull(holder.state.value.presentation.lastActionError)
        assertTrue(holder.state.value.lastError is SeatLayerException.Destroyed)
    }

    @Test
    fun anErrorEventReachesTheBuyerOnlyWithASentenceForThem() {
        val page = refusing()

        page.event("error", json("""{"code":"render_failed","message":"webgl"}"""))
        assertNull(page.presentation.lastActionError)
        assertEquals("render_failed", page.holder.state.value.lastError?.code)

        page.event("error", RecordedPayloads["err-line-waiting"])
        assertEquals("320 ahead of you", page.presentation.lastActionError?.buyerMessage)
        assertNull(page.presentation.lastActionFailure)
    }

    private fun refusing(first: String = snapshot.toString()): RecordedPage =
        RecordedPage { _, _ ->
            RecordedPage.Answer.Err(json("""{"code":"conflict","message":"seat conflict"}"""))
        }.ready(json(first))

    private suspend fun refused(action: suspend () -> Unit): SeatLayerException = try {
        action()
        throw AssertionError("Expected a refusal")
    } catch (error: SeatLayerException) {
        error
    }
}
