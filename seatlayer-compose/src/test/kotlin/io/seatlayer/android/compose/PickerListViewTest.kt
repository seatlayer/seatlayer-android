package io.seatlayer.android.compose

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.EventMode
import io.seatlayer.android.SeatLayerPickerMapState
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerThemeMode
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** The picker's own controls while the page has the seats up as a list. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerListViewTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val asked = mutableListOf<Pair<String, JsonObject?>>()

    @Test
    public fun theControlHasAThirdPartWhereThePageHasTheList() {
        show(has3D = true) { this }

        val parts = listOf(strings.mapView, strings.venue3D, strings.listView).map { part(it) }
        assertEquals(parts.map { it.left() }.sorted(), parts.map { it.left() })
        parts[0].assertIsSelected()
        parts[2].assertIsNotSelected().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("list"), views())
        // A screen reader hears what the short word means.
        composeRule.onNodeWithContentDescription("Choose seats from a list").assertExists()
    }

    @Test
    public fun aVenueWithout3DHasTheMapAndTheList() {
        show(has3D = false) { this }

        part(strings.mapView).assertIsDisplayed()
        part(strings.listView).assertIsDisplayed()
        composeRule.onNodeWithText(strings.venue3D).assertDoesNotExist()
    }

    @Test
    public fun anAppCanTakeTheListOut() {
        show(has3D = true, options = SeatLayerPickerOptions(enableList = false)) { this }

        part(strings.mapView).assertIsDisplayed()
        part(strings.venue3D).assertIsDisplayed()
        composeRule.onNodeWithText(strings.listView).assertDoesNotExist()
    }

    @Test
    public fun withNeitherTheListNor3DThereIsNoControl() {
        show(has3D = false, options = SeatLayerPickerOptions(enableList = false)) { this }

        composeRule.onNodeWithText(strings.mapView).assertDoesNotExist()
        composeRule.onNodeWithText(strings.listView).assertDoesNotExist()
    }

    @Test
    public fun aListTheAppHasOpenedCanBeLeft() {
        show(has3D = false, options = SeatLayerPickerOptions(enableList = false)) { list() }

        part(strings.listView).assertIsSelected()
        part(strings.mapView).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("map"), views())
    }

    @Test
    public fun anOlderPageKeepsTheTwoParts() {
        show(has3D = true, hasList = false) { this }

        part(strings.venue3D).assertIsDisplayed()
        composeRule.onNodeWithText(strings.listView).assertDoesNotExist()
    }

    @Test
    public fun whatBelongsToTheMapAloneIsPutAwayOverTheList() {
        show(has3D = true) { list() }

        part(strings.listView).assertIsSelected()
        part(strings.mapView).assertIsNotSelected()
        composeRule.onNodeWithContentDescription(strings.accessibility).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(strings.zoomIn).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(strings.fitWholeVenue).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("${strings.floorWord}, Lower").assertDoesNotExist()
        // The list starts under the control.
        assertTrue("$asked", insets("top") >= SeatLayerSizeTokens.MAP_CONTROL_SIZE)

        part(strings.mapView).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("map"), views())
    }

    @Test
    public fun onAPhoneHeldSidewaysTheListStartsUnderTheControlToo() {
        RuntimeEnvironment.setQualifiers("+w844dp-h390dp-land")
        show(has3D = true) { list() }

        assertTrue("$asked", insets("top") >= SeatLayerSizeTokens.MAP_CONTROL_SIZE)
    }

    @Test
    public fun aTabletsListEndsClearOfItsColumn() {
        RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")
        show(has3D = true) { list() }

        composeRule.onNodeWithContentDescription(strings.accessibility).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(strings.zoomIn).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(strings.zoomOut).assertDoesNotExist()
        assertTrue("$asked", insets("bottom") >= 2 * SeatLayerSizeTokens.MAP_CONTROL_SIZE)
    }

    @Test
    public fun aTabletsMapIsCoveredByNothing() {
        RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")
        show(has3D = true) { this }

        assertEquals(0.0, insets("top"), 0.0)
        assertEquals(0.0, insets("bottom"), 0.0)
    }

    @Test
    public fun aLookFromASeatOfTheListLeadsBackToIt() {
        show(has3D = true, scenario = PickerEvidenceScenario.Venue3D) {
            copy(view3DReturnsTo = "list")
        }

        composeRule.onNodeWithContentDescription(strings.backToVenue).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(strings.back).assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("list"), views())
    }

    @Test
    public fun theTestChipGoesUnderTheControlWhereBothDoNotFit() {
        // Large text, on the narrowest phone.
        RuntimeEnvironment.setQualifiers("+w320dp-h640dp")
        show(has3D = true, mode = EventMode.Test, fontScale = 2f) { list() }

        val chip = part(strings.testMode).getUnclippedBoundsInRoot()
        val control = part(strings.mapView).getUnclippedBoundsInRoot()
        assertTrue("$chip under $control", chip.top > control.bottom)
        assertTrue(chip.right <= 320.dp)
        // The list starts under the chip.
        assertTrue("$asked", insets("top") >= 2 * SeatLayerSizeTokens.MAP_CONTROL_SIZE)
    }

    @Test
    public fun besideTheControlTheTestChipKeepsTheTopLine() {
        show(has3D = true, mode = EventMode.Test) { list() }

        val chip = part(strings.testMode).getUnclippedBoundsInRoot()
        val control = part(strings.mapView).getUnclippedBoundsInRoot()
        assertTrue("$chip beside $control", chip.right < control.left && chip.top < control.bottom)
    }

    private fun SeatLayerPickerMapState.list() = copy(
        rung = "sections",
        buyerView = "list",
        focusedSectionId = null,
        focusedSection = null,
        canZoomOut = false,
    )

    private fun part(words: String): SemanticsNodeInteraction = composeRule.onNodeWithText(words)

    private fun SemanticsNodeInteraction.left() = getUnclippedBoundsInRoot().left

    /** The views the page was asked for. */
    private fun views() = asked.filter { it.first == "picker.setBuyerView" }
        .map { it.second?.get("view")?.jsonPrimitive?.content }

    /** What the page heard last of the band [side] of the map that is covered. */
    private fun insets(side: String): Double {
        val last = asked.last { it.first == "picker.setViewportInsets" }.second
        return last?.get(side)?.jsonPrimitive?.double ?: 0.0
    }

    private fun show(
        has3D: Boolean,
        hasList: Boolean = true,
        scenario: PickerEvidenceScenario = PickerEvidenceScenario.SectionFocus,
        mode: EventMode? = null,
        fontScale: Float = 1f,
        options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
        edit: SeatLayerPickerMapState.() -> SeatLayerPickerMapState,
    ) {
        composeRule.showWholePicker(
            pickerEvidenceScope(
                scenario = scenario,
                themeMode = SeatLayerPickerThemeMode.Light,
                options = options,
                presentationOverride = SeatLayerPickerPresentationState(),
                extraCapabilities = if (hasList) listOf("seat-list-v1") else emptyList(),
                answer = { command, payload ->
                    asked += command to payload as? JsonObject
                    JsonObject(mapOf("ok" to JsonPrimitive(true)))
                },
                snapshotEdit = {
                    it.copy(
                        event = it.event.copy(mode = mode ?: it.event.mode),
                        map = it.map.edit(),
                        capabilities = if (has3D) it.capabilities else it.capabilities - "venue3d",
                    )
                },
            ),
            scenario,
            fontScale = fontScale,
        )
    }
}
