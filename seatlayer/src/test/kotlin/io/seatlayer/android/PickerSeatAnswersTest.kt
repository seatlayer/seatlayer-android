package io.seatlayer.android

import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which seats raise a card, and which ones the picker leaves alone. */
class PickerSeatAnswersTest {
    @Test
    fun aSeatNobodyCanTakeRaisesNoCard() {
        assertFalse(seatLayerPickerMayAskAboutSeat("booked", ownHoldActive = false))
        assertFalse(seatLayerPickerMayAskAboutSeat("booked", ownHoldActive = true))
        assertFalse(seatLayerPickerMayAskAboutSeat("blocked", ownHoldActive = false))
        assertFalse(seatLayerPickerMayAskAboutSeat("blocked", ownHoldActive = true))
    }

    @Test
    fun aHeldSeatIsAskedAboutOnlyWhileThePickersOwnHoldIsLive() {
        assertFalse(seatLayerPickerMayAskAboutSeat("held", ownHoldActive = false))
        assertTrue(seatLayerPickerMayAskAboutSeat("held", ownHoldActive = true))
    }

    @Test
    fun aStatusThisBuildDoesNotKnowIsLeftAlone() {
        // Every runtime shipped before the field omits it entirely, and an
        // unknown word is not a reason to swallow a seat the runtime selected.
        assertTrue(seatLayerPickerMayAskAboutSeat(null, ownHoldActive = false))
        assertTrue(seatLayerPickerMayAskAboutSeat("reserved-for-review", ownHoldActive = false))
    }

    @Test
    fun theSnapshotPathNeverRaisesACardOverASoldSeat() {
        val holder = holder()
        holder.acceptSnapshot(
            json(
                snapshot(
                    revision = 2,
                    seats = """{"id":"seat-1","label":"A-1","status":"booked"}""",
                ),
            ),
        )

        assertNull(holder.state.value.presentation.candidateSeat)
    }

    @Test
    fun aRetapOverASeatInAnotherBuyersHoldIsIgnored() {
        val holder = holder(events = setOf("seat.retap"))
        holder.acceptSnapshot(json(snapshot(revision = 2)))

        holder.acceptSeatRetap(
            json("""{"seat":{"id":"seat-1","label":"A-1","status":"held"}}"""),
        )

        assertNull(holder.state.value.presentation.candidateSeat)
    }

    @Test
    fun aRetapOverTheBuyersOwnHeldSeatStillAsks() {
        val holder = holder(events = setOf("seat.retap"))
        holder.acceptSnapshot(json(snapshot(revision = 2, hold = true)))

        holder.acceptSeatRetap(
            json("""{"seat":{"id":"seat-1","label":"A-1","status":"held"}}"""),
        )

        val presentation = holder.state.value.presentation
        assertEquals(SeatLayerPickerCardIntent.Remove, presentation.cardIntent)
        assertEquals("A-1", presentation.candidateSeat?.label)
    }

    @Test
    fun backFromARemoveCardKeepsTheSeat() = runTest {
        val commands = mutableListOf<String>()
        val holder = holder(events = setOf("seat.retap"), onCommand = commands::add)
        holder.acceptSnapshot(json(snapshot(revision = 2, hold = true)))
        holder.acceptSeatRetap(
            json("""{"seat":{"id":"seat-1","label":"A-1","status":"held"}}"""),
        )

        assertEquals(SeatLayerPickerBackStep.Confirmation, holder.controller.back())

        assertNull(holder.state.value.presentation.candidateSeat)
        assertEquals(emptyList<String>(), commands.filter { it == "picker.deselectObjects" })
    }

    @Test
    fun anUnansweredAddOutranksARetap() {
        val holder = holder(events = setOf("seat.retap"))
        holder.acceptSnapshot(
            json(snapshot(revision = 2, seats = """{"id":"seat-2","label":"A-2"}""")),
        )
        assertEquals("A-2", holder.state.value.presentation.candidateSeat?.label)

        holder.acceptSeatRetap(json("""{"seat":{"id":"seat-1","label":"A-1"}}"""))

        val presentation = holder.state.value.presentation
        assertEquals(SeatLayerPickerCardIntent.Add, presentation.cardIntent)
        assertEquals("A-2", presentation.candidateSeat?.label)
    }

