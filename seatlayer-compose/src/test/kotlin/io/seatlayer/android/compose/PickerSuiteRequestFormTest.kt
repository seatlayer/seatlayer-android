package io.seatlayer.android.compose

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerHapticCue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode

/** The form that asks for a suite: what is typed, what is wrong with it, and what became of it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerSuiteRequestFormTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val suite = evidenceSuiteRequest()
    private val words = suite.form
    private val asked = mutableListOf<JsonObject>()
    private var answer: suspend (JsonObject) -> JsonElement = { suiteRequestAnswer(sent = true) }
    private val givenBack = mutableListOf<String>()
    private val felt = mutableListOf<SeatLayerPickerHapticCue>()
    private val listening = CoroutineScope(Dispatchers.Unconfined)

    @After
    public fun stopListening(): Unit = listening.cancel()

    @Test
    public fun theFormKeepsWhatWasTypedWhenTheCardIsLookedAtAgain() {
        val scope = open()
        text(words.title).assertCountEquals(1)
        text(words.about).assertCountEquals(1)
        field(words.name).assertIsFocused().performTextInput("Dana")

        press(words.back)

        text(words.title).assertCountEquals(0)
        assertNotNull(scope.state.presentation.suiteRequest)
        assertEquals(emptyList<String>(), givenBack)
        press(suite.askText)
        text("Dana").assertCountEquals(1)
    }

    @Test
    public fun aScreenReaderStartsAtTheTitle() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        shadowOf(manager).setTouchExplorationEnabled(true)

        open()

        composeRule.onNodeWithText(words.title).assertIsFocused()
        field(words.name).assertIsNotFocused()
    }

    @Test
    public fun eachFieldSaysWhatIsWrongAndTheRequestIsSentOnceRight() {
        answer = { typed ->
            if (typed.words("email") == EMAIL) {
                suiteRequestAnswer(sent = true)
            } else {
                suiteRequestAnswer(
                    name = "This is required.".takeIf { typed.words("name") == "" },
                    email = "Enter a valid email address.",
                )
            }
        }
        val scope = open()
        field(words.email).performClick()
        press(words.send)

        assertEquals("This is required.", faultOf(words.name))
        assertEquals("Enter a valid email address.", faultOf(words.email))
        field(words.name).assertIsFocused()

        // Mending a field takes its line away, and only its own.
        field(words.name).performTextInput(" Dana Cole and more")
        composeRule.settle()
        assertNull(faultOf(words.name))
        assertEquals("Enter a valid email address.", faultOf(words.email))
        press(words.send)
        field(words.email).assertIsFocused().performTextInput(EMAIL)
        field(words.message).performScrollTo().performTextInput("We are 14.")
        press(words.send)

        val typed = asked.last()
        assertEquals(suite.id, typed.words("suiteId"))
        // No longer than the page said it takes.
        assertEquals("Dana Cole a", typed.words("name"))
        assertEquals(EMAIL, typed.words("email"))
        assertEquals("", typed.words("phone"))
        assertEquals("We are 14.", typed.words("message"))

        text(words.sent).assertCountEquals(1)
        text(words.send).assertCountEquals(0)
        composeRule.onNode(hasPane(words.sent)).assertExists()
        // Until "Done" the suite stays lit.
        assertEquals(emptyList<String>(), givenBack)
        press(words.done)
        assertNull(scope.stateHolder.state.value.presentation.suiteRequest)
        text(suite.askText).assertCountEquals(0)
        assertEquals(listOf(suite.seatId), givenBack)
    }

    @Test
    public fun theAnswerIsWaitedForOnceAndToldEvenAfterBack() {
        val page = CompletableDeferred<JsonElement>()
        answer = { page.await() }
        open()
        press(words.send)
        press(words.send)
        assertEquals(1, asked.size)
        composeRule.onNode(RING, useUnmergedTree = true).assertExists()
        press(words.back)
        text(words.sent).assertCountEquals(0)
        assertEquals(0, felt.count { it == SeatLayerPickerHapticCue.SeatConfirmed })

        page.complete(suiteRequestAnswer(sent = true))
        composeRule.settle()

        text(words.sent).assertCountEquals(1)
        assertEquals(1, felt.count { it == SeatLayerPickerHapticCue.SeatConfirmed })
    }

    @Test
    public fun theFormSaysWhyARequestWasRefusedAndThatALineWasLost() {
        answer = { suiteRequestAnswer(message = "Suite 4 is no longer available.") }
        val scope = open()
        press(words.send)
        composeRule.onNodeWithText("Suite 4 is no longer available.").assertIsDisplayed()

        answer = {
            yield()
            throw SeatLayerException.Timeout("picker.requestSuite", 15_000)
        }
        press(words.send)
        composeRule.onNodeWithText(strings.checkConnection).assertIsDisplayed()
        // The form says it: no second notice stands over the picker.
        assertNull(scope.stateHolder.state.value.presentation.lastActionError)
    }

    @Test
    public fun theFormGoesWithThePageItWasFor() {
        val scope = open()
        field(words.name).performTextInput("Dana")

        scope.changeEvidence { it.copy(presentation = it.presentation.copy(suiteRequest = null)) }
        composeRule.settle()
        text(words.title).assertCountEquals(0)
        text(suite.askText).assertCountEquals(0)

        // The next suite starts with an empty form.
        scope.changeEvidence {
            it.copy(presentation = it.presentation.copy(suiteRequest = evidenceSuiteRequest("suite-5", "Suite 5")))
        }
        composeRule.settle()
        text("Ask for Suite 5").assertCountEquals(0)
        press(suite.askText)
        text("Ask for Suite 5").assertCountEquals(1)
        text("Dana").assertCountEquals(0)
    }

    @Test
    public fun thePickerBehindTheFormKeepsItsSize() {
        var room by mutableStateOf(600.dp)
        var formOpen by mutableStateOf(false)
        composeRule.setContent {
            Box(Modifier.width(300.dp).height(room)) {
                Box(Modifier.pickerStillSize(pickerStandsStill(formOpen)).height(900.dp)) {
                    Text("The map", Modifier.height(900.dp))
                }
            }
        }
        fun height() = composeRule.onNodeWithText("The map").getUnclippedBoundsInRoot()
            .let { it.bottom - it.top }
        composeRule.settle()
        val before = height()

        formOpen = true
        composeRule.settle()
        room = 300.dp
        composeRule.settle()
        assertEquals(before, height())

        // The keyboard may still be on its way out when the form has gone.
        formOpen = false
        composeRule.mainClock.advanceTimeBy(300)
        assertEquals(before, height())
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
        assertEquals(300f, height().value, ROUNDING)
    }

    @Test
    public fun theFieldTypedInKeepsItsFocusWhenTheRoomGetsLow() {
        var room by mutableStateOf(640.dp)
        form { Modifier.width(390.dp).height(room) }
        composeRule.onNodeWithText(words.send).assertIsDisplayed()
        field(words.phone).performClick()
        composeRule.settle()
        field(words.phone).assertIsFocused()

        room = 200.dp
        composeRule.settle()

        field(words.phone).assertIsFocused().assertIsDisplayed()
        composeRule.onNodeWithText(words.send).assertIsNotDisplayed()
        composeRule.onNodeWithText(words.send).performScrollTo().assertIsDisplayed()

        room = 640.dp
        composeRule.settle()
        field(words.phone).assertIsFocused()
        composeRule.onNodeWithText(words.send).assertIsDisplayed()
    }

    @Test
    public fun theFormStandsInTheMiddleOfATablet() {
        RuntimeEnvironment.setQualifiers("+w1024dp-h768dp-land")
        open()

        val form = composeRule.onNode(hasPane(words.title)).getUnclippedBoundsInRoot()
        assertEquals(440f, form.width.value, ROUNDING)
        assertEquals(512f, ((form.left + form.right) / 2).value, ROUNDING)
        val name = field(words.name).getUnclippedBoundsInRoot()
        assertEquals(440f - 2 * 18f, name.width.value, ROUNDING)
    }

    @Test
    public fun largeTextIsWholeAndEachFieldIsReadWithItsName() {
        form(fontScale = 2f) { Modifier.width(320.dp).height(700.dp) }

        listOf(words.title, words.about, words.name, words.email, words.phone, words.message)
            .forEach { line ->
                val node = composeRule.onNodeWithText(line, useUnmergedTree = true)
                assertFalse("$line is cut", node.isCut())
            }
        listOf(words.back, words.send).forEach { line ->
            val node = composeRule.onNodeWithText(line, useUnmergedTree = true)
            assertFalse("$line is cut", node.isCut())
        }
        field(words.email).assert(hasText(words.email))
    }

    /** The picker with the form open. */
    private fun open(): SeatLayerPickerScope {
        val scope = suiteRequestScope { name, payload -> page(name, payload) }
        listening.launch { scope.stateHolder.hapticCues.collect(felt::add) }
        composeRule.showWholePicker(scope, PickerEvidenceScenario.SectionFocus, live = true)
        press(suite.askText)
        return scope
    }

    /** The form alone, in the room that [size] gives it. */
    private fun form(fontScale: Float = 1f, size: @Composable () -> Modifier) {
        val scope = suiteRequestScope { name, payload -> page(name, payload) }
        composeRule.setContent {
            SeatLayerPickerThemeProvider(
                mode = scope.themeMode,
                explicitTheme = scope.theme,
                branding = null,
            ) {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                    LocalSeatLayerPickerScope provides scope,
                    LocalSeatLayerPickerCapture provides true,
                ) {
                    Box(size()) {
                        PickerSuiteForm(suite, rememberPickerSuiteForm(scope), onLeave = {})
                    }
                }
            }
        }
        composeRule.settle()
    }

    private suspend fun page(name: String, payload: JsonElement?): JsonElement? {
        val told = payload as? JsonObject
        if (name == "picker.deselectObjects") givenBack += told.wordList("objects")
        if (name != "picker.requestSuite" || told == null) return null
        asked += told
        return answer(told)
    }

    private fun press(label: String) {
        composeRule.onNode(hasText(label) and CLICKS).performClick()
        composeRule.settle()
    }

    private fun field(label: String): SemanticsNodeInteraction =
        composeRule.onNode(hasText(label) and hasSetTextAction())

    private fun faultOf(label: String): String? =
        field(label).fetchSemanticsNode().config.getOrElseNullable(SemanticsProperties.Error) { null }

    private fun text(line: String) =
        composeRule.onAllNodesWithText(line, useUnmergedTree = true)

    private fun hasPane(title: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    private companion object {
        const val EMAIL = "dana@example.com"
        const val ROUNDING = 1f
        val CLICKS = SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)
        val RING = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
    }
}
