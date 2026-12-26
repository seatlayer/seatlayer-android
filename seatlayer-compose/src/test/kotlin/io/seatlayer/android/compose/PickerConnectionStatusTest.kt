package io.seatlayer.android.compose

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.EventMode
import io.seatlayer.android.SeatLayerConnectionShown
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerThemeMode
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** What the map says about the connection, where, and the panel of a page that did not open. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerConnectionStatusTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")

    @Test
    public fun aBuyerWithHeldSeatsReadsThatTheyAreStillHeld() {
        show(SeatLayerConnectionShown.Offline, PickerEvidenceScenario.Cart)

        val status = status("${strings.offline} ${strings.stillHeld}")
        assertNotNull(status.liveRegion())
    }

    @Test
    public fun withoutAHoldOnlyTheConnectionIsSaid() {
        show(SeatLayerConnectionShown.Offline)
        assertNotNull(status(strings.offline).liveRegion())
    }

    @Test
    public fun updatingIsDrawnAndNotAnnounced() {
        show(SeatLayerConnectionShown.Updating)
        assertNull(status(strings.updating).liveRegion())
    }

    @Test
    public fun nothingIsSaidWhileTheLineIsFine() {
        show(SeatLayerConnectionShown.None)
        listOf(strings.offline, strings.updating, strings.backOnline).forEach {
            composeRule.onNodeWithContentDescription(it, useUnmergedTree = true)
                .assertDoesNotExist()
        }
    }

    @Test
    public fun itStandsOnTheTopLineBeforeTheMapControl() {
        show(SeatLayerConnectionShown.Offline)

        val words = status(strings.offline).getUnclippedBoundsInRoot()
        val control = composeRule.onNodeWithText(strings.mapView, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertTrue("$words $control", words.right < control.left)
        assertTrue("$words $control", words.top < control.bottom)
    }

    @Test
    public fun largeWordsGoUnderTheTopLineAcrossTheMap() {
        show(SeatLayerConnectionShown.Offline, PickerEvidenceScenario.Cart, fontScale = 2f)

        val words = status("${strings.offline} ${strings.stillHeld}").getUnclippedBoundsInRoot()
        val control = composeRule.onNodeWithText(strings.mapView, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertTrue("$words $control", words.top >= control.bottom)
        assertTrue("$words", words.width > 300.dp)
    }

    @Test
    public fun onAWideMapItIsAsWideAsItsWords() {
        RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")
        show(SeatLayerConnectionShown.Back)

        assertTrue(status(strings.backOnline).getUnclippedBoundsInRoot().width < 200.dp)
    }

    @Test
    public fun inThe3DVenueItGoesUnderTheWayBackFromASeat() {
        val scope = show(SeatLayerConnectionShown.Offline, PickerEvidenceScenario.Venue3D, live = true)
        val back = composeRule.onNodeWithText(strings.backToVenue, useUnmergedTree = true)
        val under = offline()
        assertTrue("$under", under.top >= back.getUnclippedBoundsInRoot().bottom)

        // Over the whole venue nothing stands at the start of the line.
        scope.changeEvidence { state ->
            state.copy(snapshot = state.snapshot?.let { it.copy(map = it.map.copy(view3DTargetSeatId = null)) })
        }
        composeRule.waitForIdle()
        assertTrue("${offline()} $under", offline().top < under.top)
    }

    @Test
    public fun aTestEventIsNamedInThe3DVenueToo() {
        val scope = show(SeatLayerConnectionShown.None, PickerEvidenceScenario.Venue3D, live = true)
        composeRule.onNodeWithText(strings.testMode).assertDoesNotExist()

        scope.changeEvidence { state ->
            state.copy(snapshot = state.snapshot?.let { it.copy(event = it.event.copy(mode = EventMode.Test)) })
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(strings.testMode).assertExists()
    }

    private fun offline() = composeRule
        .onNode(hasContentDescription(strings.offline, substring = true), useUnmergedTree = true)
        .getUnclippedBoundsInRoot()

    @Test
    public fun aPageThatNothingAnsweredOpensAgainByItselfAndOnAPress() {
        var retries = 0
        val tries = PickerOfflineTries { composeRule.mainClock.currentTime }
        val scope = scope(PickerEvidenceScenario.Overview)
        composeRule.setContent {
            SeatLayerPickerThemeProvider(SeatLayerPickerThemeMode.Light, scope.theme, null) {
                CompositionLocalProvider(LocalSeatLayerPickerScope provides scope) {
                    PickerMapErrorView(
                        error = SeatLayerException.Transport("failed", IOException("net::ERR")),
                        tries = tries,
                        onRetry = { retries += 1 },
                        strings = strings,
                        buttonRadius = 12.dp,
                    )
                }
            }
        }
        composeRule.onNodeWithText(strings.offline).assertExists()
        composeRule.onNodeWithText(strings.checkConnection).assertExists()

        composeRule.onNodeWithText(strings.retry).performClick()
        composeRule.waitForIdle()
        assertEquals(1, retries)

        composeRule.mainClock.advanceTimeBy(10_500)
        composeRule.waitForIdle()
        assertEquals(2, retries)
        composeRule.mainClock.advanceTimeBy(10_500)
        composeRule.waitForIdle()
        assertEquals(2, retries)
        composeRule.mainClock.advanceTimeBy(10_500)
        composeRule.waitForIdle()
        assertEquals(3, retries)
    }

    @Test
    public fun aServerThatFailedDoesNotSendTheBuyerToTheirConnection() {
        val scope = scope(PickerEvidenceScenario.Overview)
        composeRule.setContent {
            SeatLayerPickerThemeProvider(SeatLayerPickerThemeMode.Light, scope.theme, null) {
                CompositionLocalProvider(LocalSeatLayerPickerScope provides scope) {
                    PickerMapErrorView(
                        error = pickerServerFault(),
                        tries = PickerOfflineTries(),
                        onRetry = {},
                        strings = strings,
                        buttonRadius = 12.dp,
                    )
                }
            }
        }
        composeRule.onNodeWithText(strings.mapDidNotLoad).assertExists()
        composeRule.onNodeWithText(strings.retry).assertExists()
        composeRule.onNodeWithText(strings.checkConnection).assertDoesNotExist()
    }

    private fun scope(scenario: PickerEvidenceScenario) = pickerEvidenceScope(
        scenario = scenario,
        themeMode = SeatLayerPickerThemeMode.Light,
        extraCapabilities = listOf("connection-state-v1"),
    )

    private fun show(
        shown: SeatLayerConnectionShown,
        scenario: PickerEvidenceScenario = PickerEvidenceScenario.Overview,
        fontScale: Float = 1f,
        live: Boolean = false,
    ): SeatLayerPickerScope {
        val scope = scope(scenario)
        scope.stateHolder.showConnection(shown)
        composeRule.showWholePicker(scope, scenario, fontScale, live = live)
        return scope
    }

    private fun status(words: String) =
        composeRule.onNodeWithContentDescription(words, useUnmergedTree = true)

    private fun SemanticsNodeInteraction.liveRegion() =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.LiveRegion)
}
