package io.seatlayer.android.compose

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** The two answers of a seat card where it stands on its own, as in the wide layout. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerSeatAnswerTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val commands = mutableListOf<String>()
    private var selected: SeatLayerPickerSelectedSeat? = null
    private var removed: SeatLayerPickerSelectedSeat? = null

    @Test
    public fun addingASeatTakesIt() {
        show(SeatLayerPickerCardIntent.Add)

        press(strings.addSeat)

        assertEquals("adult", selected?.tierId)
        // The seat already has this ticket type.
        assertEquals(emptyList<String>(), commands)
    }

    @Test
    public fun addingASeatTakesTheTicketTypeChosenOnTheCard() {
        show(SeatLayerPickerCardIntent.Add)

        composeRule.onNodeWithText("Child", useUnmergedTree = true).performScrollTo()
        press("Child")
        press(strings.addSeat)

        assertEquals("child", selected?.tierId)
        assertEquals(listOf("picker.setSeatTier"), commands)
    }

    @Test
    public fun removingASeatGivesItBack() {
        val scope = show(SeatLayerPickerCardIntent.Remove)

        press(strings.removeSeat)

        assertEquals("picker.removeCartLine", commands.first())
        assertEquals("seat-a12", removed?.id)
        assertNotEquals("seat-a12", scope.state.presentation.candidateSeat?.id)
    }

    private fun press(words: String) {
        composeRule.onNodeWithText(words, useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
    }

    private fun show(intent: SeatLayerPickerCardIntent): SeatLayerPickerScope {
        val seat = pickerEvidenceScope(
            PickerEvidenceScenario.Confirmation,
            SeatLayerPickerThemeMode.Light,
        ).state.presentation.candidateSeat
        val scope = pickerEvidenceScope(
            scenario = PickerEvidenceScenario.Confirmation,
            themeMode = SeatLayerPickerThemeMode.Light,
            callbacks = SeatLayerPickerCallbacks(
                onSeatSelected = { selected = it },
                onSeatRemoved = { removed = it },
            ),
            presentationOverride = SeatLayerPickerPresentationState(
                candidateSeat = seat,
                cardIntent = intent,
            ),
            onCommand = commands::add,
        )
        composeRule.setContent {
            SeatLayerPickerThemeProvider(
                mode = SeatLayerPickerThemeMode.Light,
                explicitTheme = scope.theme,
                branding = null,
            ) {
                CompositionLocalProvider(LocalSeatLayerPickerScope provides scope) {
                    SeatLayerPickerSeatConfirmation()
                }
            }
        }
        composeRule.waitForIdle()
        return scope
    }
}
