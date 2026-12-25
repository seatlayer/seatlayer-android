package io.seatlayer.android.compose

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.BridgeErrorDetails
import io.seatlayer.android.SeatLayerConnectionShown
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerThemeMode
import java.io.IOException
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** Reference images of the connection status and of a page that did not open. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SeatLayerPickerConnectionGoldenTest {
    @get:Rule
    public val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    public fun offlineLight() {
        status(SeatLayerConnectionShown.Offline, SeatLayerPickerThemeMode.Light)
        composeRule.captureReference("connection-offline-light")
    }

    @Test
    public fun offlineWithAHoldDark() {
        status(
            SeatLayerConnectionShown.Offline,
            SeatLayerPickerThemeMode.Dark,
            PickerEvidenceScenario.Cart,
        )
        composeRule.captureReference("connection-offline-held-dark")
    }

    @Test
    public fun backWide() {
        RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")
        status(SeatLayerConnectionShown.Back, SeatLayerPickerThemeMode.Light)
        composeRule.captureReference("connection-back-wide")
    }

    @Test
    public fun pageUnreachedLight() {
        val scope = pickerEvidenceScope(
            PickerEvidenceScenario.Overview,
            SeatLayerPickerThemeMode.Light,
        )
        composeRule.setContent {
            SeatLayerPickerThemeProvider(SeatLayerPickerThemeMode.Light, scope.theme, null) {
                CompositionLocalProvider(LocalSeatLayerPickerScope provides scope) {
                    PickerMapErrorView(
                        error = SeatLayerException.Transport("failed", IOException("net::ERR")),
                        tries = PickerOfflineTries { 0 },
                        onRetry = {},
                        strings = scope.strings,
                        buttonRadius = 12.dp,
                    )
                }
            }
        }
        composeRule.settle()
        composeRule.captureReference("connection-page-light")
    }

    private fun status(
        shown: SeatLayerConnectionShown,
        themeMode: SeatLayerPickerThemeMode,
        scenario: PickerEvidenceScenario = PickerEvidenceScenario.Overview,
    ) {
        val scope = pickerEvidenceScope(
            scenario = scenario,
            themeMode = themeMode,
            extraCapabilities = listOf("connection-state-v1"),
        )
        scope.stateHolder.showConnection(shown)
        composeRule.showWholePicker(scope, scenario)
    }
}

/** A page whose server answered with a fault of its own. */
internal fun pickerServerFault(): SeatLayerException = SeatLayerException.Bridge(
    BridgeErrorDetails(
        code = "picker_error",
        message = "request_failed",
        retryable = null,
        conflicts = emptyList(),
        metadata = Json.parseToJsonElement("""{"status":502}"""),
    ),
)
