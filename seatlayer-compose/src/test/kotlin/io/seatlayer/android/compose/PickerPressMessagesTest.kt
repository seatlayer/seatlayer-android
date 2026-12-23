package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** What the picker says while a press has no answer. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerPressMessagesTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en")

    @Test
    public fun aHoldWithoutAnAnswerForTenSecondsSaysItTakesLonger() {
        val presses = PickerPresses()
        val answered = presses.begin()
        show(pickerAccessScope(), presses)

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
        show(pickerAccessScope(), presses)

        composeRule.mainClock.advanceTimeBy(5_000)
        answered()
        composeRule.mainClock.advanceTimeBy(SLOW_PRESS_AFTER_MILLIS)
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(strings.takingLonger).assertCountEquals(0)
    }

    private fun show(scope: SeatLayerPickerScope, presses: PickerPresses) {
        composeRule.setContent { Told(scope, presses) }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
    }

    @Composable
    private fun Told(scope: SeatLayerPickerScope, presses: PickerPresses) {
        SeatLayerPickerThemeProvider(
            mode = SeatLayerPickerThemeMode.Light,
            explicitTheme = scope.theme,
            branding = null,
        ) {
            CompositionLocalProvider(
                LocalSeatLayerPickerScope provides scope,
                LocalPickerPresses provides presses,
            ) {
                SeatLayerPickerToastLayer()
            }
        }
    }
}
