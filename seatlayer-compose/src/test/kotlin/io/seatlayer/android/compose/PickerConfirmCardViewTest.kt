package io.seatlayer.android.compose

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.BuyerAccessToken
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerPresentationState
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
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Base64

/** Over the 3D venue a seat's card opens with what that seat sees. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerConfirmCardViewTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val sent = mutableListOf<Pair<String, JsonElement?>>()
    private val errors = mutableListOf<SeatLayerException>()
    private val opened = mutableListOf<String>()

    /** What the page answers when it is asked for a picture. */
    private var drawn: suspend () -> JsonElement? = { still(url()) }

    @Test
    public fun theCardOpensWithTheViewThePageDraws() {
        phone()
        card(scope())
        waitForPicture()

        assertEquals(
            listOf<JsonElement?>(JsonObject(mapOf("seatId" to JsonPrimitive(SEAT)))),
            sentAs(STILL),
        )
        val view = frame()
        val card = composeRule.onNodeWithTag(CARD).getUnclippedBoundsInRoot()
        assertEquals(card.top.value, view.top.value, 0.6f)
        assertEquals(card.width.value, view.width.value, 0.6f)
        assertEquals(844 * 0.22f, view.height.value, 1f)
        val name = composeRule.onNodeWithContentDescription(PLACE, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertTrue("$view is over $name", view.bottom <= name.top)
        // One way to look: the picture's.
        ways(1)
    }

    @Test
    public fun aPressGoesToTheSeatAndThePictureLeavesUntilTheBuyerIsBack() {
        val scope = scope()
        card(scope)
        waitForPicture()

        composeRule.onNodeWithTag(VIEW).performClick()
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

        scope.lookFrom(SEAT)
        noFrame()
        ways(1)
        composeRule.onNodeWithText(strings.addSeat).assertExists()

        // Back over the venue the picture is there again, and nobody draws it anew.
        scope.lookFrom(null)
        composeRule.onNodeWithTag(PICTURE, useUnmergedTree = true).assertExists()
        ways(1)
        assertEquals(1, sentAs(STILL).size)
    }

    @Test
    public fun theFrameKeepsItsHeightWhileThePictureIsDrawn() {
        val ready = CompletableDeferred<Unit>()
        drawn = {
            ready.await()
            still(url())
        }
        card(scope())
        waitForStills(1)

        val before = frame()
        composeRule.onAllNodesWithTag(PICTURE, useUnmergedTree = true).assertCountEquals(0)
        ready.complete(Unit)
        waitForPicture()

        assertEquals(before, frame())
    }

    @Test
    public fun aViewThatCannotBeDrawnLeavesNoEmptyFrame() {
        drawn = { JsonObject(mapOf("image" to JsonNull)) }
        card(scope())

        waitForNoFrame()
        ways(1)
        assertEquals(1, sentAs(STILL).size)
    }

    @Test
    public fun aRefusalIsNoPictureAndNoError() {
        drawn = { throw SeatLayerException.Transport("The page is gone.") }
        val scope = scope()
        card(scope)

        waitForNoFrame()
        assertTrue(errors.isEmpty())
        assertEquals(null, scope.stateHolder.state.value.presentation.lastActionError)
    }

    @Test
    public fun aPageThatDrawsNoneIsAskedForNone() {
        card(scope(capabilities = emptyList()))

        noFrame()
        ways(1)
        assertTrue(sentAs(STILL).isEmpty())
    }

    @Test
    public fun aPickerWithoutSeatViewsShowsNone() {
        card(scope(options = SeatLayerPickerOptions(enableSeatView = false)))

        noFrame()
        ways(0)
        assertTrue(sentAs(STILL).isEmpty())
    }

    @Test
    public fun theCardOnTheMapShowsNone() {
        card(scope(PickerEvidenceScenario.Confirmation), immersive = false)

        noFrame()
        assertTrue(sentAs(STILL).isEmpty())
    }

    @Test
    public fun theVenuesOwnPhotographComesFirst() {
        card(scope(capabilities = listOf(STILL_CAPABILITY, THUMBNAIL_CAPABILITY)), PHOTOGRAPHED)
        waitForPicture()

        assertTrue(sentAs(STILL).isEmpty())
        composeRule.onNodeWithTag(VIEW).performClick()
        composeRule.waitForIdle()
        assertEquals(
            JsonObject(mapOf("seatId" to JsonPrimitive(SEAT))),
            sentAs("picker.openSeatView").single(),
        )
        assertEquals(listOf(SEAT), opened)
        assertTrue(sentAs("picker.setBuyerView").isEmpty())
    }

    @Test
    public fun withoutItsPhotographTheDrawnViewTakesThePlace() {
        card(
            scope(capabilities = listOf(STILL_CAPABILITY, THUMBNAIL_CAPABILITY)),
            PHOTOGRAPHED,
            photograph = { throw IOException("missing") },
        )
        waitForPicture()

        assertEquals(1, sentAs(STILL).size)
        composeRule.onNodeWithTag(VIEW).performClick()
        composeRule.waitForIdle()
        assertEquals(1, sentAs("picker.setBuyerView").size)
    }

    @Test
    public fun itIsLowerBesideTicketTypes() {
        phone()
        card(scope(), evidenceCardSeat())

        assertEquals(84f, frame().height.value, 0.6f)
    }

    @Test
    public fun itIsLowerOnAShortMap() {
        phone()
        card(scope(), room = 240.dp)

        assertEquals(84f, frame().height.value, 0.6f)
        composeRule.onNodeWithText(strings.addSeat).assertExists()
    }

    @Test
    public fun theAnswersKeepTheirRoomWhereThereIsTooLittleForAView() {
        phone()
        card(scope(), room = 180.dp)

        noFrame()
        ways(1)
        val answer = composeRule.onNodeWithText(strings.addSeat).getUnclippedBoundsInRoot()
        assertTrue("$answer is whole", answer.height >= 44.dp)
    }

    @Test
    public fun aScreenReaderHearsOneButtonForIt() {
        card(scope())
        waitForPicture()

        composeRule.onNodeWithContentDescription(strings.viewFromThisSeat)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(!SemanticsMatcher.keyIsDefined(SemanticsProperties.Text))
            .assertHasClickAction()
            .assertIsEnabled()
    }

    @Test
    public fun aBusyPickerTakesNoPressOnIt() {
        card(scope(busy = true))

        composeRule.onNodeWithTag(VIEW).assertIsNotEnabled()
    }

    @Test
    public fun theWayBesideThePassportStepsBackToo() {
        val scope = scope(capabilities = listOf(STILL_CAPABILITY, THUMBNAIL_CAPABILITY))
        card(scope, SEEN.copy(seatViewConfidence = CONFIDENCE))
        waitForPicture()

        composeRule.onNodeWithContentDescription(strings.passport).assertExists()
        ways(1)
        scope.lookFrom(SEAT)
        noFrame()
        ways(1)
    }

    @Test
    public fun anotherSeatStartsAnew() {
        val scope = scope(presented = SEEN)
        show(scope) { SeatLayerConfirmCard() }
        waitForPicture()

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
    public fun theCardOfYourOwnLayoutHasItInPlaceOfItsStrip() {
        show(
            scope(
                capabilities = listOf(STILL_CAPABILITY, THUMBNAIL_CAPABILITY),
                presented = PHOTOGRAPHED,
            ),
        ) { SeatLayerConfirmCard() }
        waitForPicture()

        ways(1)
        composeRule.onAllNodesWithContentDescription(strings.viewFromHere).assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription(strings.seeItIn3D).assertCountEquals(0)
    }

    @Test
    public fun theRemoveQuestionInTheSceneHasIt() {
        whole(SeatLayerPickerCardIntent.Remove)

        composeRule.onNodeWithText(strings.removeSeat, useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag(PICTURE, useUnmergedTree = true).assertExists()
    }

    @Test
    public fun theCardInTheSceneOfTheWideLayoutHasIt() {
        RuntimeEnvironment.setQualifiers("+w1024dp-h768dp-land")
        whole(SeatLayerPickerCardIntent.Add)

        assertEquals(768 * 0.22f, frame().height.value, 1f)
    }

    @Test
    public fun viewLight() {
        phone()
        whole(SeatLayerPickerCardIntent.Add)
        composeRule.captureReference("seat-card-3d-view-light")
    }

    @Test
    public fun viewDark() {
        phone()
        whole(SeatLayerPickerCardIntent.Add, mode = SeatLayerPickerThemeMode.Dark)
        composeRule.captureReference("seat-card-3d-view-dark")
    }

    private fun phone() = RuntimeEnvironment.setQualifiers("+w390dp-h844dp")

    private fun frame(): DpRect = composeRule.onNodeWithTag(VIEW).getUnclippedBoundsInRoot()

    private fun noFrame() {
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag(VIEW).assertCountEquals(0)
    }

    /** How many ways to look from the seat the card offers. */
    private fun ways(count: Int) {
        composeRule.onAllNodesWithContentDescription(strings.viewFromThisSeat)
            .assertCountEquals(count)
    }

    // The bytes become a picture off the main thread, which no idle test waits for.
    private fun waitForPicture() = composeRule.waitUntil(WAIT) {
        composeRule.onAllNodesWithTag(PICTURE, useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty()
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
        scenario: PickerEvidenceScenario = PickerEvidenceScenario.Venue3D,
        capabilities: List<String> = listOf(STILL_CAPABILITY),
        options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
        mode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Light,
        presented: SeatLayerPickerSelectedSeat? = null,
        intent: SeatLayerPickerCardIntent = SeatLayerPickerCardIntent.Add,
        busy: Boolean = false,
    ): SeatLayerPickerScope = pickerEvidenceScope(
        scenario = scenario,
        themeMode = mode,
        options = options,
        callbacks = SeatLayerPickerCallbacks(
            onError = errors::add,
            onSeatViewOpened = opened::add,
            onSeatConfidence = { _ -> },
        ),
        extraCapabilities = capabilities,
        presentationOverride = SeatLayerPickerPresentationState(
            candidateSeat = presented,
            cardIntent = intent,
            actionInFlight = busy,
        ),
        extraCommands = listOf(STILL),
        answer = { name, payload ->
            sent += name to payload
            if (name == STILL) drawn() else null
        },
        snapshotEdit = { it.inTheScene(places = null) },
    )

    private fun card(
        scope: SeatLayerPickerScope,
        seat: SeatLayerPickerSelectedSeat = SEEN,
        immersive: Boolean = true,
        room: Dp = 700.dp,
        photograph: () -> ByteArray = ::picture,
    ) = show(scope, room, photograph) {
        SeatLayerConfirmCardBody(
            seat = seat,
            intent = SeatLayerPickerCardIntent.Add,
            answered = false,
            onAnswered = {},
            immersive = immersive,
        )
    }

    private fun show(
        scope: SeatLayerPickerScope,
        room: Dp = 700.dp,
        photograph: () -> ByteArray = ::picture,
        content: @Composable () -> Unit,
    ) {
        val assets = SeatLayerBuyerAssetLoader(
            eventKey = scope.stateHolder.configuration.event,
            token = BuyerAccessToken(token = "test-bearer"),
            fetch = { _, _ -> photograph() },
        )
        composeRule.setContent {
            SeatLayerPickerThemeProvider(
                mode = SeatLayerPickerThemeMode.Light,
                explicitTheme = scope.theme,
                branding = null,
            ) {
                CompositionLocalProvider(
                    LocalSeatLayerPickerScope provides scope.following(),
                    LocalSeatLayerBuyerAssets provides assets,
                ) {
                    Box(Modifier.width(342.dp).height(room)) {
                        Box(Modifier.testTag(CARD)) { content() }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    /** The ready-made picker in the scene, with the card up and its picture on it. */
    private fun whole(
        intent: SeatLayerPickerCardIntent,
        mode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Light,
    ) {
        composeRule.showWholePicker(
            scope(mode = mode, presented = SEEN, intent = intent),
            PickerEvidenceScenario.Venue3D,
        )
        waitForPicture()
        composeRule.settle()
    }

    /** A stage between two walls, large enough to tell its sides apart. */
    private fun picture(): ByteArray {
        val bitmap = Bitmap.createBitmap(PICTURE_WIDTH, PICTURE_HEIGHT, Bitmap.Config.ARGB_8888)
        for (x in 0 until PICTURE_WIDTH) {
            for (y in 0 until PICTURE_HEIGHT) {
                val stage = x in 8..23 && y in 5..11
                val color = when {
                    stage -> 0xFFE0A050
                    y > 11 -> 0xFF6E6257
                    x < 16 -> 0xFF26324A
                    else -> 0xFF4A2632
                }
                bitmap.setPixel(x, y, color.toInt())
            }
        }
        val sink = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, sink)
        return sink.toByteArray()
    }

    private fun url(): String =
        "data:image/png;base64," + Base64.getEncoder().encodeToString(picture())

    private fun still(image: String): JsonElement =
        JsonObject(mapOf("image" to JsonPrimitive(image)))

    private companion object {
        const val STILL = "picker.seatStill"
        const val STILL_CAPABILITY = "seat-still-3d-v1"
        const val THUMBNAIL_CAPABILITY = "seat-view-thumbnail-v1"
        const val VIEW = PICKER_SEAT_VIEW_TAG
        const val PICTURE = PICKER_SEAT_PICTURE_TAG
        const val CARD = "card"
        const val SEAT = "seat-a12"
        const val PLACE = "Section 102 · Row A · Seat 12"
        const val WAIT = 5_000L
        const val PICTURE_WIDTH = 32
        const val PICTURE_HEIGHT = 18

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
