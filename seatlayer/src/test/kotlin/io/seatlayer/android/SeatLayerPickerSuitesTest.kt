package io.seatlayer.android

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** `whole-suites-v1`: a section sold as one is one question, one line, one price. */
class SeatLayerPickerSuitesTest {
    private val selected = RecordedPayloads["snapshot-suite-selected"]
    private val empty = selected.revised(
        1,
        "selection" to json("""{"seats":[],"maxSelection":10}"""),
        "cart" to json("""{"currency":"EUR","quantity":0,"total":0,"items":[],"countText":null}"""),
        "suites" to JsonArray(emptyList()),
    )

    @Test
    fun theSnapshotNamesTheSuiteAndEverySeatAndLineOfIt() {
        val snapshot = RecordedPayloads.snapshot("snapshot-suite-selected")
        val suite = snapshot.suites.single()

        assertEquals("stalls-3", suite.id)
        assertEquals("Stalls D", suite.name)
        assertEquals(8, suite.guests)
        assertEquals("8 guests", suite.guestsText)
        assertEquals("Whole suite", suite.kindText)
        assertEquals("Rows D–E, seats 1–4", suite.placeText)
        assertEquals("Private bar and parking", suite.includedText)
        assertEquals("Add suite", suite.addText)
        assertEquals("Remove suite", suite.removeText)
        assertEquals(600.0, suite.price, 0.0)
        assertEquals(8, suite.labels.size)
        assertEquals(8, suite.seatIds.size)
        assertEquals("1 suite · 8 guests", snapshot.cartCountText)
        assertTrue(
            snapshot.selection.all {
                it.suite == SeatLayerPickerSeatSuite("stalls-3", "Stalls D", 8)
            },
        )
        assertTrue(snapshot.cartLines.all { it.suiteId == "stalls-3" })
        assertEquals(suite, snapshot.suiteOf(snapshot.selection.first()))
    }

