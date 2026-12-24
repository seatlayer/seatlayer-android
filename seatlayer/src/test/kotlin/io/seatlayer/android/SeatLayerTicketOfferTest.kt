package io.seatlayer.android

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** `ticket-offer-v1`: the page says the offer and names the prices it sets. */
class SeatLayerTicketOfferTest {
    private val page = RecordedPayloads["snapshot-suite-held"].revised(
        1,
        "offer" to json(
            """{"running":true,"earlyBird":true,"name":"Early bird",
                "kicker":"Current ticket offer","line":"€60 · 12 available · 2d 5h left",
                "detail":"Seats at this price are limited.",
                "detailLabel":"How the Early bird offer works"}""",
        ),
        "catalog" to json(
            """{"categories":[
                {"key":"standard","label":"Standard","price":60,
                 "onOffer":{"name":"Early bird","earlyBird":true,"previousPrice":75},
                 "tiers":[
                   {"id":"adult","name":"Adult","price":60,
                    "onOffer":{"name":"Early bird","earlyBird":true,"previousPrice":80}},
                   {"id":"child","name":"Child","price":30}]},
                {"key":"members","label":"Members","price":40,
                 "onOffer":{"name":"Members week","earlyBird":false,"previousPrice":null}},
                {"key":"balcony","label":"Balcony","price":40}]}""",
        ),
    )

    @Test
    fun theOfferIsReadWithItsWordsItsMarkAndItsPrices() {
        val snapshot = requireNotNull(decodeSeatLayerPickerSnapshot(page))

        assertEquals(
            SeatLayerTicketOffer(
                name = "Early bird",
                running = true,
                earlyBird = true,
                kicker = "Current ticket offer",
                line = "€60 · 12 available · 2d 5h left",
                detail = "Seats at this price are limited.",
                detailLabel = "How the Early bird offer works",
            ),
            snapshot.offer,
        )
        val (standard, members, balcony) = snapshot.categories
        assertEquals(SeatLayerPriceOffer("Early bird", true, 75.0), standard.onOffer)
        assertEquals(SeatLayerPriceOffer("Early bird", true, 80.0), standard.tiers.first().onOffer)
        assertNull(standard.tiers.last().onOffer)
        assertEquals(SeatLayerPriceOffer("Members week"), members.onOffer)
        assertNull(balcony.onOffer)
    }

    @Test
    fun anOlderPageAndAValueThatMakesNoSenseHaveNoOffer() {
        assertNull(RecordedPayloads.snapshot("snapshot-suite-held").offer)
        assertNull(decodeSeatLayerTicketOffer(null))
        assertNull(decodeSeatLayerTicketOffer(JsonNull))
        assertNull(decodeSeatLayerTicketOffer(json(""""soon"""")))
        assertNull(decodeSeatLayerTicketOffer(json("""{"line":"2d 5h left"}""")))
        assertNull(decodeSeatLayerTicketOffer(json("""{"name":"  "}""")))
        assertNull(decodeSeatLayerPriceOffer(json(""""Early bird"""")))
        assertEquals(
            SeatLayerPriceOffer(),
            decodeSeatLayerPriceOffer(json("""{"name":"","previousPrice":"75"}""")),
        )
    }

    @Test
    fun aMissingWordLeavesTheRestOfTheOffer() {
        assertEquals(
            SeatLayerTicketOffer(name = "Spring"),
            decodeSeatLayerTicketOffer(
                json("""{"name":" Spring ","running":"yes","line":4,"kicker":"","detail":null}"""),
            ),
        )
        assertEquals(
            false,
            decodeSeatLayerTicketOffer(json("""{"name":"Spring","running":false}"""))?.running,
        )
    }

    @Test
    fun aPriceNamesItsOfferByCategoryAndByTicketType() {
        val snapshot = requireNotNull(decodeSeatLayerPickerSnapshot(page))

        assertEquals(75.0, snapshot.priceOfferOf("standard")?.previousPrice)
        assertEquals(80.0, snapshot.priceOfferOf("standard", "adult")?.previousPrice)
        assertNull(snapshot.priceOfferOf("standard", "child"))
        // A ticket type the page does not list has its category's price.
        assertEquals(75.0, snapshot.priceOfferOf("standard", "student")?.previousPrice)
        assertNull(snapshot.priceOfferOf("balcony"))
        assertNull(snapshot.priceOfferOf("boxes"))
        assertNull(snapshot.priceOfferOf(null))
    }

    @Test
    fun aPageThatDoesNotNameTheCapabilityHasNoOffer() {
        val silent = RecordedPage(capabilities = emptySet()).ready(page).controller.snapshot
        assertNull(silent?.offer)
        assertTrue(silent!!.categories.all { it.onOffer == null })
        assertTrue(silent.categories.flatMap { it.tiers }.all { it.onOffer == null })

        val heard = RecordedPage(capabilities = setOf(TICKET_OFFER_CAPABILITY)).ready(page)
        assertEquals("Early bird", heard.controller.snapshot?.offer?.name)
        assertNotNull(heard.controller.snapshot?.priceOfferOf("standard", "adult"))
    }

    @Test
    fun theOfferEndsWithASnapshotThatHasNone() {
        val open = RecordedPage(capabilities = setOf(TICKET_OFFER_CAPABILITY)).ready(page)

        open.snapshot(JsonObject(page.revised(2) + ("offer" to JsonNull)))

        assertNull(open.controller.snapshot?.offer)
    }
}
