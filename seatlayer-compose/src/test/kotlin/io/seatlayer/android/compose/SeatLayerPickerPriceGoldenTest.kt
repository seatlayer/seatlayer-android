package io.seatlayer.android.compose

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** Reference images of every kind of price, on the phone's chips and in the wide list. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SeatLayerPickerPriceGoldenTest {
    @get:Rule
    public val composeRule = createComposeRule()

    @Test
    public fun chips() {
        // As wide as all the chips are.
        RuntimeEnvironment.setQualifiers("+w500dp-h844dp")
        capture("prices-chips-light")
    }

    @Test
    public fun wideList() {
        RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")
        capture("prices-wide-light")
    }

    private fun capture(name: String) {
        composeRule.showWholePicker(pickerPriceScope(), PickerEvidenceScenario.SectionFocus)
        composeRule.captureReference(name)
    }
}
