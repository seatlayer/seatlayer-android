package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerSeatConfidence
import io.seatlayer.android.SeatLayerPickerSeatViewThumbnail
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerThemeMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode
import java.io.IOException

/** A seat's card opens with what that seat sees, over the 3D venue and over the map. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerConfirmCardViewTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val sent = mutableListOf<Pair<String, JsonElement?>>()
    private val errors = mutableListOf<SeatLayerException>()
    private val opened = mutableListOf<SeatLayerPickerSelectedSeat>()

    /** What the page answers when it is asked for a picture. */
    private var drawn: suspend () -> JsonElement? = { evidenceStill() }

    /** How long the page takes to give a seat back. */
    private var givenBack: suspend () -> Unit = {}

    @Test
    public fun theCardOpensWithTheViewThePageDraws() {
        composeRule.showSeatCard(scope())
        composeRule.waitForSeatPicture()

        assertEquals(
            listOf<JsonElement?>(JsonObject(mapOf("seatId" to JsonPrimitive(SEAT)))),
            sentAs(STILL),
        )
        // From edge to edge, over everything the card says.
        val view = frame()
        val card = composeRule.onNodeWithTag(SEAT_CARD_AREA).getUnclippedBoundsInRoot()
        assertEquals(card.top.value, view.top.value, 0.6f)
        assertEquals(card.left.value, view.left.value, 0.6f)
        assertEquals(card.width.value, view.width.value, 0.6f)
        assertEquals(168f, view.height.value, 0.6f)
        assertTrue(view.bottom <= composeRule.boundsOf(PLACE).top)
        // The way to look stands on it, and not a second time beside the answer.
        ways(1)
        assertTrue(composeRule.onNodeWithContentDescription(strings.lookAround).bounds() isIn view)
        assertTrue(composeRule.onNodeWithContentDescription(strings.cancel).bounds() isIn view)
    }

    @Test
    public fun aPressGoesToTheSeatAndThePictureLeavesUntilTheBuyerIsBack() {
        val scope = scope()
        composeRule.showSeatCard(scope)
        composeRule.waitForSeatPicture()

        composeRule.onNodeWithTag(PICTURE, useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertEquals(
            JsonObject(
                mapOf(
                    "view" to JsonPrimitive("venue3d"),
                    "flyToSeatId" to JsonPrimitive(SEAT),
                    "resetView" to JsonPrimitive(false),
                ),
            ),
            sentAs("picker.setBuyerView").single(),
        )

        // At the seat the buyer has the view itself.
        scope.lookFrom(SEAT)
        noFrame()
        ways(0)
        composeRule.onNodeWithContentDescription(strings.viewFromThisSeat).assertExists()
        composeRule.onNodeWithText(strings.addSeat).assertExists()

        // Back over the venue the picture is there again, and nobody draws it anew.
        scope.lookFrom(null)
        composeRule.onNodeWithTag(PICTURE, useUnmergedTree = true).assertExists()
        ways(1)
        assertEquals(1, sentAs(STILL).size)
    }

    @Test
    public fun aPressOnThePictureOfACardThatWasClosedOpensNoView(): Unit =
        nothingOpensOnceItIsClosed(scope()) {
            composeRule.waitForSeatPicture()
            composeRule.onNodeWithTag(PICTURE, useUnmergedTree = true)
        }

    @Test
    public fun aPressOnTheButtonBesideTheAnswerOpensNoneEither(): Unit =
        nothingOpensOnceItIsClosed(scope(capabilities = emptyList())) {
            composeRule.onNodeWithContentDescription(strings.lookAround)
        }

    /** The page takes its time to give the seat back, and [way] is pressed meanwhile. */
    private fun nothingOpensOnceItIsClosed(
        scope: SeatLayerPickerScope,
        way: () -> SemanticsNodeInteraction,
    ) {
        val answered = CompletableDeferred<Unit>()
        givenBack = { answered.await() }
        composeRule.showSeatCard(scope)
        val press = way()

        composeRule.onNodeWithContentDescription(strings.cancel).performClick()
        composeRule.waitForIdle()
        assertEquals(1, sentAs("picker.deselectObjects").size)
        press.performClick()
        // The page is asked for one thing after the other.
        answered.complete(Unit)
        composeRule.waitForIdle()

        assertEquals(emptyList<JsonElement?>(), sentAs("picker.setBuyerView"))
    }

    @Test
    public fun theFrameKeepsItsHeightWhileThePictureIsDrawn() {
        val ready = CompletableDeferred<Unit>()
        drawn = {
            ready.await()
            evidenceStill()
        }
        composeRule.showSeatCard(scope())
        waitForStills(1)

        val before = frame()
        val answer = composeRule.boundsOf(strings.addSeat)
        composeRule.onAllNodesWithTag(PICTURE, useUnmergedTree = true).assertCountEquals(0)
        ready.complete(Unit)
        composeRule.waitForSeatPicture()

        assertEquals(before, frame())
        assertEquals(answer, composeRule.boundsOf(strings.addSeat))
    }

    @Test
    public fun aViewThatCannotBeDrawnLeavesNoEmptyFrame() {
        drawn = { JsonObject(mapOf("image" to JsonNull)) }
        composeRule.showSeatCard(scope())

        waitForNoFrame()
        ways(1)
        assertEquals(1, sentAs(STILL).size)
    }

    @Test
    public fun aRefusalIsNoPictureAndNoError() {
        drawn = { throw SeatLayerException.Transport("The page is gone.") }
        val scope = scope()
        composeRule.showSeatCard(scope)

        waitForNoFrame()
        assertTrue(errors.isEmpty())
        assertEquals(null, scope.stateHolder.state.value.presentation.lastActionError)
    }

    @Test
    public fun aPageThatDrawsNoneIsAskedForNone() {
        composeRule.showSeatCard(scope(capabilities = emptyList()))

        noFrame()
        ways(1)
        assertTrue(sentAs(STILL).isEmpty())
    }

    @Test
    public fun aPickerWithoutSeatViewsShowsNone() {
        composeRule.showSeatCard(scope(options = SeatLayerPickerOptions(enableSeatView = false)))

        noFrame()
        assertTrue(sentAs(STILL).isEmpty())
    }

    @Test
    public fun anAppCanLeaveTheViewOut() {
        composeRule.showSeatCard(
            scope(
                options = SeatLayerPickerOptions(
                    seatCard = SeatLayerSeatCardOptions(showView = false),
                ),
            ),
        )

        noFrame()
        ways(1)
        assertTrue(sentAs(STILL).isEmpty())
    }

    @Test
    public fun onTheMapThePageDrawsItToo() {
        composeRule.showSeatCard(onTheMap(capabilities = listOf(STILL_CAPABILITY, MAP_CAPABILITY)))
        composeRule.waitForSeatPicture()

        assertEquals(1, sentAs(STILL).size)
        ways(1)
        composeRule.onNodeWithTag(PICTURE, useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertEquals(1, sentAs("picker.setBuyerView").size)
    }

    @Test
    public fun aPageThatDrawsItIn3DAloneIsNotAskedOnTheMap() {
        composeRule.showSeatCard(onTheMap(capabilities = listOf(STILL_CAPABILITY)))

        noFrame()
        ways(1)
        assertTrue(sentAs(STILL).isEmpty())
    }

    @Test
    public fun aMapThatDrawsNoneIsNotWaitedFor() {
        composeRule.showSeatCard(
            onTheMap(capabilities = listOf(STILL_CAPABILITY, MAP_CAPABILITY), offered = false),
        )

        noFrame()
        assertTrue(sentAs(STILL).isEmpty())
    }

    @Test
    public fun theVenuesOwnPhotographComesFirst() {
        composeRule.showSeatCard(
            scope(seat = PHOTOGRAPHED, capabilities = listOf(STILL_CAPABILITY, THUMBNAIL_CAPABILITY)),
        )
        composeRule.waitForSeatPicture()

        assertTrue(sentAs(STILL).isEmpty())
        composeRule.onNodeWithTag(PICTURE, useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertEquals(
            JsonObject(mapOf("seatId" to JsonPrimitive(SEAT))),
            sentAs("picker.openSeatView").single(),
        )
        assertEquals(listOf(SEAT), opened.map { it.id })
        assertTrue(sentAs("picker.setBuyerView").isEmpty())
        // The plate on it goes to the seat in 3D.
        composeRule.onNodeWithContentDescription(strings.lookAround).performClick()
        composeRule.waitForIdle()
        assertEquals(1, sentAs("picker.setBuyerView").size)
        assertEquals("the app hears of both", listOf(SEAT, SEAT), opened.map { it.id })
    }

    @Test
    public fun withoutItsPhotographTheDrawnViewTakesThePlace() {
        composeRule.showSeatCard(
            scope(seat = PHOTOGRAPHED, capabilities = listOf(STILL_CAPABILITY, THUMBNAIL_CAPABILITY)),
            photograph = { throw IOException("missing") },
        )
        composeRule.waitForSeatPicture()

        assertEquals(1, sentAs(STILL).size)
        composeRule.onNodeWithTag(PICTURE, useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertEquals(1, sentAs("picker.setBuyerView").size)
        assertTrue(sentAs("picker.openSeatView").isEmpty())
    }

    @Test
    public fun itGivesWayToTheWordsWhereTheCardIsShortOfRoom() {
        var room by mutableStateOf(600.dp)
        composeRule.showSeatCard(scope()) {
            Box(Modifier.heightIn(max = room)) { SeatLayerConfirmCard() }
        }
        composeRule.waitForSeatPicture()
        val words = composeRule.seatCard().getUnclippedBoundsInRoot().height - 168.dp
        fun give(view: Float) {
            room = words + view.dp
            composeRule.waitForIdle()
            assertTrue(composeRule.boundsOf(strings.addSeat).height > 0.dp)
            assertTrue(
                composeRule.boundsOf(strings.addSeat).bottom <=
                    composeRule.seatCard().getUnclippedBoundsInRoot().bottom,
            )
        }

        // Lower first, and then none at all: half a picture says nothing.
        give(140f)
        assertEquals(140f, frame().height.value, 1f)
        give(109f)
        assertEquals(109f, frame().height.value, 1f)
        give(100f)
        noFrame()
        ways(1)
        // In a greater height it is tried again, and nobody draws it anew.
        give(168f)
        assertEquals(168f, frame().height.value, 1f)
        composeRule.onNodeWithTag(PICTURE, useUnmergedTree = true).assertExists()
        assertEquals(1, sentAs(STILL).size)
    }

    @Test
    public fun aScreenReaderHearsOneButtonForIt() {
        composeRule.showSeatCard(scope())
        composeRule.waitForSeatPicture()

        composeRule.onNodeWithContentDescription(strings.viewFromThisSeat)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(!SemanticsMatcher.keyIsDefined(SemanticsProperties.Text))
            .assertHasClickAction()
            .assertIsEnabled()
    }

    @Test
    public fun aBusyPickerTakesNoPressOnIt() {
        composeRule.showSeatCard(scope(busy = true))

        composeRule.onNodeWithContentDescription(strings.viewFromThisSeat).assertIsNotEnabled()
        composeRule.onNodeWithContentDescription(strings.lookAround).assertIsNotEnabled()
    }

    @Test
    public fun thePassportStaysWhileThePictureIsAway() {
        val scope = scope(
            seat = SEEN.copy(seatViewConfidence = CONFIDENCE),
            capabilities = listOf(STILL_CAPABILITY, THUMBNAIL_CAPABILITY),
        )
        composeRule.showSeatCard(scope)
        composeRule.waitForSeatPicture()

        composeRule.onNodeWithText(CONFIDENCE.headline).assertExists()
        scope.lookFrom(SEAT)
        noFrame()
        composeRule.onNodeWithText(CONFIDENCE.headline).assertExists()
    }

    @Test
    public fun anotherSeatStartsAnew() {
        val scope = scope()
        composeRule.showSeatCard(scope)
        composeRule.waitForSeatPicture()

        scope.changeEvidence {
            it.copy(
                presentation = it.presentation.copy(candidateSeat = SEEN.copy(id = "seat-b1")),
            )
        }
        waitForStills(2)

        assertEquals(
            listOf(SEAT, "seat-b1").map { JsonObject(mapOf("seatId" to JsonPrimitive(it))) },
            sentAs(STILL),
        )
    }

    @Test
    public fun theRemoveQuestionInTheSceneHasIt() {
        whole(SeatLayerPickerCardIntent.Remove)

        composeRule.onNodeWithText(strings.removeSeat, useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag(PICTURE, useUnmergedTree = true).assertExists()
    }

    @Test
    public fun theCardInTheSceneOfTheWideLayoutHasIt() {
        RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")
        whole(SeatLayerPickerCardIntent.Add)

        // The scene does not say where a seat is drawn: the phone's card stands at its foot.
        assertEquals(168f, frame().height.value, 1f)
    }

    @Test
    public fun viewLight() {
        whole(SeatLayerPickerCardIntent.Add)
        composeRule.captureReference("seat-card-3d-view-light")
    }

    @Test
    public fun viewDark() {
        whole(SeatLayerPickerCardIntent.Add, mode = SeatLayerPickerThemeMode.Dark)
        composeRule.captureReference("seat-card-3d-view-dark")
    }

    private fun frame(): DpRect = composeRule.onNodeWithTag(VIEW).getUnclippedBoundsInRoot()

    private fun SemanticsNodeInteraction.bounds(): DpRect =
        getUnclippedBoundsInRoot()

    private infix fun DpRect.isIn(other: DpRect): Boolean =
        left >= other.left && top >= other.top && right <= other.right && bottom <= other.bottom

    private fun noFrame() {
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag(VIEW).assertCountEquals(0)
    }

    /** How many ways to the seat in 3D the card offers. */
    private fun ways(count: Int) {
        composeRule.onAllNodesWithContentDescription(strings.lookAround).assertCountEquals(count)
    }

    private fun waitForNoFrame() = composeRule.waitUntil(WAIT) {
        composeRule.onAllNodesWithTag(VIEW).fetchSemanticsNodes().isEmpty()
    }

    private fun waitForStills(count: Int) = composeRule.waitUntil(WAIT) {
        sentAs(STILL).size == count
    }

    private fun sentAs(name: String): List<JsonElement?> =
        sent.filter { it.first == name }.map { it.second }

    /** The buyer looks from the seat [id], or with null over the whole venue. */
    private fun SeatLayerPickerScope.lookFrom(id: String?) {
        changeEvidence { state ->
            val snapshot = requireNotNull(state.snapshot)
            state.copy(
                snapshot = snapshot.copy(map = snapshot.map.copy(view3DTargetSeatId = id)),
            )
        }
        composeRule.waitForIdle()
    }

    private fun scope(
        seat: SeatLayerPickerSelectedSeat = SEEN,
        capabilities: List<String> = listOf(STILL_CAPABILITY),
        options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
        mode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Light,
        intent: SeatLayerPickerCardIntent = SeatLayerPickerCardIntent.Add,
        inScene: Boolean = true,
        busy: Boolean = false,
        features: Set<String> = emptySet(),
    ): SeatLayerPickerScope = evidenceCardScope(
        seat = seat,
        intent = intent,
        options = options,
        callbacks = SeatLayerPickerCallbacks(
            onError = errors::add,
            onSeatViewOpened = opened::add,
        ),
        capabilities = capabilities,
        mode = mode,
        inScene = inScene,
        busy = busy,
        answer = { name, payload ->
            sent += name to payload
            if (name == "picker.deselectObjects") givenBack()
            if (name == STILL) drawn() else null
        },
        snapshotEdit = { it.copy(capabilities = it.capabilities + features) },
    )

    /** The same over the flat map, where the event says whether a picture is [offered]. */
    private fun onTheMap(capabilities: List<String>, offered: Boolean = true) = scope(
        capabilities = capabilities,
        inScene = false,
        features = if (offered) setOf("seatStillOnMap") else emptySet(),
    )

    /** The ready-made picker in the scene, with the card up and its picture on it. */
    private fun whole(
        intent: SeatLayerPickerCardIntent,
        mode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Light,
    ) {
        composeRule.showWholePicker(
            scope(mode = mode, intent = intent),
            PickerEvidenceScenario.Venue3D,
        )
        composeRule.waitForSeatPicture()
        composeRule.settle()
    }

    private companion object {
        const val STILL = "picker.seatStill"
        const val STILL_CAPABILITY = "seat-still-3d-v1"
        const val MAP_CAPABILITY = "seat-still-map-v1"
        const val THUMBNAIL_CAPABILITY = "seat-view-thumbnail-v1"
        const val VIEW = PICKER_SEAT_VIEW_TAG
        const val PICTURE = PICKER_SEAT_PICTURE_TAG
        const val SEAT = "seat-a12"
        const val PLACE = "Section 102 · Standard"
        const val WAIT = 5_000L

        /** A seat with one price. */
        val SEEN = evidenceCardSeat().copy(
            tiers = emptyList(),
            tierId = null,
            accessibility = emptyList(),
        )
        val PHOTOGRAPHED = SEEN.copy(
            seatViewThumbnail = SeatLayerPickerSeatViewThumbnail(
                reference = "/pub/events/ev_android_visual_fixture/assets/seat-a12.jpg",
            ),
        )
        val CONFIDENCE = SeatLayerPickerSeatConfidence(
            headline = "Modelled from the venue plan",
            model = "Photogrammetry",
            reality = "Rebuilt from surveyed rows",
            coverage = "Every tier",
            provenance = "Venue-supplied drawings",
            freshness = "Checked this season",
        )
    }
}
