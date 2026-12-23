package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerActionFailure
import io.seatlayer.android.SeatLayerPickerErrorCodes
import io.seatlayer.android.buyerMessage
import kotlin.math.ceil
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/*
 * What a refused action says to the buyer, in the buyer's language.
 *
 * The machine code and the server's message stay with the host's `onError`. A
 * sentence the page wrote for the buyer comes first. After that the code
 * decides where it names its own sentence, and otherwise the action the buyer
 * asked for does.
 */

/** One buyer sentence, with the line under it where the picker has one. */
internal data class PickerErrorWords(val message: String, val detail: String? = null)

/** Commands that secure seats, where any refusal means they were not secured. */
private val HOLD_COMMANDS = setOf(
    "picker.continue",
    "picker.holdGA",
    "picker.holdSelection",
    "picker.resumeHold",
    "picker.setTableQuantity",
)

private const val BEST_AVAILABLE = "picker.bestAvailable"
private const val EXTEND_HOLD = "picker.extendHold"

/** The two ways a buyer gives a ticket back. */
private val REMOVALS = setOf("picker.removeCartLine")

/**
 * Failures of the app, the page or the call itself, where asking again cannot
 * help: a page the app cannot speak to, or a call made wrongly.
 */
private val CANNOT_RETRY = setOf(
    "bad_payload",
    "destroyed",
    "handoff_not_owned",
    "holdId_required",
    "idempotency_key_conflict",
    "idempotency_key_reused",
    "invalid_channel_scope",
    "invalid_expect_extends",
    "invalid_idempotency_key",
    "invalid_referral",
    "labels_and_holdId_required",
    "picker_requires_protocol_2",
    "read_only",
    "selections_required",
    "sl_incompatible",
    "table_quantity_rejected",
    "unsupported_command",
    "unsupported_state_contract",
)

/** The same, where asking again may help. */
private val MAY_RETRY = setOf(
    "command_failed",
    "decoding",
    "internal_error",
    "not_ready",
    "picker_error",
    "render_failed",
    "sl_transport",
    "unknown",
    "unknown_error",
)

/** Refusals that are about the seats whichever action met them. */
private val TAKEN_CODES = setOf(
    "allocation_exhausted",
    "conflict",
    "hold_unavailable",
    "invalid_selection",
    "not_enough_together",
    "release_closed",
    "release_exhausted",
)

private val EVENT_UNAVAILABLE_CODES = setOf(
    "credit_limit_reached",
    "event_not_found",
    "key_not_found",
    "key_revoked",
    "mode_mismatch",
    "order_edit_in_progress",
    "org_mismatch",
)

private val EXPIRED_ACCESS_CODES = setOf(
    "access_provider_closed",
    "access_provider_timeout",
    "buyer_access_expired",
    "buyer_access_invalid",
    "no_token",
    "provider_failed",
)

/**
 * What a web view calls a request that reached no server. Such a failure has no
 * code of its own: it arrives under the page's fallback code with only the
 * browser's message.
 */
private val NO_CONNECTION = Regex(
    "failed to fetch|load failed|network ?error|network connection was lost|" +
        "internet connection appears to be offline|could not connect to the server|" +
        "request timed out|hostname could not be found",
    RegexOption.IGNORE_CASE,
)

/** Whether [message] is a web view's own word for a request that got no answer. */
internal fun pickerReachedNoServer(message: String): Boolean =
    NO_CONNECTION.containsMatchIn(message)

/** Codes a page gives a failure that has no name of its own. */
private val UNNAMED_FAULTS = setOf("command_failed", "internal_error", "picker_error")

/** What kept a press from its answer. */
internal enum class PickerFailureKind {
    /** Nothing answered: the device or the line is down, or time ran out. */
    Connection,

    /** The server answered with a fault of its own (5xx). */
    ServerFault,

    /** The server said no, or anything the other two do not cover. */
    Refusal,
}

/** Which kind of failure [error] is. */
internal fun pickerFailureKind(error: SeatLayerException): PickerFailureKind {
    // These have words of their own, which the first two kinds would not say.
    if (error.buyerMessage != null || error.code == SeatLayerPickerErrorCodes.LINE_WAITING) {
        return PickerFailureKind.Refusal
    }
    if (error.code == "sl_timeout" || error.code == "host_timeout") {
        return PickerFailureKind.Connection
    }
    val details = (error as? SeatLayerException.Bridge)?.details
        ?: return PickerFailureKind.Refusal
    val status = ((details.metadata as? JsonObject)?.get("status") as? JsonPrimitive)?.intOrNull
    val unnamed = error.code in UNNAMED_FAULTS || details.message.startsWith("request_failed")
    return when {
        status == null && pickerReachedNoServer(details.message) -> PickerFailureKind.Connection
        status != null && status >= SERVER_FAULT && unnamed -> PickerFailureKind.ServerFault
        else -> PickerFailureKind.Refusal
    }
}

