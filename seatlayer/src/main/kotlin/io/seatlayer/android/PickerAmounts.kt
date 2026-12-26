package io.seatlayer.android

/*
 * How many tickets one answer may ask for, by the page's own rule: it answers any
 * other number with no hold and no reason.
 */

/** The numbers a buyer can choose from, for one standing area. */
public data class SeatLayerPickerAmounts(
    val least: Int,
    val most: Int,
    /** What the place itself still offers, before the limit of the order. Null where the page does not count it. */
    val available: Int?,
)

/**
 * How many tickets of [area] can be asked for now, or null where none can.
 *
 * One by one that is any number that is free and left in the order. An area that is
 * sold to one party asks for its guests: all its places, or a number inside its range.
 * With the wheelchair filter on, an area offers its wheelchair spaces, and one that is
 * sold to one party has to have any.
 */
public fun SeatLayerPickerSnapshot.amountsOf(
    area: SeatLayerPickerGeneralAdmissionArea,
): SeatLayerPickerAmounts? = amountsOf(area, maxSelection - ticketsOfLimit)

private fun SeatLayerPickerSnapshot.amountsOf(
    area: SeatLayerPickerGeneralAdmissionArea,
    left: Int,
): SeatLayerPickerAmounts? {
    val party = area.bookingMode == "whole" || area.bookingMode == "variable"
    val advertised = area.available?.coerceAtLeast(0)
    val open = when {
        "wheelchair" !in map.accessibilityFilter -> advertised
        !party -> minOf(advertised ?: 0, area.wheelchairAvailable?.coerceAtLeast(0) ?: 0)
        (area.wheelchairPlaces ?: 0) > 0 -> advertised
        else -> 0
    }
    val room = minOf(left, open ?: left)
    if (!party) return SeatLayerPickerAmounts(1, room, open).takeIf { room >= 1 }
    val places = (area.maxOccupancy ?: area.capacity ?: open ?: 0).coerceAtLeast(0)
    val least = if (area.bookingMode == "whole") {
        places
    } else {
        minOf(places, area.minOccupancy ?: 1).coerceAtLeast(1)
    }
    val most = minOf(places, room)
    return SeatLayerPickerAmounts(least, most, open).takeIf { least >= 1 && most >= least }
}

/** Whether [area] has tickets to give and only the order has no room for them. */
internal fun SeatLayerPickerSnapshot.limitClosesArea(
    area: SeatLayerPickerGeneralAdmissionArea,
): Boolean = amountsOf(area) == null && amountsOf(area, Int.MAX_VALUE) != null

/** The tickets that count for the limit of the order: a whole suite is one of them. */
internal val SeatLayerPickerSnapshot.ticketsOfLimit: Int
    get() {
        val inSuites = cartLines.filter { it.suiteId != null || it.suite != null }
        return ticketCount - inSuites.sumOf(SeatLayerPickerCartLine::quantity) +
            inSuites.distinctBy { it.suiteId ?: it.suite?.id }.size
    }

/** [area] as this snapshot has it. */
internal fun SeatLayerPickerSnapshot.now(
    area: SeatLayerPickerGeneralAdmissionArea,
): SeatLayerPickerGeneralAdmissionArea =
    generalAdmissionAreas.firstOrNull { it.id == area.id } ?: area
