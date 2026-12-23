package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerRemovalPhase
import io.seatlayer.android.SeatLayerPickerRemovalUndo
import io.seatlayer.android.SeatLayerPickerThemeMode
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
        RuntimeEnvironment.setQualifiers("+w1024dp-h768dp-land")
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
        val inset = SeatLayerSizeTokens.WIDE_PANEL_PAD_X.dp
        assertTrue("$accessibility", accessibility.left >= PANEL_START + inset)
        assertTrue("$accessibility", accessibility.right <= SCREEN - inset)
    }

    @Test
    public fun thePanelsPartsStandClearOfItsEdges() {
        show(SeatLayerPickerOptions())

        val inset = SeatLayerSizeTokens.WIDE_PANEL_PAD_X.dp
        listOf(strings.ticketPrices, strings.yourSeats, strings.findSeatsTogether).forEach { words ->
            val bounds = bounds(words)
            assertTrue("$words at $bounds", bounds.left >= PANEL_START + inset)
        }
    }

    @Test
    public fun theByLineIsClearOfTheBottomEdge() {
        show(SeatLayerPickerOptions())

        val line = bounds(strings.poweredBy)
        val clear = 768.dp - line.bottom
        // Half a point of rounding to whole pixels.
        assertTrue("$line", clear >= SeatLayerSizeTokens.FOOT_MIN_INSET.dp - 0.5.dp)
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

    private fun show(options: SeatLayerPickerOptions) {
        val scenario = PickerEvidenceScenario.SectionFocus
        composeRule.showWholePicker(
            pickerEvidenceScope(scenario, SeatLayerPickerThemeMode.Light, options),
            scenario,
        )
    }

    private companion object {
        val SCREEN = 1024.dp
        val PANEL_START = SCREEN - SeatLayerPickerStyles().panelWidth
    }
}
