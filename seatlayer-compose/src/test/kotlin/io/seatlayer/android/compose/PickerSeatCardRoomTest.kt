package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerSeatCommercial
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerSeatsTogether
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** The seat card where there is little room for it, in large text and from right to left. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerSeatCardRoomTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")

    @Test
    public fun aCardWithRoomHasItsViewAndAllItsWords() {
        whole(ROW)

        assertEquals(168f, composeRule.onNodeWithTag(VIEW).getUnclippedBoundsInRoot().height.value, 1f)
        answersAreWhole()
        // The seat it asks about has its place on the map over it.
        assertTrue("${card()}", card().top.value >= 2 * SeatLayerSizeTokens.MINIMUM_HIT_TARGET)
    }

    @Test
    public fun onASmallPhoneTheWordsComeBeforeTheView() {
        RuntimeEnvironment.setQualifiers("+w320dp-h568dp")
        whole(MUCH_TO_SAY)

        composeRule.onAllNodesWithTag(VIEW).assertCountEquals(0)
        answersAreWhole()
        composeRule.onNodeWithContentDescription(strings.lookAround).assertIsDisplayed()
        // What does not fit is scrolled to, over the answers.
        composeRule.onNodeWithText(strings.seatsTogether).performScrollTo().assertIsDisplayed()
        answersAreWhole()
        assertTrue("a strip of the map is left over ${card()}", card().top >= 72.dp)
    }

    @Test
    public fun onAPhoneOnItsSideWhichIsSidewaysTheAnswersStayWhole() {
        RuntimeEnvironment.setQualifiers("+w844dp-h390dp-land")
        whole(ROW)

        answersAreWhole()
        nothingIsCut()
        assertTrue(card().top >= 0.dp && card().bottom <= 391.dp)
        assertTrue(
            "no wider than a sheet",
            (card().right - card().left).value <= SeatLayerSizeTokens.CONFIRM_SHEET_MAX_WIDTH + 1f,
        )
    }

    @Test
    public fun inTextTwiceAsLargeNothingIsCut() {
        whole(ROW, fontScale = 2f)

        answersAreWhole()
        nothingIsCut()
        val name = composeRule.boundsOf("Row D, seat 3")
        val price = composeRule.boundsOf("USD 60.00")
        assertTrue("$name leaves $price its place", name.right <= price.left)
    }

    @Test
    public fun onASmallPhoneInTextTwiceAsLargeTheAnswersStayWhole() {
        RuntimeEnvironment.setQualifiers("+w320dp-h568dp")
        whole(MUCH_TO_SAY, fontScale = 2f)

        answersAreWhole()
        nothingIsCut()
        assertTrue("${card()}", card().top >= 0.dp)
    }

    @Test
    public fun theAnswersShareTheirRowWhereTheirWordsFit() {
        composeRule.showSeatCard(evidenceCardScope(), width = 360.dp)

        val look = bounds(strings.lookAround)
        val answer = answer()
        assertTrue("$look is before $answer", look.right < answer.left)
        assertEquals("one height", look.height.value, answer.height.value, 0.6f)
    }

    @Test
    public fun theAnswersStackWhereOneRowWouldCutTheirWords() {
        composeRule.showSeatCard(
            evidenceCardScope().speaking("de"),
            width = 260.dp,
            fontScale = 1.3f,
        )
        val german = SeatLayerPickerStrings.localized("de")

        val look = bounds(german.lookAround)
        val answer = answer(german.addSeat)
        assertTrue("$look is over $answer", look.bottom < answer.top)
        assertEquals(look.left, answer.left)
        assertEquals(look.right, answer.right)
        nothingIsCut()
    }

    @Test
    public fun aPriceThatLeavesNoRoomForAWordStandsUnderTheName() {
        composeRule.showSeatCard(
            evidenceCardScope(evidenceRowSeat(price = 1_250_000.0)).speaking("de"),
            width = 280.dp,
            fontScale = 1.3f,
        )

        val name = composeRule.boundsOf("Reihe D, Platz 3")
        val price = composeRule.boundsOf("USD 1250000.00")
        assertTrue("$price is under $name", price.top >= name.bottom)
        assertEquals("at the end of its line", 264f, price.right.value, 1f)
        nothingIsCut()
    }

    @Test
    public fun theWordAfterTheAnswerIsWholeBesideItsTick() {
        // The button keeps its width while "Added" takes the place of "Add seat".
        val scope = evidenceCardScope()
        composeRule.showSeatCard(scope, width = 360.dp) {
            PickerCardGo(
                look = scope.strings.aroundLook {},
                labels = listOf(strings.addSeat),
                receipt = strings.added,
            ) {
                PickerSeatCardPrimary(label = strings.added, onClick = {}, answered = true)
            }
        }

        val word = composeRule.onNodeWithText(strings.added, useUnmergedTree = true)
        assertEquals(1, word.textLayout().lineCount)
        assertFalse(word.isCut())
    }

    @Test
    public fun noWordIsCutInAnyLanguage() {
        var language by mutableStateOf("en")
        val scope = evidenceCardScope(
            seat = MUCH_TO_SAY,
            snapshotEdit = { it.copy(together = together(MUCH_TO_SAY)) },
        )
        var width by mutableStateOf(320.dp)
        var scale by mutableStateOf(1f)
        composeRule.showSeatCard(scope, width = 390.dp) {
            CompositionLocalProvider(
                LocalSeatLayerPickerScope provides scope.speaking(language),
                LocalDensity provides Density(LocalDensity.current.density, scale),
            ) {
                Box(Modifier.width(width)) { SeatLayerConfirmCard() }
            }
        }

        for (tag in SeatLayerPickerStrings.supportedLanguageTags) {
            for ((across, size) in listOf(390.dp to 1f, 320.dp to 1f, 320.dp to 2f)) {
                language = tag
                width = across
                scale = size
                composeRule.waitForIdle()
                nothingIsCut("$tag at $across, $size")
            }
        }
    }

    @Test
    public fun aCardReadFromTheRightHasEverythingOnTheOtherSide() {
        val arabic = SeatLayerPickerStrings.localized("ar")
        composeRule.showSeatCard(
            evidenceCardScope().speaking("ar"),
            direction = LayoutDirection.Rtl,
        )

        val card = card()
        val name = composeRule.boundsOf(arabic.rowSeat("D", "3"))
        val price = composeRule.boundsOf("USD 60.00")
        assertTrue("$name begins at the right", card.right - name.right <= 17.dp)
        assertTrue("$price ends the line", price.right <= name.left)
        assertTrue(bounds(arabic.cancel).left - card.left <= 5.dp)
        assertTrue(bounds(arabic.lookAround).left > answer(arabic.addSeat).right)
        nothingIsCut()
    }

    private fun whole(seat: SeatLayerPickerSelectedSeat, fontScale: Float = 1f) {
        composeRule.showWholePicker(
            evidenceCardScope(
                seat = seat,
                capabilities = listOf("seat-still-3d-v1", "seat-still-map-v1"),
                answer = { name, _ -> if (name == "picker.seatStill") evidenceStill() else null },
                snapshotEdit = {
                    it.copy(
                        together = together(seat),
                        capabilities = it.capabilities + "seatStillOnMap",
                    )
                },
            ),
            evidenceCardScenario(inScene = false),
            fontScale = fontScale,
        )
    }

    private fun card(): DpRect = composeRule.seatCard().getUnclippedBoundsInRoot()

    private fun bounds(name: String): DpRect =
        composeRule.onNodeWithContentDescription(name).getUnclippedBoundsInRoot()

    private fun answer(words: String = strings.addSeat): DpRect =
        composeRule.onNodeWithText(words).getUnclippedBoundsInRoot()

    private fun answersAreWhole() {
        val answer = answer()
        assertTrue("$answer", answer.height.value >= SeatLayerSizeTokens.CONFIRM_ACTION_HEIGHT - 1f)
        assertTrue("$answer is on ${card()}", answer.bottom <= card().bottom && answer.top >= card().top)
    }

    /** Every word on the card has room for all of its letters. */
    private fun nothingIsCut(where: String = "") {
        val texts = composeRule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult) and
                hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsProperties.IsDialog)),
            useUnmergedTree = true,
        )
        val count = texts.fetchSemanticsNodes().size
        assertTrue("$where: $count texts", count > 2)
        repeat(count) { index ->
            val layout = texts[index].textLayout()
            val words = layout.layoutInput.text.text
            // Without a height to keep to, a text takes all it needs.
            val bounded = layout.layoutInput.constraints.hasBoundedHeight
            assertFalse("$where: $words is cut", bounded && texts[index].isCut())
            for (line in 0 until layout.lineCount) {
                val width = layout.getLineRight(line) - layout.getLineLeft(line)
                assertTrue("$where: $words is $width wide", width <= layout.size.width + 1)
                val end = layout.getLineEnd(line)
                assertFalse("$where: $words breaks at $end", words.splitsAWordAt(end))
            }
        }
    }

    /** Whether a line that ends at [end] parts two letters of a script that puts spaces between words. */
    private fun String.splitsAWordAt(end: Int): Boolean =
        end in 1 until length && this[end - 1].isLetter() && this[end].isLetter() &&
            Character.UnicodeScript.of(this[end].code) in SPACED

    private companion object {
        const val VIEW = PICKER_SEAT_VIEW_TAG
        val SPACED = setOf(
            Character.UnicodeScript.LATIN,
            Character.UnicodeScript.CYRILLIC,
            Character.UnicodeScript.GREEK,
            Character.UnicodeScript.ARABIC,
            Character.UnicodeScript.HEBREW,
            Character.UnicodeScript.DEVANAGARI,
        )
        val ROW = evidenceRowSeat()

        /** A seat with notes, ticket types and neighbours. */
        val MUCH_TO_SAY = evidenceCardSeat().copy(
            aisle = true,
            entrance = "Gate B",
            commercial = SeatLayerPickerSeatCommercial(
                restrictedView = true,
                organizerNote = "Pillar at the aisle end.",
            ),
        )

        fun together(seat: SeatLayerPickerSelectedSeat) =
            SeatLayerSeatsTogether(seat.id, listOf(seat.id), 4)
    }
}
