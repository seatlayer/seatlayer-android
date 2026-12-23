package io.seatlayer.android.compose

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** Reference images of an event that sells a section as one suite, in the picker around it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SeatLayerPickerSuiteGoldenTest {
    @get:Rule
    public val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    public fun cardLight() {
        capture(SeatLayerPickerThemeMode.Light, CARD, "suite-card-light")
    }

    @Test
    public fun cardDark() {
        capture(SeatLayerPickerThemeMode.Dark, CARD, "suite-card-dark")
    }

    @Test
    public fun cartLight() {
        capture(SeatLayerPickerThemeMode.Light, CART, "suite-cart-light")
    }

    @Test
    public fun cartClosedLight() {
        capture(
            SeatLayerPickerThemeMode.Light,
            CART.copy(cartExpanded = false),
            "suite-cart-closed-light",
        )
    }

    private fun capture(
        themeMode: SeatLayerPickerThemeMode,
        presentation: SeatLayerPickerPresentationState,
        name: String,
    ) {
        val scenario = PickerEvidenceScenario.SectionFocus
        val scope = pickerEvidenceScope(
            scenario = scenario,
            themeMode = themeMode,
            extraCapabilities = listOf("whole-suites-v1"),
            presentationOverride = presentation,
            snapshotEdit = { it.withSuite(selection = (1..2).map(::evidenceSuiteSeat)) },
        )
        val builders = SeatLayerPickerBuilders(
            map = { _, _ -> PickerEvidenceRenderer(scenario) },
        )
        composeRule.setContent {
            SeatLayerPickerThemeProvider(
                mode = themeMode,
                explicitTheme = scope.theme,
                branding = scope.state.snapshot?.branding,
            ) {
                CompositionLocalProvider(
                    LocalSeatLayerPickerScope provides scope,
                    LocalSeatLayerPickerClock provides { SEATLAYER_EVIDENCE_NOW_MILLIS.toLong() },
                    LocalSeatLayerPickerCapture provides true,
                ) {
                    Box(Modifier.fillMaxSize().background(scope.theme.background)) {
                        with(scope) {
                            SeatLayerReadyMadePicker(
                                modifier = Modifier.fillMaxSize(),
                                builders = builders,
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        composeRule.captureReference(name)
    }

    private companion object {
        /** The count keeps what stood in the cart before the card opened: one ticket. */
        val CARD = SeatLayerPickerPresentationState(candidateSeat = evidenceSuiteSeat())
        val CART = SeatLayerPickerPresentationState(
            cartExpanded = true,
            cartCountText = "1 suite · 12 guests, 1 ticket",
        )
    }
}
