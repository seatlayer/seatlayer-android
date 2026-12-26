package io.seatlayer.android

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/*
 * What a refused action leaves behind for the buyer to read: the page's own
 * sentence, and what the buyer had asked for.
 */

/**
 * The sentence the page wrote for the buyer, in the page's language, or null.
 *
 * Say it as it is, before any words of your own for the code: the page sends it
 * where it knows more than the code tells.
 */
public val BridgeErrorDetails.buyerMessage: String?
    get() = (metadata as? JsonObject)
        ?.string("buyerMessage")
        ?.trim()
        ?.takeIf(String::isNotEmpty)

/** [BridgeErrorDetails.buyerMessage] of a failure the page answered, or null. */
public val SeatLayerException.buyerMessage: String?
    get() = (this as? SeatLayerException.Bridge)?.details?.buyerMessage

/**
 * The action a failure answered, as far as its sentence needs it.
 *
 * What a refusal says depends on what the buyer asked for.
 */
public data class SeatLayerPickerActionFailure(
    /** The bridge command, such as `picker.bestAvailable`. */
    val command: String,
    /** How many seats were asked for. */
    val quantity: Int? = null,
    /** The cart line a removal named, as the buyer reads it. */
    val label: String? = null,
)

/**
 * What the buyer asks for in words of their own: choosing, holding, removing.
 *
 * A camera move or a layout report that fails is nothing to tell them. More time
 * has an ending of its own beside the clock, and a handoff that cannot be given
 * back keeps the notice it was offered from.
 */
private val ANSWERED_COMMANDS: Set<String> = setOf(
    JOIN_LINE_COMMAND,
    "picker.bestAvailable",
    "picker.continue",
    "picker.deselectObjects",
    "picker.holdGA",
    "picker.holdSelection",
    "picker.removeCartLine",
    "picker.resumeHold",
    "picker.selectObjects",
    "picker.setSeatTier",
    "picker.setTableQuantity",
)

/**
 * Runs one command and keeps its refusal where the buyer reads it.
 *
 * The refusal of the action before goes as the new one starts, so an old
 * sentence never stands over a newer answer. The error itself still reaches the
 * caller, and nothing is sent again.
 */
internal suspend fun <T> SeatLayerPickerController.answering(
    command: String,
    payload: JsonElement? = null,
    action: suspend () -> T,
): T {
    if (command !in ANSWERED_COMMANDS) return action()
    val failure = failureOf(command, payload as? JsonObject)
    stateHolder.recordActionError(null)
    try {
        return action()
    } catch (error: SeatLayerException) {
        stateHolder.recordActionError(error, failure)
        throw error
    }
}

/** Read before the command goes: the answer may already have taken the line away. */
private fun SeatLayerPickerController.failureOf(
    command: String,
    payload: JsonObject?,
): SeatLayerPickerActionFailure {
    // Lines that go together have one name to the buyer.
    val label = payload?.string("label") ?: uniquePickerStrings(payload?.get("labels")).firstOrNull()
    val line = label?.let { name -> snapshot?.cartLines?.firstOrNull { it.label == name } }
    return SeatLayerPickerActionFailure(
        command = command,
        quantity = exactPickerInteger(payload?.get("qty")),
        label = line?.suite?.name ?: line?.displayLabel ?: label,
    )
}
