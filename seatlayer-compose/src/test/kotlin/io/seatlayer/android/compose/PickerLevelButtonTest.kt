package io.seatlayer.android.compose

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** The level button of the ready-made picker, pressed. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerLevelButtonTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val commands = mutableListOf<String>()

    @Test
    public fun theButtonStandsInTheMapsLowerStartCorner() {
        show()

        val button = button().assertIsDisplayed().assertHasClickAction()
            .getUnclippedBoundsInRoot()
        val venue = composeRule.onNodeWithContentDescription("Show whole venue")
            .getUnclippedBoundsInRoot()

        assertEquals(SeatLayerSizeTokens.MAP_ANCHOR_INSET, button.left.value, 0.5f)
        val middle = (button.top + button.bottom) / 2
        assertTrue("$button is beside $venue", middle > venue.top && middle < venue.bottom)
    }

    @Test
    public fun aLevelIsAskedForOnceAndTheListCloses() {
        show()
        button().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Lower").assertIsSelected()

        composeRule.onNodeWithText("Upper").performClick()
        composeRule.waitForIdle()

        assertEquals(1, commands.count { it == "picker.setFloor" })
        composeRule.onAllNodesWithText("Upper").assertCountEquals(0)
    }

    @Test
    public fun theListOpensAgainAfterAChoiceAndAfterAPressBesideIt() {
        show()
        button().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Upper").performClick()
        composeRule.waitForIdle()

        button().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Upper").assertIsDisplayed()

        composeRule.pressBesideTheList()
        composeRule.onAllNodesWithText("Upper").assertCountEquals(0)

        button().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Upper").assertIsDisplayed()
    }

    @Test
    public fun theLevelOnTheMapIsNotAskedForAgain() {
        show()
        button().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Lower").performClick()
        composeRule.waitForIdle()

        assertEquals(0, commands.count { it == "picker.setFloor" })
    }

    @Test
    public fun allLevelsComesFirstWhereThePageCanStackThem() {
        show { it.copy(map = it.map.copy(floorMode = "single")) }
        button().performClick()
        composeRule.waitForIdle()

        val all = composeRule.onNodeWithText("All levels").getUnclippedBoundsInRoot()
        val lower = composeRule.onNodeWithText("Lower").getUnclippedBoundsInRoot()
        assertTrue("$all is over $lower", all.top < lower.top)
    }

    @Test
    public fun aVenueWithOneLevelHasNoButton() {
        show { it.copy(map = it.map.copy(floors = it.map.floors.take(2))) }

        button().assertDoesNotExist()
    }

    @Test
    public fun theButtonTakesNoPressWhileACardAsks() {
        val asking = pickerEvidenceScope(
            PickerEvidenceScenario.Confirmation,
            SeatLayerPickerThemeMode.Light,
        ).state.presentation
        show(presentation = asking)

        button().performClick()
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText("Upper").assertCountEquals(0)
    }

    @Test
    public fun aTabletKeepsTheStripInItsPanel() {
        RuntimeEnvironment.setQualifiers("+sw820dp-w1180dp-h820dp-land")
        show()

        button().assertDoesNotExist()
        composeRule.onNodeWithText("Upper").assertIsDisplayed()
    }

    private fun button() = composeRule.onNodeWithContentDescription("Floor, Lower")

    private fun show(
        presentation: SeatLayerPickerPresentationState = SeatLayerPickerPresentationState(),
        edit: (SeatLayerPickerSnapshot) -> SeatLayerPickerSnapshot = { it },
    ) {
        composeRule.showWholePicker(
            pickerEvidenceScope(
                scenario = PickerEvidenceScenario.SectionFocus,
                themeMode = SeatLayerPickerThemeMode.Light,
                presentationOverride = presentation,
                onCommand = commands::add,
                snapshotEdit = edit,
            ),
            PickerEvidenceScenario.SectionFocus,
        )
    }
}