/** Whether [command] secures seats: a hold, or the step to checkout. */
internal fun pickerSecuresSeats(command: String?): Boolean = command in HOLD_COMMANDS

/** The label prefix of a standing place, which has no name a buyer reads. */
private const val STANDING_PLACE = "__sl_ga__"
private const val SERVICE_UNAVAILABLE = 503
private const val SERVER_FAULT = 500
private const val SECONDS_PER_MINUTE = 60.0
private const val NAMED_SEATS = 3

/** The buyer's sentence for [error]: never a code, nor the error's own text. */
internal fun pickerErrorWords(
    error: SeatLayerException,
    strings: SeatLayerPickerStrings,
    failure: SeatLayerPickerActionFailure? = null,
    suiteNames: Map<String, String> = emptyMap(),
): PickerErrorWords {
    error.buyerMessage?.let { return PickerErrorWords(it) }
    val refusal = PickerRefusal(error, failure, suiteNames)
    return refusal.codeWords(strings)
        ?: refusal.connectionWords(strings)
        ?: refusal.reasonWords(strings)
        ?: refusal.actionWords(strings)
        ?: refusal.seatWords(strings)
        ?: refusal.nobodysWords(strings)
}

/** One failure read apart, so each step below asks one question of it. */
private class PickerRefusal(
    private val error: SeatLayerException,
    private val failure: SeatLayerPickerActionFailure?,
    private val suiteNames: Map<String, String>,
) {
    private val bridge = error as? SeatLayerException.Bridge
    private val details = bridge?.details?.metadata as? JsonObject
    private val code = error.code
    private val message = bridge?.details?.message.orEmpty()
    private val status = whole("status")
    private val command = failure?.command

    /**
     * Whether the server said no. The page's fallback codes carry an HTTP
     * status when it did, with nothing more to say about it.
     */
    private val answered = code !in CANNOT_RETRY && code !in MAY_RETRY && code != "sl_timeout" ||
        status != null && (code == "command_failed" || code == "picker_error")

    /** Codes that name one sentence, whatever was asked for. */
    @Suppress("CyclomaticComplexMethod")
    fun codeWords(strings: SeatLayerPickerStrings): PickerErrorWords? = when (code) {
        // The seats are free: it is the buyer's turn that has not come.
        SeatLayerPickerErrorCodes.LINE_WAITING -> PickerErrorWords(
            message.trim().ifEmpty { strings.takingLonger },
        )
        "maintenance_mode" -> PickerErrorWords(maintenance(strings))
        "sl_timeout", "host_timeout" -> PickerErrorWords(strings.checkConnection)
        "rate_limited" -> PickerErrorWords(strings.tooManyAttempts)
        "guests_only" -> PickerErrorWords(strings.guestsOnly)
        "guest_choice_closed" -> PickerErrorWords(strings.guestChoiceClosed)
        "event_closed" -> PickerErrorWords(strings.salesClosedToast)
        "companion_pair_required" -> PickerErrorWords(strings.companionPairRequired)
        "ticket_option_not_applicable" -> PickerErrorWords(strings.ticketOptionNotApplicable)
        "cannot_extend" -> PickerErrorWords(strings.couldNotAddMoreTime)
        "channel_paused" -> PickerErrorWords(strings.accessPausedTitle, strings.accessPausedCopy)
        "buyer_access_revoked" ->
            PickerErrorWords(strings.accessRevokedTitle, strings.accessRevokedCopy)
        in EXPIRED_ACCESS_CODES ->
            PickerErrorWords(strings.accessExpiredTitle, strings.accessExpiredCopy)
        else -> if (
            code == "access_provider_unavailable" ||
            code.startsWith("buyer_access_") && code.endsWith("_mismatch")
        ) {
            PickerErrorWords(strings.accessUnverifiedTitle, strings.accessUnverifiedCopy)
        } else {
            null
        }
    }

    /** A request that reached no server, and one the server could not take. */
    fun connectionWords(strings: SeatLayerPickerStrings): PickerErrorWords? {
        val unreached = when (status) {
            null -> pickerReachedNoServer(message)
            SERVICE_UNAVAILABLE -> true
            else -> status >= SERVER_FAULT && message.startsWith("request_failed")
        }
        return when {
            unreached -> PickerErrorWords(strings.checkConnection)
            "seat sales are closed" in message -> PickerErrorWords(strings.salesClosedToast)
            else -> null
        }
    }

    /**
     * What the code says about anything but a removal and more time, which have
     * a sentence of their own for every refusal.
     */
    fun reasonWords(strings: SeatLayerPickerStrings): PickerErrorWords? {
        if (command in REMOVALS || command == EXTEND_HOLD) return null
        val words = when (code) {
            "hold_quantity_exceeded" -> pickerTicketLimitWords(
                strings,
                whole("max") ?: whole("limit") ?: 0,
            )
            "seat_held_for_renewal" -> strings.seatHeldForRenewal
            "channel_access_denied" -> strings.accessUnverifiedCopy
            "hold_not_active" -> strings.holdExpired
            "hold_not_found", "legacy_hold_requires_restart" -> strings.savedSeatsNotRestored
            in EVENT_UNAVAILABLE_CODES -> strings.eventUnavailable
            "forbidden", "not_found" -> strings.eventUnavailable.takeIf {
                command == BEST_AVAILABLE || command in HOLD_COMMANDS
            }
            else -> null
        }
        return words?.let { PickerErrorWords(it) }
    }

    /** Best Available, a removal and more time answer for themselves. */
    fun actionWords(strings: SeatLayerPickerStrings): PickerErrorWords? = when (command) {
        BEST_AVAILABLE -> if (!answered) {
            nobodysWords(strings)
        } else {
            val quantity = failure?.quantity
            PickerErrorWords(
                when {
                    code == "not_enough_together" && quantity != null ->
                        strings.couldNotFindSeatsTogether(quantity)
                    code == "sold_out" -> strings.ticketTypeSoldOut
                    else -> strings.seatsNoLongerAvailableTryAnother
                },
            )
        }
        in REMOVALS -> {
            val label = failure?.label
            if (label == null || !answered) {
                nobodysWords(strings)
            } else {
                PickerErrorWords(
                    strings.couldNotRemoveLabel(
                        if (label.startsWith(STANDING_PLACE)) strings.generalAdmission else label,
                    ),
                )
            }
        }
        EXTEND_HOLD -> PickerErrorWords(strings.couldNotAddMoreTime).takeIf { answered }
        else -> null
    }

    /**
     * The seats themselves. A standing place has no name of its own to lose,
     * and its area may well have more: only seats are named. A seat of a whole
     * suite is said as the suite, once.
     */
    fun seatWords(strings: SeatLayerPickerStrings): PickerErrorWords? {
        val named = bridge?.details?.conflicts.orEmpty()
            .mapNotNull { it.label?.takeIf(String::isNotEmpty) }
            .map { suiteNames[it] ?: it }
            .distinct()
            .take(NAMED_SEATS)
            .filterNot { it.startsWith(STANDING_PLACE) }
        val words = when {
            named.size == 1 -> strings.labelNoLongerAvailable(named.single())
            named.isNotEmpty() -> strings.labelsNoLongerAvailable(named.joinToString(", "))
            code == "sold_out" -> strings.ticketTypeSoldOut
            code == "not_for_sale" -> strings.seatUnavailable
            code in TAKEN_CODES || answered && command in HOLD_COMMANDS -> strings.seatsJustTaken
            else -> null
        }
        return words?.let { PickerErrorWords(it) }
    }

    /** Neither the action's sentence nor one of the code's own is true of it. */
    fun nobodysWords(strings: SeatLayerPickerStrings): PickerErrorWords = PickerErrorWords(
        if (code in CANNOT_RETRY) strings.eventUnavailable else strings.checkConnection,
    )

    private fun maintenance(strings: SeatLayerPickerStrings): String {
        val notice = (details?.get("notice") as? JsonPrimitive)
            ?.takeIf(JsonPrimitive::isString)?.content?.trim().orEmpty()
        val seconds = number("retryAfterS")
        return when {
            notice.isNotEmpty() -> notice
            seconds == null || seconds < 0 -> strings.maintenancePausedShortly
            else -> strings.maintenancePaused(
                ceil(seconds / SECONDS_PER_MINUTE).toInt().coerceAtLeast(1),
            )
        }
    }

    private fun number(key: String): Double? = (details?.get(key) as? JsonPrimitive)
        ?.takeUnless(JsonPrimitive::isString)
        ?.content
        ?.toDoubleOrNull()
        ?.takeIf(Double::isFinite)

    private fun whole(key: String): Int? = number(key)
        ?.takeIf { it % 1.0 == 0.0 && it in Int.MIN_VALUE.toDouble()..Int.MAX_VALUE.toDouble() }
        ?.toInt()
}

/** The order's ticket limit as a sentence, or null where the number is missing. */
internal fun pickerTicketLimitWords(strings: SeatLayerPickerStrings, limit: Int): String? = when {
    limit < 1 -> null
    limit == 1 -> strings.maxOneTicketForOrder
    else -> strings.maxTicketsForOrder(limit)
}