    @Test
    fun aTableIsInNoCartUntilItsGuestsAreCounted() = runTest {
        val commands = mutableListOf<String>()
        val holder = holder(events = setOf("seat.retap"), onCommand = commands::add)
        holder.acceptSnapshot(json(withTable(revision = 2)))

        val asked = holder.state.value
        assertEquals("V6", asked.presentation.pendingTable?.label)
        assertNull(asked.presentation.candidateSeat)
        assertEquals(emptyList<String>(), asked.presentation.confirmedCart(asked.snapshot).items.map { it.label })
        // One question at a time.
        holder.acceptSeatRetap(json("""{"seat":{"id":"seat-1","label":"A-1"}}"""))
        assertNull(holder.state.value.presentation.candidateSeat)

        holder.controller.confirmPendingTable()

        val taken = holder.state.value
        assertNull(taken.presentation.pendingTable)
        assertEquals(listOf("V6"), taken.presentation.confirmedCart(taken.snapshot).items.map { it.label })
        assertEquals(emptyList<String>(), commands)
    }

    @Test
    fun anAnswerIsForTheSeatItWasGivenTo() = runTest {
        val page = RecordedPage(answer = { _, _ -> null }).ready(twoTypes(1, "A-1"))
        val answer = async { page.controller.confirmPending("child") }
        runCurrent()
        // Another press before the page has set the ticket type.
        page.snapshot(twoTypes(2, "A-1", "A-2"))
        page.answerLast("{}")

        assertTrue(answer.await())
        assertEquals("A-2", page.presentation.candidateSeat?.label)
        assertEquals(listOf("A-1"), page.cart)
    }

    @Test
    fun anAnswerIsForTheTableItWasGivenTo() = runTest {
        val page = RecordedPage(answer = { _, _ -> null }).ready(tables(1, "V6"))
        val table = requireNotNull(page.presentation.pendingTable)
        val answer = async { page.controller.confirmTable(table, guests = 4) }
        runCurrent()
        assertEquals(
            "picker.setTableQuantity" to json("""{"label":"V6","quantity":4}"""),
            page.commands.single(),
        )
        // Back while the answer is on its way does not give the table back.
        page.controller.back()
        assertEquals(1, page.commands.size)

        page.snapshot(tables(2, "V6", "V7"))
        page.answerLast("{}")
        answer.await()

        assertEquals("V7", page.presentation.pendingTable?.label)
        assertEquals(listOf("V6"), page.cart)
    }

    @Test
    fun aTableThatThePageRefusesIsStillAskedAbout() = runTest {
        val page = RecordedPage(
            answer = { _, _ -> RecordedPage.Answer.Err(json("""{"code":"conflict","message":"no"}""")) },
        ).ready(tables(1, "V6"))
        val table = requireNotNull(page.presentation.pendingTable)

        assertTrue(runCatching { page.controller.confirmTable(table, guests = 4) }.isFailure)

        assertEquals("V6", page.presentation.pendingTable?.label)
        page.controller.back()
        assertEquals("picker.deselectObjects", page.commands.last().first)
    }

    private val RecordedPage.cart: List<String>
        get() = presentation.confirmedCart(controller.snapshot).items.map { it.label }

    private fun twoTypes(revision: Int, vararg labels: String) = chosen(
        revision,
        labels.map {
            """{"id":"$it","label":"$it","objectType":"seat","categoryKey":"a","tierId":"adult",
                "tiers":[{"id":"adult","name":"Adult","price":20},{"id":"child","name":"Child","price":10}]}"""
        },
    )

    private fun tables(revision: Int, vararg labels: String) = chosen(
        revision,
        labels.map {
            """{"id":"$it","label":"$it","objectType":"table","bookingMode":"variable",
                "minOccupancy":2,"maxOccupancy":6}"""
        },
    )

    private fun chosen(revision: Int, seats: List<String>): JsonElement = json(
        """{"schema":"$SEATLAYER_PICKER_SNAPSHOT_SCHEMA","sessionId":"s","revision":$revision,
            "event":{"key":"ev_demo"},"selection":{"seats":[${seats.joinToString()}],"maxSelection":10}}""",
    )

