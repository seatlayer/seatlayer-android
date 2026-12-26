package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerCartLine
import io.seatlayer.android.SeatLayerPickerCheckoutHandoff
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerThemeMode
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** Standing tickets of one area: the same ones are one line with their number, and leave together. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerStandingTicketsTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val sent = mutableListOf<String>()

    @Test
    public fun theSameTicketIsTheAreaTheCategoryTheTypeAndThePrice() {
        val (first, second) = place(1) to place(2)
        val others = listOf(
            place(1, area = "terrace"),
            place(4).copy(categoryKey = "premium"),
            place(5).copy(tierId = "student"),
            place(6).copy(unitPrice = 20.0),
            place(7).copy(held = false),
        )

        val cart = listOf(first) + others + second
        val shown = pickerStandingAsOne(cart)

        assertEquals(listOf(2, 1, 1, 1, 1, 1), shown.map(SeatLayerPickerCartLine::quantity))
        assertEquals(listOf(first, second), pickerStandingBehind(shown.first(), cart))
        // A cart of the app's own may draw each ticket by itself.
        assertEquals(listOf(second), pickerStandingBehind(second, cart))
        // A ticket that the hold has is the ticket it was before the hold.
        assertEquals(pickerStandingKey(first), pickerStandingKey(first.copy(held = true)))
    }

    @Test
    public fun seatsAreLeftAlone() {
        val seats = listOf(evidenceTicketLine("A-1", "215", "A", "1"), evidenceTicketLine("A-2", "215", "A", "2"))

        assertNull(pickerStandingKey(seats.first()))
        assertEquals(seats, pickerStandingAsOne(seats))
        assertEquals(listOf(seats[0]), pickerStandingBehind(seats[0], seats))
    }

    @Test
    public fun aTicketNamedWithoutItsNumberIsOfItsArea() {
        val booked = listOf(place(1).copy(label = "Lawn"), place(2).copy(label = "Lawn", quantity = 2))

        assertEquals(listOf(3), pickerStandingAsOne(booked).map(SeatLayerPickerCartLine::quantity))
    }

    @Test
    public fun theCartHasOneLineForEachKindWithItsNumber() {
        show(place(1), place(2), place(3).copy(tierId = "child", unitPrice = 18.0), place(4))

        text("Lawn\u00a0· 3\u00a0tickets\u00a0· Adult").assertCountEquals(1)
        text("USD 75.00").assertCountEquals(1)
        text("Lawn\u00a0· 1\u00a0ticket\u00a0· Child").assertCountEquals(1)
        composeRule.onAllNodesWithContentDescription("Remove 3 tickets Lawn").assertCountEquals(1)
        composeRule.onAllNodesWithContentDescription("Remove 1 ticket Lawn").assertCountEquals(1)
    }

    @Test
    public fun oneCrossTakesThemOffInOneCommand() {
        val told = mutableListOf<String>()
        show(place(1), place(2), capabilities = listOf("cart-lines-remove-v1"), onSeatRemoved = told::add)

        composeRule.onNodeWithContentDescription("Remove 2 tickets Lawn").performClick()
        settled()

        assertEquals(listOf("""{"labels":["__sl_ga__lawn__1","__sl_ga__lawn__2"]}"""), sent)
        // No seat on the map is behind them.
        assertEquals(emptyList<String>(), told)
    }

    @Test
    public fun oneCrossTakesThemOffOneAfterTheOtherOnAnOlderPage() {
        show(place(1), place(2))

        composeRule.onNodeWithContentDescription("Remove 2 tickets Lawn").performClick()
        settled()

        assertEquals(
            listOf("""{"label":"__sl_ga__lawn__1"}""", """{"label":"__sl_ga__lawn__2"}"""),
            sent,
        )
    }

    @Test
    public fun theBookedTicketsAreOnePillWithTheirNumber() {
        val lines = listOf(place(1), place(2), place(3))
        val scope = pickerEvidenceScope(
            scenario = PickerEvidenceScenario.SectionFocus,
            themeMode = SeatLayerPickerThemeMode.Light,
            presentationOverride = SeatLayerPickerPresentationState(
                bookedHandoff = SeatLayerPickerCheckoutHandoff("hold", 0.0, "USD", lines, 75.0),
            ),
        )
        draw(scope) { SeatLayerPickerBookedOverlay() }

        text("Lawn").assertCountEquals(1)
        text("×3").assertCountEquals(1)
    }

    private fun show(
        vararg lines: SeatLayerPickerCartLine,
        capabilities: List<String> = emptyList(),
        onSeatRemoved: (String) -> Unit = {},
    ) = draw(
        pickerEvidenceScope(
            scenario = PickerEvidenceScenario.SectionFocus,
            themeMode = SeatLayerPickerThemeMode.Light,
            callbacks = SeatLayerPickerCallbacks(onSeatRemoved = { onSeatRemoved(it.label) }),
            extraCapabilities = capabilities,
            answer = { command, payload ->
                if (command == "picker.removeCartLine") sent += Json.encodeToString(payload)
                null
            },
            snapshotEdit = { it.copy(cartLines = lines.toList(), ticketCount = lines.size) },
        ),
    ) { SeatLayerPickerCartList() }

    private fun draw(scope: SeatLayerPickerScope, content: @Composable () -> Unit) {
        composeRule.setContent {
            SeatLayerPickerThemeProvider(
                mode = SeatLayerPickerThemeMode.Light,
                explicitTheme = scope.theme,
                branding = null,
            ) {
                CompositionLocalProvider(LocalSeatLayerPickerScope provides scope) {
                    Box(Modifier.width(360.dp)) { content() }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun settled() = composeRule.waitForIdle()

    /** Place [number] of [area], as the page writes it. */
    private fun place(number: Int, area: String = "lawn") =
        evidenceTicketLine("__sl_ga__${area}__$number", "", "", "").copy(
            displayLabel = "Lawn",
            objectId = area,
            objectType = "ga",
            unitPrice = 25.0,
            tierId = "adult",
            sectionLabel = null,
            rowLabel = null,
            seatNumber = null,
            seatId = null,
        )

    private fun text(words: String) = composeRule.onAllNodesWithText(words, useUnmergedTree = true)
}
