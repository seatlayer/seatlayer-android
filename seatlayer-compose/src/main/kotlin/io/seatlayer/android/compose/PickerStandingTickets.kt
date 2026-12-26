package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerPickerCartLine

/*
 * Standing tickets of one area that are the same ticket: one kind, one price.
 *
 * Nothing tells one from another, so the buyer sees them as one line with their
 * number, and they leave the cart together.
 */

/** What the same standing tickets have in common. */
internal data class PickerStandingKey(
    val area: String,
    val categoryKey: String,
    val tierId: String?,
    val unitPrice: Double,
    val currency: String,
    /** Whether a hold runs that this ticket is not on. */
    val unheld: Boolean,
)

/** The page numbers the places of an area behind the area's own id. */
private val STANDING_PLACE = Regex("^__sl_ga__(.+)__[^_]*$")

/** What [line] shares with the tickets that are the same as it, or null for a ticket with a place of its own. */
internal fun pickerStandingKey(line: SeatLayerPickerCartLine): PickerStandingKey? {
    if (line.objectType != "ga") return null
    val area = STANDING_PLACE.find(line.label)?.groupValues?.get(1)
        ?: line.objectId.ifBlank { null }
        ?: line.displayLabel?.ifBlank { null }
        ?: line.label
    return PickerStandingKey(
        area = area,
        categoryKey = line.categoryKey,
        tierId = line.tierId,
        unitPrice = line.unitPrice,
        currency = line.currency,
        unheld = line.held == false,
    )
}

/** [lines] with the first of the same standing tickets standing for all of them, and for their number. */
internal fun pickerStandingAsOne(
    lines: List<SeatLayerPickerCartLine>,
): List<SeatLayerPickerCartLine> {
    val places = mutableMapOf<PickerStandingKey, Int>()
    val together = mutableListOf<SeatLayerPickerCartLine>()
    lines.forEach { line ->
        val key = pickerStandingKey(line)
        val at = key?.let(places::get)
        if (at != null) {
            together[at] = together[at].copy(quantity = together[at].quantity + line.quantity)
        } else {
            if (key != null) places[key] = together.size
            together += line
        }
    }
    return together
}

/**
 * The lines of [cart] that [line] stands for: itself, and as many others of the
 * same standing tickets as its number says.
 */
internal fun pickerStandingBehind(
    line: SeatLayerPickerCartLine,
    cart: List<SeatLayerPickerCartLine>,
): List<SeatLayerPickerCartLine> {
    val key = pickerStandingKey(line) ?: return listOf(line)
    val same = cart.filter { pickerStandingKey(it) == key }.sortedBy { it.label != line.label }
    var left = line.quantity
    return same.takeWhile { ticket -> (left > 0).also { left -= ticket.quantity } }.ifEmpty { listOf(line) }
}
