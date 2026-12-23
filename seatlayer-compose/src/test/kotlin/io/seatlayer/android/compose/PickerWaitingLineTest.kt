package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerNotice
import io.seatlayer.android.SeatLayerPickerNoticeTone
import io.seatlayer.android.SeatLayerPickerThemeMode
import io.seatlayer.android.SeatLayerWaitingLine
import io.seatlayer.android.SeatLayerWaitingLineButton
import io.seatlayer.android.SeatLayerWaitingLineNote
import io.seatlayer.android.SeatLayerWaitingLineTurn
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** What the waiting line of a big on-sale changes on the screen, and what it leaves alone. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerWaitingLineTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val commands = mutableListOf<String>()

    @Test
    public fun theLineHasTheButtonUntilSeatsAreHeld() {
        val button = SeatLayerWaitingLineButton("320 ahead of you", fill = 42.0)

        val waiting = requireNotNull(pickerLineCtaState(button, false, false, false))
        assertEquals("320 ahead of you", waiting.label)
        assertFalse(waiting.enabled)
        assertTrue(waiting.statesReason)

        assertNull(pickerLineCtaState(button, holdActive = true, joining = false, seatCardOpen = false))
        assertNull(pickerLineCtaState(null, holdActive = false, joining = false, seatCardOpen = false))
    }

    @Test
    public fun onlyAnOfferToJoinCanBePressedAndOnlyOnce() {
        val button = SeatLayerWaitingLineButton("Join the line", joins = true)

        val offer = requireNotNull(pickerLineCtaState(button, false, joining = false, seatCardOpen = false))
        assertTrue(offer.enabled)
        assertFalse(offer.statesReason)
        assertFalse(offer.findsBestSeats)
        val asked = requireNotNull(pickerLineCtaState(button, false, joining = true, seatCardOpen = false))
        assertFalse(asked.enabled)
        val behindACard = requireNotNull(pickerLineCtaState(button, false, joining = false, seatCardOpen = true))
        assertFalse(behindACard.enabled)
    }

    @Test
    public fun aTickRedrawsTheButtonAndNothingAroundIt() {
        val scope = scope(PickerEvidenceScenario.SectionFocus)
        scope.stateHolder.hearLine(counting("Opens in 12:05"))
        var surroundings = 0
        show(scope) {
            Column {
                SideEffect { surroundings += 1 }
                SeatLayerPickerHeader(onClose = {})
                SeatLayerPickerLineNote()
                SeatLayerBookButton(onFindBestSeats = {})
            }
        }
        composeRule.onNodeWithText("Opens in 12:05").assertIsNotEnabled()
        composeRule.onNodeWithText("Tickets go on sale at 18:30").assertExists()
        val drawn = surroundings

        scope.stateHolder.hearLine(counting("Opens in 12:04"))
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Opens in 12:04").assertExists()
        composeRule.onAllNodesWithText("Opens in 12:05").assertCountEquals(0)
        assertEquals(drawn, surroundings)

        // The line has nothing more to say: the button is the buyer's again.
        scope.stateHolder.hearLine(null)
        composeRule.waitForIdle()
        composeRule.onNodeWithText(strings.findBestSeatsCta).assertIsEnabled()
        composeRule.onAllNodesWithText("Tickets go on sale at 18:30").assertCountEquals(0)
    }

    @Test
    public fun aPressOnTheOfferJoinsTheLineAndBuysNothing() {
        val scope = scope(PickerEvidenceScenario.SectionFocus)
        scope.stateHolder.hearLine(
            SeatLayerWaitingLine(button = SeatLayerWaitingLineButton("Join the line", joins = true)),
        )
        show(scope) { SeatLayerBookButton() }

        composeRule.onNodeWithText("Join the line").assertHasClickAction().performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("picker.joinLine"), commands)
    }

    @Test
    public fun seatsAlreadyHeldKeepTheirButtonAndTheirClock() {
        val scope = scope(PickerEvidenceScenario.Cart)
        scope.stateHolder.hearLine(
            SeatLayerWaitingLine(
                button = SeatLayerWaitingLineButton("320 ahead of you"),
                turn = SeatLayerWaitingLineTurn("Your turn", NOW + 60_000.0),
            ),
        )
        show(scope) {
            Column {
                SeatLayerPickerHoldCountdown()
                SeatLayerBookButton()
            }
        }

        composeRule.onNodeWithText(strings.continueToCheckout).assertExists()
        composeRule.onNodeWithText("8:00").assertExists()
        composeRule.onAllNodesWithText("Your turn", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("320 ahead of you").assertCountEquals(0)
    }

    @Test
    public fun theTurnCountsInTheHoldsPillAndStopsAtZero() {
        val scope = scope(PickerEvidenceScenario.SectionFocus)
        scope.stateHolder.hearLine(
            SeatLayerWaitingLine(turn = SeatLayerWaitingLineTurn("Your turn", NOW + 272_000.0)),
        )
        show(scope) { SeatLayerPickerHoldCountdown() }

        composeRule.onNodeWithText("Your turn").assertExists()
        composeRule.onNodeWithText("4:32").assertExists()
        composeRule.onNodeWithContentDescription("Your turn, ${strings.timeRemaining}").assertExists()

        scope.stateHolder.hearLine(
            SeatLayerWaitingLine(turn = SeatLayerWaitingLineTurn("Your turn", NOW - 1.0)),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("0:00").assertExists()
    }

    @Test
    public fun nothingSaysThatSalesAreClosedWhileTheLineSpeaks() {
        val scope = scope(PickerEvidenceScenario.SectionFocus, salesClosed = true)
        scope.stateHolder.hearLine(counting("Opens in 12:05"))
        show(scope) {
            Column {
                SeatLayerPickerHeader(onClose = {})
                SeatLayerPickerSalesClosedStatement()
                SeatLayerBookButton()
                if (pickerProvenEmpty()) SeatLayerPickerEmptyView()
            }
        }

        composeRule.onAllNodesWithText(strings.salesClosed).assertCountEquals(0)
        composeRule.onAllNodesWithText(strings.salesClosedPill).assertCountEquals(0)
        composeRule.onAllNodesWithText(strings.salesClosedCta).assertCountEquals(0)
        composeRule.onAllNodesWithText(strings.soldOutTitle).assertCountEquals(0)

        // The page has nothing more to say about a line, so the event speaks for itself.
        scope.stateHolder.hearLine(null)
        composeRule.waitForIdle()
        composeRule.onNodeWithText(strings.salesClosedCta).assertIsNotEnabled()
        composeRule.onAllNodesWithText(strings.salesClosed)[0].assertExists()
    }

    @Test
    public fun theNoteIsAnnouncedOnceAndTheButtonNever() {
        val scope = scope(PickerEvidenceScenario.SectionFocus)
        scope.stateHolder.hearLine(counting("Opens in 12:05"))
        composeRule.mainClock.autoAdvance = false
        show(scope) {
            Column {
                SeatLayerPickerLineNote()
                SeatLayerBookButton()
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        val live = SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)
        val quiet = SemanticsMatcher.keyNotDefined(SemanticsProperties.LiveRegion)
        composeRule.onNodeWithText("Tickets go on sale at 18:30").assert(live)
        composeRule.onNodeWithText("Opens in 12:05").assert(quiet)
        composeRule.mainClock.advanceTimeBy(1_500)
        composeRule.onNodeWithText("Tickets go on sale at 18:30").assert(quiet)
    }

    @Test
    public fun aNoticeKeepsItsToneAndALimitIsAWarningWithItsNumber() {
        assertEquals(
            SeatLayerPickerToast("It's your turn", SeatLayerPickerToastTone.Success),
            pickerNoticeToast(SeatLayerPickerNotice("It's your turn", SeatLayerPickerNoticeTone.Success)),
        )
        assertEquals(
            SeatLayerPickerToastTone.Warning,
            pickerNoticeToast(SeatLayerPickerNotice("Late", SeatLayerPickerNoticeTone.Warning)).tone,
        )
        assertEquals(
            SeatLayerPickerToastTone.Neutral,
            pickerNoticeToast(SeatLayerPickerNotice("Busy")).tone,
        )

        val scope = scope(PickerEvidenceScenario.SectionFocus)
        lateinit var queue: SeatLayerPickerToastQueue
        composeRule.mainClock.autoAdvance = false
        show(scope) {
            queue = rememberSeatLayerPickerToastQueue()
            SeatLayerPickerToastLayer(queue = queue)
        }
        composeRule.mainClock.advanceTimeByFrame()

        runBlocking { scope.stateHolder.hearNotice(SeatLayerPickerNotice("It's your turn")) }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithText("It's your turn").assertExists()

        runBlocking { scope.stateHolder.hearSelectionLimit(4) }
        composeRule.mainClock.advanceTimeBy(100)
        assertEquals(
            SeatLayerPickerToast(strings.maxTicketsForOrder(4), SeatLayerPickerToastTone.Warning),
            queue.current,
        )
        val raised = queue.generation

        // Answered for the full time again, in the same place.
        runBlocking { scope.stateHolder.hearSelectionLimit(4) }
        composeRule.mainClock.advanceTimeBy(100)
        assertEquals(raised + 1, queue.generation)
        assertNotNull(queue.current)

        runBlocking { scope.stateHolder.hearSelectionLimit(1) }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithText(strings.maxOneTicketForOrder).assertExists()
    }

    private fun counting(words: String) = SeatLayerWaitingLine(
        button = SeatLayerWaitingLineButton(words),
        note = SeatLayerWaitingLineNote(
            "Tickets go on sale at 18:30",
            "Keep this page open. It opens by itself.",
        ),
    )

    private fun scope(scenario: PickerEvidenceScenario, salesClosed: Boolean = false) =
        pickerEvidenceScope(
            scenario = scenario,
            themeMode = SeatLayerPickerThemeMode.Light,
            extraCapabilities = listOf("waiting-line-v1"),
            onCommand = commands::add,
            snapshotEdit = { it.copy(event = it.event.copy(salesClosed = salesClosed)) },
        )

    private fun show(scope: SeatLayerPickerScope, content: @Composable () -> Unit) {
        composeRule.setContent {
            SeatLayerPickerThemeProvider(
                mode = SeatLayerPickerThemeMode.Light,
                explicitTheme = scope.theme,
                branding = null,
            ) {
                CompositionLocalProvider(
                    LocalSeatLayerPickerScope provides scope,
                    LocalSeatLayerPickerClock provides { NOW.toLong() },
                    LocalSeatLayerPickerCapture provides true,
                ) { content() }
            }
        }
    }

    private companion object {
        const val NOW: Double = SEATLAYER_EVIDENCE_NOW_MILLIS
    }
}
