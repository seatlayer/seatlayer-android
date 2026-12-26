package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerRemovalPhase
import io.seatlayer.android.SeatLayerPickerRemovalUndo
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/**
 * A ticket that leaves the cart leaves its place behind for a moment, and the
 * place closes: the cards under it move up instead of jumping.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerCartPlacesTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val commands = mutableListOf<String>()

    /** The tickets of the cart, each a row and a number: "A 1". */
    private var seats by mutableStateOf(emptyList<String>())

    /** The ticket the page has been asked to remove, until it has answered. */
    private var leaving by mutableStateOf<String?>(null)

    @Test
    public fun thePlaceOfACardClosesAndTheOnesUnderItMoveUp() {
        show("A 1", "B 1", "C 1")
        val before = height()
        val card = height("C 1") - height("B 1")

        val film = film { seats = listOf("A 1", "C 1") }

        assertSmooth(before, film)
        assertEquals(before - card, film.last(), ROUNDING)
    }

    @Test
    public fun theFirstCardTakesTheGapUnderItAlong() {
        show("A 1", "B 1")
        val before = height()
        val top = height("A 1")

        val film = film { seats = listOf("B 1") }

        assertSmooth(before, film)
        assertEquals(top, height("B 1"), ROUNDING)
    }

    @Test
    public fun aSeatOfARowLeavesItsPlaceAndTheNextOnesCloseUp() {
        show("A 1", "A 2", "A 3")
        val high = height()
        val second = seat("2").left.value
        val third = seat("3").left.value

        val film = film({ seat("3").left.value }) { seats = listOf("A 1", "A 3") }

        assertSmooth(third, film)
        assertEquals(second, film.last(), ROUNDING)
        assertEquals(high, height(), ROUNDING)
        text("2").assertCountEquals(0)
    }

    @Test
    public fun theHeadingOfARowCountsWithoutTheSeatAtOnce() {
        show("A 1", "A 2", "A 3")

        change { seats = listOf("A 1", "A 3") }

        composeRule.onAllNodesWithContentDescription(strings.seatsFree(2), substring = true)
            .assertCountEquals(1)
        text("2").assertCountEquals(1)
    }

    @Test
    public fun aRowOfTwoGetsSmallerWhenOneSeatIsLeft() {
        show("A 1", "A 2", "B 1")
        val before = height()

        val film = film { seats = listOf("A 1", "B 1") }

        assertSmooth(before, film)
        text("Stalls\u00a0· Row\u00a0A\u00a0· Seat\u00a01").assertCountEquals(1)
    }

    @Test
    public fun aPlaceThatIsClosingIsNothingToPressOrToRead() {
        show("A 1", "B 1")
        val closing = one("A 1").getUnclippedBoundsInRoot()

        change { seats = listOf("B 1") }

        composeRule.onAllNodesWithText(words("A 1")).assertCountEquals(0)
        composeRule.onAllNodesWithText(words("B 1")).assertCountEquals(1)
        composeRule.onNodeWithTag(LIST).performTouchInput {
            down(Offset(width / 2f, closing.top.toPx() + 4))
            up()
        }
        settle()
        assertEquals(emptyList<String>(), commands)
    }

    @Test
    public fun aTicketThatIsBackBeforeItsPlaceHasClosedOpensIt() {
        show("A 1", "B 1")
        val before = height()

        change { seats = listOf("B 1") }
        composeRule.mainClock.advanceTimeBy(100)
        assertTrue(height() < before)
        change { seats = listOf("A 1", "B 1") }
        settle()

        assertEquals(before, height(), 0f)
        text(words("A 1")).assertCountEquals(1)
    }

    @Test
    public fun theLastTicketLeavesWithTheList() {
        show("A 1")

        change { seats = emptyList() }

        assertEquals(0f, height(), 0f)
    }

    @Test
    public fun aCardStaysUnderTheFingerThatMovesIt() {
        show("A 1", "B 1")
        val home = one("A 1").getUnclippedBoundsInRoot()
        val list = composeRule.onNodeWithTag(LIST)
        val steps = mutableListOf<Float>()

        list.performTouchInput { down(Offset(width / 2f, home.top.toPx())) }
        repeat(STEPS) {
            list.performTouchInput { moveBy(Offset(-STEP.toPx(), 0f)) }
            composeRule.mainClock.advanceTimeByFrame()
            steps += one("A 1").getUnclippedBoundsInRoot().left.value
        }

        // The first ones only tell that this is a swipe.
        val ways = steps.zipWithNext { one, next -> one - next }.drop(2)
        ways.forEach { way -> assertEquals("$ways", STEP.value, way, ROUNDING) }
    }

    @Test
    public fun aCardSwipedAwayStaysOutUntilItsTicketHasGone() {
        show("A 1", "B 1")
        val before = height()
        val home = one("A 1").getUnclippedBoundsInRoot().left

        swipe("A 1") { swipeLeft(startX = right, endX = left) }
        settle()

        // Asked for with the release, and nothing has closed yet.
        assertEquals(listOf("picker.removeCartLine"), commands)
        assertTrue(one("A 1").getUnclippedBoundsInRoot().left < home - 200.dp)
        assertEquals(before, height(), 0f)

        change { seats = listOf("B 1") }
        settle()
        assertTrue(height() < before)
        text(words("A 1")).assertCountEquals(0)
    }

    @Test
    public fun aCardSwipedAwayComesBackWhenItsTicketStays() {
        show("A 1", "B 1")
        val home = one("A 1").getUnclippedBoundsInRoot()

        swipe("A 1") { swipeLeft(startX = right, endX = left) }
        settle()
        change { leaving = null }
        settle()

        assertEquals(home, one("A 1").getUnclippedBoundsInRoot())
        // And it can be taken out again.
        swipe("A 1") { swipeLeft(startX = right, endX = left) }
        settle()
        assertEquals(2, commands.size)
    }

    @Test
    public fun theSwipeGoesTheOtherWayWhereOneReadsFromTheRight() {
        show("A 1", "B 1", direction = LayoutDirection.Rtl)
        val home = one("A 1").getUnclippedBoundsInRoot()

        swipe("A 1") { swipeLeft(startX = right, endX = left) }
        settle()
        assertEquals(emptyList<String>(), commands)
        assertEquals(home, one("A 1").getUnclippedBoundsInRoot())

        swipe("A 1") { swipeRight(startX = left, endX = right) }
        settle()
        assertEquals(listOf("picker.removeCartLine"), commands)
        assertTrue(one("A 1").getUnclippedBoundsInRoot().left > home.left + 200.dp)
    }

    @Test
    public fun newTicketsLandOneAfterTheOther() {
        show("A 1")
        val stands = width("A 1")

        change { seats = listOf("A 1", "B 1", "C 1") }

        assertEquals(stands, width("A 1"), 0f)
        assertTrue(width("B 1") < stands)
        fun look() = listOf("A 1", "B 1", "C 1").joinToString { "${width(it)}" } +
            " @" + composeRule.mainClock.currentTime
        val said = mutableListOf(look())
        repeat(6) {
            composeRule.mainClock.advanceTimeByFrame()
            said += "f " + look()
            composeRule.waitForIdle()
            said += "i " + look()
            composeRule.runOnIdle { Snapshot.sendApplyNotifications() }
            composeRule.waitForIdle()
            said += "s " + look()
        }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.waitForIdle()
        said += "100 " + look()
        settle()
        said += "end " + look()
        org.junit.Assert.fail(said.joinToString("\n"))
        val film = List(FRAMES) {
            (width("B 1") to width("C 1")).also {
                composeRule.mainClock.advanceTimeByFrame()
                composeRule.waitForIdle()
            }
        }
        assertTrue("$film", film.any { (first, second) -> second < first })
        assertTrue("$film", film.none { (first, second) -> second > first })
        settle()
        listOf("A 1", "B 1", "C 1").forEach { assertEquals(it, stands, width(it), ROUNDING) }
    }

    @Test
    public fun theSeatLeftOfARowOfTwoHasNotJustCome() {
        show("A 1", "A 2")

        change { seats = listOf("A 1") }

        val first = width("A 1")
        settle()
        assertEquals(width("A 1"), first, 0f)
    }

    @Test
    public fun eachTicketHasItsTurnUntilTheCartChanges() {
        val arrivals = PickerCartArrivals()

        assertEquals(mapOf<Any, Int>("a" to 0, "b" to 1), arrivals.of(listOf("a", "b")))
        assertEquals(mapOf<Any, Int>("a" to 0, "b" to 1), arrivals.of(listOf("a", "b")))
        assertEquals(mapOf<Any, Int>("c" to 0), arrivals.of(listOf("a", "c", "b")))
        assertEquals(emptyMap<Any, Int>(), arrivals.of(listOf("a", "b")))
    }

    private fun show(vararg shown: String, direction: LayoutDirection = LayoutDirection.Ltr) {
        seats = shown.toList()
        composeRule.setContent {
            val scope = pickerEvidenceScope(
                scenario = PickerEvidenceScenario.SectionFocus,
                themeMode = SeatLayerPickerThemeMode.Light,
                presentationOverride = SeatLayerPickerPresentationState(
                    actionInFlight = leaving != null,
                    removalUndo = leaving?.let {
                        SeatLayerPickerRemovalUndo(line(it), "session", SeatLayerPickerRemovalPhase.AwaitingRemove)
                    },
                ),
                onCommand = {
                    commands += it
                    leaving = seats.first()
                },
                snapshotEdit = {
                    it.copy(cartLines = seats.map(::line), ticketCount = seats.size, selection = emptyList())
                },
            )
            SeatLayerPickerThemeProvider(
                mode = SeatLayerPickerThemeMode.Light,
                explicitTheme = scope.theme,
                branding = null,
            ) {
                CompositionLocalProvider(
                    LocalSeatLayerPickerScope provides scope,
                    LocalLayoutDirection provides direction,
                ) {
                    Column(Modifier.width(360.dp).testTag(LIST)) {
                        SeatLayerPickerCartList()
                        Box(Modifier.fillMaxWidth().height(1.dp).testTag(UNDER))
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
    }

    private fun line(seat: String) =
        evidenceTicketLine(seat, "Stalls", seat.substringBefore(' '), seat.substringAfter(' '))
            .copy(unitPrice = 78.0, currency = "USD")

    /** The page's new cart, and the first frames that draw it. */
    private fun change(edit: () -> Unit) {
        composeRule.runOnIdle {
            edit()
            Snapshot.sendApplyNotifications()
        }
        repeat(2) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
    }

    private fun settle() = repeat(SETTLED) {
        composeRule.mainClock.advanceTimeBy(STEP_MS)
        composeRule.waitForIdle()
    }

    /** Where [at] is after [edit], frame by frame, until nothing moves. */
    private fun film(at: () -> Float = ::height, edit: () -> Unit): List<Float> {
        change(edit)
        return List(FRAMES) { at().also { composeRule.mainClock.advanceTimeByFrame() } }
    }

    /** Goes from [from] to its last value, never back and never in a jump. */
    private fun assertSmooth(from: Float, film: List<Float>) {
        val way = from - film.last()
        assertTrue("$film does not move from $from", way > 1f)
        (listOf(from) + film).zipWithNext { one, next ->
            assertTrue("$one to $next in $film", (one - next) / way in -ROUNDING / way..0.3f)
        }
    }

    private fun swipe(seat: String, gesture: TouchInjectionScope.() -> Unit) =
        one(seat).performTouchInput(gesture)

    private fun words(seat: String) =
        "Stalls\u00a0· Row\u00a0${seat.substringBefore(' ')}\u00a0· Seat\u00a0${seat.substringAfter(' ')}"

    private fun one(seat: String) = text(words(seat))[0]

    private fun text(words: String) = composeRule.onAllNodesWithText(words, useUnmergedTree = true)

    private fun seat(number: String): DpRect = text(number)[0].getUnclippedBoundsInRoot()

    private fun width(seat: String): Float =
        one(seat).getUnclippedBoundsInRoot().let { it.right - it.left }.value

    private fun height(): Float = composeRule.onNodeWithTag(UNDER).getUnclippedBoundsInRoot().top.value

    private fun height(seat: String): Float = one(seat).getUnclippedBoundsInRoot().top.value

    private companion object {
        /** Bounds are whole pixels, which are not whole points. */
        const val ROUNDING = 1.1f

        const val FRAMES = 30
        const val STEPS = 8
        val STEP = 16.dp
        const val SETTLED = 24
        const val STEP_MS = 50L
        const val LIST = "list"
        const val UNDER = "under the list"
    }
}
