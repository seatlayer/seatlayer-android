package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerHold
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Why sales are closed, in the same words wherever the picker says it.
 *
 * "Ticket sales for this event have ended" is a claim a buyer acts on: said of
 * an event that has not opened yet, it sends them away for good.
 */
@RunWith(AndroidJUnit4::class)
public class PickerSalesClosedTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en")

    @Test
    public fun anEventThatHasNotOpenedIsNeverSaidToHaveEnded() {
        places(closed("testable"))

        // The header, the statement and the cart's row.
        count("Sales haven\u2019t opened yet", 3)
        count("Tickets for this event aren\u2019t on sale yet.", 1)
        count(DATE, 2)
        composeRule.onAllNodesWithText("ended", substring = true, useUnmergedTree = true).assertCountEquals(0)
        assertEquals("Sales haven\u2019t opened yet", words("setup").button)
    }

    @Test
    public fun closedOnlineSaysThatTheBoxOfficeSellsOn() {
        places(closed("paused", venueSelling = true))

        count("Online sales have closed", 2)
        // The header has room for the short words only.
        count("Sales are closed", 1)
        count("You can still buy tickets at the venue box office.", 1)
        assertEquals("Online sales have closed", words("live").title)
        assertEquals("", words("live").sentence)
    }

    @Test
    public fun anEventThatHasEndedHasItsDate() {
        places(closed("ended"))

        count("This event has ended", 3)
        count(DATE, 2)
        count(strings.salesClosedCopy, 0)
    }

    @Test
    public fun aMapThatDoesNotSayWhyKeepsItsWords() {
        for (state in listOf(null, "some later word")) {
            assertEquals(strings.salesClosed, words(state).title)
            assertEquals(strings.salesClosedCopy, words(state).sentence)
            assertEquals(strings.salesClosedToast, words(state).toast)
        }
    }

    @Test
    public fun heldSeatsArePaidForUntilTheEventHasEnded() {
        val held = SeatLayerPickerHold(true, null, "picker")
        val paused = closed("paused", venueSelling = true, hold = held).state.snapshot
        assertEquals(
            "Your 2 seats are still held for you. Finish paying to keep them.",
            pickerSalesClosedWords(paused, strings, held = 2).sentence,
        )
        assertEquals(
            "Your 1 seat is still held for you. Finish paying to keep it.",
            pickerSalesClosedWords(paused, strings, held = 1).sentence,
        )
        assertFalse(pickerClosedForThisBuyer(paused))
        assertTrue(pickerClosedForThisBuyer(closed("ended", hold = held).state.snapshot))
    }

    @Test
    public fun itIsSaidOnceWhenItHappens() {
        val scope = mutableStateOf(pickerAccessScope())
        val queue = SeatLayerPickerToastQueue()
        composeRule.setContent {
            CompositionLocalProvider(LocalSeatLayerPickerScope provides scope.value) {
                PickerSalesClosedMessages(queue)
            }
        }
        composeRule.waitForIdle()
        assertEquals(null, queue.current)
        val before = scope.value
        scope.value = closed("paused", like = before)
        composeRule.waitForIdle()
        assertEquals("Online sales just closed. The seat map is now view-only.", queue.current?.message)
        queue.dismiss()
        scope.value = closed("ended", like = before)
        composeRule.waitForIdle()
        assertEquals(null, queue.current)
    }

    @Test
    public fun longWordsLeaveTheEventItsHalfOfTheHeader() {
        show(pickerAccessScope()) {
            PickerHeaderBar(
                title = "Fixture Arena",
                brandLabel = null,
                closeLabel = "Close",
                onClose = {},
                salesClosedLabel = SeatLayerPickerStrings.localized("el").salesNotOpenPill.repeat(2),
            )
        }
        val pill = composeRule
            .onNodeWithText(SeatLayerPickerStrings.localized("el").salesNotOpenPill, substring = true, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertTrue("$pill is wider than half", pill.right - pill.left <= (WIDTH / 2).dp)
    }

    private fun words(state: String?): PickerSalesClosedWords =
        pickerSalesClosedWords(closed(state).state.snapshot, strings)

    private fun count(text: String, times: Int) {
        composeRule.onAllNodesWithText(text, useUnmergedTree = true).assertCountEquals(times)
    }

    private fun closed(
        state: String?,
        venueSelling: Boolean = false,
        hold: SeatLayerPickerHold = SeatLayerPickerHold(false, null, null),
        like: SeatLayerPickerScope? = null,
    ): SeatLayerPickerScope {
        val scope = pickerAccessScope(
            salesClosed = true,
            salesState = state,
            venueSelling = venueSelling,
            startsAtLabel = DATE,
            hold = hold,
        )
        return if (like == null) scope else SameHolder(scope, like)
    }

    /** Another moment of the same picker. */
    private class SameHolder(
        now: SeatLayerPickerScope,
        before: SeatLayerPickerScope,
    ) : SeatLayerPickerScope by now {
        override val stateHolder = before.stateHolder
    }

    private fun places(scope: SeatLayerPickerScope) = show(scope) {
        Column {
            SeatLayerPickerHeader(onClose = {})
            SeatLayerPickerSalesClosedStatement()
            PickerCartBar(open = false, asking = false, onToggle = {}) {}
        }
    }

    private fun show(scope: SeatLayerPickerScope, content: @Composable () -> Unit) {
        composeRule.setContent {
            SeatLayerPickerThemeProvider(
                mode = SeatLayerPickerThemeMode.Light,
                explicitTheme = scope.theme,
                branding = scope.state.snapshot?.branding,
            ) {
                CompositionLocalProvider(LocalSeatLayerPickerScope provides scope) {
                    Box(Modifier.width(WIDTH.dp)) { content() }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private companion object {
        const val WIDTH = 390
        const val DATE = "Sat 15 Aug \u00b7 15:00"
    }
}
