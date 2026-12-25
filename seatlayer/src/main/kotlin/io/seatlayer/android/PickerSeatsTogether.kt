package io.seatlayer.android

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/*
 * Several seats on one seat card: the pressed one, and free ones beside it.
 *
 * The page finds them. The app names the seat and how many it wants, the page
 * selects them on the map and says in each snapshot which they are.
 */

/** The capability under which a seat's card can take the seats beside it. */
internal const val SEATS_TOGETHER_CAPABILITY: String = "seats-together-v1"
internal const val SELECTION_FOCUS_COMMAND: String = "picker.setSelectionFocus"

/**
 * The seats a seat card asks about together: the one the buyer has pressed, and
 * free ones beside it.
 *
 * They are chosen on the map while the card asks, and in no cart until the buyer
 * adds them. They can change meanwhile: a seat that another buyer takes leaves
 * them, and the next free one may come in.
 */
public data class SeatLayerSeatsTogether(
    /** The seat the buyer has pressed. */
    val seatId: String,
    /** All of them, the pressed seat too, in the order of their row. */
    val seatIds: List<String>,
    /**
     * How many there can be: what is free beside the seat at its price, and what
     * the buyer's limit leaves.
     */
    val most: Int,
)

/** Whether the card of a seat can take the free seats beside it too. */
public val SeatLayerPickerController.supportsSeatsTogether: Boolean
    get() = supportsCapabilityAndCommand(SEATS_TOGETHER_CAPABILITY, SELECTION_FOCUS_COMMAND)

/**
 * Marks [seatId] as the seat a card asks about, and has the page choose the free
 * seats beside it, [count] in all.
 *
 * For a card of your own: ask for 1 when it opens, and for the new number at each
 * step. The page reports the seats as [SeatLayerPickerSnapshot.together]; none of
 * them is in the cart. Clear the focus once the buyer has added them
 * ([SeatLayerPickerController.forgetSelectionFocus]). To give them back, give back
 * [seatId] alone: the page gives the others back with it.
 *
 * A page that cannot do this marks the seat, and no more.
 */
public suspend fun SeatLayerPickerController.setSelectionFocus(seatId: String, count: Int) {
    requirePositiveValue(count, "count")
    performSetSelectionFocus(seatId, count)
}

/** The seats chosen together with the seat [seatId], where it is the pressed one. */
public fun SeatLayerPickerSnapshot.seatsTogetherWith(
    seatId: String,
): List<SeatLayerPickerSelectedSeat> {
    val ids = together?.takeIf { it.seatId == seatId }?.seatIds ?: return emptyList()
    return ids.mapNotNull { id -> selection.firstOrNull { it.id == id } }
}

/** `selection.together`, or null where the page reports none, or one it cannot mean. */
internal fun decodeSeatsTogether(value: JsonElement?): SeatLayerSeatsTogether? {
    val root = value as? JsonObject ?: return null
    val seatId = root.string("seatId")?.takeIf(String::isNotEmpty) ?: return null
    val seatIds = uniquePickerStrings(root["seatIds"])
    if (seatId !in seatIds) return null
    return SeatLayerSeatsTogether(
        seatId = seatId,
        seatIds = seatIds,
        most = exactPickerInteger(root["most"]) ?: seatIds.size,
    )
}