    @Test
    fun backLeavesTheCardOfATableInTheCartBeforeTheSheetUnderIt() = runTest {
        val holder = holder()
        holder.acceptSnapshot(json(withTable(revision = 2)))
        holder.controller.confirmPendingTable()
        holder.setCartSheetExpanded(true)
        val table = requireNotNull(holder.state.value.snapshot).selection.single()
        holder.controller.openSeatCard(table, SeatLayerPickerCardIntent.Remove)

        assertEquals(SeatLayerPickerBackStep.Confirmation, holder.controller.back())
        assertEquals("V6", holder.state.value.snapshot?.selection?.single()?.label)
        assertEquals(SeatLayerPickerBackStep.Cart, holder.controller.back())
    }

    @Test
    fun aCardAboutATicketOfTheCartGivesWayToWhatStillWaits() = runTest {
        val holder = holder()
        holder.acceptSnapshot(json(snapshot(revision = 2, seats = """{"id":"seat-1","label":"A-1"}""")))
        val bought = requireNotNull(holder.state.value.presentation.candidateSeat)
        holder.controller.confirmPending()
        holder.acceptSnapshot(
            json(
                snapshot(
                    revision = 3,
                    seats = """{"id":"seat-1","label":"A-1"},{"id":"seat-2","label":"A-2"}""",
                ),
            ),
        )
        holder.controller.openSeatCard(bought, SeatLayerPickerCardIntent.Remove)
        assertEquals("A-1", holder.state.value.presentation.seatAwaitingRemoval?.label)

        holder.controller.dismissSeatRemoval()

        assertNull(holder.state.value.presentation.seatAwaitingRemoval)
        assertEquals("A-2", holder.state.value.presentation.candidateSeat?.label)
    }

    @Test
    fun theStatusFieldArrivesWholeOrNotAtAll() {
        val decoded = decodeSeatLayerPickerSnapshot(
            json(
                snapshot(
                    revision = 1,
                    seats = """{"id":"a","label":"A-1","status":"blocked"},
                        {"id":"b","label":"A-2"},{"id":"c","label":"A-3","status":""}""",
                ),
            ),
        )
        val statuses = requireNotNull(decoded).selection.map { it.status }
        assertEquals(listOf("blocked", null, null), statuses)
    }

    private fun holder(
        events: Set<String> = emptySet(),
        onCommand: (String) -> Unit = {},
    ): SeatLayerPickerStateHolder {
        val holder = SeatLayerPickerStateHolder(SeatLayerConfiguration(event = "ev"))
        val profile = holder.bridgeProfile
        holder.beginLoading()
        holder.connect(
            SeatLayerPickerCommandTransport { command, _ ->
                onCommand(command)
                null
            },
            BundleInfo(
                bundle = "test",
                protocolRange = profile.protocolRange,
                capabilities = profile.requiredCapabilities.toList(),
                events = (profile.requiredEvents + events).toList(),
                commands = profile.requiredCommands.toList(),
            ),
        )
        holder.markReady(
            ReadyInfo(
                protocolRevision = 2,
                mode = EventMode.Live,
                transport = TransportName.Android,
                eventKey = "ev",
            ),
        )
        return holder
    }

    private companion object {
        fun snapshot(
            revision: Int,
            sessionId: String = "s",
            seats: String = "",
            hold: Boolean = false,
        ): String =
            """{"schema":"$SEATLAYER_PICKER_SNAPSHOT_SCHEMA","sessionId":"$sessionId",
                "revision":$revision,"event":{"key":"ev"},"hold":{"active":$hold},
                "selection":{"seats":[$seats]}}"""

        /** A table for two to six guests that is selected, with its line in the cart. */
        fun withTable(revision: Int): String =
            """{"schema":"$SEATLAYER_PICKER_SNAPSHOT_SCHEMA","sessionId":"s","revision":$revision,
                "event":{"key":"ev"},"hold":{"active":false},
                "selection":{"seats":[{"id":"t6","label":"V6","objectType":"table",
                "bookingMode":"variable","minOccupancy":2,"maxOccupancy":6}]},
                "cart":{"currency":"EUR","quantity":2,"items":[{"label":"V6",
                "objectType":"table","unitPrice":50,"currency":"EUR","quantity":2}]}}"""

        fun json(raw: String): JsonElement = bridgeJson.parseToJsonElement(raw)
    }
}
