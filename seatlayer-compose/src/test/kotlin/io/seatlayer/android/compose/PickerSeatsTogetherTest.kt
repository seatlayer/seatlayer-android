package io.seatlayer.android.compose

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerSeatsTogether
import kotlinx.coroutines.CompletableDeferred
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/**
 * "Seats together": the seat card asks about a seat and the free ones beside it, and one
 * answer is the answer for all of them.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerSeatsTogetherTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val sent = mutableListOf<Pair<String, JsonElement?>>()
    private val told = mutableListOf<SeatLayerPickerSelectedSeat>()
    private lateinit var scope: SeatLayerPickerScope

    /** Every seat of the row, the pressed one first and the others as the page seats them. */
    private var row = listOf(3, 4, 5, 2).map(::evidenceRowSeat)

    /** Held back until it is done, to see what the card shows meanwhile. */
    private var slow: CompletableDeferred<Unit>? = null

    @Test
    public fun theCardOffersTheSeatsBesideTheOneThatWasPressed() {
        open()

        assertEquals(listOf<Int?>(1), counts())
        composeRule.onNodeWithText(strings.seatsTogether).assertExists()
        composeRule.onNodeWithText("Row D, seat 3").assertExists()
        composeRule.onNodeWithText("1").assertExists()

        press(strings.moreSeats)
        press(strings.moreSeats)
        assertEquals(listOf<Int?>(1, 2, 3), counts())
        composeRule.onNodeWithText("3").assertExists()
        composeRule.onNodeWithText("Row D, seats 3 to 5").assertExists()
        composeRule.onNodeWithText("Add 3 seats").assertExists()
        // What they cost together, and what one of them does.
        composeRule.onNodeWithText("USD 180.00").assertExists()
        composeRule.onNodeWithText("USD 60.00 each").assertExists()

        press(strings.fewerSeats)
        composeRule.onNodeWithText("Row D, seats 3 and 4").assertExists()
        composeRule.onNodeWithText("Add 2 seats").assertExists()
    }

    @Test
    public fun noneOfThemIsInTheCartWhileTheCardAsks() {
        open()
        press(strings.moreSeats)

        assertEquals(3, scope.stateHolder.state.value.snapshot?.cartLines?.size)
        assertEquals(listOf("line-other"), cart())
        assertEquals("d3", scope.stateHolder.state.value.presentation.candidateSeat?.id)
        assertTrue(told.isEmpty())
    }

    @Test
    public fun oneAnswerPutsAllOfThemInTheCart() {
        open()
        press(strings.moreSeats)

        composeRule.onNodeWithText("Add 2 seats").performClick()
        composeRule.waitForIdle()

        composeRule.seatCardIsGone()
        assertEquals(listOf("d3", "d4"), told.map { it.id })
        assertEquals(listOf("line-other", "d3", "d4"), cart())
        // Neither is asked about again, and none is given back.
        assertNull(scope.stateHolder.state.value.presentation.candidateSeat)
        assertTrue(sent.none { it.first in GIVING_BACK })
        // The page hears that the question is over.
        assertEquals(JsonObject(mapOf("seatId" to JsonNull)), focused().last())
    }

    @Test
    public fun theirOneTicketTypeIsForAllOfThem() {
        val types = evidenceCardSeat().tiers
        row = row.map { it.copy(tiers = types, tierId = "adult", price = 78.0) }
        open()
        press(strings.moreSeats)
        composeRule.onNodeWithText("Child", useUnmergedTree = true).performClick()
        composeRule.onNodeWithText("USD 92.00").assertExists()
        composeRule.onNodeWithText("USD 46.00 each").assertExists()

        composeRule.onNodeWithText("Add 2 seats").performClick()
        composeRule.waitForIdle()

        // The page sets it for the seats chosen with the one that is named.
        val set = sent.single { it.first == "picker.setSeatTier" }.second as JsonObject
        assertEquals(JsonPrimitive("d3"), set["seatId"])
        assertEquals(JsonPrimitive("child"), set["tierId"])
        assertEquals(listOf("child", "child"), told.map { it.tierId })
        assertEquals(listOf(46.0, 46.0), told.map { it.price })
    }

    @Test
    public fun closingGivesThePressedSeatBackAndThePageTheOthers() {
        open()
        press(strings.moreSeats)

        press(strings.cancel)

        val given = sent.single { it.first in GIVING_BACK }.second.toString()
        assertTrue(given, "D-3" in given && "D-4" !in given)
        assertTrue(told.isEmpty())
        composeRule.seatCardIsGone()
        assertEquals(JsonObject(mapOf("seatId" to JsonNull)), focused().last())
    }

    @Test
    public fun theNumberIsWhatTheBuyerPressedWhileThePageAnswers() {
        open()
        val ready = CompletableDeferred<Unit>()
        slow = ready

        press(strings.moreSeats)
        press(strings.moreSeats)
        composeRule.onNodeWithText("3").assertExists()
        composeRule.onNodeWithText("Row D, seat 3").assertExists()

        // An answer pressed now is for the seats that were asked for.
        composeRule.onNodeWithText(strings.addSeat).performClick()
        composeRule.waitForIdle()
        assertTrue(told.isEmpty())
        ready.complete(Unit)
        composeRule.waitForIdle()

        composeRule.seatCardIsGone()
        assertEquals(listOf<Int?>(1, 2, 3, null), counts())
        assertEquals(listOf("d3", "d4", "d5"), told.map { it.id })
    }

    @Test
    public fun theNumberStopsAtWhatTheRowHasAndAtOne() {
        open(most = 2)

        composeRule.onNodeWithContentDescription(strings.fewerSeats).assertIsNotEnabled()
        press(strings.moreSeats)
        composeRule.onNodeWithContentDescription(strings.moreSeats).assertIsNotEnabled()
        composeRule.onNodeWithContentDescription(strings.fewerSeats).assertIsEnabled()
        press(strings.moreSeats)

        assertEquals(listOf<Int?>(1, 2), counts())
        composeRule.onNodeWithText("2").assertExists()
    }

    @Test
    public fun pressesThatComeBeforeTheCardIsDrawnAgainAllCount() {
        open()
        val ready = CompletableDeferred<Unit>()
        slow = ready

        // The page has yet to answer the first of them.
        pressAtOnce(strings.moreSeats, times = 3)
        composeRule.onNodeWithText("4").assertExists()
        ready.complete(Unit)
        composeRule.waitForIdle()
        assertEquals(listOf<Int?>(1, 2, 3, 4), counts())
        composeRule.onNodeWithText("Add 4 seats").assertExists()

        // It has answered each, and the card has yet to show it.
        slow = null
        pressAtOnce(strings.fewerSeats, times = 2)
        assertEquals(listOf<Int?>(1, 2, 3, 4, 3, 2), counts())
        composeRule.onNodeWithText("Add 2 seats").assertExists()
    }

    @Test
    public fun suchAPressPastTheMostOrTheFirstAsksForNothing() {
        open(most = 2)

        pressAtOnce(strings.moreSeats, times = 3)
        assertEquals(listOf<Int?>(1, 2), counts())

        pressAtOnce(strings.fewerSeats, times = 3)
        assertEquals(listOf<Int?>(1, 2, 1), counts())
        composeRule.onNodeWithText(strings.addSeat).assertExists()
    }

    @Test
    public fun aRefusedNumberGoesBackToTheSeatsThereAre() {
        open()
        slow = CompletableDeferred<Unit>().apply {
            completeExceptionally(SeatLayerException.Transport("offline"))
        }

        press(strings.moreSeats)

        composeRule.onNodeWithText("1").assertExists()
        composeRule.onNodeWithText("Row D, seat 3").assertExists()
        composeRule.onNodeWithText(strings.addSeat).assertExists()
    }

    @Test
    public fun seatsThatCostDifferentAmountsHaveNoPriceForOne() {
        row = listOf(evidenceRowSeat(3), evidenceRowSeat(4, price = 45.0))
        open(most = 2)
        press(strings.moreSeats)

        composeRule.onNodeWithText("USD 105.00").assertExists()
        composeRule.onAllNodesWithText("each", substring = true).assertCountEquals(0)
    }

    @Test
    public fun aSeatAloneInItsRowHasNoSuchLine() {
        open(most = 1)

        composeRule.onAllNodesWithText(strings.seatsTogether).assertCountEquals(0)
        composeRule.onNodeWithText(strings.addSeat).assertExists()
    }

    @Test
    public fun aPageThatCannotSeatThemTogetherIsNotAskedTo() {
        open(capable = false)

        assertEquals(listOf<Int?>(null), counts())
        composeRule.onAllNodesWithText(strings.seatsTogether).assertCountEquals(0)
    }

    @Test
    public fun anAppCanLeaveTheLineOut() {
        open(card = SeatLayerSeatCardOptions(showSeatsTogether = false))

        assertEquals(listOf<Int?>(null), counts())
        composeRule.onAllNodesWithText(strings.seatsTogether).assertCountEquals(0)
    }

    @Test
    public fun theWideCardHasTheLineToo() {
        RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")
        open()
        press(strings.moreSeats)

        composeRule.onNodeWithText("Row D, seats 3 and 4").assertExists()
        composeRule.onNodeWithText("Add 2 seats").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("d3", "d4"), told.map { it.id })
    }

    private fun open(
        most: Int = 4,
        capable: Boolean = true,
        card: SeatLayerSeatCardOptions = SeatLayerSeatCardOptions(),
    ) {
        scope = evidenceCardScope(
            seat = row.first(),
            options = SeatLayerPickerOptions(seatCard = card),
            callbacks = SeatLayerPickerCallbacks(onSeatSelected = told::add),
            capabilities = if (capable) listOf("seats-together-v1") else emptyList(),
            answer = { name, payload ->
                sent += name to payload
                val count = ((payload as? JsonObject)?.get("count") as? JsonPrimitive)?.int
                if (name == FOCUS && count != null) {
                    slow?.await()
                    choose(row.take(count.coerceIn(1, most)), most)
                }
                null
            },
        )
        composeRule.showWholePicker(scope, evidenceCardScenario(inScene = false), live = true)
    }

    /** The page has chosen [seats], and says how many there can be. */
    private fun choose(seats: List<SeatLayerPickerSelectedSeat>, most: Int) = scope.changeEvidence {
        val lines = listOf(evidenceTicketLine("other", "Stalls", "F", "1").copy(lineKey = "line-other")) +
            seats.map { seat ->
                evidenceTicketLine(seat.label, "Stalls", "D", seat.seatNumber.orEmpty())
                    .copy(lineKey = seat.id, seatId = seat.id)
            }
        it.copy(
            snapshot = it.snapshot?.copy(
                selection = seats,
                cartLines = lines,
                together = SeatLayerSeatsTogether(
                    seatId = seats.first().id,
                    seatIds = seats.map { seat -> seat.id }.sorted(),
                    most = most,
                ),
            ),
        )
    }

    private fun cart(): List<String> = scope.stateHolder.state.value.let { state ->
        state.presentation.confirmedCart(state.snapshot).items.map { it.lineKey }
    }

    private fun focused(): List<JsonElement?> = sent.filter { it.first == FOCUS }.map { it.second }

    /** The numbers the page was asked for, in order; null where it was told of none. */
    private fun counts(): List<Int?> = focused().map {
        ((it as JsonObject)["count"] as? JsonPrimitive)?.int
    }

    private fun press(name: String) {
        composeRule.onNodeWithContentDescription(name).performClick()
        composeRule.waitForIdle()
    }

    /** Presses [name] as drawn now, with nothing drawn between one press and the next. */
    private fun pressAtOnce(name: String, times: Int) {
        val drawn = composeRule.onNodeWithContentDescription(name).fetchSemanticsNode()
        val press = requireNotNull(drawn.config[SemanticsActions.OnClick].action)
        composeRule.runOnUiThread { repeat(times) { press() } }
        composeRule.waitForIdle()
    }

    private companion object {
        const val FOCUS = "picker.setSelectionFocus"
        val GIVING_BACK = setOf("picker.deselectObjects", "picker.removeCartLine")
    }
}
