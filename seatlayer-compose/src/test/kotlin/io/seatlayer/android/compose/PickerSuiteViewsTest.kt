package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerCheckoutHandoff
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerState
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** One seat card, one cart card and one count for a whole suite. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerSuiteViewsTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val commands = mutableListOf<String>()

    @Test
    public fun theSeatCardAsksAboutTheWholeSuite() {
        showCard(SeatLayerPickerCardIntent.Add)

        text("12 guests").assertCountEquals(0)
        text("Suite 4").assertCountEquals(1)
        text(strings.guestsWord.uppercase()).assertCountEquals(1)
        text("Whole suite").assertCountEquals(1)
        text("USD 3000.00").assertCountEquals(1)
        text("Rows A–B, seats 1–6").assertCountEquals(1)
        text("Private bar and parking").assertCountEquals(1)
        text("Add suite").assertCountEquals(1)
        // Nothing of the one seat it stands on, and no ticket type to choose.
        text(strings.rowWord.uppercase()).assertCountEquals(0)
        text(strings.addSeat).assertCountEquals(0)
        text("USD 145.00").assertCountEquals(0)
        text(strings.accessNeed("aisle-seat")).assertCountEquals(0)
        text("Child").assertCountEquals(0)
    }

    @Test
    public fun theCardOfAChosenSuiteAsksToRemoveAllOfIt() {
        showCard(SeatLayerPickerCardIntent.Remove)

        text("Remove suite").assertCountEquals(1)
        text(strings.removeSeat).assertCountEquals(0)
    }

    @Test
    public fun aSuiteThePageHasNotDescribedYetShowsNoPrice() {
        showCard(SeatLayerPickerCardIntent.Add, told = false)

        text("Suite 4").assertCountEquals(1)
        text("12").assertCountEquals(1)
        text("Premium").assertCountEquals(1)
        text("USD", substring = true).assertCountEquals(0)
        text(strings.addSeat).assertCountEquals(0)
    }

    @Test
    public fun theCartShowsASuiteAsOneCardWithItsOwnPrice() {
        val scope = scope(SeatLayerPickerPresentationState(cartCountText = COUNT))
        show(scope) {
            Column {
                SeatLayerPickerCartList()
                PickerTotalLine(collapsed = true, onOpenCart = {})
            }
        }

        text("Suite 4").assertCountEquals(1)
        text("12 guests · Whole suite").assertCountEquals(1)
        text("Rows A–B, seats 1–6").assertCountEquals(1)
        text("USD 3000.00").assertCountEquals(1)
        text("USD 250.00").assertCountEquals(0)
        // The ticket of its own keeps its card, and the total is of both.
        text("USD 78.00").assertCountEquals(1)
        text("USD 3078.00").assertCountEquals(1)
        text(COUNT).assertCountEquals(1)
        text(strings.ticketCount(13)).assertCountEquals(0)
        text("A · 12,  Suite 4").assertCountEquals(1)
    }

    @Test
    public fun aLongCountWrapsAndLeavesTheTotalItsPlace() {
        val long = "2 suites · 24 guests, 3 tickets, 4 places on the standing floor"
        show(scope(SeatLayerPickerPresentationState(cartCountText = long))) {
            Box(Modifier.width(320.dp)) {
                PickerTotalLine(collapsed = false, onOpenCart = {})
            }
        }

        val count = text(long)[0].getUnclippedBoundsInRoot()
        val total = text("USD 3078.00")[0].getUnclippedBoundsInRoot()
        assertTrue("$count runs into $total", count.right <= total.left)
        assertTrue("$total leaves the line", total.right <= 320.dp)
        assertTrue("$count is on one line", count.bottom - count.top > total.bottom - total.top)
    }

    @Test
    public fun theSuitesCardIsRemovedWithOneCommand() {
        show(scope(SeatLayerPickerPresentationState())) { SeatLayerPickerCartList() }

        composeRule.onNodeWithContentDescription("Remove suite Suite 4").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("picker.removeCartLine"), commands)
    }

    @Test
    public fun aSuiteWhoseCardIsOpenIsNotInTheCartYet() {
        val scope = scope(
            SeatLayerPickerPresentationState(candidateSeat = evidenceSuiteSeat()),
        )
        show(scope) {
            Column {
                SeatLayerPickerCartList()
                PickerTotalLine(collapsed = true, onOpenCart = {})
            }
        }

        text("Suite 4", substring = true).assertCountEquals(0)
        text(strings.ticketCount(1)).assertCountEquals(1)
        text("USD 3078.00").assertCountEquals(0)
    }

    @Test
    public fun aCartWithASuiteNotDescribedYetHasNoTotal() {
        show(scope(SeatLayerPickerPresentationState(), told = false)) {
            Column {
                SeatLayerPickerCartList()
                PickerTotalLine(collapsed = false, onOpenCart = {})
            }
        }

        text("Suite 4").assertCountEquals(1)
        text("${strings.guestsWord} 12").assertCountEquals(1)
        // The one ticket's price, and nothing that adds up parts of a suite.
        text("USD", substring = true).assertCountEquals(1)
        composeRule.onAllNodesWithContentDescription("${strings.removeSeat} Suite 4")
            .assertCountEquals(1)
    }

    @Test
    public fun theSaleKeepsTheWordsTheCartWasCountedWith() {
        val handoff = SeatLayerPickerCheckoutHandoff(
            holdId = "hold-1",
            expiresAt = SEATLAYER_EVIDENCE_NOW_MILLIS,
            currency = "USD",
            lineItems = evidenceSuiteLines(),
            total = 3_000.0,
        )
        val base = scope(
            SeatLayerPickerPresentationState(
                checkoutHandoff = handoff,
                cartCountText = "1 suite · 12 guests",
            ),
        )
        var current by mutableStateOf(base.state)
        val scope = object : SeatLayerPickerScope by base {
            override val state: SeatLayerPickerState get() = current
        }
        show(scope) { SeatLayerPickerBookedOverlay() }
        text(strings.allSetTitle).assertCountEquals(0)

        // The sale takes the cart away, and its count with it.
        current = current.copy(
            snapshot = current.snapshot?.copy(
                cartLines = emptyList(),
                suites = emptyList(),
                cartCountText = null,
            ),
            presentation = SeatLayerPickerPresentationState(bookedHandoff = handoff),
        )
        composeRule.waitForIdle()

        text("1 suite · 12 guests ${strings.confirmedAndOnWay}").assertCountEquals(1)
        composeRule.onNodeWithText("Suite 4").assertExists()
    }

    private fun text(words: String, substring: Boolean = false) =
        composeRule.onAllNodesWithText(words, substring = substring, useUnmergedTree = true)

    private fun showCard(intent: SeatLayerPickerCardIntent, told: Boolean = true) {
        val seat = withTypes(evidenceSuiteSeat())
        show(scope(SeatLayerPickerPresentationState(), told)) {
            SeatLayerConfirmCardBody(
                seat = seat,
                intent = intent,
                answered = false,
                onAnswered = {},
            )
        }
    }

    /** The seat with the types it would be sold in on its own. */
    private fun withTypes(seat: SeatLayerPickerSelectedSeat): SeatLayerPickerSelectedSeat {
        val sold = pickerEvidenceScope(
            PickerEvidenceScenario.Confirmation,
            SeatLayerPickerThemeMode.Light,
        ).state.presentation.candidateSeat
        return seat.copy(tiers = requireNotNull(sold).tiers, tierId = "adult")
    }

    private fun scope(
        presentation: SeatLayerPickerPresentationState,
        told: Boolean = true,
    ): SeatLayerPickerScope = pickerEvidenceScope(
        scenario = PickerEvidenceScenario.SectionFocus,
        themeMode = SeatLayerPickerThemeMode.Light,
        extraCapabilities = listOf("whole-suites-v1"),
        presentationOverride = presentation,
        onCommand = commands::add,
        snapshotEdit = { it.withSuite(told = told) },
    )

    private fun show(scope: SeatLayerPickerScope, content: @Composable () -> Unit) {
        composeRule.setContent {
            SeatLayerPickerThemeProvider(
                mode = SeatLayerPickerThemeMode.Light,
                explicitTheme = scope.theme,
                branding = null,
            ) {
                CompositionLocalProvider(LocalSeatLayerPickerScope provides scope, content = content)
            }
        }
        composeRule.waitForIdle()
    }

    private companion object {
        const val COUNT = "1 suite · 12 guests, 1 ticket"
    }
}
