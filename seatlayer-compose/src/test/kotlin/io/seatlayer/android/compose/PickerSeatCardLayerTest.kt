package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerCartLanding
import io.seatlayer.android.SeatLayerPickerScreenPoint
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerSeatView
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** The seat card in the ready-made picker: where it stands, how it goes, and what waits for it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerSeatCardLayerTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val sent = mutableListOf<Pair<String, JsonElement?>>()
    private val told = mutableListOf<SeatLayerPickerSelectedSeat>()

    @Test
    public fun theCardStandsOnTheFootOfTheScreenOverTheCart() {
        open()

        val card = card()
        assertEquals(390f, card.width.value, ROUNDING)
        assertEquals(844f, card.bottom.value, ROUNDING)
        // The cart waits under it, and no reader finds it there.
        val checkout = composeRule.onNodeWithText(strings.holdAndCheckout, useUnmergedTree = true)
        assertTrue("$card covers the cart", checkout.getUnclippedBoundsInRoot().top >= card.top)
        assertTrue(
            composeRule.onAllNodesWithText(strings.addSeat).fetchSemanticsNodes().size == 1,
        )
    }

    @Test
    public fun theMapKeepsItsSizeUnderTheCard() {
        val scope = open(
            seat = null,
            builders = SeatLayerPickerBuilders(
                map = { _, _ -> Box(Modifier.fillMaxSize().testTag(MAP)) },
            ),
        )
        val before = composeRule.onNodeWithTag(MAP, useUnmergedTree = true).getUnclippedBoundsInRoot()

        scope.ask(evidenceRowSeat())

        composeRule.onNodeWithText(strings.addSeat).assertIsDisplayed()
        assertEquals(before, composeRule.onNodeWithTag(MAP, useUnmergedTree = true).getUnclippedBoundsInRoot())
    }

    @Test
    public fun theMapIsMovedUntilTheSeatStandsClearOfTheCard() {
        open()

        val framed = sent.first { it.first == "picker.frameSeat" }.second as JsonObject
        assertEquals(JsonPrimitive("d3"), framed["seatId"])
        val fraction = (framed["fraction"] as JsonPrimitive).double
        assertTrue("$fraction", fraction > 0 && fraction < SEATLAYER_SHEET_LIFT_FRACTION)
    }

    @Test
    public fun inTheSceneThePageHearsWhatTheCardCovers() {
        open(inScene = true)

        val framed = sent.filter { it.first == "picker.frameSeat" }.map { it.second as JsonObject }.distinct().single()
        assertEquals(setOf("seatId", "covered"), framed.keys)
        assertEquals(JsonPrimitive("d3"), framed["seatId"])
        val covered = (framed["covered"] as JsonPrimitive).double
        val card = card()
        assertTrue("$covered for $card", covered > 0 && covered >= (card.bottom - card.top).value / 2)
    }

    @Test
    public fun theViewFromASeatHearsWhatTheCardCovers() {
        open(inScene = true, lookingFrom = "d3")

        val framed = sent.last { it.first == "picker.frameSeat" }.second as JsonObject
        assertEquals(JsonPrimitive("d3"), framed["seatId"])
        assertTrue((framed["covered"] as JsonPrimitive).double > 0)
    }

    /** One press goes back to the venue, and the card stays with its seat. */
    @Test
    public fun theWayBackToTheVenueLeavesTheCardUp() {
        open(inScene = true, lookingFrom = "d3")

        // The one under the card is hidden from a screen reader, and out of reach.
        composeRule.onNode(
            hasContentDescription(strings.backToVenue) and
                SemanticsMatcher("can be reached") { !hiddenFromAccessibility(it) },
        ).performClick()
        composeRule.waitForIdle()

        val asked = sent.last { it.first == "picker.setBuyerView" }.second as JsonObject
        assertEquals(JsonPrimitive(true), asked["resetView"])
        assertTrue(sent.none { it.first == "picker.deselectObjects" })
        composeRule.onNodeWithText(strings.addSeat).assertIsDisplayed()
    }

    @Test
    public fun theCrossGivesTheSeatBack() {
        val scope = open()

        composeRule.onNodeWithContentDescription(strings.cancel).performClick()

        assertGivenBackOnce(scope)
    }

    @Test
    public fun aPressBesideTheCardGivesTheSeatBack() {
        val scope = open()

        composeRule.onRoot().performTouchInput { click(Offset(centerX, height * 0.4f)) }

        assertGivenBackOnce(scope)
    }

    @Test
    public fun backGivesTheSeatBack() {
        val scope = open()

        runBlocking { scope.controller.back() }

        assertGivenBackOnce(scope)
    }

    @Test
    public fun aPushDownGivesTheSeatBackOnce() {
        val scope = open()

        composeRule.onNodeWithText("Row D, seat 3").performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 160.dp.toPx())
        }

        assertGivenBackOnce(scope)
    }

    @Test
    public fun aPushTheCardSpringsBackFromKeepsTheSeat() {
        val scope = open()
        val before = card()

        composeRule.onNodeWithText("Row D, seat 3").performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 40.dp.toPx(), durationMillis = 1_000)
        }
        composeRule.settle()

        assertEquals(before, card())
        assertNotNull(scope.now.candidateSeat)
        assertTrue(givenBack().isEmpty())
    }

    @Test
    public fun aCardDoesNotFollowAFingerUp() {
        open()
        val before = card()

        composeRule.onNodeWithText("Row D, seat 3").performTouchInput {
            down(center)
            moveBy(Offset(0f, -120.dp.toPx()))
        }
        composeRule.waitForIdle()

        // It stands on the foot of the screen: there is nothing under it to show.
        assertEquals(before, card())
    }

    @Test
    public fun closingTheRemoveCardKeepsTheSeat() {
        val scope = open(intent = SeatLayerPickerCardIntent.Remove)

        composeRule.onNodeWithContentDescription(strings.cancel).performClick()
        composeRule.seatCardIsGone()

        assertTrue(givenBack().isEmpty())
        assertEquals(null, scope.now.seatAwaitingRemoval)
    }

    @Test
    public fun thePageHearsWhichSeatTheCardAsksAbout() {
        open()
        fun focused() = sent.filter { it.first == "picker.setSelectionFocus" }.map { it.second }
        assertEquals(
            listOf<JsonElement?>(JsonObject(mapOf("seatId" to JsonPrimitive("d3")))),
            focused(),
        )

        composeRule.onNodeWithText(strings.addSeat).performClick()
        composeRule.seatCardIsGone()

        assertEquals(JsonObject(mapOf("seatId" to JsonNull)), focused().last())
        assertEquals(2, focused().size)
    }

    @Test
    public fun whatIsSetOnTheCardIsKeptWhileTheBuyerLooksFromTheSeat() {
        val scope = open(seat = evidenceCardSeat())
        composeRule.onNodeWithText("Child", substring = true).performClick()

        scope.changeEvidence { it.copy(seatView = SEAT_VIEW) }
        composeRule.seatCardIsGone()
        scope.changeEvidence { it.copy(seatView = null) }
        composeRule.settle()

        composeRule.onNodeWithText("Child", substring = true)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        composeRule.onNodeWithText(strings.addSeat).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("child"), told.map { it.tierId })
    }

    @Test
    public fun thePickersMessageStandsOverTheCard() {
        val scope = open()
        composeRule.mainClock.autoAdvance = false

        runBlocking { scope.stateHolder.hearSelectionLimit(4) }
        composeRule.mainClock.advanceTimeBy(600)

        val said = composeRule
            .onNodeWithText(strings.maxTicketsForOrder(4), useUnmergedTree = true)
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        assertTrue("$said is over ${card()}", said.bottom <= card().top)
    }

    @Test
    public fun theButtonSaysSoBeforeTheTicketFliesToTheCart() {
        val scope = open(still = false)
        composeRule.mainClock.autoAdvance = false

        composeRule.onNodeWithText(strings.addSeat).performClick()
        composeRule.mainClock.advanceTimeBy(120)

        // The seat is in the cart on the press, and the host has heard of it.
        assertEquals(listOf("d3"), told.map { it.id })
        assertEquals(null, scope.now.candidateSeat)
        composeRule.onNodeWithText(strings.added, useUnmergedTree = true).assertIsDisplayed()
        // The count swells when the ticket lands, so it waits from the press on.
        assertEquals(SeatLayerPickerCartLanding.Flying, scope.now.cartLanding)

        composeRule.mainClock.advanceTimeBy(700)
        composeRule.onAllNodesWithText(strings.added, useUnmergedTree = true).assertCountEquals(0)
        composeRule.mainClock.advanceTimeBy(3_000)
        assertTrue(scope.now.cartLanding != SeatLayerPickerCartLanding.Flying)
    }

    @Test
    public fun nothingOnACardThatWaitsMoves() {
        open(still = false)
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(2_000)

        // An animation writes a state on each of its frames.
        var writes = 0
        val watch = Snapshot.registerGlobalWriteObserver { writes += 1 }
        composeRule.mainClock.advanceTimeBy(6_000)
        watch.dispose()

        assertEquals(0, writes)
    }

    @Test
    public fun theWideCardStandsBesideItsSeatAndTheMapStaysLive() {
        wide()
        val scope = open(seat = AT_THE_MIDDLE)

        val card = card()
        assertTrue("$card", card.width.value <= SeatLayerSizeTokens.CONFIRM_CARD_WIDE_MAX_WIDTH + ROUNDING)
        val point = requireNotNull(AT_THE_MIDDLE.screenPoint)
        assertEquals("centred on the seat", point.x.toFloat(), (card.left + card.right).value / 2, ROUNDING)

        // The buyer may move the map or press another seat: neither is an answer.
        composeRule.onRoot().performTouchInput { click(Offset(20.dp.toPx(), height * 0.8f)) }
        composeRule.waitForIdle()
        assertNotNull(scope.now.candidateSeat)

        composeRule.onNodeWithContentDescription(strings.cancel).performClick()
        assertGivenBackOnce(scope)
    }

    @Test
    public fun theWideCardWithoutAPlaceForItsSeatStandsInTheMiddle() {
        wide()
        open(
            builders = SeatLayerPickerBuilders(
                map = { _, _ -> Box(Modifier.fillMaxSize().testTag(MAP)) },
            ),
        )

        val map = composeRule.onNodeWithTag(MAP, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val card = card()
        assertEquals((map.left + map.right).value, (card.left + card.right).value, 2 * ROUNDING)
        assertEquals((map.top + map.bottom).value, (card.top + card.bottom).value, 2 * ROUNDING)
    }

    private fun open(
        seat: SeatLayerPickerSelectedSeat? = evidenceRowSeat(),
        intent: SeatLayerPickerCardIntent = SeatLayerPickerCardIntent.Add,
        still: Boolean = true,
        inScene: Boolean = false,
        lookingFrom: String? = null,
        builders: SeatLayerPickerBuilders = SeatLayerPickerBuilders(),
    ): SeatLayerPickerScope {
        val scope = evidenceCardScope(
            seat = seat ?: evidenceRowSeat(),
            intent = intent,
            capabilities = listOf("seat-over-card-3d-v1"),
            inScene = inScene,
            callbacks = SeatLayerPickerCallbacks(onSeatSelected = told::add),
            answer = { name, payload ->
                sent += name to payload
                null
            },
            snapshotEdit = {
                it.copy(
                    cartLines = listOf(evidenceTicketLine("F-1", "Stalls", "F", "1")),
                    map = it.map.copy(view3DTargetSeatId = lookingFrom),
                )
            },
        )
        if (seat == null) scope.ask(null)
        composeRule.showWholePicker(
            scope,
            evidenceCardScenario(inScene),
            live = true,
            still = still,
            builders = builders,
        )
        return scope
    }

    private fun SeatLayerPickerScope.ask(seat: SeatLayerPickerSelectedSeat?) {
        changeEvidence { it.copy(presentation = it.presentation.copy(candidateSeat = seat)) }
        if (seat != null) composeRule.settle()
    }

    private val SeatLayerPickerScope.now get() = stateHolder.state.value.presentation

    private fun wide() = RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")

    private fun card(): DpRect = composeRule.seatCard().getUnclippedBoundsInRoot()

    private fun assertGivenBackOnce(scope: SeatLayerPickerScope) {
        composeRule.seatCardIsGone()
        assertEquals(1, givenBack().size)
        assertTrue("D-3" in givenBack().single())
        assertEquals(null, scope.now.candidateSeat)
        assertTrue(told.isEmpty())
    }

    private fun givenBack(): List<String> = sent
        .filter { it.first == "picker.deselectObjects" || it.first == "picker.removeCartLine" }
        .map { it.second.toString() }

    private companion object {
        /** Bounds are whole pixels, which are not whole points. */
        const val ROUNDING = 1f
        const val MAP = "map"
        val AT_THE_MIDDLE = evidenceRowSeat().copy(
            screenPoint = SeatLayerPickerScreenPoint(320.0, 520.0),
        )
        val SEAT_VIEW = SeatLayerSeatView(
            seatId = "seat-a12",
            title = "Section 102 · Row A · Seat 12",
            caption = null,
            badge = null,
            real = true,
            generated = false,
            dragHint = null,
        )
    }
}
