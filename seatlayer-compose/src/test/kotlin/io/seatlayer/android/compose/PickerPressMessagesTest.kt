package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.BridgeErrorDetails
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerActionFailure
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerRefusedPress
import io.seatlayer.android.SeatLayerPickerThemeMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** What a press that no server refused is told with, and where. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerPressMessagesTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en")

    @Test
    public fun aPressWithoutAnAnswerIsToldInTheSmallMessageAndNotInTheRedLine() {
        show(timeout(), CHECKOUT, PickerPresses())

        composeRule.onNodeWithContentDescription(strings.checkConnection).assertExists()
        composeRule.onAllNodesWithContentDescription(strings.dismissError).assertCountEquals(0)
    }

    @Test
    public fun aLayoutOfTheAppsOwnKeepsTheRedLine() {
        show(timeout(), CHECKOUT, presses = null)

        composeRule.onNodeWithText(strings.checkConnection).assertExists()
        composeRule.onNodeWithContentDescription(strings.dismissError).assertHasClickAction()
    }

    @Test
    public fun aRefusalStaysInTheRedLine() {
        show(bridge("conflict", status = 409), CHECKOUT, PickerPresses())

        composeRule.onNodeWithText(strings.seatsJustTaken).assertExists()
        composeRule.onNodeWithContentDescription(strings.dismissError).assertHasClickAction()
    }

    @Test
    public fun aCheckoutTheServerFailedOffersThePressOnceMore() {
        val presses = PickerPresses()
        val calls = mutableListOf<String>()
        val scope = scope(
            bridge("command_failed", status = 500),
            CHECKOUT,
            SeatLayerPickerCallbacks(onError = { calls += "failed" }, onContinue = { calls += "on" }),
        )
        // The press that failed: the picker's own button sent it.
        runBlocking { presses.checkout(scope) }
        assertEquals("a checkout that failed is not told as one", listOf("failed"), calls)
        calls.clear()
        show(scope, presses)

        composeRule.onNodeWithText(strings.couldNotReachCheckout).assertExists()
        composeRule.onNodeWithContentDescription(strings.retry).performClick()
        composeRule.waitForIdle()

        // This picker has no page, so its button cannot be pressed and neither
        // can the offer: it goes away and sends nothing.
        composeRule.onAllNodesWithText(strings.couldNotReachCheckout).assertCountEquals(0)
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    public fun aCheckoutOfTheAppsOwnIsNotOfferedAgain() {
        show(bridge("command_failed", status = 500), CHECKOUT, PickerPresses())

        composeRule.onNodeWithText(strings.couldNotReachCheckout).assertExists()
        composeRule.onAllNodesWithText(strings.retry).assertCountEquals(0)
    }

    @Test
    public fun aHoldWithoutAnAnswerForTenSecondsSaysItTakesLonger() {
        val presses = PickerPresses()
        val answered = presses.begin()
        show(scope(null, null), presses)

        composeRule.mainClock.advanceTimeBy(SLOW_PRESS_AFTER_MILLIS - 2_000)
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(strings.takingLonger).assertCountEquals(0)
        composeRule.mainClock.advanceTimeBy(2_500)
        composeRule.waitForIdle()
        composeRule.onNodeWithText(strings.takingLonger).assertExists()
        answered()
    }

    @Test
    public fun aHoldAnsweredInTimeSaysNothing() {
        val presses = PickerPresses()
        val answered = presses.begin()
        show(scope(null, null), presses)

        composeRule.mainClock.advanceTimeBy(5_000)
        answered()
        composeRule.mainClock.advanceTimeBy(SLOW_PRESS_AFTER_MILLIS)
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(strings.takingLonger).assertCountEquals(0)
    }

    @Test
    public fun aPressThatIsNotTakenSaysWhy() {
        val scope = scope(null, null)
        show(scope, PickerPresses())

        scope.refuses(SeatLayerPickerRefusedPress.SalesClosed)
        composeRule.onNodeWithText(strings.salesClosedToast).assertExists()

        scope.refuses(SeatLayerPickerRefusedPress.SoldOut)
        composeRule.onNodeWithText(strings.soldOutTitle).assertExists()

        // A reason of a later version has no words here, and leaves what stands.
        scope.refuses(SeatLayerPickerRefusedPress("moved"))
        composeRule.onNodeWithText(strings.soldOutTitle).assertExists()
    }

    @Test
    public fun aPressOnAnEventThatIsOverSaysThatItHasEnded() {
        val scope = pickerAccessScope(salesClosed = true, salesState = "ended")
        show(scope, PickerPresses())

        scope.refuses(SeatLayerPickerRefusedPress.SalesClosed)
        composeRule.onNodeWithText(strings.eventEndedToast).assertExists()
    }

    /** Not "just closed": it may have closed long before the press. */
    @Test
    public fun aPressAfterOnlineSalesSaysThatTheyHaveClosed() {
        val scope = pickerAccessScope(salesClosed = true, salesState = "paused")
        show(scope, PickerPresses())

        scope.refuses(SeatLayerPickerRefusedPress.SalesClosed)
        composeRule.onNodeWithText("Seats can’t be picked: online sales have closed").assertExists()
    }

    @Suppress("UNCHECKED_CAST")
    private fun SeatLayerPickerScope.refuses(press: SeatLayerPickerRefusedPress) {
        val field = stateHolder.javaClass.getDeclaredField("mutableRefusedPresses")
        field.isAccessible = true
        composeRule.runOnIdle {
            (field.get(stateHolder) as MutableSharedFlow<SeatLayerPickerRefusedPress>).tryEmit(press)
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
    }

    private fun timeout() = SeatLayerException.Timeout(CHECKOUT, 45_000)

    private fun bridge(code: String, status: Int) = SeatLayerException.Bridge(
        BridgeErrorDetails(
            code = code,
            message = "raw server words",
            retryable = false,
            conflicts = emptyList(),
            metadata = buildJsonObject { put("status", status) },
        ),
    )

    private fun scope(
        error: SeatLayerException?,
        command: String?,
        callbacks: SeatLayerPickerCallbacks = SeatLayerPickerCallbacks(),
    ): SeatLayerPickerScope {
        val base = pickerAccessScope(
            presentation = SeatLayerPickerPresentationState(
                lastActionError = error,
                lastActionFailure = command?.let { SeatLayerPickerActionFailure(it) },
            ),
        )
        return object : SeatLayerPickerScope by base {
            override val callbacks = callbacks
        }
    }

    private fun show(error: SeatLayerException?, command: String?, presses: PickerPresses?) =
        show(scope(error, command), presses)

    private fun show(scope: SeatLayerPickerScope, presses: PickerPresses?) {
        composeRule.setContent { Told(scope, presses) }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
    }

    /** The red line and the small message, as the ready-made picker has both. */
    @Composable
    private fun Told(scope: SeatLayerPickerScope, presses: PickerPresses?) {
        SeatLayerPickerThemeProvider(
            mode = SeatLayerPickerThemeMode.Light,
            explicitTheme = scope.theme,
            branding = null,
        ) {
            CompositionLocalProvider(
                LocalSeatLayerPickerScope provides scope,
                LocalPickerPresses provides presses,
            ) {
                Column {
                    SeatLayerPickerActionError()
                    SeatLayerPickerToastLayer()
                }
            }
        }
    }

    private companion object {
        const val CHECKOUT = "picker.continue"
    }
}
