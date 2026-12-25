package io.seatlayer.android.compose

import android.content.pm.ApplicationInfo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerThemeMode
import kotlinx.serialization.json.JsonElement
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** Reference images of a suite without a price: its card, its form and what follows. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SeatLayerPickerSuiteAskGoldenTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val suite = evidenceSuiteRequest()
    private var answer: JsonElement = suiteRequestAnswer(sent = true)

    @Test
    public fun cardLight() {
        show()
        composeRule.captureReference("suite-ask-card-light")
    }

    @Test
    public fun cardDark() {
        show(SeatLayerPickerThemeMode.Dark)
        composeRule.captureReference("suite-ask-card-dark")
    }

    @Test
    public fun cardInTheScene() {
        show(scenario = PickerEvidenceScenario.Venue3D)
        composeRule.captureReference("suite-ask-card-3d")
    }

    @Test
    public fun cardWide() {
        tablet()
        show()
        composeRule.captureReference("suite-ask-card-wide")
    }

    @Test
    public fun formLight() {
        show()
        press(suite.askText)
        composeRule.captureScreenReference("suite-ask-form-light")
    }

    @Test
    public fun formRightToLeft() {
        show(direction = LayoutDirection.Rtl)
        press(suite.askText)
        composeRule.captureScreenReference("suite-ask-form-rtl")
    }

    @Test
    public fun formWithFaultsDark() {
        faults()
        show(SeatLayerPickerThemeMode.Dark)
        press(suite.askText)
        press(suite.form.send)
        composeRule.captureScreenReference("suite-ask-form-faults-dark")
    }

    @Test
    public fun formWithFaultsLargeText() {
        faults()
        show(fontScale = 2f)
        press(suite.askText)
        press(suite.form.send)
        composeRule.captureScreenReference("suite-ask-form-faults-large-text")
    }

    @Test
    public fun formWide() {
        tablet()
        show()
        press(suite.askText)
        composeRule.captureScreenReference("suite-ask-form-wide")
    }

    @Test
    public fun sentLight() {
        show()
        press(suite.askText)
        press(suite.form.send)
        composeRule.captureScreenReference("suite-ask-sent-light")
    }

    /** The form's window takes these from the device and the app, not from the picker around it. */
    private fun device(fontScale: Float, direction: LayoutDirection) {
        RuntimeEnvironment.setFontScale(fontScale)
        if (direction == LayoutDirection.Rtl) {
            RuntimeEnvironment.setQualifiers("+ldrtl")
            RuntimeEnvironment.getApplication().applicationInfo.apply {
                flags = flags or ApplicationInfo.FLAG_SUPPORTS_RTL
            }
        }
    }

    private fun tablet() = RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")

    private fun faults() {
        answer = suiteRequestAnswer(
            name = "This is required.",
            email = "Enter a valid email address.",
            message = "You already asked for 3 suites. The organizer answers by email.",
        )
    }

    private fun show(
        themeMode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Light,
        scenario: PickerEvidenceScenario = PickerEvidenceScenario.SectionFocus,
        fontScale: Float = 1f,
        direction: LayoutDirection = LayoutDirection.Ltr,
    ) {
        device(fontScale, direction)
        val scope = suiteRequestScope(suite, scenario, themeMode) { name, _ ->
            answer.takeIf { name == "picker.requestSuite" }
        }
        composeRule.showWholePicker(scope, scenario, fontScale, direction, live = true)
    }

    private fun press(label: String) {
        composeRule.onNodeWithText(label).performClick()
        composeRule.settle()
    }
}
