package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/** Draws the whole ready-made picker of [scope] over the still picture of [scenario]. */
internal fun ComposeContentTestRule.showWholePicker(
    scope: SeatLayerPickerScope,
    scenario: PickerEvidenceScenario,
    fontScale: Float = 1f,
    direction: LayoutDirection = LayoutDirection.Ltr,
) {
    val builders = SeatLayerPickerBuilders(map = { _, _ -> PickerEvidenceRenderer(scenario) })
    setContent {
        val density = LocalDensity.current.density
        SeatLayerPickerThemeProvider(
            mode = scope.themeMode,
            explicitTheme = scope.theme,
            branding = scope.state.snapshot?.branding,
        ) {
            CompositionLocalProvider(
                LocalDensity provides Density(density, fontScale),
                LocalLayoutDirection provides direction,
                LocalSeatLayerPickerScope provides scope,
                LocalSeatLayerPickerClock provides { SEATLAYER_EVIDENCE_NOW_MILLIS.toLong() },
                LocalSeatLayerPickerCapture provides true,
            ) {
                Box(Modifier.fillMaxSize().background(scope.theme.background)) {
                    with(scope) {
                        SeatLayerReadyMadePicker(Modifier.fillMaxSize(), builders)
                    }
                }
            }
        }
    }
    settle()
}

/** Past every entrance and every delay before the first frame that stays. */
internal fun ComposeContentTestRule.settle() {
    waitForIdle()
    mainClock.advanceTimeBy(500)
    waitForIdle()
}
