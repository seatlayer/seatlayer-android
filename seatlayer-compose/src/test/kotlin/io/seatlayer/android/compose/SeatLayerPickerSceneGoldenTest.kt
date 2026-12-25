package io.seatlayer.android.compose

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** Reference images of the 3D view with the map's own buttons and the list of its places. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SeatLayerPickerSceneGoldenTest {
    @get:Rule
    public val composeRule = createComposeRule()

    @Test
    public fun phoneLight() {
        show(SeatLayerPickerThemeMode.Light)
        composeRule.captureReference("scene-places-light")
    }

    @Test
    public fun phoneListLight() {
        list(SeatLayerPickerThemeMode.Light, "scene-places-list-light")
    }

    @Test
    public fun phoneListDarkFromRightToLeft() {
        list(SeatLayerPickerThemeMode.Dark, "scene-places-list-dark-rtl", LayoutDirection.Rtl)
    }

    @Test
    public fun phoneListInLargeText() {
        list(SeatLayerPickerThemeMode.Light, "scene-places-list-large-text", fontScale = 2f)
    }

    @Test
    public fun wideListLight() {
        RuntimeEnvironment.setQualifiers("+sw820dp-w1180dp-h820dp-land")
        list(SeatLayerPickerThemeMode.Light, "wide-scene-places-list-light")
    }

    @Test
    public fun phoneHeldSideways() {
        RuntimeEnvironment.setQualifiers("+w844dp-h390dp-land")
        show(SeatLayerPickerThemeMode.Light)
        composeRule.captureReference("scene-places-sideways-light")
    }

    private fun list(
        mode: SeatLayerPickerThemeMode,
        name: String,
        direction: LayoutDirection = LayoutDirection.Ltr,
        fontScale: Float = 1f,
    ) {
        show(mode, direction, fontScale)
        composeRule.onNodeWithContentDescription("Levels & zones").performClick()
        composeRule.settle()
        composeRule.captureScreenReference(name)
    }

    private fun show(
        mode: SeatLayerPickerThemeMode,
        direction: LayoutDirection = LayoutDirection.Ltr,
        fontScale: Float = 1f,
    ) {
        val scenario = PickerEvidenceScenario.Venue3D
        composeRule.showWholePicker(
            pickerEvidenceScope(
                scenario,
                mode,
                presentationOverride = SeatLayerPickerPresentationState(),
                snapshotEdit = { it.inTheScene() },
            ),
            scenario,
            fontScale,
            direction,
        )
    }
}
