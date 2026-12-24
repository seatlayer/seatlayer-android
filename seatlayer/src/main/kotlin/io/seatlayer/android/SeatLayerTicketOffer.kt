package io.seatlayer.android

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/*
 * An event's ticket offer, as the page reports it.
 *
 * The page reads the offer, counts it down and says it in the buyer's language.
 * The picker prints those words as they are.
 */

/** The capability under which a page reports its ticket offers. */
internal const val TICKET_OFFER_CAPABILITY: String = "ticket-offer-v1"

/** The ticket offer that runs, or the next one, in the page's words. */
public data class SeatLayerTicketOffer(
    /** The offer's name, "Early bird". */
    val name: String,
    /** Whether the offer runs now. False for one that starts later. */
    val running: Boolean = true,
    /** Whether the organizer calls it an early bird: its own mark and colour. */
    val earlyBird: Boolean = false,
    /**
     * What stands over the name, "Current ticket offer". Null for an offer on
     * some ticket types only, which says its name and its end.
     */
    val kicker: String? = null,
    /**
     * Its facts in one line, "€60 · 12 available · 2d 5h left"; empty without
     * any. While it counts down, a new snapshot comes with each minute.
     */
    val line: String = "",
    /** How the offer works, for a press on the "i"; null where [kicker] is. */
    val detail: String? = null,
    /** The name of that "i" for a screen reader; null where [detail] is. */
    val detailLabel: String? = null,
)

/** A price that a ticket offer sets. There only while an offer sets the price. */
public data class SeatLayerPriceOffer(
    /** The offer's name, "Early bird"; null where the organizer gave it none. */
    val name: String? = null,
    /** Whether the organizer calls it an early bird, which has its own mark. */
    val earlyBird: Boolean = false,
    /**
     * The price before the offer, to strike through beside the price now.
     *
     * Null where it was not higher, and on a category whose ticket types alone
     * are on offer: each of those has its own.
     */
    val previousPrice: Double? = null,
)

/**
 * The offer that sets the price of the category [categoryKey], or of its ticket
 * type [tierId]; null where the price is not on offer.
 */
public fun SeatLayerPickerSnapshot.priceOfferOf(
    categoryKey: String?,
    tierId: String? = null,
): SeatLayerPriceOffer? {
    val category = categories.firstOrNull { it.key == categoryKey } ?: return null
    val tier = category.tiers.firstOrNull { it.id == tierId }
    return if (tier != null) tier.onOffer else category.onOffer
}

/** `snapshot.offer`, or null for no offer and for one without a name. */
internal fun decodeSeatLayerTicketOffer(value: JsonElement?): SeatLayerTicketOffer? {
    val root = value as? JsonObject ?: return null
    return SeatLayerTicketOffer(
        name = root.words("name") ?: return null,
        running = root.boolean("running") ?: true,
        earlyBird = root.boolean("earlyBird") ?: false,
        kicker = root.words("kicker"),
        line = root.words("line").orEmpty(),
        detail = root.words("detail"),
        detailLabel = root.words("detailLabel"),
    )
}

/** `onOffer` of a category or a ticket type, or null for a price that is not on offer. */
internal fun decodeSeatLayerPriceOffer(value: JsonElement?): SeatLayerPriceOffer? {
    val root = value as? JsonObject ?: return null
    return SeatLayerPriceOffer(
        name = root.words("name"),
        earlyBird = root.boolean("earlyBird") ?: false,
        previousPrice = finitePickerDouble(root["previousPrice"]),
    )
}

internal fun SeatLayerPickerSnapshot.withoutOffers(): SeatLayerPickerSnapshot = copy(
    categories = categories.map { category ->
        category.copy(
            tiers = category.tiers.map { it.copy(onOffer = null) },
            onOffer = null,
        )
    },
    offer = null,
)
