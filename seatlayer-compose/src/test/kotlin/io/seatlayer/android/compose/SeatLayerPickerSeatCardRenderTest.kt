package io.seatlayer.android.compose

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SEATLAYER_PICKER_ACCESS_NEED_KEYS
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerSeatCommercial
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerSeatsTogether
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** The card as it is read out: one dialog, named by its question, with its answers as actions. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SeatLayerPickerSeatCardRenderTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")

    @Test
    fun everyGlyphTheModelCanNameHasADrawing() {
        val keys = SEATLAYER_PICKER_ACCESS_NEED_KEYS +
            listOf("restrictedView", "obstructedView", "premium", "note", "aisle", "entrance", "booth")
        keys.forEach { key ->
            assertNotNull("no drawing for $key", seatLayerSeatIconPath(key))
        }
        // A key this build does not know draws nothing rather than a broken box.
        assertNull(seatLayerSeatIconPath("teleportation"))
        assertNotNull(seatLayerSeatIconFillPath("contrast"))
        assertNull(seatLayerSeatIconFillPath("premium"))
    }

    @Test
    fun theCardIsOneDialogNamedByOneSentence() {
        show()

        // The category and the price are part of the sentence the card is named
        // by, not a second thing to hunt for.
        assertEquals("Row D, seat 3 · Stalls · Standard · USD 60.00", said(SemanticsProperties.PaneTitle))
        assertEquals(listOf(strings.addSeat, strings.cancel), actions())
    }

    @Test
    fun theSentenceNamesEverySeatItAsksAbout() {
        show(
            others = listOf(evidenceRowSeat(4), evidenceRowSeat(5)),
            ids = listOf("d3", "d4", "d5"),
        )

        assertEquals(
            "Row D, seats 3 to 5 · Stalls · Standard · USD 180.00",
            said(SemanticsProperties.PaneTitle),
        )
        assertEquals(listOf(strings.addSeats(3), strings.cancel), actions())
    }

    @Test
    fun theRemoveCardAsksTheOppositeQuestionInTheSameDialog() {
        show(intent = SeatLayerPickerCardIntent.Remove)

        composeRule.onNodeWithText(strings.removeSeat).assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        composeRule.onNodeWithContentDescription(strings.cancel).assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        assertEquals(listOf(strings.removeSeat, strings.cancel), actions())
    }

    @Test
    fun theCardIsTraversedBeforeEverythingPaintedBeforeIt() {
        show()

        assertEquals(-1f, said(SemanticsProperties.TraversalIndex))
        assertEquals(true, said(SemanticsProperties.IsTraversalGroup))
    }

    @Test
    fun aReaderHearsTheSeatThenItsNotesThenTheAnswer() {
        show(
            seat = evidenceRowSeat().copy(
                accessibility = listOf("hearing"),
                aisle = true,
                entrance = "Door 4",
                commercial = SeatLayerPickerSeatCommercial(
                    restrictedView = true,
                    obstructedView = true,
                    premium = true,
                    organizerNote = ORGANIZER_NOTE,
                ),
            ),
        )

        // The organizer's line hangs on the first selling mark rather than standing alone.
        val expected = listOf(
            "Stalls · Standard",
            "Row D, seat 3",
            "USD 60.00",
            strings.accessNeed("hearing"),
            strings.aisleSeat,
            strings.restrictedView,
            ORGANIZER_NOTE,
            strings.obstructedView,
            strings.premiumSeat,
            "${strings.entrance}: Door 4",
            strings.addSeat,
        )
        assertEquals(expected, composeRule.onRoot().fetchSemanticsNode().words())
    }

    @Test
    fun aNoteIsHeardWithWhatTheOrganizerSaysOfIt() {
        show(
            seat = evidenceRowSeat().copy(
                commercial = SeatLayerPickerSeatCommercial(
                    restrictedView = true,
                    organizerNote = ORGANIZER_NOTE,
                ),
            ),
        )

        // One stop for both lines.
        composeRule.onNodeWithText(strings.restrictedView)
            .assert(SemanticsMatcher("also says the organizer's words") { node ->
                ORGANIZER_NOTE in node.words()
            })
    }

    @Test
    fun theNumberOfSeatsIsAnnouncedAndItsButtonsHaveNames() {
        show(ids = listOf("d3"))

        listOf(strings.fewerSeats, strings.moreSeats).forEach { name ->
            composeRule.onNodeWithContentDescription(name)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        }
        composeRule.onNodeWithText("1")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        composeRule.onNodeWithText("Row D, seat 3")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
    }

    @Test
    fun aTicketTypeIsChosenByOneStopThatSaysWhetherItIs() {
        show(seat = evidenceCardSeat().copy(accessibility = emptyList()))
        val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)

        composeRule.onNodeWithText("Adult", substring = true)
            .assert(radio)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        composeRule.onNodeWithText("Child", substring = true)
            .assert(radio)
            .assertHasClickAction()
            .performClick()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
    }

    private fun show(
        seat: SeatLayerPickerSelectedSeat = evidenceRowSeat(),
        intent: SeatLayerPickerCardIntent = SeatLayerPickerCardIntent.Add,
        others: List<SeatLayerPickerSelectedSeat> = emptyList(),
        ids: List<String> = emptyList(),
    ) = composeRule.showSeatCard(
        evidenceCardScope(
            seat = seat,
            intent = intent,
            snapshotEdit = {
                it.copy(
                    selection = it.selection + others,
                    together = SeatLayerSeatsTogether(seat.id, ids, 6).takeIf { ids.isNotEmpty() },
                )
            },
        ),
    )

    private fun <T> said(key: SemanticsPropertyKey<T>): T? =
        composeRule.seatCard().fetchSemanticsNode().config.getOrNull(key)

    private fun actions(): List<String> =
        composeRule.seatCard().fetchSemanticsNode()
            .config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    private companion object {
        const val ORGANIZER_NOTE = "Pillar at the aisle end."
    }
}

/** The texts under this node, in the order a reader walks them. */
private fun SemanticsNode.words(): List<String> = buildList {
    config.getOrNull(SemanticsProperties.Text)?.let { texts -> addAll(texts.map { it.text }) }
    children.forEach { addAll(it.words()) }
}
