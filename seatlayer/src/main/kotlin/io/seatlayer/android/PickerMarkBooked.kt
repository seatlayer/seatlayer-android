package io.seatlayer.android

import kotlinx.serialization.json.JsonObject

/** The capability of a page that takes the app's word for a booking. */
internal const val MARK_BOOKED_CAPABILITY: String = "hold-mark-booked-v1"
internal const val MARK_BOOKED_COMMAND: String = "picker.markBooked"

/**
 * Which holds are booked, and which of them the buyer was told about.
 *
 * A hold is told once: a second word of it, as a retry or a late webhook gives,
 * must not come over the cart the buyer has started since.
 */
internal class SeatLayerBookedHolds {
    private val said = mutableSetOf<String>()
    private val told = mutableSetOf<String>()

    /** The page said that [holdId] is booked. */
    fun say(holdId: String) {
        said += holdId
    }

    /** [handoff], the first time that it is known to be booked. */
    fun tell(handoff: SeatLayerPickerCheckoutHandoff?): SeatLayerPickerCheckoutHandoff? =
        handoff?.takeIf { it.holdId in said && told.add(it.holdId) }
}

internal suspend fun SeatLayerPickerController.performMarkBooked(holdId: String?): Boolean {
    holdId?.let { requireNonEmptyValue(it, "holdId") }
    if (!supportsMarkBooked) return false
    val answer = answeredMutation(
        MARK_BOOKED_COMMAND,
        jsonObject("holdId" to jsonString(holdId)),
    ) as? JsonObject
    if (answer?.boolean("booked") != true) return false
    stateHolder.acceptBooked(answer.string("holdId") ?: holdId)
    return true
}
