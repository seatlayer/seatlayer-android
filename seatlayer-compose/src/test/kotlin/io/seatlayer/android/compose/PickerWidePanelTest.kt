package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerRemovalPhase
import io.seatlayer.android.SeatLayerPickerRemovalUndo
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** The side panel of the wide layout. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerWidePanelTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en")

    @Before
    public fun tablet() {
        RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")
    }

    @Test
    public fun theWayIntoTheVenueIsDrawnOnceOnTheMap() {
        show(SeatLayerPickerOptions())

        composeRule.onAllNodesWithText(strings.venue3D).assertCountEquals(1)
        val control = bounds(strings.venue3D)
        assertTrue("$control is in the panel", control.right <= PANEL_START)
    }

    @Test
    public fun thePanelHasTheMapsControlsWhereTheMapHidesThem() {
        show(
            SeatLayerPickerOptions(chrome = SeatLayerPickerChromeOptions(showMapControls = false)),
        )

        composeRule.onAllNodesWithText(strings.venue3D).assertCountEquals(1)
        assertTrue(bounds(strings.venue3D).left >= PANEL_START)
        val accessibility = composeRule.onNodeWithContentDescription(strings.accessibility)
            .getUnclippedBoundsInRoot()
        assertTrue("$accessibility", accessibility.left >= PANEL_START + INSET)
        assertTrue("$accessibility", accessibility.right <= SCREEN - INSET)
    }

    @Test
    public fun thePanelsPartsStandClearOfItsEdges() {
        show(SeatLayerPickerOptions())

        listOf(strings.ticketPrices, strings.yourSeats, strings.findSeatsTogether).forEach { words ->
            val bounds = bounds(words)
            assertTrue("$words at $bounds", bounds.left >= PANEL_START + INSET)
        }
    }

    @Test
    public fun thePricesAreAListUnderTheirHeadingAndNotChipsToo() {
        show(SeatLayerPickerOptions())

        val heading = bounds(strings.ticketPrices)
        val standard = row("Standard").getUnclippedBoundsInRoot()
        val premium = row("Premium").getUnclippedBoundsInRoot()
        assertTrue("$standard is under $heading", standard.top >= heading.bottom)
        assertTrue("$premium is under $standard", premium.top >= standard.bottom - ROUNDING)
        assertEquals("one under the other", standard.left.value, premium.left.value, 0.5f)
        assertTrue("$standard is in the panel", standard.left >= PANEL_START)
        composeRule.onAllNodesWithText("Standard", useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    public fun theFootStandsUnderAnEmptyCart() {
        show(SeatLayerPickerOptions())

        composeRule.onNodeWithText(strings.noSeatsSelected, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(strings.findBestSeatsCta).assertIsDisplayed().assertIsNotEnabled()
    }

    @Test
    public fun theBestSeatsCardLeavesItsPlaceToTheTickets() {
        show(SeatLayerPickerOptions(), PickerEvidenceScenario.Cart)

        composeRule.onAllNodesWithText(strings.findSeatsTogether).assertCountEquals(0)
        val heading = bounds(strings.yourSeats)
        val ticket = bounds("Section 102\u00a0· Row\u00a0A")
        assertTrue("$ticket follows $heading", ticket.top - heading.bottom < 60.dp)
    }

    @Test
    public fun theButtonAsksForSeatsWhereNoneAreFoundForTheBuyer() {
        show(SeatLayerPickerOptions(enableBestAvailable = false))

        composeRule.onAllNodesWithText(strings.findBestSeatsCta).assertCountEquals(0)
        composeRule.onNodeWithText(strings.selectSeats).assertIsDisplayed().assertIsNotEnabled()
    }

    @Test
    public fun theSectionsAreListedOnlyWhereTheAppAsksForThem() {
        show(SeatLayerPickerOptions())

        composeRule.onAllNodesWithText("Section 103", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    public fun theSectionsAreListedByTheOption() {
        show(
            SeatLayerPickerOptions(chrome = SeatLayerPickerChromeOptions(showSectionNavigator = true)),
        )

        val section = bounds("Section 103")
        assertTrue("$section is in the panel", section.left >= PANEL_START)
    }

    @Test
    public fun theHeaderSaysWhenAndWhereTheEventIs() {
        show(SeatLayerPickerOptions())

        val name = bounds("Fixture Arena")
        val line = bounds("Fri, 14 May, 19:30 \u00b7 North Hall")
        assertTrue("$line is under $name", line.top >= name.bottom - ROUNDING)
    }

    @Test
    public fun theHeaderSaysOnlyTheNameWhereTheAppHidesTheDetails() {
        show(SeatLayerPickerOptions(hideEventDetails = true))

        composeRule.onAllNodesWithText("North Hall", substring = true, useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    public fun atALargeTextSizeEverythingOverTheFootScrollsTogether() {
        // A low tablet, where the tickets need more height than there is.
        RuntimeEnvironment.setQualifiers("+sw600dp-w1024dp-h600dp-land")
        show(SeatLayerPickerOptions(), PickerEvidenceScenario.Cart, fontScale = 1.6f) { snapshot ->
            // Six rows, each with a card of its own.
            snapshot.copy(
                cartLines = (1..6).map { evidenceTicketLine("$it-14", "Section 102", "$it", "14") },
            )
        }

        composeRule.onNodeWithText(strings.continueToCheckout).assertIsDisplayed()
        val last = composeRule.onNodeWithText("Row\u00a06\u00a0· Seat\u00a014", substring = true, useUnmergedTree = true)
        last.performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(strings.ticketPrices).assertIsNotDisplayed()
    }

    @Test
    public fun thePanelEndsWithItsButtonClearOfTheBottomEdge() {
        show(SeatLayerPickerOptions())

        composeRule.onAllNodesWithText(strings.poweredBy, useUnmergedTree = true).assertCountEquals(0)
        val button = composeRule.onNodeWithText(strings.findBestSeatsCta).getUnclippedBoundsInRoot()
        val room = 768.dp - button.bottom
        assertTrue("$button", room >= SeatLayerSizeTokens.FOOT_MIN_INSET.dp - ROUNDING)
        assertTrue("$button", room <= SeatLayerSizeTokens.FOOT_MIN_INSET.dp + ROUNDING)
    }

    @Test
    public fun aRemovedSuiteIsOfferedBackByItsName() {
        val scope = pickerEvidenceScope(
            scenario = PickerEvidenceScenario.SectionFocus,
            themeMode = SeatLayerPickerThemeMode.Light,
            presentationOverride = SeatLayerPickerPresentationState(
                removalUndo = SeatLayerPickerRemovalUndo(
                    line = evidenceSuiteLines().first(),
                    sessionId = "android-visual-session",
                    phase = SeatLayerPickerRemovalPhase.UndoWindow,
                ),
            ),
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalSeatLayerPickerScope provides scope) {
                Box { SeatLayerPickerUndoNotice() }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Suite 4").assertExists()
        composeRule.onAllNodesWithText(strings.seatRemoved).assertCountEquals(0)
        composeRule.onNodeWithContentDescription(strings.undo).assertExists()
    }

    private fun bounds(words: String): DpRect =
        composeRule.onNodeWithText(words, useUnmergedTree = true).getUnclippedBoundsInRoot()

    private fun row(name: String) = composeRule.onNodeWithText(name)

    private fun show(
        options: SeatLayerPickerOptions,
        scenario: PickerEvidenceScenario = PickerEvidenceScenario.SectionFocus,
        fontScale: Float = 1f,
        snapshotEdit: (SeatLayerPickerSnapshot) -> SeatLayerPickerSnapshot = { it },
    ) {
        composeRule.showWholePicker(
            pickerEvidenceScope(
                scenario,
                SeatLayerPickerThemeMode.Light,
                options,
                snapshotEdit = snapshotEdit,
            ),
            scenario,
            fontScale,
        )
    }

    private companion object {
        /** Bounds are whole pixels, which are not whole points. */
        val ROUNDING = 0.5.dp
        val INSET = SeatLayerSizeTokens.WIDE_PANEL_PAD_X.dp - ROUNDING
        val SCREEN = 1024.dp
        val PANEL_START = SCREEN - SeatLayerPickerStyles().panelWidth
    }
}
