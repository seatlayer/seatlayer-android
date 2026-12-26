package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.seatlayer.android.SeatLayerPickerState

/**
 * Draws the whole ready-made picker of [scope] over the still picture of [scenario].
 * With [live] it follows the picker's own state, as an app's does. Without [still]
 * it moves as it does for a buyer. A map in [builders] stands in the picture's place.
 */
internal fun ComposeContentTestRule.showWholePicker(
    scope: SeatLayerPickerScope,
    scenario: PickerEvidenceScenario,
    fontScale: Float = 1f,
    direction: LayoutDirection = LayoutDirection.Ltr,
    live: Boolean = false,
    still: Boolean = true,
    builders: SeatLayerPickerBuilders = SeatLayerPickerBuilders(),
) {
    setContent {
        WholePicker(scope, scenario, fontScale, direction, live, still, builders)
    }
    settle()
}

/** What [showWholePicker] draws, for a test that draws more than one after another. */
@Composable
internal fun WholePicker(
    scope: SeatLayerPickerScope,
    scenario: PickerEvidenceScenario,
    fontScale: Float = 1f,
    direction: LayoutDirection = LayoutDirection.Ltr,
    live: Boolean = false,
    still: Boolean = true,
    builders: SeatLayerPickerBuilders = SeatLayerPickerBuilders(),
) {
    val parts = remember(builders, scenario) {
        builders.copy(map = builders.map ?: { _, _ -> PickerEvidenceRenderer(scenario) })
    }
    val density = LocalDensity.current.density
    val shown = if (live) scope.following() else scope
    SeatLayerPickerThemeProvider(
        mode = scope.themeMode,
        explicitTheme = scope.theme,
        branding = scope.state.snapshot?.branding,
    ) {
        CompositionLocalProvider(
            LocalDensity provides Density(density, fontScale),
            LocalLayoutDirection provides direction,
            LocalSeatLayerPickerScope provides shown,
            LocalPickerTablePrompts provides remember { PickerTablePrompts() },
            LocalSeatLayerPickerClock provides { SEATLAYER_EVIDENCE_NOW_MILLIS.toLong() },
            LocalSeatLayerPickerCapture provides still,
        ) {
            Box(Modifier.fillMaxSize().background(scope.theme.background)) {
                with(shown) {
                    SeatLayerReadyMadePicker(Modifier.fillMaxSize(), parts)
                }
            }
        }
    }
}

/** This scope over the newest state of its picker. */
@Composable
internal fun SeatLayerPickerScope.following(): SeatLayerPickerScope {
    val now by stateHolder.state.collectAsState()
    return remember(this, now) {
        object : SeatLayerPickerScope by this {
            override val state: SeatLayerPickerState = now
        }
    }
}

/** Past every entrance and every delay before the first frame that stays. */
internal fun ComposeContentTestRule.settle() {
    waitForIdle()
    mainClock.advanceTimeBy(500)
    waitForIdle()
}
