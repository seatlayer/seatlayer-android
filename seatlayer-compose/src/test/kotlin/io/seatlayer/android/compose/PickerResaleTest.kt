package io.seatlayer.android.compose

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerSeatResale
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPickerThemeMode
import io.seatlayer.android.SeatLayerSeatsTogether
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/**
 * Seats that their holders sell on: what one of them put up together is one question on
 * the card, and leaves the cart together.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerResaleTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val commands = mutableListOf<String>()
    private val told = mutableListOf<String>()
    private val removed = mutableListOf<String>()

    @Test
    public fun seatsSoldTogetherAreOneQuestionInNoOtherNumber() {
        val scope = card(pair(), SeatLayerPickerCardIntent.Add)

        composeRule.onNodeWithText("Row D, seats 3 and 4").assertExists()
        composeRule.onNodeWithText("USD 120.00").assertExists()
        text(strings.resale).assertCountEquals(1)
        text("These 2 seats are sold together.").assertCountEquals(1)
        text(strings.seatsTogether).assertCountEquals(0)

        composeRule.onNodeWithText("Add 2 seats").performClick()
        composeRule.waitForIdle()

        composeRule.seatCardIsGone()
        assertEquals(listOf("D-3", "D-4"), told)
        assertEquals(null, scope.stateHolder.state.value.presentation.candidateSeat)
    }

    @Test
    public fun aSeatSoldOnItsOwnSaysWhoSellsIt() {
        card(listOf(seat(3, "d3")), SeatLayerPickerCardIntent.Add)

        composeRule.onNodeWithText("Row D, seat 3").assertExists()
        text("The holder of this seat is selling it.").assertCountEquals(1)
        composeRule.onNodeWithText(strings.addSeat).assertExists()
    }

    @Test
    public fun theyAreGivenBackTogether() {
        card(pair(), SeatLayerPickerCardIntent.Remove)

        composeRule.onNodeWithText("Row D, seats 3 and 4").assertExists()
        composeRule.onNodeWithText("Remove 2 seats").performClick()
        composeRule.waitForIdle()

        assertEquals(1, commands.count { it in GIVING_BACK })
        assertEquals(listOf("D-3", "D-4"), removed)
    }

    @Test
    public fun oneCrossInTheCartTakesAllOfThemOut() {
        val seats = pair() + evidenceRowSeat(7)
        val scope = pickerEvidenceScope(
            scenario = PickerEvidenceScenario.SectionFocus,
            themeMode = SeatLayerPickerThemeMode.Light,
            callbacks = SeatLayerPickerCallbacks(onSeatRemoved = { removed += it.label }),
            presentationOverride = SeatLayerPickerPresentationState(),
            onCommand = commands::add,
            snapshotEdit = { it.chosen(seats) },
        )
        composeRule.setContent {
            SeatLayerPickerThemeProvider(
                mode = SeatLayerPickerThemeMode.Light,
                explicitTheme = scope.theme,
                branding = null,
            ) {
                CompositionLocalProvider(LocalSeatLayerPickerScope provides scope) {
                    SeatLayerPickerCartList()
                }
            }
        }
        composeRule.waitForIdle()

        // Both of them say it, and the seat beside them does not.
        text("Resale These 2 seats are sold together.").assertCountEquals(2)
        val crosses = composeRule.onAllNodesWithContentDescription("Remove 2 seats")
        crosses.assertCountEquals(2)
        crosses[1].performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("picker.removeCartLine"), commands)
        assertEquals(listOf("D-4", "D-3"), removed)
    }

    private fun card(
        seats: List<SeatLayerPickerSelectedSeat>,
        intent: SeatLayerPickerCardIntent,
    ): SeatLayerPickerScope {
        val scope = evidenceCardScope(
            seat = seats.first(),
            intent = intent,
            callbacks = SeatLayerPickerCallbacks(
                onSeatSelected = { told += it.label },
                onSeatRemoved = { removed += it.label },
            ),
            capabilities = listOf("seats-together-v1", "resale-together-v1"),
            answer = { name, _ ->
                commands += name
                null
            },
            snapshotEdit = { it.chosen(seats, asked = intent == SeatLayerPickerCardIntent.Add) },
        )
        composeRule.showWholePicker(scope, evidenceCardScenario(inScene = false), live = true)
        assertTrue(told.isEmpty())
        return scope
    }

    private fun text(words: String) =
        composeRule.onAllNodesWithText(words, useUnmergedTree = true)

    private fun pair() = listOf(seat(3, "d3", "d4"), seat(4, "d3", "d4"))

    /** A seat of the row that its holder sells with the others of [ids]. */
    private fun seat(number: Int, vararg ids: String) =
        evidenceRowSeat(number).copy(resale = SeatLayerPickerSeatResale(ids.toList()))

    /** This page with [seats] chosen, and with a card that asks about all of them. */
    private fun SeatLayerPickerSnapshot.chosen(
        seats: List<SeatLayerPickerSelectedSeat>,
        asked: Boolean = false,
    ) = copy(
        selection = seats,
        cartLines = seats.map {
            evidenceTicketLine(it.label, "Stalls", "D", it.seatNumber.orEmpty())
                .copy(lineKey = it.id, seatId = it.id)
        },
        together = seats.first().resale?.seatIds?.takeIf { asked && it.size > 1 }?.let {
            SeatLayerSeatsTogether(seats.first().id, it, most = it.size, whole = true)
        },
    )

    private companion object {
        val GIVING_BACK = setOf("picker.deselectObjects", "picker.removeCartLine")
    }
}
