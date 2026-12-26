package io.seatlayer.android.compose

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerMapCorner
import io.seatlayer.android.SeatLayerPickerMapTheme
import io.seatlayer.android.SeatLayerPickerPhase
import io.seatlayer.android.SeatLayerPickerThemeMode
import io.seatlayer.android.SeatLayerPickerViewportInsets
import io.seatlayer.android.SeatLayerVenueSketch
import kotlinx.coroutines.CompletableDeferred
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/**
 * The venue's own blocks stand on the page while it builds the map. The page
 * draws them and says so; asked here is what the picker wants of it, and that
 * its own loading picture gives way to them and to nothing else.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerVenueSketchTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")

    /** What the page was told that the bars cover. */
    private val told = mutableListOf<JsonObject?>()

    /** Holds the page's answer to that back. */
    private var framed: CompletableDeferred<Unit>? = null
    private var pressed = 0

    // What the page is asked for.

    @Test
    public fun aPhoneAsksInItsColoursAndNamesThePlacesOfItsControls() {
        val corner = SeatLayerPickerMapCorner(width = 60.0, height = 152.0)
        assertEquals(
            SeatLayerVenueSketch(
                ground = "#e9edf4",
                ink = "#172033",
                insets3D = SeatLayerPickerViewportInsets(top = 52.0, corner = corner),
                insets = SeatLayerPickerViewportInsets(corner = corner),
            ),
            asked(),
        )
    }

    @Test
    public fun theBandIsTheOneThePageHearsOfWhenItsMapIsThere() {
        val scope = loading()

        scope.isReady()

        assertEquals(1, told.size)
        val corner = compactMapCorner(scope.options.chrome, LayoutDirection.Ltr)
        val asked = requireNotNull(pickerVenueInsets(scope.options, corner).with3D)
        // Measured on the screen, so rounded to its pixels.
        assertEquals(asked.top, requireNotNull(told.single().number("top")), 1.0)
        val said = told.single()?.get("corner") as? JsonObject
        assertEquals(asked.corner?.width, said.number("width"))
        assertEquals(asked.corner?.height, said.number("height"))
    }

    @Test
    public fun aPhoneHeldSidewaysKeepsNoBandForItsCorners() {
        val asked = requireNotNull(pickerVenueInsets(SeatLayerPickerOptions(), null, low = true).with3D)

        assertEquals(0.0, asked.top, 0.0)
    }

    @Test
    public fun aPhoneWithoutThatControlKeepsNoBand() {
        val chrome = SeatLayerPickerChromeOptions(showViewModeControl = false)

        assertNull(asked(SeatLayerPickerOptions(chrome = chrome))?.insets3D)
        assertNull(pickerVenueInsets(SeatLayerPickerOptions(enable3D = false), null).with3D)
    }

    @Test
    public fun controlsOfTheHostsOwnNameNoCorner() {
        assertEquals(
            SeatLayerVenueSketch(
                ground = "#e9edf4",
                ink = "#172033",
                insets3D = SeatLayerPickerViewportInsets(top = 52.0),
            ),
            asked(builders = SeatLayerPickerBuilders(mapControls = { _, _ -> })),
        )
    }

    @Test
    public fun aTabletHasThatControlBesideItsWideMap() {
        tablet()

        assertEquals(SeatLayerVenueSketch(ground = "#e9edf4", ink = "#172033"), asked())
    }

    @Test
    public fun theDarkSideAsksInItsOwnColours() {
        val dark = requireNotNull(asked(themeMode = SeatLayerPickerThemeMode.Dark))

        assertEquals(pickerVenueSketch(SeatLayerPickerTheme.dark())?.ground, dark.ground)
        assertNotEquals("#e9edf4", dark.ground)
        assertNotEquals("#172033", dark.ink)
    }

    @Test
    public fun nothingIsAskedUnderALoadingPictureOfTheHostsOwn() {
        assertNull(asked(builders = SeatLayerPickerBuilders(loading = { _, _ -> })))
    }

    @Test
    public fun aLayoutOfTheHostsOwnAsksOnlyWhereItSaysSo() {
        assertNull(askedByMap { SeatLayerPickerMap(NOWHERE) })
    }

    @Test
    public fun aLayoutOfTheHostsOwnThatSaysSoHasNoBand() {
        assertEquals(
            SeatLayerVenueSketch(ground = "#e9edf4", ink = "#172033"),
            askedByMap { SeatLayerPickerMap(showVenueWhileLoading = true, NOWHERE) },
        )
    }

    @Test
    public fun theBlocksNeedAGroundToStandOn() {
        val light = SeatLayerPickerTheme.light()
        fun ground(colour: String) =
            pickerVenueSketch(light.copy(mapTheme = light.mapTheme.on(colour)))?.ground

        assertEquals("#0d0e12", ground("#0D0E12"))
        assertEquals("#0d0e12", ground("#0D0E12FF"))
        assertEquals("#112233", ground("#123"))
        for (seeThrough in listOf("#0D0E1200", "#FF0D0E12", "#1234", "transparent", "")) {
            assertNull(seeThrough, ground(seeThrough))
        }
    }

    // What the buyer sees.

    @Test
    public fun theLoadingPictureGivesWayToTheVenueAndTheWordsAreStillSaid() {
        framed = CompletableDeferred()
        val scope = loading()
        pictures().assertCountEquals(1)
        composeRule.mainClock.autoAdvance = false

        scope.stateHolder.showVenue()
        composeRule.mainClock.advanceTimeBy(SeatLayerMotionTokens.EXIT / 2L)
        pictures().assertCountEquals(1)
        composeRule.mainClock.advanceTimeBy(SeatLayerMotionTokens.EXIT.toLong())
        pictures().assertCountEquals(0)
        composeRule.onNodeWithContentDescription(strings.loading).assertIsDisplayed()

        // The map is there, and the page has not yet said that it stands in its place.
        scope.isReady(settled = false)
        pictures().assertCountEquals(0)
        loadingWords().assertCountEquals(1)

        framed?.complete(Unit)
        composeRule.mainClock.advanceTimeBy(100)
        loadingWords().assertCountEquals(0)
    }

    @Test
    public fun withoutTheVenueNothingChanges() {
        loading()

        pictures().assertCountEquals(1)
        composeRule.mainClock.advanceTimeBy(9_000)

        pictures().assertCountEquals(1)
        slowWords().assertCountEquals(1)
    }

    @Test
    public fun thereIsNoMapToPressUntilItIsThere() {
        val scope = loading()

        press()
        scope.stateHolder.showVenue()
        composeRule.settle()
        press()
        assertEquals(0, pressed)

        scope.isReady()
        press()
        assertEquals(1, pressed)
    }

    @Test
    public fun aLongLoadSaysSoOverTheFootOfTheVenue() {
        val scope = loading()
        scope.stateHolder.showVenue()
        composeRule.settle()
        slowWords().assertCountEquals(0)

        composeRule.mainClock.advanceTimeBy(8_000)
        composeRule.waitForIdle()

        pictures().assertCountEquals(0)
        val words = composeRule.onNodeWithText(strings.loadingTakingLonger, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val view = composeRule.onNodeWithContentDescription(strings.loadingTakingLonger)
            .getUnclippedBoundsInRoot()
        val foot = view.bottom - words.bottom
        assertTrue("$foot", foot in 31.dp..33.dp)
    }

    @Test
    public fun aBuyerWhoAskedForNoMotionSeesNone() {
        val scope = loading(still = true)
        composeRule.mainClock.autoAdvance = false

        scope.stateHolder.showVenue()
        repeat(FRAMES) { composeRule.mainClock.advanceTimeByFrame() }

        pictures().assertCountEquals(0)
    }

    // One page after another.

    @Test
    public fun aNewPageStartsWithThePictureAndHearsOfTheBarsAgain() {
        val scope = loading()
        scope.stateHolder.showVenue()
        scope.isReady()
        assertEquals(1, told.size)

        scope.stateHolder.showVenue(shown = false)
        scope.changeEvidence { it.copy(phase = SeatLayerPickerPhase.Loading, snapshot = null) }
        composeRule.settle()
        pictures().assertCountEquals(1)
        framed = CompletableDeferred()
        scope.isReady()

        // Its map stays under the loading view until it has answered.
        loadingWords().assertCountEquals(1)
        framed?.complete(Unit)
        composeRule.settle()
        loadingWords().assertCountEquals(0)
        assertEquals(setOf(told.first()), told.toSet())
        assertTrue("$told", told.size > 1)
    }

    @Test
    public fun aTabletSaysThatNothingCoversTheMapOnEveryPage() {
        tablet()
        val scope = loading()

        scope.isReady()
        scope.changeEvidence { it.copy(phase = SeatLayerPickerPhase.Loading, snapshot = null) }
        composeRule.settle()
        scope.isReady()

        assertEquals(2, told.size)
        for (side in listOf("top", "right", "bottom", "left")) {
            assertEquals(side, listOf(0.0, 0.0), told.map { it.number(side) })
        }
    }

    private fun scope(
        options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
        themeMode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Light,
    ) = pickerEvidenceScope(
        scenario = PickerEvidenceScenario.Loading,
        themeMode = themeMode,
        options = options,
        answer = { command, payload ->
            if (command == "picker.setViewportInsets") {
                told += payload as? JsonObject
                framed?.await()
            }
            null
        },
    )

    /** What the ready-made picker asks its page for. Its map has no size, so no page opens. */
    private fun asked(
        options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
        themeMode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Light,
        builders: SeatLayerPickerBuilders = SeatLayerPickerBuilders(),
    ): SeatLayerVenueSketch? {
        val scope = scope(options, themeMode)
        composeRule.showWholePicker(
            scope,
            PickerEvidenceScenario.Loading,
            builders = builders.copy(map = { _, content -> Box(NOWHERE) { content() } }),
        )
        return scope.stateHolder.venueSketch
    }

    private fun askedByMap(content: @Composable () -> Unit): SeatLayerVenueSketch? {
        val scope = scope()
        composeRule.setContent {
            CompositionLocalProvider(LocalSeatLayerPickerScope provides scope, content = content)
        }
        composeRule.settle()
        return scope.stateHolder.venueSketch
    }

    /** The ready-made picker over a map that counts the presses it gets, while it loads. */
    private fun loading(still: Boolean = false): SeatLayerPickerScope {
        val scope = scope()
        composeRule.showWholePicker(
            scope,
            PickerEvidenceScenario.Loading,
            live = true,
            still = still,
            builders = SeatLayerPickerBuilders(
                map = { _, _ ->
                    Box(
                        Modifier.fillMaxSize().pointerInput(Unit) {
                            detectTapGestures { pressed += 1 }
                        },
                    )
                },
            ),
        )
        return scope
    }

    private fun SeatLayerPickerScope.isReady(settled: Boolean = true) {
        val ready = pickerEvidenceScope(
            PickerEvidenceScenario.SectionFocus,
            SeatLayerPickerThemeMode.Light,
        ).state
        changeEvidence { it.copy(phase = ready.phase, snapshot = ready.snapshot) }
        if (settled) composeRule.settle() else composeRule.mainClock.advanceTimeBy(100)
    }

    private fun press() {
        composeRule.onRoot().performTouchInput { click(Offset(width * 0.3f, height * 0.4f)) }
        composeRule.settle()
    }

    private fun tablet() = RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")

    private fun pictures() =
        composeRule.onAllNodesWithTag(PICKER_LOADING_PICTURE_TAG, useUnmergedTree = true)

    private fun loadingWords() = composeRule.onAllNodesWithContentDescription(strings.loading)

    private fun slowWords() =
        composeRule.onAllNodesWithText(strings.loadingTakingLonger, useUnmergedTree = true)

    private fun JsonObject?.number(key: String): Double? = this?.words(key)?.toDouble()

    private fun SeatLayerPickerMapTheme.on(background: String) = copy(background = background)

    private companion object {
        val NOWHERE: Modifier = Modifier.size(0.dp)

        /** One to hear of the venue, one to draw it, one to spare. */
        const val FRAMES = 3
    }
}
