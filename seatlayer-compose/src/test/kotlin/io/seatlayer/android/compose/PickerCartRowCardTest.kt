package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerCartLine
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerSeatCommercial
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** The seats of one row on one card of the cart. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerCartRowCardTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val commands = mutableListOf<String>()

    @Test
    public fun aRowSaysItsPlaceAndItsPriceOnce() {
        show(line("6"), line("5"), line("10"))

        text("215\u00a0· Row\u00a028").assertCountEquals(1)
        text("3 × USD 78.00").assertCountEquals(1)
        text("USD 78.00").assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription("215, Row 28, ${strings.seatsFree(3)}")
            .assertCountEquals(1)
        // In the order of their numbers, on one line.
        val seats = listOf("5", "6", "10").map(::bounds)
        assertTrue("$seats", seats.zipWithNext().all { (one, next) -> one.right < next.left })
        assertEquals(1, seats.map(DpRect::top).distinct().size)
    }

    @Test
    public fun aPressOnASeatTakesTheMapToItAndItsCrossRemovesIt() {
        show(line("5"), line("6"))

        composeRule.onAllNodesWithText("6", useUnmergedTree = true)[0].performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("picker.frameSeat"), commands)

        composeRule.onNodeWithContentDescription("${strings.removeSeat} 215 6").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("picker.frameSeat", "picker.removeCartLine"), commands)
    }

    @Test
    public fun theCrossOfASeatIsAWholeTouchTarget() {
        show(line("5"), line("6"))

        val cross = composeRule.onNodeWithContentDescription("${strings.removeSeat} 215 5")
            .getUnclippedBoundsInRoot()
        assertEquals(SeatLayerSizeTokens.MINIMUM_HIT_TARGET, (cross.right - cross.left).value, ROUNDING)
        assertEquals(SeatLayerSizeTokens.MINIMUM_HIT_TARGET, (cross.bottom - cross.top).value, ROUNDING)
    }

    @Test
    public fun seatsOfDifferentPricesStandBesideTheirs() {
        show(line("5"), line("6"), line("12", price = 60.0))

        text("215\u00a0· Row\u00a028\u00a0· ${strings.seatsFree(3)}").assertCountEquals(1)
        val pair = bounds("2 × USD 78.00")
        val single = bounds("USD 60.00")
        assertTrue("$single is not under $pair", single.top > pair.bottom)
        assertTrue(bounds("6").right < pair.left && bounds("12").top > bounds("6").bottom)
    }

    @Test
    public fun seatsWithANoteAreListedOneUnderTheOther() {
        show(
            line("5"),
            line("6"),
            selection = listOf(
                seat("5"),
                seat("6").copy(commercial = SeatLayerPickerSeatCommercial(organizerNote = "A pillar is near.")),
            ),
        )

        text("Seat\u00a05").assertCountEquals(1)
        text("Seat\u00a06").assertCountEquals(1)
        text("A pillar is near.", substring = true).assertCountEquals(1)
        text("USD 78.00").assertCountEquals(2)
        text("2 × USD 78.00").assertCountEquals(0)
        assertTrue(bounds("Seat\u00a06").top > bounds("Seat\u00a05").bottom)
    }

    @Test
    public fun aPriceLongerThanHalfOfTheLineHasOneOfItsOwn() {
        show(
            line("5", price = 2_075.75, currency = "KWD"),
            line("6", price = 2_075.75, currency = "KWD"),
            width = 200.dp,
        )

        val heading = bounds("215\u00a0· Row\u00a028")
        val price = text("2 × ", substring = true)[0].getUnclippedBoundsInRoot()
        assertTrue("$price is not under $heading", price.top >= heading.bottom)
        assertTrue("$price leaves the card", price.right <= 200.dp)
        assertTrue("$price is not at the end", price.left > heading.left)
    }

    @Test
    public fun aSeatAloneInItsRowIsOneLine() {
        show(line("5"), line("1", row = "3"))

        text(ALONE).assertCountEquals(1)
        text("215\u00a0· Row\u00a03\u00a0· Seat\u00a01").assertCountEquals(1)
        text("USD 78.00").assertCountEquals(2)
    }

    @Test
    public fun aSwipedTicketThatStaysInTheCartComesBack() {
        // The page is still answering for another ticket.
        show(line("5"), presentation = SeatLayerPickerPresentationState(actionInFlight = true))
        val before = bounds(ALONE)

        text(ALONE)[0].performTouchInput { swipeLeft(startX = right, endX = -SWIPE) }
        composeRule.waitForIdle()

        assertEquals(emptyList<String>(), commands)
        assertEquals(before, bounds(ALONE))
    }

    private fun show(
        vararg lines: SeatLayerPickerCartLine,
        selection: List<SeatLayerPickerSelectedSeat> = lines.map { seat(it.seatNumber.orEmpty()) },
        width: Dp = 360.dp,
        presentation: SeatLayerPickerPresentationState = SeatLayerPickerPresentationState(),
    ) {
        val scope = pickerEvidenceScope(
            scenario = PickerEvidenceScenario.SectionFocus,
            themeMode = SeatLayerPickerThemeMode.Light,
            presentationOverride = presentation,
            onCommand = commands::add,
            snapshotEdit = {
                it.copy(cartLines = lines.toList(), ticketCount = lines.size, selection = selection)
            },
        )
        composeRule.setContent {
            SeatLayerPickerThemeProvider(
                mode = SeatLayerPickerThemeMode.Light,
                explicitTheme = scope.theme,
                branding = null,
            ) {
                CompositionLocalProvider(LocalSeatLayerPickerScope provides scope) {
                    Box(Modifier.width(width)) { SeatLayerPickerCartList() }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun line(
        number: String,
        row: String = "28",
        price: Double = 78.0,
        currency: String = "USD",
    ) = evidenceTicketLine("$row-$number", "215", row, number)
        .copy(unitPrice = price, currency = currency)

    private fun seat(number: String) = evidenceRowSeat(number.toInt()).copy(
        id = "seat-28-$number",
        label = "28-$number",
        sectionLabel = "215",
        rowLabel = "28",
    )

    private fun text(words: String, substring: Boolean = false) =
        composeRule.onAllNodesWithText(words, substring = substring, useUnmergedTree = true)

    private fun bounds(words: String): DpRect = text(words)[0].getUnclippedBoundsInRoot()

    private companion object {
        /** Bounds are whole pixels, which are not whole points. */
        const val ROUNDING = 0.6f

        /** How far a finger goes past the start of the card, in pixels. */
        const val SWIPE = 600f

        const val ALONE = "215\u00a0· Row\u00a028\u00a0· Seat\u00a05"
    }
}
