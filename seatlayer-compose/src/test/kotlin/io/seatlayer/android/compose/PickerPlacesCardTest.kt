package io.seatlayer.android.compose

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.BridgeErrorDetails
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerCategoryTier
import io.seatlayer.android.SeatLayerPickerGeneralAdmissionArea
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerPrompt
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPickerThemeMode
import io.seatlayer.android.amountsOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** The card that asks how many tickets of a standing area: the seat card with another question. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerPlacesCardTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val sent = mutableListOf<String>()
    private var answer: suspend () -> JsonElement? = { null }

    @Test
    public fun aPhoneCountsTheTicketsAndSaysWhatTheyCostTogether() = countsTheTickets()

    @Test
    public fun aWideMapDoesTheSame() {
        wide()
        countsTheTickets()
    }

    private fun countsTheTickets() {
        open(LAWN)

        shows("Standing", "Lawn", "EUR 25.00", "How many tickets?", "40 left", "1", "Add 1 ticket · EUR 25.00")
        more()
        more()
        shows("3", "Add 3 tickets · EUR 75.00")
        button("Fewer tickets").performClick()
        press("Add 2 tickets · EUR 50.00")

        assertEquals(listOf("""{"areaId":"lawn","qty":2}"""), sent)
        composeRule.seatCardIsGone()
    }

    @Test
    public fun itStandsOnTheFootOfAPhone() {
        open(LAWN)

        val card = composeRule.seatCard().getUnclippedBoundsInRoot()
        assertEquals(390f, card.width().value, 1f)
        assertEquals(844f, card.bottom.value, 1f)
    }

    @Test
    public fun onAWideMapItStandsInTheMiddle() {
        wide()
        open(LAWN)

        val card = composeRule.seatCard().getUnclippedBoundsInRoot()
        assertEquals(768f / 2, (card.top + card.bottom).value / 2, 60f)
        assertTrue("$card", card.top > 100.dp && card.left > 40.dp)
        assertTrue("$card", card.width() <= SeatLayerSizeTokens.CONFIRM_CARD_WIDE_MAX_WIDTH.dp + 1.dp)
    }

    @Test
    public fun itSaysWhyItStopsAtTheMostTicketsOfOneOrder() {
        open(LAWN) { it.copy(maxSelection = 2) }

        shows("40 left")
        more()

        shows("2", "You can select up to 2 tickets for this order.")
        button("More tickets").assertIsNotEnabled()
    }

    @Test
    public fun theLimitItNamesIsThatOfTheOrderAndNotWhatIsLeftOfIt() {
        open(LAWN) {
            it.copy(ticketCount = 8, cartLines = listOf(evidenceTicketLine("A-12", "A", "A", "12").copy(quantity = 8)))
        }
        more()

        shows("2", "You can select up to 10 tickets for this order.")
        button("More tickets").assertIsNotEnabled()
    }

    @Test
    public fun itKeepsItsNumbersWhileTheHoldTakesTheLastPlaces() {
        val waits = CompletableDeferred<JsonElement?>()
        val scope = open(LAWN.copy(available = 2))
        answer = { waits.await() }
        more()
        press("Add 2 tickets · EUR 50.00")

        scope.changeEvidence { state ->
            state.copy(snapshot = state.snapshot?.copy(generalAdmissionAreas = listOf(LAWN.copy(available = 0))))
        }
        scope.changeEvidence { state ->
            val sold = LAWN.copy(available = 0)
            state.copy(
                presentation = state.presentation.copy(activePrompt = SeatLayerPickerPrompt.GeneralAdmission(sold)),
            )
        }
        composeRule.waitForIdle()

        shows("2", "Add 2 tickets · EUR 50.00")
        waits.complete(null)
        composeRule.seatCardIsGone()
    }

    @Test
    public fun itTakesThePriceOfTheTicketTypeThatIsChosen() {
        open(LAWN.copy(tiers = listOf(tier("adult", "Adult", 25.0), tier("student", "Student", 18.0))))
        more()
        shows("Add 2 tickets · EUR 50.00")

        composeRule.onNodeWithText("Student").performClick()

        composeRule.onNodeWithText("Student").assertIsSelected()
        shows("2", "Add 2 tickets · EUR 36.00")
        press("Add 2 tickets · EUR 36.00")
        assertEquals(listOf("""{"areaId":"lawn","qty":2,"tierId":"student"}"""), sent)
    }

    @Test
    public fun itSpeaksOfGuestsWhereOnePartyBooksTheWholeArea() {
        open(LAWN.copy(available = 8, bookingMode = "whole", minOccupancy = 8, maxOccupancy = 8))

        shows("EUR 25.00 per guest", "8", "Book the whole area · EUR 200.00")
        // One number is no choice.
        composeRule.onAllNodesWithContentDescription("More guests").assertCountEquals(0)
        press("Book the whole area · EUR 200.00")
        assertEquals(listOf("""{"areaId":"lawn","qty":8}"""), sent)
    }

    @Test
    public fun aPartySaysHowManyCome() {
        open(LAWN.copy(available = 8, bookingMode = "variable", minOccupancy = 2, maxOccupancy = 8))

        composeRule.onNodeWithContentDescription("More guests").performClick()

        shows("EUR 25.00 per guest", "3", "Choose between 2 and 8 guests.", "Book · EUR 75.00")
    }

    @Test
    public fun closedItOrdersNothing() {
        val scope = open(LAWN)

        composeRule.onNodeWithContentDescription("Cancel").performClick()

        composeRule.seatCardIsGone()
        assertNull(scope.stateHolder.state.value.presentation.activePrompt)
        assertTrue(sent.isEmpty())
    }

    @Test
    public fun aPressBesideItPutsItAway() {
        open(LAWN)

        composeRule.onRoot().performTouchInput { click(Offset(width * 0.3f, height * 0.4f)) }

        composeRule.seatCardIsGone()
        assertTrue(sent.isEmpty())
    }

    @Test
    public fun aRefusalIsSaidOnTheCardAndTheNumberStays() {
        open(LAWN)
        answer = { Json.parseToJsonElement("""{"held":false}""") }
        more()

        press("Add 2 tickets · EUR 50.00")

        val taken = pickerErrorWords(
            SeatLayerException.Bridge(BridgeErrorDetails("hold_unavailable", "", null, emptyList(), null)),
            SeatLayerPickerStrings.localized("en-US"),
        )
        composeRule.onNode(hasText(taken.message, substring = true) and onCard(), useUnmergedTree = true)
            .assertExists()
        shows("2")
        // Another number is another question.
        more()
        composeRule.onAllNodes(hasText(taken.message, substring = true) and onCard(), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    public fun aSecondPressWhileItWaitsDoesNothing() {
        val waits = CompletableDeferred<JsonElement?>()
        open(LAWN)
        answer = { waits.await() }

        press("Add 1 ticket · EUR 25.00")
        press("Add 1 ticket · EUR 25.00")
        button("More tickets").assertIsNotEnabled()

        assertEquals(1, sent.size)
        waits.complete(null)
        composeRule.seatCardIsGone()
    }

    @Test
    public fun theNumberStepsBackWhenFewerAreLeft() {
        val scope = open(LAWN)
        more()
        more()

        scope.changeEvidence { state ->
            val fewer = LAWN.copy(available = 2)
            state.copy(
                snapshot = state.snapshot?.copy(generalAdmissionAreas = listOf(fewer)),
                presentation = state.presentation.copy(
                    activePrompt = SeatLayerPickerPrompt.GeneralAdmission(fewer),
                ),
            )
        }
        composeRule.waitForIdle()

        shows("2", "2 left", "Add 2 tickets · EUR 50.00")
    }

    @Test
    public fun theWheelchairSpacesAndTheWayInAreSaid() {
        open(LAWN.copy(wheelchairPlaces = 6, wheelchairAvailable = 4, entrance = "Door 4"))

        shows("Wheelchair space", "4 left", "Entrance: Door 4")
    }

    @Test
    public fun theHostSaysWhatItLeavesOut() {
        val card = SeatLayerSeatCardOptions(showPrice = false, showEntrance = false)
        open(LAWN.copy(entrance = "Door 4"), SeatLayerPickerOptions(seatCard = card))

        shows("Lawn", "Add tickets")
        composeRule.onAllNodesWithText("EUR", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Entrance", substring = true).assertCountEquals(0)
    }

    @Test
    public fun anAreaWithoutANameIsCalledByItsKind() {
        val words = words(LAWN.copy(label = null, displayLabel = null, displayType = null))

        assertEquals(PickerSeatCardNames(place = "", title = "General admission"), words.names)
    }

    @Test
    public fun oneTicketLeftInTheOrderIsSaidInTheSingular() {
        val words = words(LAWN) { it.copy(maxSelection = 1) }

        assertEquals("You can select up to 1 ticket for this order.", words.count.detail)
    }

    @Test
    public fun whatThePageDoesNotCountIsNotSaid() {
        assertNull(words(LAWN.copy(available = null)).count.detail)
    }

    @Test
    public fun itReadsFromTheRightInArabic() {
        open(LAWN, direction = LayoutDirection.Rtl)

        val fewer = button("Fewer tickets").getUnclippedBoundsInRoot()
        val more = button("More tickets").getUnclippedBoundsInRoot()
        assertTrue("$more is left of $fewer", more.right <= fewer.left)
    }

    @Test
    public fun largeTextKeepsEveryAnswerInReach() {
        open(
            LAWN.copy(tiers = listOf(tier("adult", "Adult", 25.0), tier("student", "Student", 18.0))),
            fontScale = 2f,
        )

        val card = composeRule.seatCard().getUnclippedBoundsInRoot()
        val go = composeRule.onNodeWithText("Add 1 ticket · EUR 25.00").getUnclippedBoundsInRoot()
        assertTrue("$go in $card", go.bottom <= card.bottom && go.top >= card.top)
    }

    /** In a layout of the app's own there is no place for it: it has a window of its own. */
    @Test
    public fun aloneItOpensOverTheWholeScreen() {
        val scope = scope(LAWN)
        composeRule.setContent {
            CompositionLocalProvider(LocalSeatLayerPickerScope provides scope.following()) {
                SeatLayerPickerGeneralAdmissionPrompt()
            }
        }
        composeRule.waitForIdle()

        // The window, and the card in it.
        composeRule.onAllNodes(isDialog()).assertCountEquals(2)
        more()
        press("Add 2 tickets · EUR 50.00")
        assertEquals(listOf("""{"areaId":"lawn","qty":2}"""), sent)
        composeRule.seatCardIsGone()
        composeRule.onAllNodes(isDialog()).assertCountEquals(0)
    }

    @Test
    public fun aPromptOfTheAppsOwnStandsInItsPlace() {
        val own = SeatLayerPickerBuilders(
            generalAdmissionPrompt = { _, _ -> Text("Mine") },
        )
        open(LAWN, builders = own)

        composeRule.onNodeWithText("Mine").assertExists()
        composeRule.onAllNodesWithText("Lawn").assertCountEquals(0)
    }

    private fun words(
        area: SeatLayerPickerGeneralAdmissionArea,
        edit: (SeatLayerPickerSnapshot) -> SeatLayerPickerSnapshot = { it },
    ): PickerPlacesWords {
        val scope = scope(area, edit = edit)
        val amounts = requireNotNull(scope.state.snapshot?.amountsOf(area))
        return scope.areaWords(area, amounts, amounts.least, area.tiers.firstOrNull())
    }

    private fun scope(
        area: SeatLayerPickerGeneralAdmissionArea,
        options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
        edit: (SeatLayerPickerSnapshot) -> SeatLayerPickerSnapshot = { it },
    ) = pickerEvidenceScope(
        scenario = PickerEvidenceScenario.SectionFocus,
        themeMode = SeatLayerPickerThemeMode.Light,
        options = options,
        presentationOverride = SeatLayerPickerPresentationState(
            activePrompt = SeatLayerPickerPrompt.GeneralAdmission(area),
        ),
        extraCommands = listOf("picker.holdGA"),
        answer = { command, payload ->
            if (command == "picker.holdGA") {
                sent += Json.encodeToString(payload)
                answer()
            } else {
                null
            }
        },
        snapshotEdit = {
            edit(
                it.copy(
                    cartLines = emptyList(),
                    ticketCount = 0,
                    maxSelection = 10,
                    generalAdmissionAreas = listOf(area),
                ),
            )
        },
    )

    private fun open(
        area: SeatLayerPickerGeneralAdmissionArea,
        options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
        fontScale: Float = 1f,
        direction: LayoutDirection = LayoutDirection.Ltr,
        builders: SeatLayerPickerBuilders = SeatLayerPickerBuilders(),
        edit: (SeatLayerPickerSnapshot) -> SeatLayerPickerSnapshot = { it },
    ): SeatLayerPickerScope {
        val scope = scope(area, options, edit)
        composeRule.showWholePicker(
            scope,
            PickerEvidenceScenario.SectionFocus,
            fontScale = fontScale,
            direction = direction,
            live = true,
            builders = builders,
        )
        return scope
    }

    private fun shows(vararg words: String) = words.forEach {
        composeRule.onNode(hasText(it) and onCard(), useUnmergedTree = true).assertExists()
    }

    private fun onCard() = hasAnyAncestor(
        SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions),
    )

    /** The button named [name] on the card. The search for the best seats has two of the same names. */
    private fun button(name: String) = composeRule.onNode(hasContentDescription(name) and onCard())

    private fun more() {
        button("More tickets").performClick()
        composeRule.waitForIdle()
    }

    private fun press(words: String) {
        composeRule.onNodeWithText(words).performClick()
        composeRule.waitForIdle()
    }

    private fun wide() = RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")

    private fun tier(id: String, name: String, price: Double) = SeatLayerPickerCategoryTier(
        id = id,
        name = name,
        price = price,
        currency = "EUR",
        buyerMessage = null,
        restriction = null,
    )

    private fun DpRect.width() = right - left

    private companion object {
        val LAWN = SeatLayerPickerGeneralAdmissionArea(
            id = "lawn",
            label = "lawn-1",
            capacity = 40,
            available = 40,
            categoryKey = "standard",
            price = 25.0,
            currency = "EUR",
            tiers = emptyList(),
            displayLabel = "Lawn",
            displayType = "Standing",
        )
    }
}
