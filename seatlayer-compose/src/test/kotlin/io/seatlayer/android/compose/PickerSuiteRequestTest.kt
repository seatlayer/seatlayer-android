package io.seatlayer.android.compose

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerSuiteRequest
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** The card of a suite without a price, in the ready-made picker around it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerSuiteRequestTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val suite = evidenceSuiteRequest()
    private val told = mutableListOf<Pair<String, JsonObject?>>()

    @Test
    public fun theCardSaysTheSuiteInThePagesWords() {
        val scope = picker()

        words("Suite 4").assertCountEquals(1)
        words("Whole suite · 12 guests").assertCountEquals(1)
        words("Price on request").assertCountEquals(1)
        words("Rows A–B, seats 1–6").assertCountEquals(1)
        words("Private bar and parking").assertCountEquals(1)
        composeRule.onNodeWithText(suite.askText).assertIsDisplayed()
        // Nothing asks about a ticket.
        assertNull(scope.state.presentation.candidateSeat)
        words(strings.addSeat).assertCountEquals(0)
    }

    @Test
    public fun theCrossGivesTheSuiteBack() {
        val scope = picker()

        composeRule.onNodeWithContentDescription(strings.cancel).performClick()
        composeRule.settle()

        assertGone(scope)
    }

    @Test
    public fun aPressBesideTheCardGivesTheSuiteBack() {
        val scope = picker()

        composeRule.onRoot().performTouchInput { click(Offset(centerX, height * 0.3f)) }
        composeRule.settle()

        assertGone(scope)
    }

    @Test
    public fun aPressWhereAButtonOfTheWideMapStoodIsAPressBesideTheCard() {
        RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")
        val scope = picker(suite = null)
        val button = composeRule.onNodeWithContentDescription(strings.zoomIn)
            .getUnclippedBoundsInRoot()
        raise(scope)
        val card = composeRule.onNode(CARD).getUnclippedBoundsInRoot()
        assertTrue("$button is beside $card", button.left > card.right)

        composeRule.onRoot().performTouchInput {
            click(
                Offset(
                    ((button.left + button.right) / 2).toPx(),
                    ((button.top + button.bottom) / 2).toPx(),
                ),
            )
        }
        composeRule.settle()

        assertGone(scope)
        assertTrue(told.none { (name, _) -> name == "picker.zoomIn" })
    }

    @Test
    public fun onAPhoneTheCardStandsOnTheFootOfTheScreenOverTheCart() {
        picker()

        val card = composeRule.onNode(CARD).getUnclippedBoundsInRoot()
        assertEquals(844f, card.bottom.value, ROUNDING)
        assertEquals(390f, card.width.value, ROUNDING)
    }

    @Test
    public fun movingTheMapKeepsTheCard() {
        val scope = picker()

        composeRule.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.3f))
            moveBy(Offset(0f, height * 0.1f))
            up()
        }
        composeRule.settle()

        assertNotNull(scope.state.presentation.suiteRequest)
        assertEquals(emptyList<String>(), givenBack())
    }

    @Test
    public fun aPushDownGivesTheSuiteBack() {
        val scope = picker()

        words("Suite 4").onFirst()
            .performTouchInput { swipeDown(startY = centerY, endY = centerY + 160.dp.toPx()) }
        composeRule.settle()

        assertGone(scope)
    }

    @Test
    public fun theCardLooksAtTheSuiteIn3DAndInsideFromItsSeat() {
        val scope = picker()
        look(strings.lookAround)

        val flown = told.last { (name, _) -> name == "picker.setBuyerView" }.second
        assertEquals(suite.seatId, flown?.words("flyToSeatId"))

        scope.changeEvidence { state ->
            state.copy(snapshot = state.snapshot?.let { it.copy(map = it.map.copy(buyerView = "venue3d")) })
        }
        composeRule.settle()
        composeRule.onAllNodesWithContentDescription(strings.lookAround).assertCountEquals(0)
        look(strings.viewFromThisSeat)

        val opened = told.last { (name, _) -> name == "picker.openSeatView" }.second
        assertEquals(suite.seatId, opened?.words("seatId"))
    }

    @Test
    public fun aSeatsCardWaitsBehindTheSuitesAndComesWithoutIt() {
        val scope = picker()
        scope.present { it.copy(candidateSeat = evidenceCardSeat()) }
        words(strings.addSeat).assertCountEquals(0)

        scope.present { it.copy(suiteRequest = null) }

        words(suite.askText).assertCountEquals(0)
        words(strings.addSeat).assertCountEquals(1)
    }

    @Test
    public fun aPickerToLookAtOnlyHasNoCard() {
        picker(options = SeatLayerPickerOptions(readOnly = true))

        words(suite.askText).assertCountEquals(0)
    }

    @Test
    public fun anAppsOwnCardTakesItsPlace() {
        picker(
            builders = SeatLayerPickerBuilders(
                suiteRequest = { context, _ ->
                    SeatLayerPickerText("Ours: ${context.controller.suiteRequest?.name}")
                },
            ),
        )

        words("Ours: Suite 4").assertCountEquals(1)
        words(suite.askText).assertCountEquals(0)
    }

    @Test
    public fun theCardStandsAtTheFootOfAWideMapAndTheMapIsMovedClearOfIt() {
        RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")
        val scope = picker()

        val card = composeRule.onNode(CARD).getUnclippedBoundsInRoot()
        assertEquals(
            768f - SeatLayerSizeTokens.CONFIRM_CARD_REST_INSET,
            card.bottom.value,
            ROUNDING,
        )
        assertTrue("$card", card.width.value <= SeatLayerSizeTokens.CONFIRM_CARD_MAX_WIDTH + ROUNDING)
        val framed = told.first { (name, _) -> name == "picker.frameSeat" }.second
        assertEquals(suite.seatId, framed?.words("seatId"))

        composeRule.onRoot().performTouchInput { click(Offset(width * 0.2f, height * 0.3f)) }
        composeRule.settle()
        assertGone(scope)
    }

    @Test
    public fun largeTextCutsNothingOfTheCard() {
        picker(fontScale = 2f)

        val card = composeRule.onNode(CARD).getUnclippedBoundsInRoot()
        assertTrue("$card", card.top >= 0.dp && card.left >= 0.dp && card.right <= 390.dp)
        listOf("Suite 4", "Whole suite · 12 guests", "Price on request", suite.askText).forEach { line ->
            val node = words(line).onFirst()
            node.assertIsDisplayed()
            assertFalse("$line is cut", node.isCut())
        }
    }

    private fun picker(
        suite: SeatLayerPickerSuiteRequest? = this.suite,
        options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
        fontScale: Float = 1f,
        builders: SeatLayerPickerBuilders = SeatLayerPickerBuilders(),
    ): SeatLayerPickerScope {
        val scope = suiteRequestScope(suite = suite, options = options) { name, payload ->
            told += name to payload as? JsonObject
            null
        }
        composeRule.showWholePicker(
            scope,
            PickerEvidenceScenario.SectionFocus,
            fontScale = fontScale,
            live = true,
            builders = builders,
        )
        return scope
    }

    private fun raise(scope: SeatLayerPickerScope) =
        scope.present { it.copy(suiteRequest = suite) }

    private fun SeatLayerPickerScope.present(
        edit: (SeatLayerPickerPresentationState) -> SeatLayerPickerPresentationState,
    ) {
        changeEvidence { it.copy(presentation = edit(it.presentation)) }
        composeRule.settle()
    }

    private fun look(spoken: String) {
        composeRule.onNodeWithContentDescription(spoken).performClick()
        composeRule.settle()
    }

    private fun assertGone(scope: SeatLayerPickerScope) {
        assertNull(scope.stateHolder.state.value.presentation.suiteRequest)
        words(suite.askText).assertCountEquals(0)
        assertEquals(listOf(suite.seatId), givenBack())
    }

    private fun givenBack(): List<String> = told
        .filter { (name, _) -> name == "picker.deselectObjects" }
        .flatMap { (_, payload) -> payload.wordList("objects") }

    private fun words(text: String, substring: Boolean = false) =
        composeRule.onAllNodesWithText(text, substring = substring, useUnmergedTree = true)

    private companion object {
        /** Bounds are whole pixels, which are not whole points. */
        const val ROUNDING = 1f
        val CARD = SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)
    }
}
