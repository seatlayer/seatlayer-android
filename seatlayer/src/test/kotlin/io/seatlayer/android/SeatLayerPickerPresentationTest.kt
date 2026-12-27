package io.seatlayer.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeatLayerPickerPresentationTest {
    @Test
    fun `confirmed cart removes the exact addressed pending line and label fallback`() {
        val lines = listOf(
            line("one", "same", "seat-1", 25.0),
            line("two", "same", "seat-2", 30.0),
            line("three", "same", null, 20.0),
            line("four", "other", null, 15.0),
        )
        val projection = SeatLayerPickerProjections.confirmedCart(
            items = lines,
            pending = seat(id = "seat-2", label = "same"),
        )

        assertEquals(listOf("one", "four"), projection.items.map { it.lineKey })
        assertEquals(2, projection.totals.quantity)
        assertEquals(40.0, projection.totals.total, 0.0)
        assertEquals("EUR", projection.totals.currency)
    }

    @Test
    fun `mixed currencies never claim one aggregate currency`() {
        val totals = SeatLayerPickerProjections.totals(
            listOf(
                line("ga", "GA", null, 12.0, quantity = 3, currency = "EUR"),
                line("table", "Table 1", null, 20.0, quantity = 4, currency = "USD"),
            ),
        )

        assertEquals(7, totals.quantity)
        assertEquals(116.0, totals.total, 0.0)
        assertNull(totals.currency)
        assertTrue(totals.hasMixedCurrencies)
    }

    @Test
    fun `seat labels never invent a range across gaps`() {
        assertEquals(
            "1, 2, 4 +2",
            SeatLayerPickerProjections.seatRunLabel(listOf("1", "2", "4", "5", "6")),
        )
    }

    @Test
    fun `undo requires its window the same session and continued absence`() {
        assertTrue(
            SeatLayerPickerProjections.canUndoRemoval(
                SeatLayerPickerRemovalPhase.UndoWindow,
                sameSession = true,
                stillAbsent = true,
            ),
        )
        assertFalse(
            SeatLayerPickerProjections.canUndoRemoval(
                SeatLayerPickerRemovalPhase.AwaitingRemove,
                sameSession = true,
                stillAbsent = true,
            ),
        )
        assertFalse(
            SeatLayerPickerProjections.canUndoRemoval(
                SeatLayerPickerRemovalPhase.UndoWindow,
                sameSession = false,
                stillAbsent = true,
            ),
        )
        assertFalse(
            SeatLayerPickerProjections.canUndoRemoval(
                SeatLayerPickerRemovalPhase.UndoWindow,
                sameSession = true,
                stillAbsent = false,
            ),
        )
    }

    @Test
    fun `back ladder selects exactly the top presentation layer`() {
        val pending = seat(id = "seat-2", label = "A-2")
        val ga = SeatLayerPickerGeneralAdmissionArea(
            id = "ga",
            label = "Standing",
            capacity = null,
            available = 20,
            categoryKey = null,
            price = null,
            currency = null,
            tiers = emptyList(),
        )
        val section = snapshot(map = """{"focusedSectionId":"section-a"}""")
        val venue3D = snapshot(map = """{"buyerView":"venue3d"}""")
        val uninitializedSeats = snapshot(map = """{"rung":"seats"}""")
        val navigableSeats = snapshot(
            map = """{"rung":"seats"}""",
            catalog =
                """{"categories":[{"key":"live","available":1,"notForSale":false}]}""",
        )

        assertEquals(
            SeatLayerPickerBackStep.Prompt,
            SeatLayerPickerPresentationState(
                activePrompt = SeatLayerPickerPrompt.GeneralAdmission(ga),
                cartExpanded = true,
                candidateSeat = pending,
            ).nextBackStep(section),
        )
        assertEquals(
            SeatLayerPickerBackStep.Cart,
            SeatLayerPickerPresentationState(
                cartExpanded = true,
                candidateSeat = pending,
            ).nextBackStep(section),
        )
        assertEquals(
            SeatLayerPickerBackStep.Confirmation,
            SeatLayerPickerPresentationState(candidateSeat = pending).nextBackStep(section),
        )
        assertEquals(
            SeatLayerPickerBackStep.Section,
            SeatLayerPickerPresentationState().nextBackStep(section),
        )
        assertEquals(
            SeatLayerPickerBackStep.Venue3D,
            SeatLayerPickerPresentationState().nextBackStep(venue3D),
        )
        assertEquals(
            SeatLayerPickerBackStep.Close,
            SeatLayerPickerPresentationState().nextBackStep(uninitializedSeats),
        )
        assertEquals(
            SeatLayerPickerBackStep.Section,
            SeatLayerPickerPresentationState().nextBackStep(navigableSeats),
        )
        for ((atFit, step) in listOf(
            true to SeatLayerPickerBackStep.Close,
            false to SeatLayerPickerBackStep.Section,
        )) {
            val smallHall = snapshot(
                map = """{"rung":"seats","canZoomOut":true,"atVenueFit":$atFit}""",
                catalog = """{"categories":[{"key":"live","available":1,"notForSale":false}]}""",
            )
            assertEquals(step, SeatLayerPickerPresentationState().nextBackStep(smallHall))
        }
        assertEquals(
            SeatLayerPickerBackStep.Close,
            SeatLayerPickerPresentationState().nextBackStep(snapshot()),
        )
        // The card goes before the view it stands over.
        assertEquals(
            SeatLayerPickerBackStep.Confirmation,
            SeatLayerPickerPresentationState(candidateSeat = pending).nextBackStep(venue3D),
        )
        val view = SeatLayerSeatView(
            seatId = "seat-2",
            title = "A-2",
            caption = null,
            badge = null,
            real = true,
            generated = false,
            dragHint = null,
        )
        assertEquals(
            SeatLayerPickerBackStep.Panorama,
            SeatLayerPickerPresentationState(candidateSeat = pending).nextBackStep(venue3D, view),
        )
        // The view opens from the card about a table, also from the one over the open cart.
        val table = SeatLayerPickerPresentationState(
            pendingTable = pending,
            activePrompt = SeatLayerPickerPrompt.Table(pending),
            cartExpanded = true,
        )
        assertEquals(SeatLayerPickerBackStep.Panorama, table.nextBackStep(section, view))
        assertEquals(SeatLayerPickerBackStep.Prompt, table.nextBackStep(section))
        val inCart = SeatLayerPickerPresentationState(
            candidateSeat = pending,
            cardIntent = SeatLayerPickerCardIntent.Remove,
            cartExpanded = true,
        )
        assertEquals(SeatLayerPickerBackStep.Panorama, inCart.nextBackStep(section, view))
        assertEquals(SeatLayerPickerBackStep.Confirmation, inCart.nextBackStep(section))
    }

    @Test
    fun `empty state requires affirmative inventory evidence`() {
        assertFalse(SeatLayerPickerProjections.isProvenEmpty(snapshot()))
        assertTrue(
            SeatLayerPickerProjections.isProvenEmpty(
                snapshot(event = """{"key":"ev","salesClosed":true}"""),
            ),
        )
        assertTrue(
            SeatLayerPickerProjections.isProvenEmpty(
                snapshot(
                    catalog =
                        """{"categories":[{"key":"sold","available":0,"notForSale":true}]}""",
                ),
            ),
        )
        assertFalse(
            SeatLayerPickerProjections.isProvenEmpty(
                snapshot(
                    catalog =
                        """{"categories":[{"key":"live","available":1,"notForSale":false}]}""",
                ),
            ),
        )
    }

    @Test
    fun `a host owned hold that came back from checkout stops gating the cart`() {
        val held = heldSnapshot()
        val inCheckout = SeatLayerPickerPresentationState(
            checkoutHandoff = handoff(),
        )
        // On the way OUT the gate is right: the cart belongs to the checkout.
        assertFalse(inCheckout.canMutateCart(held))
        assertFalse(inCheckout.canCheckout(held, ready = true, readOnly = false))

        // On the way BACK nothing inside the picker ever answers the handoff,
        // so without the excuse Continue is dead for the rest of the session.
        val resumed = inCheckout.copy(resumeAfterCheckout = true)
        assertTrue(resumed.canMutateCart(held))
        assertTrue(resumed.canCheckout(held, ready = true, readOnly = false))
        assertFalse(resumed.checkoutHoldsTheCart)
    }

    @Test
    fun `a seat tapped after the checkout came back still raises its card`() {
        val held = heldSnapshot()
        val resumed = SeatLayerPickerPresentationState(
            checkoutHandoff = handoff(),
            resumeAfterCheckout = true,
            candidateSeat = seat(id = "seat-9", label = "same"),
        )
        // The card is the only question on the screen while it is up, so
        // Continue waits for it — but the seat is asked about, not swallowed.
        assertEquals("seat-9", resumed.candidateSeat?.id)
        assertFalse(resumed.canCheckout(held, ready = true, readOnly = false))
        assertTrue(resumed.copy(candidateSeat = null).canCheckout(held, true, readOnly = false))
    }

    @Test
    fun `undo matches the ticket, never the row scoped line key`() {
        // Two seats of one row share the runtime's `lineKey`, so matching on it
        // reports the removed seat as still in the cart and never offers undo.
        val removed = line("row_102-A", "102-A-1", "seat-1", 25.0)
        val neighbour = line("row_102-A", "102-A-2", "seat-2", 25.0)
        assertFalse(SeatLayerPickerProjections.sameTicket(removed, neighbour))
        assertEquals(removed.lineKey, neighbour.lineKey)
    }

    private fun handoff(): SeatLayerPickerCheckoutHandoff = SeatLayerPickerCheckoutHandoff(
        holdId = "hold-1",
        expiresAt = 0.0,
        currency = "EUR",
        lineItems = emptyList(),
        total = 25.0,
    )

    /** A snapshot whose hold the HOST owns, with one line in the cart. */
    private fun heldSnapshot(): SeatLayerPickerSnapshot = decodeSeatLayerPickerSnapshot(
        bridgeJson.parseToJsonElement(
            """
            {
              "schema":"$SEATLAYER_PICKER_SNAPSHOT_SCHEMA",
              "sessionId":"session-a",
              "revision":1,
              "event":{"key":"ev"},
              "map":{},
              "catalog":{},
              "hold":{"active":true,"ownership":"host"},
              "cart":{
                "items":[
                  {"label":"A-1","objectId":"seat-1","seatId":"seat-1",
                   "lineKey":"row_102-A","unitPrice":25.0,"currency":"EUR","quantity":1}
                ]
              }
            }
            """.trimIndent(),
        ),
    )!!

    private fun line(
        key: String,
        label: String,
        seatId: String?,
        price: Double,
        quantity: Int = 1,
        currency: String = "EUR",
        seatNumber: String? = null,
    ): SeatLayerPickerCartLine = SeatLayerPickerCartLine(
        lineKey = key,
        label = label,
        displayLabel = null,
        displayType = null,
        objectId = "object-$key",
        objectType = "seat",
        categoryKey = "standard",
        tierId = null,
        unitPrice = price,
        currency = currency,
        quantity = quantity,
        seatId = seatId,
        sectionLabel = "Gallery",
        rowLabel = "A",
        seatNumber = seatNumber,
    )

    private fun seat(id: String, label: String): SeatLayerPickerSelectedSeat =
        SeatLayerPickerSelectedSeat(
            id = id,
            label = label,
            displayLabel = null,
            displayType = null,
            objectId = "row-a",
            objectType = "seat",
            bookingMode = null,
            sectionLabel = "Gallery",
            rowLabel = "A",
            seatNumber = "2",
            categoryKey = "standard",
            price = 30.0,
            currency = "EUR",
            tiers = emptyList(),
            tierId = null,
            accessibility = emptyList(),
            wheelchairSpaceType = null,
            quantity = null,
            capacity = null,
            minOccupancy = null,
            maxOccupancy = null,
        )

    private fun snapshot(
        event: String = """{"key":"ev"}""",
        map: String = "{}",
        catalog: String = "{}",
    ): SeatLayerPickerSnapshot = decodeSeatLayerPickerSnapshot(
        bridgeJson.parseToJsonElement(
            """
            {
              "schema":"$SEATLAYER_PICKER_SNAPSHOT_SCHEMA",
              "sessionId":"session-a",
              "revision":1,
              "event":$event,
              "map":$map,
              "catalog":$catalog
            }
            """.trimIndent(),
        ),
    )!!
}
