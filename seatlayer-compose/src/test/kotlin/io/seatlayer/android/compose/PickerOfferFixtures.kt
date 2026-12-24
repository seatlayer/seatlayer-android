package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPriceOffer
import io.seatlayer.android.SeatLayerTicketOffer

/*
 * One event with a ticket offer on its Standard price: 60 in the place of 75.
 */

internal const val OFFER_LINE: String = "USD 60.00 · 12 available · 2d 5h left"
internal const val OFFER_DETAIL: String = "Seats at this price are limited. The offer ends on 20 May."
internal const val OFFER_INFO: String = "How the Early bird offer works"

/** The offer as a page writes it. */
internal fun evidenceOffer(line: String = OFFER_LINE): SeatLayerTicketOffer = SeatLayerTicketOffer(
    name = "Early bird",
    earlyBird = true,
    kicker = "Current ticket offer",
    line = line,
    detail = OFFER_DETAIL,
    detailLabel = OFFER_INFO,
)

/** An offer on some ticket types only. */
internal fun evidenceOfferOnTypes(): SeatLayerTicketOffer =
    SeatLayerTicketOffer(name = "Members week", line = "2d 5h left")

/** This snapshot while [offer] runs, on the Standard price or on its Adult type alone. */
internal fun SeatLayerPickerSnapshot.withOffer(
    offer: SeatLayerTicketOffer = evidenceOffer(),
    free: Int? = null,
): SeatLayerPickerSnapshot {
    val typesOnly = offer.kicker == null
    fun on(before: Double?) = SeatLayerPriceOffer(offer.name, offer.earlyBird, before)
    val lines = cartLines.map { it.copy(unitPrice = 60.0) }
    return copy(
        offer = offer,
        cartLines = lines,
        cartTotal = lines.sumOf { it.total },
        categories = categories.map { category ->
            if (category.key != "standard") return@map category
            category.copy(
                priceMin = 60.0,
                priceMax = 60.0,
                free = free,
                onOffer = on(75.0.takeUnless { typesOnly }),
                tiers = category.tiers.map { tier ->
                    if (tier.id == "adult") tier.copy(price = 60.0, onOffer = on(75.0)) else tier
                },
            )
        },
    )
}
