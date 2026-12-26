package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerHold
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/**
 * A seat the buyer chooses while a hold is running is in the cart, but nobody
 * keeps it for them yet: the button counts it and its outline is dashed.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerCartUnheldTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")
    private var tickets = emptyList<PickerCartTicket>()

    @Test
    public fun aSeatChosenAfterThePickerHeldTheOthersIsDashed() {
        show("picker", "A 1" to true, "A 2" to false, "B 5" to false)

        assertEquals(listOf(false, true, true), tickets.map(PickerCartTicket::unheld))
        assertEquals(listOf(false, false, false), tickets.map(PickerCartTicket::held))
        assertEquals(2, cards())
        composeRule.onNodeWithText(strings.secureMoreAndCheckout(2)).assertExists()
    }

    @Test
    public fun withAHoldOfTheAppTheLockIsOnTheHeldSeatsOnly() {
        show("host", "A 1" to true, "A 2" to false, "B 5" to true)

        assertEquals(listOf(true, false, true), tickets.map(PickerCartTicket::held))
        assertEquals(listOf(false, false, false), tickets.map(PickerCartTicket::unheld))
        // The new seat has a card of its own beside the held one of its row, and
        // can be swiped away.
        assertEquals(3, cards())
        assertEquals(listOf(false, true, false), tickets.map(PickerCartTicket::swipes))
    }

    @Test
    public fun aPageThatDoesNotSayHoldsEveryLine() {
        show("host", "A 1" to null, "A 2" to null)

        assertEquals(listOf(true, true), tickets.map(PickerCartTicket::held))
        assertEquals(1, cards())
        composeRule.onNodeWithText(strings.continueToCheckout).assertExists()
    }

    @Test
    public fun withoutAHoldNothingIsMarked() {
        show(null, "A 1" to null, "A 2" to null)

        assertEquals(listOf(false, false), tickets.map(PickerCartTicket::held))
        assertEquals(listOf(false, false), tickets.map(PickerCartTicket::unheld))
        composeRule.onNodeWithText(strings.holdAndCheckout).assertExists()
    }

    private fun cards(): Int = pickerCartCards(tickets, PickerCartTicket::held, PickerCartTicket::words).size

    /** The cart with [seats] in it, each with what the page says of its hold. */
    private fun show(owner: String?, vararg seats: Pair<String, Boolean?>) {
        composeRule.setContent {
            val scope = pickerEvidenceScope(
                scenario = PickerEvidenceScenario.SectionFocus,
                themeMode = SeatLayerPickerThemeMode.Light,
                snapshotEdit = {
                    it.copy(
                        cartLines = seats.map { (seat, held) ->
                            evidenceTicketLine(seat, "Stalls", seat.substringBefore(' '), seat.substringAfter(' '))
                                .copy(held = held)
                        },
                        ticketCount = seats.size,
                        selection = emptyList(),
                        hold = SeatLayerPickerHold(active = owner != null, expiresAt = null, owner = owner),
                    )
                },
            )
            SeatLayerPickerThemeProvider(
                mode = SeatLayerPickerThemeMode.Light,
                explicitTheme = scope.theme,
                branding = null,
            ) {
                CompositionLocalProvider(LocalSeatLayerPickerScope provides scope) {
                    val coroutines = rememberCoroutineScope()
                    tickets = scope.state.snapshot?.cartLines.orEmpty().map { scope.cartTicket(it, coroutines) }
                    Column(Modifier.width(360.dp)) {
                        SeatLayerPickerCartList()
                        SeatLayerBookButton()
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }
}
