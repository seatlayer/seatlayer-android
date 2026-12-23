package io.seatlayer.android.compose

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.seatlayer.android.SeatLayerPickerThemeMode
import io.seatlayer.android.SeatLayerWaitingLine
import io.seatlayer.android.SeatLayerWaitingLineButton
import io.seatlayer.android.SeatLayerWaitingLineNote
import io.seatlayer.android.SeatLayerWaitingLineTurn
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** Reference images of an event with a waiting line, in the picker around it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SeatLayerPickerLineGoldenTest {
    @get:Rule
    public val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    public fun waitingLight() {
        capture(SeatLayerPickerThemeMode.Light, WAITING, "waiting-line-light")
    }

    @Test
    public fun waitingDark() {
        capture(SeatLayerPickerThemeMode.Dark, WAITING, "waiting-line-dark")
    }

    @Test
    public fun waitingWide() {
        RuntimeEnvironment.setQualifiers("+w1024dp-h768dp-land")
        capture(SeatLayerPickerThemeMode.Light, WAITING, "waiting-line-wide")
    }

    @Test
    public fun turnLight() {
        val turn = SeatLayerWaitingLine(
            turn = SeatLayerWaitingLineTurn(
                "Your turn",
                SEATLAYER_EVIDENCE_NOW_MILLIS + 272_000.0,
            ),
        )
        capture(SeatLayerPickerThemeMode.Light, turn, "waiting-line-turn-light")
    }

    private fun capture(
        themeMode: SeatLayerPickerThemeMode,
        line: SeatLayerWaitingLine,
        name: String,
    ) {
        val scenario = PickerEvidenceScenario.SectionFocus
        val scope = pickerEvidenceScope(
            scenario = scenario,
            themeMode = themeMode,
            extraCapabilities = listOf("waiting-line-v1"),
            snapshotEdit = { it.copy(event = it.event.copy(salesClosed = line.speaks)) },
        )
        scope.stateHolder.hearLine(line)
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
        composeRule.onRoot().captureRoboImage("src/test/snapshots/$name.png")
    }

    private companion object {
        val WAITING = SeatLayerWaitingLine(
            button = SeatLayerWaitingLineButton("320 ahead of you", fill = 42.0),
            note = SeatLayerWaitingLineNote(
                "You are in the waiting line",
                "Keep this page open. It opens by itself. You can choose your seats now.",
            ),
        )
    }
}
