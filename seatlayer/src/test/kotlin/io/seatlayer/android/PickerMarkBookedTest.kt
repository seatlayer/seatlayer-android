package io.seatlayer.android

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PickerMarkBookedTest {
    private val start = RecordedPayloads["snapshot-line-before"]
    private val held = start.revised(8, "hold" to json("""{"active":true}"""))
    private val gone = start.revised(9, "hold" to json("""{"active":false}"""))
    private val handoff = requireNotNull(
        decodeSeatLayerPickerCheckoutHandoff(
            json("""{"holdId":"hold-9","expiresAt":1,"currency":"EUR","total":55.0,"lineItems":[]}"""),
        ),
    )

    private fun page(
        answer: String,
        capabilities: Set<String> = setOf(MARK_BOOKED_CAPABILITY),
    ) = RecordedPage(capabilities) { command, _ ->
        if (command == MARK_BOOKED_COMMAND) RecordedPage.Answer.Res(json(answer)) else null
    }.ready(start).apply {
        snapshot(held)
        holder.setCheckoutHandoff(handoff)
    }

    private val RecordedPage.booked get() = holder.state.value.presentation.bookedHandoff

    @Test
    fun aHoldThatOnlyLeavesTheMapIsNoSale() {
        val page = page("{}")

        page.snapshot(gone)

        assertNull(page.booked)
    }

    @Test
    fun theHoldTheServerBookedIsToldOnce() = runTest {
        val page = page("""{"booked":true,"status":"booked","holdId":"hold-9","revision":8}""")
        assertTrue(page.controller.supportsMarkBooked)

        assertTrue(page.controller.markBooked("hold-9"))
        assertEquals("hold-9", page.booked?.holdId)
        assertEquals("hold-9", page.commands.single().second?.string("holdId"))

        page.snapshot(gone)
        assertEquals("hold-9", page.booked?.holdId)
        page.controller.dismissBookedOverlay()

        // A late webhook, over the cart the buyer has started since.
        assertTrue(page.controller.markBooked("hold-9"))
        page.snapshot(gone.revised(10))
        assertNull(page.booked)
    }

    @Test
    fun withoutANameItIsTheHoldHandedToCheckout() = runTest {
        val page = page("""{"booked":true,"status":"booked"}""")

        assertTrue(page.controller.markBooked())

        assertFalse("holdId" in page.commands.single().second.orEmpty())
        assertEquals("hold-9", page.booked?.holdId)
    }

    @Test
    fun aBookingInsideTheCheckoutCallbackIsToldWhenItReturns() = runTest {
        val page = RecordedPage(setOf(MARK_BOOKED_CAPABILITY)) { _, _ ->
            RecordedPage.Answer.Res(json("""{"booked":true,"holdId":"hold-9"}"""))
        }.ready(start)

        page.controller.markBooked("hold-9")
        assertNull(page.booked)

        page.holder.setCheckoutHandoff(handoff)
        assertEquals("hold-9", page.booked?.holdId)
    }

    @Test
    fun anotherHoldAndAnOlderPageChangeNothing() = runTest {
        val other = page("""{"booked":false,"status":"different_hold","revision":8}""")
        assertFalse(other.controller.markBooked("hold-1"))
        assertNull(other.booked)

        val older = page("""{"booked":true}""", capabilities = emptySet())
        assertFalse(older.controller.markBooked())
        assertTrue(older.commands.isEmpty())
        // There a hold gone without an expiry is still taken for a sale, once.
        older.snapshot(gone)
        assertEquals("hold-9", older.booked?.holdId)
        older.controller.dismissBookedOverlay()
        older.snapshot(gone.revised(10))
        assertNull(older.booked)
    }

    @Test
    fun aLiveHoldPutsTheBookedScreenAway() = runTest {
        val page = page("""{"booked":true,"holdId":"hold-9"}""")
        page.controller.markBooked()

        page.snapshot(held.revised(12))

        assertNull(page.booked)
    }
}