    @Test
    fun aSuiteWithoutItsPriceOrWordsIsLeftOutAndTheRestStays() {
        val whole = (selected["suites"] as JsonArray).single() as JsonObject
        fun without(key: String) = JsonObject(whole - key)
        val snapshot = decodeSeatLayerPickerSnapshot(
            selected.revised(
                9,
                "suites" to JsonArray(
                    listOf(
                        without("price"),
                        without("addText"),
                        JsonPrimitive("suite"),
                        JsonNull,
                        JsonObject(whole + ("placeText" to JsonNull) + ("includedText" to JsonPrimitive(""))),
                    ),
                ),
            ),
        )

        val suite = requireNotNull(snapshot).suites.single()
        assertNull(suite.placeText)
        assertNull(suite.includedText)
        assertNull(decodePickerSeatSuite(json("""{"name":"Suite 4"}""")))
        assertNull(decodePickerSeatSuite(json(""""Suite 4"""")))
    }

    @Test
    fun oneTapOnASuiteAsksOnceOnItsFirstSeatAndOneAnswerIsForAllOfThem() {
        val page = RecordedPage().ready(empty)
        page.snapshot(selected)

        assertEquals("D-1", page.presentation.candidateSeat?.label)
        assertEquals(SeatLayerPickerCardIntent.Add, page.presentation.cardIntent)

        page.controller.confirmPending()

        assertNull(page.presentation.candidateSeat)
        // The next snapshot asks nothing again.
        page.snapshot(selected.revised(20))
        assertNull(page.presentation.candidateSeat)
    }

    @Test
    fun anOpenSuiteCardKeepsEveryLineThePriceAndTheCountOutOfTheCart() {
        val page = RecordedPage().ready(empty)
        page.snapshot(selected)
        val snapshot = page.controller.snapshot

        assertEquals(8, snapshot?.cartLines?.size)
        assertEquals(0, page.presentation.confirmedCart(snapshot).items.size)
        assertEquals(0.0, page.presentation.confirmedCart(snapshot).totals.total, 0.0)
        assertNull(page.presentation.cartCountText)
        assertFalse(page.controller.canCheckout)

        page.controller.confirmPending()

        val cart = page.presentation.confirmedCart(snapshot)
        assertEquals(8, cart.items.size)
        assertEquals(600.0, cart.totals.total, 0.0)
        assertEquals("1 suite · 8 guests", page.presentation.cartCountText)
        assertTrue(page.controller.canCheckout)
    }

    @Test
    fun aCardForAnotherSeatKeepsTheCountWordsFromBeforeItOpened() {
        val page = RecordedPage().ready(empty)
        page.snapshot(selected)
        page.controller.confirmPending()
        val seat = json(
            """{"id":"s-9","label":"A-9","categoryKey":"stalls","price":75,"currency":"EUR"}""",
        )
        val line = json(
            """{"label":"A-9","seatId":"s-9","unitPrice":75,"currency":"EUR","quantity":1}""",
        )
        page.snapshot(
            selected.revised(
                21,
                "selection" to added(selected, "selection", "seats", seat),
                "cart" to JsonObject(
                    added(selected, "cart", "items", line) +
                        ("countText" to JsonPrimitive("1 suite · 8 guests, 1 ticket")),
                ),
            ),
        )

        assertEquals("A-9", page.presentation.candidateSeat?.label)
        assertEquals("1 suite · 8 guests", page.presentation.cartCountText)
        assertEquals(
            600.0,
            page.presentation.confirmedCart(page.controller.snapshot).totals.total,
            0.0,
        )

        page.controller.confirmPending()

        assertEquals("1 suite · 8 guests, 1 ticket", page.presentation.cartCountText)
        assertEquals(
            675.0,
            page.presentation.confirmedCart(page.controller.snapshot).totals.total,
            0.0,
        )
    }

    @Test
    fun theCountWordsWaitForTheGuestsOfATable() {
        val page = RecordedPage().ready(empty)
        page.snapshot(selected)
        page.controller.confirmPending()
        val table = json("""{"id":"t6","label":"V6","objectType":"table","bookingMode":"variable","maxOccupancy":6}""")
        val counted = JsonObject(
            selected.getValue("cart").jsonObject + ("countText" to JsonPrimitive("1 suite · 8 guests, 1 ticket")),
        )
        page.snapshot(selected.revised(21, "selection" to added(selected, "selection", "seats", table), "cart" to counted))

        assertEquals("V6", page.presentation.pendingTable?.label)
        assertEquals("1 suite · 8 guests", page.presentation.cartCountText)

        page.controller.confirmPendingTable()

        assertEquals("1 suite · 8 guests, 1 ticket", page.presentation.cartCountText)
    }

    @Test
    fun theTotalIsThePagesPriceAndNeverTheSumOfTheSeats() {
        val snapshot = RecordedPayloads.snapshot("snapshot-suite-selected")
        val priced = snapshot.suites.map { it.copy(price = 4_800.0) }

        assertEquals(
            4_800.0,
            SeatLayerPickerProjections.confirmedCart(snapshot.cartLines, null, priced).totals.total,
            0.0,
        )
    }

    @Test
    fun cancellingANewSuiteSendsOneCommandForOneOfItsSeats() = runTest {
        val page = RecordedPage().ready(empty)
        page.snapshot(selected)

        assertTrue(page.controller.cancelPending())

        val (command, payload) = page.commands.single()
        assertEquals("picker.deselectObjects", command)
        assertEquals(json("""{"objects":["D-1"]}"""), payload)
        assertNull(page.presentation.candidateSeat)
    }

    @Test
    fun aSuiteHasNoTicketTypeToChoose() = runTest {
        val page = RecordedPage().ready(empty)
        val seats = ((selected["selection"] as JsonObject)["seats"] as JsonArray).map { seat ->
            JsonObject(
                (seat as JsonObject) +
                    ("tiers" to json("""[{"id":"adult","name":"Adult","price":75}]""")),
            )
        }
        page.snapshot(
            selected.revised(22, "selection" to JsonObject(mapOf("seats" to JsonArray(seats)))),
        )

        // Nor does a type the seat names, and none of its seats offers, stop it.
        assertTrue(page.controller.confirmPending("adult-early"))

        assertTrue(page.commands.isEmpty())
        assertNull(page.presentation.candidateSeat)
    }

    @Test
    fun aSecondTapOnAHeldSuiteAsksToGiveItBack() {
        val held = RecordedPayloads["snapshot-suite-held"]
        val page = RecordedPage().ready(held)
        assertNull(page.presentation.candidateSeat)
        assertEquals("1 suite · 8 guests", page.presentation.cartCountText)

        val seat = ((held["selection"] as JsonObject)["seats"] as JsonArray)[2]
        page.event("seat.retap", JsonObject(mapOf("seat" to seat)))

        val asked = requireNotNull(page.presentation.seatAwaitingRemoval)
        assertEquals("Remove suite", page.controller.snapshot?.suiteOf(asked)?.removeText)
        // The suite is still the buyer's until the card is answered.
        assertEquals(8, page.presentation.confirmedCart(page.controller.snapshot).items.size)
        assertEquals("1 suite · 8 guests", page.presentation.cartCountText)
    }

    @Test
    fun aSeatCanNameASuiteTheListDoesNotHaveYet() {
        val page = RecordedPage().ready(empty)
        page.snapshot(selected.revised(23, "suites" to JsonArray(emptyList())))
        val seat = requireNotNull(page.presentation.candidateSeat)

        assertEquals("Stalls D", seat.suite?.name)
        assertEquals(8, seat.suite?.seats)
        assertNull(page.controller.snapshot?.suiteOf(seat))
        assertEquals(0, page.presentation.confirmedCart(page.controller.snapshot).items.size)
    }

    @Test
    fun theHandoffKeepsOneLineASeatEachWithItsSuite() {
        val handoff = requireNotNull(
            decodeSeatLayerPickerCheckoutHandoff(RecordedPayloads["res-continue-suite"]["handoff"]),
        )

        assertEquals(8, handoff.lineItems.size)
        assertEquals(1440.0, handoff.total, 0.0)
        handoff.lineItems.forEach { line ->
            assertEquals(SeatLayerPickerSeatSuite("stalls-3", "Stalls D", 8), line.suite)
            assertEquals("stalls-3", line.suiteId)
            assertEquals(180.0, line.unitPrice, 0.0)
        }
    }

    @Test
    fun aPageThatDoesNotNameTheCapabilitySellsSeats() {
        val page = RecordedPage(capabilities = emptySet()).ready(empty)
        page.snapshot(selected)
        val snapshot = requireNotNull(page.controller.snapshot)

        assertEquals("E-4", page.presentation.candidateSeat?.label)
        assertEquals(7, page.presentation.confirmedCart(snapshot).items.size)
        assertTrue(snapshot.suites.isEmpty())
        assertNull(snapshot.cartCountText)
        assertTrue(snapshot.selection.none { it.suite != null })
        assertTrue(snapshot.cartLines.none { it.suiteId != null || it.suite != null })
        assertNotNull(snapshot.raw)
    }

    private fun added(
        root: JsonObject,
        part: String,
        list: String,
        entry: JsonElement,
    ): JsonObject {
        val node = root[part] as JsonObject
        return JsonObject(node + (list to JsonArray(node[list] as JsonArray + entry)))
    }
}
