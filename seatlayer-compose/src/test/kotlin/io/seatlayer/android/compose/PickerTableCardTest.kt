package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerCategoryTier
import io.seatlayer.android.SeatLayerPickerPrompt
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** The seat card about a table that is sold as one, before it is in the cart and after. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerTableCardTest {
    @get:Rule
    public val composeRule = createComposeRule()

    @Test
    public fun aPhoneAsksHowManyComeAndSaysWhatTheyPay() = asksForTheGuests()

    @Test
    public fun aWideMapDoesTheSame() {
        wide()
        asksForTheGuests()
    }

    private fun asksForTheGuests() {
        val page = open(TablePage())

        shows("Table V6", "Main Floor · Premium", "EUR 50.00 each", "EUR 100.00")
        shows("Guests", "2 to 6 at this table", "2", "Add table for 2")
        composeRule.onAllNodes(isDialog()).assertCountEquals(1)
        button("Fewer guests").assertIsNotEnabled()
        more()
        shows("3", "EUR 150.00", "Add table for 3")
        assertEquals("nothing is sent while the buyer counts", emptyList<String>(), page.told(SET))

        press("Add table for 3")

        assertEquals(listOf("""{"label":"V6","quantity":3}"""), page.told(SET))
        // The seat as the page has it after that.
        assertEquals(listOf("V6" to 3), page.selected.map { it.label to it.quantity })
        assertNull(page.scope.stateHolder.state.value.presentation.pendingTable)
        composeRule.seatCardIsGone()
    }

    @Test
    public fun itSaysWhyItStopsBelowTheChairsOfTheTable() {
        open(TablePage(edit = { it.copy(maxSelection = 3) }))

        shows("2 to 6 at this table")
        more()

        shows("3", "You can select up to 3 tickets for this order.", "Add table for 3")
        button("More guests").assertIsNotEnabled()
    }

    @Test
    public fun theRestOfTheCartLeavesLessRoom() {
        open(
            TablePage(
                edit = {
                    val others = evidenceTicketLine("A-12", "Section 102", "A", "12").copy(quantity = 7)
                    it.copy(cartLines = it.cartLines + others, ticketCount = it.ticketCount + 7)
                },
            ),
        )
        more()

        shows("3", "You can select up to 10 tickets for this order.")
        button("More guests").assertIsNotEnabled()
    }

    @Test
    public fun withNoRoomInTheOrderItStillSaysHowManyComeAndKeepsThem() {
        val full: (SeatLayerPickerSnapshot) -> SeatLayerPickerSnapshot = {
            val others = evidenceTicketLine("A-12", "Section 102", "A", "12").copy(quantity = 8)
            it.copy(cartLines = it.cartLines + others, ticketCount = it.ticketCount + 8)
        }
        val page = open(TablePage(evidencePartyTable(guests = 2), inCart = true, edit = full))

        shows("Guests", "2", "You can select up to 10 tickets for this order.", "Keep 2 guests")
        composeRule.onAllNodesWithText("The whole table").assertCountEquals(0)
        listOf("Fewer guests", "More guests").forEach { button(it).assertIsNotEnabled() }
        button("Remove table").assertExists()
        press("Keep 2 guests")

        assertEquals(emptyList<String>(), page.told("picker.removeCartLine"))
        composeRule.seatCardIsGone()
    }

    @Test
    public fun aTableAddedToAFullOrderIsAskedAboutInTheSameWay() {
        open(TablePage(edit = { it.copy(maxSelection = 2) }))

        shows("Guests", "2", "You can select up to 2 tickets for this order.", "Add table for 2")
        listOf("Fewer guests", "More guests").forEach { button(it).assertIsNotEnabled() }
    }

    @Test
    public fun anotherPressMeanwhileDoesNotTakeTheAnswer() = answersForItsOwnTable(TablePage())

    @Test
    public fun norDoesItWhereThePromptAsks() =
        answersForItsOwnTable(TablePage(options = SeatLayerPickerOptions(confirmSelection = false)))

    private fun answersForItsOwnTable(page: TablePage) {
        val other = evidencePartyTable().copy(id = "t7", label = "V7", objectId = "t7", rowLabel = "V7")
        page.seats = {
            page.scope.changeEvidence { state ->
                val seats = listOf(evidencePartyTable(guests = it), other)
                val lines = listOf(evidenceTableLine(seats.first()), evidenceTableLine(other).copy(label = "V7"))
                state.copy(
                    snapshot = state.snapshot?.copy(selection = seats, cartLines = lines),
                    presentation = state.presentation.copy(
                        pendingTable = other,
                        activePrompt = SeatLayerPickerPrompt.Table(other),
                    ),
                )
            }
        }
        open(page)
        press("Add table for 2")

        val state = page.scope.stateHolder.state.value
        assertEquals("V7", state.presentation.pendingTable?.label)
        assertEquals(listOf("V6"), state.presentation.confirmedCart(state.snapshot).items.map { it.label })
    }

    @Test
    public fun closedTheTableGoesBack() {
        val page = open(TablePage())
        more()

        composeRule.onNodeWithContentDescription("Cancel").performClick()

        composeRule.seatCardIsGone()
        assertEquals(listOf("""{"objects":["V6"]}"""), page.told("picker.deselectObjects"))
        assertEquals(emptyList<String>(), page.told(SET))
        assertTrue(page.selected.isEmpty())
    }

    @Test
    public fun theTicketTypeSetsThePriceOfEveryGuest() {
        val tiers = listOf(tier("adult", "Adult", 50.0), tier("child", "Child", 20.0))
        val page = open(TablePage(evidencePartyTable().copy(tiers = tiers, tierId = "adult")))
        more()

        composeRule.onNodeWithText("Child").performClick()

        shows("EUR 20.00 each", "EUR 60.00")
        press("Add table for 3")
        assertEquals(
            listOf("picker.setSeatTier", SET),
            page.sent.map { it.substringBefore(" ") }.filter { it == SET || it == "picker.setSeatTier" },
        )
        assertEquals(listOf("child" to 20.0), page.selected.map { it.tierId to it.price })
    }

    @Test
    public fun aTableSoldWholeSaysThatNobodyElseSitsThere() {
        val page = open(TablePage(evidenceWholeTable()))

        shows("Table V6", "EUR 300.00", "EUR 50.00 each")
        shows("The whole table", "6 guests. Nobody else sits here.", "Add table")
        composeRule.onAllNodesWithContentDescription("More guests").assertCountEquals(0)
        press("Add table")

        assertEquals("it has its guests already", emptyList<String>(), page.told(SET))
        assertEquals(listOf("V6"), page.selected.map(SeatLayerPickerSelectedSeat::label))
    }

    @Test
    public fun aRefusalIsSaidOnTheCardAndTheNumberStays() {
        val page = open(TablePage())
        page.seats = { throw refusal() }
        more()

        press("Add table for 3")

        val refused = page.scope.stateHolder.state.value.presentation
        val words = pickerErrorWords(
            requireNotNull(refused.lastActionError),
            SeatLayerPickerStrings.localized("en-US"),
            refused.lastActionFailure,
        )
        shows("3", "Add table for 3")
        composeRule.onNode(hasText(words.message, substring = true) and onCard(), useUnmergedTree = true)
            .assertExists()
        assertTrue(page.selected.isEmpty())
        more()
        composeRule.onAllNodes(hasText(words.message, substring = true) and onCard(), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    public fun aTableOfTheCartKeepsOrChangesItsGuests() = changesTheGuests()

    @Test
    public fun aWideMapChangesThemToo() {
        wide()
        changesTheGuests()
    }

    private fun changesTheGuests() {
        val page = open(TablePage(evidencePartyTable(guests = 3), inCart = true))

        shows("Table V6", "EUR 150.00", "Keep 3 guests")
        button("Remove table").assertExists()
        more()
        shows("EUR 200.00")
        press("Change to 4 guests")

        assertEquals(listOf("""{"label":"V6","quantity":4}"""), page.told(SET))
        composeRule.seatCardIsGone()
        hearsNothing(page)
    }

    @Test
    public fun theMapMarksAsManyChairsAsGuestsCome() {
        val page = open(TablePage(capabilities = listOf("seats-together-v1", "table-card-v1")))
        more()
        more()
        button("Fewer guests").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(2, 3, 4, 3).map { """{"seatId":"t6","count":$it}""" }, page.told(FOCUS))

        press("Add table for 3")
        composeRule.seatCardIsGone()
        assertEquals("""{"seatId":null}""", page.told(FOCUS).last())
    }

    @Test
    public fun theSameNumberIsNotSentAgain() {
        val page = open(TablePage(evidencePartyTable(guests = 3), inCart = true))
        more()
        button("Fewer guests").performClick()

        press("Keep 3 guests")

        composeRule.seatCardIsGone()
        assertEquals(emptyList<String>(), page.told(SET))
        hearsNothing(page)
    }

    @Test
    public fun theOtherButtonTakesTheTableOut() {
        val page = open(TablePage(evidencePartyTable(guests = 3), inCart = true))

        button("Remove table").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("""{"label":"V6"}"""), page.told("picker.removeCartLine"))
        assertEquals(listOf("V6"), page.removed)
        assertTrue(page.selected.isEmpty())
        composeRule.seatCardIsGone()
    }

    @Test
    public fun aWholeTableOfTheCartCanOnlyBeRemoved() {
        open(TablePage(evidenceWholeTable(), inCart = true))

        shows("Remove table", "The whole table", "6 guests. Nobody else sits here.")
        listOf("Remove table", "More guests").forEach {
            composeRule.onAllNodes(hasContentDescription(it) and onCard()).assertCountEquals(0)
        }
    }

    @Test
    public fun theCartRaisesTheCardOverItsOpenSheet() = theCartChangesTheGuests(expanded = true)

    @Test
    public fun theCartOfAWideMapRaisesItToo() {
        wide()
        theCartChangesTheGuests(expanded = false)
    }

    private fun theCartChangesTheGuests(expanded: Boolean) {
        val page = open(
            TablePage(evidencePartyTable(guests = 4), inCart = true, asks = null, expanded = expanded),
        )
        composeRule.onNodeWithContentDescription(CHANGE).performClick()
        composeRule.waitForIdle()

        shows("Keep 4 guests")
        more()
        press("Change to 5 guests")

        assertEquals(listOf("""{"label":"V6","quantity":5}"""), page.told(SET))
        composeRule.seatCardIsGone()
        composeRule.onNodeWithContentDescription("Change: Table V6, 5 guests").assertExists()
    }

    @Test
    public fun theCartOffersNoChangeWhereNothingCanAnswerIt() {
        val party = evidencePartyTable(guests = 4)
        val own = SeatLayerPickerBuilders(confirmCard = { _, _ -> Text("Mine") })
        fun cart(
            table: SeatLayerPickerSelectedSeat = party,
            options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
            builders: SeatLayerPickerBuilders = SeatLayerPickerBuilders(),
        ) = options.seatCardIsReadyMade(builders) to
            TablePage(table, inCart = true, options = options, asks = null).ticket(options.seatCardIsReadyMade(builders))

        assertTrue(cart().second.change != null)
        assertNull("the app's own card knows no guests", cart(builders = own).second.change)
        assertNull(
            cart(options = SeatLayerPickerOptions(chrome = SeatLayerPickerChromeOptions(showConfirmCard = false)))
                .second.change,
        )
        assertNull("nothing can be changed", cart(options = SeatLayerPickerOptions(readOnly = true)).second.change)
        assertNull("a whole table has its guests", cart(evidenceWholeTable()).second.change)
        assertNull("four chairs and no fewer", cart(party.copy(minOccupancy = 4, maxOccupancy = 4)).second.change)
    }

    @Test
    public fun withAHoldOfTheAppOnlyATableChosenSinceCanChange() {
        fun change(held: Boolean) = TablePage(
            evidencePartyTable(guests = 4),
            inCart = true,
            asks = null,
            edit = {
                it.copy(
                    hold = it.hold.copy(owner = "host"),
                    cartLines = it.cartLines.map { line -> line.copy(held = held) },
                )
            },
        ).ticket(changesGuests = true).let { listOf(it.change != null, it.swipes) }

        assertEquals(listOf(false, false), change(held = true))
        assertEquals(listOf(true, true), change(held = false))
    }

    @Test
    public fun aCartListOnItsOwnSaysChangeOnlyWhenItIsTold() {
        val page = TablePage(evidencePartyTable(guests = 4), inCart = true, asks = null)
        composeRule.showSeatCard(page.scope) { SeatLayerPickerCartList() }

        composeRule.onNodeWithText("Table V6\u00a0· 4\u00a0guests").assertExists()
        composeRule.onAllNodesWithContentDescription(CHANGE).assertCountEquals(0)
    }

    @Test
    public fun theChangeButtonStandsBehindTheWordsAndIsAWholeTarget() {
        val page = TablePage(evidencePartyTable(guests = 4), inCart = true, asks = null)
        composeRule.showSeatCard(page.scope) { SeatLayerPickerCartList(changesGuests = true) }

        val words = composeRule.onNodeWithText("Table V6\u00a0· 4\u00a0guests", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val change = composeRule.onNodeWithContentDescription(CHANGE).getUnclippedBoundsInRoot()
        val price = composeRule.onNodeWithText("EUR 200.00", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("$words $change $price", words.right <= change.left && change.right <= price.left)
        assertTrue("$change", change.bottom - change.top >= SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp)
    }

    @Test
    public fun withLargeTextOnANarrowPhoneTheButtonStandsUnderTheWords() {
        val page = TablePage(evidencePartyTable(guests = 4), inCart = true, asks = null)
        composeRule.showSeatCard(page.scope, fontScale = 1.5f) {
            Box(Modifier.width(320.dp)) { SeatLayerPickerCartList(changesGuests = true) }
        }

        val text = composeRule.onNodeWithText("Table V6\u00a0· 4\u00a0guests", useUnmergedTree = true)
        val words = text.getUnclippedBoundsInRoot()
        val change = composeRule.onNodeWithContentDescription(CHANGE).getUnclippedBoundsInRoot()
        val price = composeRule.onNodeWithText("EUR 200.00", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("$words $change", words.bottom <= change.top)
        assertTrue("$words $change $price", maxOf(words.right, change.right) <= price.left)
        assertTrue("no word is broken", text.textLayout().lineCount <= 3)
    }

    @Test
    public fun itReadsFromTheRightInArabic() {
        composeRule.showWholePicker(
            TablePage(evidencePartyTable(guests = 3), inCart = true).scope,
            PickerEvidenceScenario.SectionFocus,
            direction = LayoutDirection.Rtl,
            live = true,
        )

        val more = button("More guests").getUnclippedBoundsInRoot()
        val fewer = button("Fewer guests").getUnclippedBoundsInRoot()
        assertTrue("$more is left of $fewer", more.right <= fewer.left)
    }

    @Test
    public fun theButtonsStayWhereTheyAreWhileTheBuyerCounts() {
        open(TablePage(evidencePartyTable(guests = 3), inCart = true))
        val before = button("Remove table").getUnclippedBoundsInRoot()

        more()

        assertEquals(before, button("Remove table").getUnclippedBoundsInRoot())
    }

    @Test
    public fun whereTheSeatCardIsOffThePromptAsksInTheSameWords() {
        val page = open(TablePage(options = SeatLayerPickerOptions(confirmSelection = false)))

        promptAsks(page)
    }

    @Test
    public fun withACardOfTheAppsOwnThePromptAsks() {
        val page = open(
            TablePage(),
            SeatLayerPickerBuilders(confirmCard = { _, _ -> Text("Mine") }),
        )

        promptAsks(page)
        composeRule.onAllNodesWithText("Mine").assertCountEquals(0)
    }

    private fun promptAsks(page: TablePage) {
        composeRule.onAllNodes(isDialog()).assertCountEquals(1)
        shows("Table V6", "EUR 50.00 each", "EUR 100.00", "Guests", "2 to 6 at this table")
        more()
        press("Add table for 3")

        assertEquals(listOf("""{"label":"V6","quantity":3}"""), page.told(SET))
        assertNull(page.scope.stateHolder.state.value.presentation.activePrompt)
        composeRule.seatCardIsGone()
    }

    @Test
    public fun theCheckoutKeepsItsWordsUnderTheCard() {
        val asks = SeatLayerPickerStrings.localized("en-US").confirmYourTickets
        wide()
        open(TablePage())
        composeRule.onAllNodesWithText(asks).assertCountEquals(0)
    }

    @Test
    public fun underAPromptItSaysWhatItWaitsFor() {
        val asks = SeatLayerPickerStrings.localized("en-US").confirmYourTickets
        wide()
        open(TablePage(options = SeatLayerPickerOptions(confirmSelection = false)))
        composeRule.onAllNodesWithText(asks).assertCountEquals(1)
    }

    @Test
    public fun aPromptOfTheAppsOwnTakesThePlaceOfTheCard() {
        open(TablePage(), SeatLayerPickerBuilders(tablePrompt = { _, _ -> Text("Mine") }))

        composeRule.onNodeWithText("Mine").assertExists()
        composeRule.onAllNodes(isDialog()).assertCountEquals(0)
    }

    @Test
    public fun inALayoutOfTheAppsOwnTheCardAsksAlone() {
        val page = TablePage()
        composeRule.showSeatCard(page.scope)

        more()
        press("Add table for 3")

        assertEquals(listOf("""{"label":"V6","quantity":3}"""), page.told(SET))
        composeRule.seatCardIsGone()
    }

    @Test
    public fun itLeavesTheTableToADialogOfTheAppsOwn() {
        composeRule.showSeatCard(TablePage().scope) {
            SeatLayerConfirmCard(asksForGuests = false)
            SeatLayerPickerSeatConfirmation(asksForGuests = false)
        }

        composeRule.seatCardIsGone()
    }

    @Test
    public fun besideAPromptTheCardLeavesTheTableToIt() {
        val page = TablePage()
        composeRule.showSeatCard(page.scope) {
            SeatLayerPickerTablePrompt()
            SeatLayerConfirmCard()
        }
        composeRule.settle()

        // The prompt's window, and the card in it.
        composeRule.onAllNodesWithText("Add table for 2").assertCountEquals(1)
        composeRule.onAllNodes(isDialog()).assertCountEquals(2)
    }

    @Test
    public fun aHeldTableOfThePromptIsKeptChangedOrTakenOff() {
        val table = evidencePartyTable(guests = 3).copy(status = "held")
        val page = open(TablePage(table, options = SeatLayerPickerOptions(confirmSelection = false)))

        shows("Keep 3 guests")
        button("Remove table").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("""{"objects":["V6"]}"""), page.told("picker.deselectObjects"))
        composeRule.seatCardIsGone()
    }

    private fun open(
        page: TablePage,
        builders: SeatLayerPickerBuilders = SeatLayerPickerBuilders(),
    ): TablePage {
        composeRule.showWholePicker(
            page.scope,
            PickerEvidenceScenario.SectionFocus,
            live = true,
            builders = builders,
        )
        return page
    }

    private fun TablePage.ticket(changesGuests: Boolean): PickerCartTicket {
        val line = requireNotNull(scope.state.snapshot).cartLines.single()
        return scope.cartTicket(line, kotlinx.coroutines.MainScope(), changesGuests)
    }

    /** Neither keeping nor changing is choosing a seat, or giving one up. */
    private fun hearsNothing(page: TablePage) {
        assertTrue(page.selected.isEmpty())
        assertTrue(page.removed.isEmpty())
    }

    private fun shows(vararg words: String) = words.forEach {
        composeRule.onNode(hasText(it) and onCard(), useUnmergedTree = true).assertExists()
    }

    private fun onCard() = hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))

    private fun button(name: String) = composeRule.onNode(hasContentDescription(name) and onCard())

    private fun more() {
        button("More guests").performClick()
        composeRule.waitForIdle()
    }

    private fun press(words: String) {
        composeRule.onNode(hasText(words) and onCard()).performClick()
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

    private companion object {
        const val SET = "picker.setTableQuantity"
        const val FOCUS = "picker.setSelectionFocus"
        const val CHANGE = "Change: Table V6, 4 guests"
    }
}
