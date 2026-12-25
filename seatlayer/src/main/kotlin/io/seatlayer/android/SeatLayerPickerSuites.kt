package io.seatlayer.android

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/*
 * Whole suites: a section an event sells as one, all of its seats to one buyer.
 *
 * The page keeps the seats together. A tap takes or gives back all of them, and
 * the picker shows them as one thing: one card, one cart line, one price.
 */

/** The capability under which a page sells a section as one suite. */
internal const val WHOLE_SUITES_CAPABILITY: String = "whole-suites-v1"

/**
 * One whole suite that is chosen or held.
 *
 * The texts are in the page's language and ready to print. [price] is the price
 * of the whole suite: a seat or a cart line of it carries only a part.
 */
public data class SeatLayerPickerSuite(
    val id: String,
    val name: String,
    val guests: Int,
    /** "12 guests". */
    val guestsText: String,
    /** "Whole suite". Takes the place of a ticket type. */
    val kindText: String,
    /** "Rows A–B, seats 1–6", or null on a plan without rows. */
    val placeText: String?,
    /** "Private bar and parking", or null when the organizer wrote nothing. */
    val includedText: String?,
    val addText: String,
    val removeText: String,
    val price: Double,
    val currency: String,
    /** The labels of its seats. */
    val labels: List<String>,
    val seatIds: List<String>,
)

/**
 * The suite a seat or a cart line belongs to.
 *
 * [SeatLayerPickerSnapshot.suites] says the rest of it. For a moment after a tap
 * on a cold page that list can lack the suite a seat already names.
 */
public data class SeatLayerPickerSeatSuite(
    val id: String,
    val name: String,
    /** How many seats the suite has. */
    val seats: Int,
)

/** The suite a seat stands for, with everything the page says of it. */
public fun SeatLayerPickerSnapshot.suiteOf(
    seat: SeatLayerPickerSelectedSeat,
): SeatLayerPickerSuite? = seat.suite?.let { named -> suites.firstOrNull { it.id == named.id } }

internal fun decodePickerSuite(value: JsonElement): SeatLayerPickerSuite? {
    val root = value as? JsonObject ?: return null
    return SeatLayerPickerSuite(
        id = root.text("id") ?: return null,
        name = root.text("name") ?: return null,
        guests = exactPickerInteger(root["guests"])?.takeIf { it > 0 } ?: return null,
        guestsText = root.text("guestsText") ?: return null,
        kindText = root.text("kindText") ?: return null,
        placeText = root.text("placeText"),
        includedText = root.text("includedText"),
        addText = root.text("addText") ?: return null,
        removeText = root.text("removeText") ?: return null,
        price = finitePickerDouble(root["price"]) ?: return null,
        currency = root.text("currency") ?: return null,
        labels = uniquePickerStrings(root["labels"]),
        seatIds = uniquePickerStrings(root["seatIds"]),
    )
}

internal fun decodePickerSeatSuite(value: JsonElement?): SeatLayerPickerSeatSuite? {
    val root = value as? JsonObject ?: return null
    val id = root.text("id") ?: return null
    return SeatLayerPickerSeatSuite(
        id = id,
        name = root.text("name") ?: id,
        seats = exactPickerInteger(root["seats"])?.coerceAtLeast(0) ?: 0,
    )
}

private fun JsonObject.text(name: String): String? =
    string(name)?.trim()?.takeIf(String::isNotEmpty)

/** Whether [line] is one of the suite [suiteId]'s. */
internal fun SeatLayerPickerCartLine.isOfSuite(suiteId: String?): Boolean =
    suiteId != null && this.suiteId == suiteId

/**
 * What [items] cost, with each suite in [suites] at its own price.
 *
 * A line of a suite carries a part of the price, so the parts are never added up
 * where the page has said the whole.
 */
internal fun pickerCartTotal(
    items: List<SeatLayerPickerCartLine>,
    suites: List<SeatLayerPickerSuite>,
): Double {
    val prices = suites.associate { it.id to it.price }
    val priced = items.mapNotNullTo(mutableSetOf<String>()) { line ->
        line.suiteId?.takeIf(prices::containsKey)
    }
    return priced.sumOf(prices::getValue) + items
        .filterNot { it.suiteId in priced }
        .sumOf { it.unitPrice * it.quantity.coerceAtLeast(1) }
}

/**
 * This snapshot without what its page has not said it speaks.
 *
 * A field that came without its capability is one this build may misread.
 */
internal fun SeatLayerPickerSnapshot.spokenWith(
    supports: (String) -> Boolean,
): SeatLayerPickerSnapshot {
    val alone = if (supports(SEATS_TOGETHER_CAPABILITY)) this else copy(together = null)
    val lined = if (supports(WAITING_LINE_CAPABILITY)) alone else alone.copy(line = null)
    val heard = if (supports(TICKET_OFFER_CAPABILITY)) lined else lined.withoutOffers()
    if (supports(WHOLE_SUITES_CAPABILITY)) return heard
    return heard.copy(
        selection = selection.map { it.copy(suite = null) },
        cartLines = cartLines.map { it.copy(suiteId = null, suite = null) },
        suites = emptyList(),
        cartCountText = null,
    )
}
