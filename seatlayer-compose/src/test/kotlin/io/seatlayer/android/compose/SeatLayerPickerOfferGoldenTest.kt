package io.seatlayer.android.compose

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** Reference images of an event with a ticket offer, over the open cart and beside the map. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SeatLayerPickerOfferGoldenTest {
    @get:Rule
    public val composeRule = createComposeRule()

    @Test
    public fun cartLight() {
        cart(SeatLayerPickerThemeMode.Light, "offer-cart-light")
    }

    @Test
    public fun cartDark() {
        cart(SeatLayerPickerThemeMode.Dark, "offer-cart-dark")
    }

    @Test
    public fun wideLight() {
        wide(SeatLayerPickerThemeMode.Light, "offer-wide-light")
    }

    @Test
    public fun wideDark() {
        wide(SeatLayerPickerThemeMode.Dark, "offer-wide-dark")
    }

    private fun cart(themeMode: SeatLayerPickerThemeMode, name: String) {
        capture(
            PickerEvidenceScenario.Cart,
            themeMode,
            SeatLayerPickerPresentationState(cartExpanded = true),
            name,
        )
    }

    private fun wide(themeMode: SeatLayerPickerThemeMode, name: String) {
        RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")
        capture(
            PickerEvidenceScenario.SectionFocus,
            themeMode,
            SeatLayerPickerPresentationState(),
            name,
        )
    }

    private fun capture(
        scenario: PickerEvidenceScenario,
        themeMode: SeatLayerPickerThemeMode,
        presentation: SeatLayerPickerPresentationState,
        name: String,
    ) {
        val scope = pickerEvidenceScope(
            scenario = scenario,
            themeMode = themeMode,
            extraCapabilities = listOf("ticket-offer-v1"),
            presentationOverride = presentation,
            snapshotEdit = { it.withOffer() },
        )
        composeRule.showWholePicker(scope, scenario)
        composeRule.captureReference(name)
    }
}
