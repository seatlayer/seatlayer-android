package io.seatlayer.android

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PickerHostPricingTest {
    private val snapshot = RecordedPayloads["snapshot-line-before"]
    private val pricing = SeatLayerHostPricing(
        categories = mapOf(
            "stalls" to SeatLayerHostPrice(45.0, mapOf("child" to 20.0)),
            "balcony" to SeatLayerHostPrice(30.0),
            "silent" to SeatLayerHostPrice(),
        ),
        objects = mapOf(
            "A-12" to SeatLayerHostPrice(60.0),
            // A seat has no base price beside its ticket types.
            "A-13" to SeatLayerHostPrice(99.0, mapOf("adult" to 60.0, "odd" to Double.NaN)),
        ),
    )
    private val wire = json(
        """{"prices":{"stalls":{"base":45.0,"tiers":{"child":20.0}},"balcony":30.0},
            "objects":{"A-12":60.0,"A-13":{"tiers":{"adult":60.0}}}}""",
    )

    @Test
    fun thePricesTravelInThePagesOwnShape() {
        assertEquals(wire, pricing.toBridge())
        assertNull(SeatLayerHostPricing().toBridge())
        assertNull(SeatLayerHostPricing(mapOf("stalls" to SeatLayerHostPrice())).toBridge())
    }

    @Test
    fun newPricesAreOneCommandAndNullGivesTheChartsBack() = runTest {
        val page = RecordedPage(capabilities = setOf(HOST_PRICING_CAPABILITY)).ready(snapshot)
        assertTrue(page.controller.supportsHostPricing)

        page.controller.setPricing(pricing)
        page.controller.setPricing(null)

        assertEquals(
            listOf(SET_PRICING_COMMAND to wire, SET_PRICING_COMMAND to json("null")),
            page.commands.map { (command, payload) -> command to payload?.get("pricing") },
        )
    }

    @Test
    fun aPageThatDoesNotNameTheCapabilityKeepsTheChartsPrices() = runTest {
        val page = RecordedPage(capabilities = emptySet()).ready(snapshot)

        page.controller.setPricing(pricing)

        assertFalse(page.controller.supportsHostPricing)
        assertTrue(page.commands.isEmpty())
    }

    @Test
    fun aPageOpensWithThePricesSetLast() = runTest {
        val holder = SeatLayerPickerStateHolder(
            SeatLayerConfiguration(event = "ev_demo"),
            SeatLayerPickerBehavior(pricing = pricing),
        )
        fun opensWith(capability: String) = holder.bridgeProfile.initPayload(
            configuration = holder.configuration,
            bundle = decodeBundle(json("""{"capabilities":["$capability"]}""")),
            pricing = holder.hostPricing,
        ).objectValue("config")?.get("pricing")

        assertEquals(wire, opensWith(HOST_PRICING_CAPABILITY))
        assertNull(opensWith("some-other-v1"))

        // Told before the page is there: kept for it.
        holder.controller.setPricing(SeatLayerHostPricing(mapOf("stalls" to SeatLayerHostPrice(5.0))))
        assertEquals(json("""{"prices":{"stalls":5.0}}"""), opensWith(HOST_PRICING_CAPABILITY))
    }
}
