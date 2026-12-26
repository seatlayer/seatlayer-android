package io.seatlayer.android.compose

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayer3DTouchNavigation
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPickerThemeMode
import io.seatlayer.android.SeatLayerPickerVenueArea
import io.seatlayer.android.SeatLayerPickerVenuePlaces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** The map's own buttons over a 3D view that names its levels and zones. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerSceneLevelsTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val commands = mutableListOf<String>()

    @Test
    public fun theButtonListsTheLevelsAndTheZonesWithTheirPrices() {
        show()
        press("Levels & zones")

        val order = listOf("Levels", "All levels", "Lower", "Upper", "Zones", "North stand", "South stand")
            .map { composeRule.onNodeWithText(it).assertIsDisplayed().getUnclippedBoundsInRoot().top }
        assertEquals(order.sorted(), order)
        composeRule.onNodeWithText("All levels").assertIsSelected()
        composeRule.onNodeWithText("Zones").assert(heading)
        composeRule.onNode(hasText("North stand") and hasText("From €60")).assertExists()
    }

    @Test
    public fun aLevelAndAZoneAreEachGoneToWithTheirOwnCommand() {
        show()
        press("Levels & zones")
        choose("North stand")
        assertEquals(listOf("picker.focusSection"), asked())

        // The list opens again after a choice, and after a press beside it.
        press("Levels & zones")
        composeRule.pressBesideTheList()
        composeRule.onAllNodesWithText("Upper").assertCountEquals(0)
        assertEquals(listOf("picker.focusSection"), asked())

        press("Levels & zones")
        choose("Upper")
        assertEquals(listOf("picker.focusSection", "picker.setFloor"), asked())
    }

    @Test
    public fun theButtonSaysWhereTheBuyerIsAndTheSamePlaceIsGoneToAgain() {
        show { it.inTheScene(evidencePlaces().copy(floorId = "floor-2", areaId = "north")) }

        press("Levels & zones, North stand")
        composeRule.onNodeWithText("Upper").assertIsSelected()
        choose("North stand")

        // The buyer may have turned the scene since.
        assertEquals(listOf("picker.focusSection"), asked())
    }

    @Test
    public fun aVenueWithZonesAloneHasOneListWithNoTitle() {
        show { it.inTheScene(SeatLayerPickerVenuePlaces(areas = evidencePlaces().areas)) }
        press("Zones")

        composeRule.onNodeWithText("South stand").assertIsDisplayed()
        composeRule.onAllNodes(heading and hasText("Zones")).assertCountEquals(0)
        composeRule.onAllNodesWithText("All levels").assertCountEquals(0)
    }

    @Test
    public fun aLongListEndsOverItsButton() {
        val sections = (1..40).map { SeatLayerPickerVenueArea("s$it", "section", "Section $it") }
        show { it.inTheScene(SeatLayerPickerVenuePlaces(areas = sections)) }
        val button = composeRule.onNodeWithContentDescription("Zones").getUnclippedBoundsInRoot()
        press("Zones")

        val list = composeRule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Zones"))
            .getUnclippedBoundsInRoot()
        val height = (list.bottom - list.top).value
        assertTrue("$height is less than ${button.top}", height < button.top.value)
        composeRule.onNodeWithText("Section 1").assertIsDisplayed()
    }

    @Test
    public fun thePhonesColumnStandsOverTheSceneAndTheScenesOwnRowDoesNot() {
        show()

        composeRule.onNodeWithContentDescription(strings.accessibility).assertIsDisplayed()
        // The scene has no rungs: `+` is live there, whatever the map says.
        composeRule.onNodeWithContentDescription(strings.zoomIn).assertIsEnabled().performClick()
        composeRule.onNodeWithContentDescription(strings.fitWholeVenue).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("picker.zoomIn", "picker.overview"), asked())
        composeRule.onAllNodesWithContentDescription(strings.zoomOut).assertCountEquals(0)
        composeRule.onNodeWithText(strings.fitWholeVenue, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    public fun theWideColumnStartsWithTheWholeVenue() {
        wide()
        show()

        val column = listOf(
            strings.fitWholeVenue, strings.mapView, strings.accessibility, strings.zoomIn, strings.zoomOut,
        ).map { words ->
            composeRule.onNode(hasContentDescription(words) or hasText(words))
                .assertIsDisplayed().getUnclippedBoundsInRoot().top
        }
        assertEquals(column.sorted(), column)
        composeRule.onNodeWithContentDescription(strings.zoomOut).assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("picker.zoomOut"), asked())
        // The levels are in the list on the map, not in the panel's strip.
        composeRule.onNodeWithText("Upper").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Levels & zones").assertIsDisplayed()
    }

    @Test
    public fun onAPhoneHeldSidewaysTheDragButtonStandsClearOfTheColumn() {
        // As low as the phone is broad.
        RuntimeEnvironment.setQualifiers("+w844dp-h390dp-land")
        show(gestures = SeatLayer3DTouchNavigation.Classic)
        theDragButtonStandsAtTheStartOver(strings.fitWholeVenue)
    }

    @Test
    public fun onASmallPhoneHeldSidewaysTheDragButtonStandsClearOfTheColumn() {
        RuntimeEnvironment.setQualifiers("+w740dp-h360dp-land")
        show(gestures = SeatLayer3DTouchNavigation.Classic)
        theDragButtonStandsAtTheStartOver(strings.accessibility)
    }

    @Test
    public fun aFingerMovesTheVenueSoThereIsNoDragButton() {
        show()

        composeRule.onNodeWithContentDescription(strings.moveVenue).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(strings.rotateVenue).assertDoesNotExist()
    }

    @Test
    public fun theEarlierGesturesHaveTheirDragButton() {
        show(gestures = SeatLayer3DTouchNavigation.Classic)

        press(strings.moveVenue)
        assertTrue("$commands", "picker.setVenue3DNavigationMode" in commands)
    }

    @Test
    public fun anOlderPageKeepsTheScenesOwnRow() {
        show { it.inTheScene(places = null) }

        composeRule.onNodeWithText(strings.fitWholeVenue, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(strings.accessibility).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Levels & zones").assertDoesNotExist()
    }

    @Test
    public fun aSeatAsTheTargetHasTheScenesOwnControls() {
        show { it.copy(map = it.map.copy(view3DPlaces = evidencePlaces())) }

        composeRule.onNodeWithContentDescription(strings.nextSeat).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(strings.accessibility).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Levels & zones").assertDoesNotExist()
        // One way back to the whole venue, and the row ends inside the screen.
        composeRule.onNodeWithContentDescription(strings.backToVenue).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(strings.fitWholeVenue).assertDoesNotExist()
    }

    @Test
    public fun anAppCanLeaveTheButtonOut() {
        show(SeatLayerPickerChromeOptions(showFloorSelector = false))

        composeRule.onNodeWithContentDescription("Levels & zones").assertDoesNotExist()
        composeRule.onNodeWithContentDescription(strings.zoomIn).assertIsDisplayed()
    }

    @Test
    public fun withoutTheMapsColumnTheSceneKeepsItsOwnRow() {
        show(SeatLayerPickerChromeOptions(showMapControls = false))

        composeRule.onNodeWithText(strings.fitWholeVenue, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Levels & zones").assertIsDisplayed()
    }

    @Test
    public fun anAppsOwnLayoutKeepsTheRowOnlyWithAnOlderPage() {
        var places by mutableStateOf<SeatLayerPickerVenuePlaces?>(null)
        composeRule.setContent {
            CompositionLocalProvider(
                LocalSeatLayerPickerScope provides sceneScope { it.inTheScene(places = places) },
            ) {
                SeatLayerVenue3D(Modifier, showSceneControls = false)
            }
        }
        composeRule.onNodeWithText(strings.fitWholeVenue, useUnmergedTree = true).assertIsDisplayed()

        places = evidencePlaces()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(strings.fitWholeVenue, useUnmergedTree = true).assertDoesNotExist()
    }

    private fun theDragButtonStandsAtTheStartOver(columnHead: String) {
        val drag = composeRule.onNodeWithContentDescription(strings.moveVenue)
            .assertIsDisplayed().getUnclippedBoundsInRoot()
        val levels = composeRule.onNodeWithContentDescription("Levels & zones")
            .assertIsDisplayed().getUnclippedBoundsInRoot()
        val column = composeRule.onNodeWithContentDescription(columnHead)
            .assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("$drag is beside $column", drag.right < column.left)
        assertTrue("$drag is over $levels", drag.bottom < levels.top)
    }

    private fun wide() = RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")

    private fun press(button: String) {
        composeRule.onNodeWithContentDescription(button).performClick()
        composeRule.waitForIdle()
    }

    private fun choose(row: String) {
        composeRule.onNodeWithText(row).performClick()
        composeRule.waitForIdle()
    }

    /** What the page was asked to do with the camera. */
    private fun asked() = commands.filter { it in CAMERA }

    private fun show(
        chrome: SeatLayerPickerChromeOptions = SeatLayerPickerChromeOptions(),
        gestures: SeatLayer3DTouchNavigation = SeatLayer3DTouchNavigation.Map,
        edit: (SeatLayerPickerSnapshot) -> SeatLayerPickerSnapshot = { it.inTheScene() },
    ) {
        composeRule.showWholePicker(
            sceneScope(chrome, gestures, edit),
            PickerEvidenceScenario.Venue3D,
        )
    }

    private fun sceneScope(
        chrome: SeatLayerPickerChromeOptions = SeatLayerPickerChromeOptions(),
        gestures: SeatLayer3DTouchNavigation = SeatLayer3DTouchNavigation.Map,
        edit: (SeatLayerPickerSnapshot) -> SeatLayerPickerSnapshot,
    ) = pickerEvidenceScope(
        scenario = PickerEvidenceScenario.Venue3D,
        themeMode = SeatLayerPickerThemeMode.Light,
        options = SeatLayerPickerOptions(chrome = chrome, touchNavigation3D = gestures),
        presentationOverride = SeatLayerPickerPresentationState(),
        onCommand = commands::add,
        snapshotEdit = edit,
    )

    private companion object {
        val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        val CAMERA = setOf(
            "picker.focusSection", "picker.setFloor", "picker.overview", "picker.zoomIn", "picker.zoomOut",
        )
    }
}
