package io.seatlayer.android.compose

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerSeatCommercial
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerSeatsTogether
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** What stands on a seat card, from top to bottom, and what the app may leave out. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerSeatCardFaceTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")

    @Test
    public fun theSeatIsTheHeadlineAndItsPlaceASmallLineOverIt() {
        show()

        val place = composeRule.boundsOf("Stalls · Standard")
        val name = composeRule.boundsOf("Row D, seat 3")
        val price = composeRule.boundsOf("USD 60.00")
        assertTrue("$place is over $name", place.bottom <= name.top)
        assertTrue("the dot is before $place", place.left > name.left)
        assertTrue("$price is beside $name", price.left >= name.right && price.top < name.bottom)
        assertEquals(21.sp, size("Row D, seat 3"))
        assertTrue(size("Stalls · Standard").value < size("Row D, seat 3").value)
        assertTrue(size("USD 60.00").value <= size("Row D, seat 3").value)
    }

    @Test
    public fun aNameTooLongForItsLineIsSmallerAndNeverCut() {
        show(
            evidenceRowSeat().copy(
                sectionLabel = "Upper Grand Circle Balcony Left Wing, Stage Side",
                rowLabel = "Grand Circle Extension",
                seatNumber = "114",
            ),
        )

        val name = "Row Grand Circle Extension, seat 114"
        val place = "Upper Grand Circle Balcony Left Wing, Stage Side · Standard"
        assertEquals(18.sp, size(name))
        for (words in listOf(name, place)) {
            val layout = composeRule.onNodeWithText(words, useUnmergedTree = true).textLayout()
            assertTrue("$words is on ${layout.lineCount} lines", layout.lineCount > 1)
            assertTrue("$words is whole", !layout.hasVisualOverflow)
        }
        // It breaks under itself, beside the price and not under it.
        assertTrue(composeRule.boundsOf(name).right <= composeRule.boundsOf("USD 60.00").left)
    }

    @Test
    public fun everythingThereIsToSayStandsInOneOrder() {
        // Tall enough for all of it, without a word scrolled away.
        RuntimeEnvironment.setQualifiers("+w390dp-h1500dp")
        show(
            seat = evidenceCardSeat().copy(
                accessibility = listOf("hearing"),
                aisle = true,
                entrance = "Gate B",
                commercial = SeatLayerPickerSeatCommercial(
                    restrictedView = true,
                    premium = true,
                    organizerNote = "Pillar at the aisle end.",
                ),
            ),
            card = SeatLayerSeatCardOptions(
                text = { _, _ -> listOf("Free drink at the bar", "Show your ticket.") },
            ),
            most = 4,
        )

        val lines = listOf(
            "Section 102 · Standard",
            "Row A, seat 12",
            strings.accessNeed("hearing"),
            strings.aisleSeat,
            strings.restrictedView,
            "Pillar at the aisle end.",
            strings.premiumSeat,
            "${strings.entrance}: Gate B",
            "Adult",
            "Child",
            "Companion",
            "Free drink at the bar",
            "Show your ticket.",
            strings.seatsTogether,
            strings.addSeat,
        )
        val tops = lines.map { composeRule.boundsOf(it) }
        tops.zipWithNext().forEachIndexed { index, (one, next) ->
            assertTrue("${lines[index]} is over ${lines[index + 1]}", one.bottom <= next.top + 1.dp)
        }
    }

    @Test
    public fun aSeatWithNothingToSayIsItsFirstLinesAndItsAnswer() {
        show()

        val card = composeRule.seatCard()
        val words = composeRule.boundsOf("Row D, seat 3")
        val answer = composeRule.boundsOf(strings.addSeat)
        assertTrue(answer.top - words.bottom < 48.dp)
        card.assertHeightIsAtLeast(120.dp)
        composeRule.onAllNodesWithText(strings.seatsTogether).assertCountEquals(0)
    }

    @Test
    public fun aBoothSaysItsKindAndIsSelected() {
        show(
            evidenceRowSeat().copy(
                objectType = "booth",
                boothType = "corner",
                displayLabel = "Stand B12",
                seatNumber = null,
            ),
        )

        composeRule.onNodeWithText("Stand B12").assertExists()
        composeRule.onNodeWithText(strings.boothTypeCorner, useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText(strings.select).assertExists()
        composeRule.onAllNodesWithText(strings.addSeat).assertCountEquals(0)
    }

    @Test
    public fun oneTicketTypeSaysWhatItAsksOfTheBuyerAndIsNoChoice() {
        val child = evidenceCardSeat().tiers[1]
        show(evidenceRowSeat().copy(tiers = listOf(child), tierId = child.id))

        composeRule.onNodeWithText("For guests aged 3–15. ID may be requested.").assertExists()
        composeRule.onAllNodesWithText("Child", useUnmergedTree = true).assertCountEquals(0)
        composeRule.onNodeWithText("USD 46.00").assertExists()
    }

    @Test
    public fun aTableSoldWholeSaysWhatItCostsForAllOfItsGuests() {
        show(
            evidenceRowSeat().copy(
                objectType = "table",
                bookingMode = "whole",
                capacity = 6,
                quantity = 6,
                price = 60.0,
                rowLabel = "V7",
                seatNumber = null,
                tiers = emptyList(),
                tierId = null,
            ),
        )

        composeRule.onNodeWithText("Table V7").assertExists()
        composeRule.onNodeWithText("USD 360.00").assertExists()
        composeRule.onNodeWithText("USD 60.00 each").assertExists()
    }

    @Test
    public fun theRemoveQuestionIsTheSameCardWithAnotherAnswer() {
        show(intent = SeatLayerPickerCardIntent.Remove, most = 4)

        composeRule.onNodeWithText("Row D, seat 3").assertExists()
        composeRule.onNodeWithText(strings.removeSeat).assertExists()
        composeRule.onAllNodesWithText(strings.addSeat).assertCountEquals(0)
        // It is about the one seat that was pressed.
        composeRule.onAllNodesWithText(strings.seatsTogether).assertCountEquals(0)
    }

    @Test
    public fun aTicketInTheCartHasNoTypeToChoose() {
        show(evidenceCardSeat(), intent = SeatLayerPickerCardIntent.Remove)

        composeRule.onNodeWithText(strings.removeSeat).assertExists()
        composeRule.onAllNodesWithText("Child", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    public fun anAppCanLeaveOutThePrice() {
        show(evidenceCardSeat(), card = SeatLayerSeatCardOptions(showPrice = false))

        composeRule.onAllNodesWithText("USD", substring = true, useUnmergedTree = true)
            .assertCountEquals(0)
        composeRule.onNodeWithText("Row A, seat 12").assertExists()
        composeRule.onNodeWithText("Child", useUnmergedTree = true).assertExists()
    }

    @Test
    public fun anAppCanLeaveOutTheCategory() {
        show(card = SeatLayerSeatCardOptions(showCategory = false))

        composeRule.onAllNodesWithText("Standard", substring = true).assertCountEquals(0)
        // Its dot goes with it: the section stands where the name does.
        assertEquals(
            composeRule.boundsOf("Row D, seat 3").left.value,
            composeRule.boundsOf("Stalls").left.value,
            0.6f,
        )
    }

    @Test
    public fun anAppCanLeaveOutTheEntranceAlone() {
        show(
            evidenceRowSeat().copy(entrance = "Gate B", aisle = true),
            card = SeatLayerSeatCardOptions(showEntrance = false),
        )

        composeRule.onAllNodesWithText("Gate B", substring = true, useUnmergedTree = true)
            .assertCountEquals(0)
        composeRule.onNodeWithText(strings.aisleSeat, useUnmergedTree = true).assertExists()
    }

    @Test
    public fun theAppHearsWhichQuestionItsWordsAreFor() {
        val asked = mutableListOf<Pair<String, SeatLayerPickerCardIntent>>()
        show(
            intent = SeatLayerPickerCardIntent.Remove,
            card = SeatLayerSeatCardOptions(
                text = { seat, intent ->
                    asked += seat.id to intent
                    listOf("Refunded within a day")
                },
            ),
        )

        composeRule.onNodeWithText("Refunded within a day").assertExists()
        assertEquals(setOf("d3" to SeatLayerPickerCardIntent.Remove), asked.toSet())
    }

    @Test
    public fun wordsThatFailLeaveTheCardAsItIs() {
        show(card = SeatLayerSeatCardOptions(text = { _, _ -> error("no words today") }))

        composeRule.onNodeWithText("Row D, seat 3").assertExists()
        composeRule.onNodeWithText(strings.addSeat).assertExists()
    }

    @Test
    public fun aBusyPickerTakesNoAnswerOfItsOwnAccord() {
        composeRule.showSeatCard(evidenceCardScope(busy = true))

        composeRule.onNodeWithContentDescription(strings.cancel).assertIsNotEnabled()
        composeRule.onNodeWithContentDescription(strings.lookAround).assertIsNotEnabled()
        composeRule.onNodeWithText(strings.addSeat).assertIsEnabled()
    }

    @Test
    public fun everythingThatCanBePressedIsLargeEnoughForAFinger() {
        show(evidenceCardSeat(), most = 4)

        listOf(strings.cancel, strings.moreSeats, strings.fewerSeats).forEach { name ->
            composeRule.onNodeWithContentDescription(name)
                .assertTouchWidthIsEqualTo(48.dp)
                .assertTouchHeightIsEqualTo(48.dp)
        }
        composeRule.onNodeWithContentDescription(strings.lookAround).assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText(strings.addSeat).assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Child", substring = true).assertHeightIsAtLeast(48.dp)
    }

    private fun size(words: String) =
        composeRule.onNodeWithText(words, useUnmergedTree = true).textLayout().layoutInput.style.fontSize

    private fun show(
        seat: SeatLayerPickerSelectedSeat = evidenceRowSeat(),
        intent: SeatLayerPickerCardIntent = SeatLayerPickerCardIntent.Add,
        card: SeatLayerSeatCardOptions = SeatLayerSeatCardOptions(),
        most: Int = 0,
    ) = composeRule.showSeatCard(
        evidenceCardScope(
            seat = seat,
            intent = intent,
            options = SeatLayerPickerOptions(seatCard = card),
            snapshotEdit = {
                it.copy(
                    together = SeatLayerSeatsTogether(seat.id, listOf(seat.id), most)
                        .takeIf { most > 0 },
                )
            },
        ),
        height = 1200.dp,
    )
}
