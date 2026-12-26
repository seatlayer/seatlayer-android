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
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** Reference images of an event whose tickets can not be bought now, and why. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SeatLayerPickerSalesClosedGoldenTest {
    @get:Rule
    public val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    public fun notOpenLight() {
        capture(SeatLayerPickerThemeMode.Light, "testable", "sales-not-open-light")
    }

    @Test
    public fun onlineClosedLight() {
        capture(SeatLayerPickerThemeMode.Light, "paused", "sales-online-closed-light", open = true)
    }

    @Test
    public fun endedDark() {
        capture(SeatLayerPickerThemeMode.Dark, "ended", "sales-ended-dark", open = true)
    }

    @Test
    public fun onlineClosedWide() {
        RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")
        capture(SeatLayerPickerThemeMode.Light, "paused", "sales-online-closed-wide-light")
    }

    private fun capture(
        themeMode: SeatLayerPickerThemeMode,
        salesState: String,
        name: String,
        open: Boolean = false,
    ) {
        val scenario = PickerEvidenceScenario.SectionFocus
        val scope = pickerEvidenceScope(
            scenario = scenario,
            themeMode = themeMode,
            snapshotEdit = {
                it.copy(
                    event = it.event.copy(
                        salesClosed = true,
                        salesState = salesState,
                        venueSelling = true,
                        startsAtLabel = "Sat 15 Aug \u00b7 15:00",
                    ),
                )
            },
            presentationOverride = SeatLayerPickerPresentationState(cartExpanded = open),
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
}
