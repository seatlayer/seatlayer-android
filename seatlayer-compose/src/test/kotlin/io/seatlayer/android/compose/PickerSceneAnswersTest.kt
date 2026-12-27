package io.seatlayer.android.compose

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** What the picker asks and says while the buyer is inside the 3D venue or a seat's view. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerSceneAnswersTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val commands = mutableListOf<String>()
    private var selected: SeatLayerPickerSelectedSeat? = null
    private var removed: SeatLayerPickerSelectedSeat? = null

    @Test
    public fun aSeatTappedInTheSceneIsAnsweredOnThePhone() {
        show(SeatLayerPickerCardIntent.Add)

        // The scene's own controls stand where the card does, and take no press.
        composeRule.onNodeWithContentDescription(strings.nextSeat, useUnmergedTree = true)
            .assertDoesNotExist()
        press(strings.addSeat)

        assertEquals("seat-a12", selected?.id)
    }

    @Test
    public fun aSeatTappedInTheSceneIsAnsweredInTheWideLayout() {
        wide()
        show(SeatLayerPickerCardIntent.Add)

        val card = composeRule.onNodeWithText(strings.addSeat, useUnmergedTree = true)
        card.assertIsDisplayed().assert(reachable)
        press(strings.addSeat)

        assertEquals("seat-a12", selected?.id)
    }

    @Test
    public fun theRemoveCardAsksInTheSceneOfTheWideLayout() {
        wide()
        show(SeatLayerPickerCardIntent.Remove)

        press(strings.removeSeat)

        assertEquals(1, commands.count { it == "picker.removeCartLine" })
        assertEquals("seat-a12", removed?.id)
    }

    @Test
    public fun cancelInTheSceneKeepsASeatOfTheCart() {
        show(SeatLayerPickerCardIntent.Remove)

        composeRule.onNodeWithContentDescription(strings.cancel, useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()

        assertEquals(0, commands.count { it == "picker.removeCartLine" })
        assertEquals(null, removed)
    }

    @Test
    public fun theWideCardOnTheMapIsReachedByAScreenReader() {
        wide()
        val scope = scope(PickerEvidenceScenario.Confirmation, card(SeatLayerPickerCardIntent.Add))
        composeRule.showWholePicker(scope, PickerEvidenceScenario.Confirmation)

        composeRule.onNodeWithText(strings.addSeat, useUnmergedTree = true).assert(reachable)
    }

    @Test
    public fun theStandingPromptOpensInTheScene() {
        prompt(PickerEvidenceScenario.GeneralAdmission, "Standing floor")
    }

    @Test
    public fun theCardOfATableOpensInTheSceneOfTheWideLayout() {
        wide()
        prompt(PickerEvidenceScenario.Table, strings.atThisTable(2, 8))
    }

    private fun prompt(asked: PickerEvidenceScenario, words: String) {
        val presentation = pickerEvidenceScope(asked, SeatLayerPickerThemeMode.Light)
            .state.presentation
        composeRule.showWholePicker(
            scope(PickerEvidenceScenario.Venue3D, presentation),
            PickerEvidenceScenario.Venue3D,
        )

        composeRule.onNodeWithText(words, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    public fun theTicketLimitIsSaidInTheSceneAboveItsControls() {
        val scope = scope(PickerEvidenceScenario.Venue3D, SeatLayerPickerPresentationState())
        composeRule.showWholePicker(scope, PickerEvidenceScenario.Venue3D)

        val said = say(scope)

        val controls = composeRule
            .onNodeWithContentDescription(strings.nextSeat, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertTrue("${said.bottom} over ${controls.top}", said.bottom <= controls.top)
    }

    @Test
    public fun theTicketLimitIsSaidInTheViewFromASeatAboveItsWords() {
        val scope = scope(PickerEvidenceScenario.Panorama, SeatLayerPickerPresentationState())
        composeRule.showWholePicker(scope, PickerEvidenceScenario.Panorama)

        val said = say(scope)

        val words = composeRule
            .onNodeWithText("Section 102 · Row A · Seat 12", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertTrue("${said.bottom} over ${words.top}", said.bottom <= words.top)
    }

    @Test
    public fun aMessageClearsThePagesOwnBandWhereThePickerDrawsNoWords() {
        assertEquals(48.dp, pickerNoticeInset(0.dp, 0.dp, panorama = true))
        assertEquals(96.dp, pickerNoticeInset(10.dp, 96.dp, panorama = true))
        assertEquals(10.dp, pickerNoticeInset(10.dp, 0.dp, panorama = false))
    }

    private fun say(scope: SeatLayerPickerScope): DpRect {
        composeRule.mainClock.autoAdvance = false
        runBlocking { scope.stateHolder.hearSelectionLimit(4) }
        composeRule.mainClock.advanceTimeBy(600)
        return composeRule
            .onNodeWithText(strings.maxTicketsForOrder(4), useUnmergedTree = true)
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
    }

    private fun wide() = RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")

    private fun press(words: String) {
        composeRule.onNodeWithText(words, useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
    }

    private fun show(intent: SeatLayerPickerCardIntent) {
        composeRule.showWholePicker(
            scope(PickerEvidenceScenario.Venue3D, card(intent)),
            PickerEvidenceScenario.Venue3D,
        )
    }

    private fun card(intent: SeatLayerPickerCardIntent) = SeatLayerPickerPresentationState(
        candidateSeat = pickerEvidenceScope(
            PickerEvidenceScenario.Confirmation,
            SeatLayerPickerThemeMode.Light,
        ).state.presentation.candidateSeat,
        cardIntent = intent,
    )

    private fun scope(
        scenario: PickerEvidenceScenario,
        presentation: SeatLayerPickerPresentationState,
    ) = pickerEvidenceScope(
        scenario = scenario,
        themeMode = SeatLayerPickerThemeMode.Light,
        callbacks = SeatLayerPickerCallbacks(
            onSeatSelected = { selected = it },
            onSeatRemoved = { removed = it },
        ),
        presentationOverride = presentation,
        onCommand = commands::add,
    )

    private companion object {
        /** Not inside a part of the screen that is hidden while a card asks. */
        val reachable = !hasAnyAncestor(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility),
        )
    }
}
