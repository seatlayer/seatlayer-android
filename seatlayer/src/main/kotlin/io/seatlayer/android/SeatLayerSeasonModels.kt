package io.seatlayer.android

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** What the Season page is doing, as its status line says. Open: a newer page may name another kind. */
@JvmInline
public value class SeatLayerSeasonStatusKind(public val raw: String) {
    public companion object {
        public val Loading: SeatLayerSeasonStatusKind = SeatLayerSeasonStatusKind("loading")
        public val Ready: SeatLayerSeasonStatusKind = SeatLayerSeasonStatusKind("ready")
        public val Pending: SeatLayerSeasonStatusKind = SeatLayerSeasonStatusKind("pending")
        public val Held: SeatLayerSeasonStatusKind = SeatLayerSeasonStatusKind("held")
        public val Booked: SeatLayerSeasonStatusKind = SeatLayerSeasonStatusKind("booked")
        public val Released: SeatLayerSeasonStatusKind = SeatLayerSeasonStatusKind("released")
        public val RenewalIntent: SeatLayerSeasonStatusKind = SeatLayerSeasonStatusKind("renewal_intent")
        public val PartialTerminal: SeatLayerSeasonStatusKind = SeatLayerSeasonStatusKind("partial_terminal")
        public val Failed: SeatLayerSeasonStatusKind = SeatLayerSeasonStatusKind("failed")
    }
}

/** One date of the Season's package, in its order. */
public data class SeatLayerSeasonDate(
    val position: Int,
    val eventKey: String,
    val name: String,
    /** Epoch milliseconds; null while the date has no start yet. */
    val startsAt: Double?,
    /** The start as the page writes it, in the Season's zone and the page's language. */
    val startsAtLabel: String?,
    /** No longer part of what a new hold takes. */
    val past: Boolean,
    /** Taken off sale. */
    val cancelled: Boolean,
)

/**
 * The page's status line: a kind to decide on, and the sentence the buyer sees
 * and hears. Decide on [kind], never on [message].
 */
public data class SeatLayerSeasonStatus(
    val kind: SeatLayerSeasonStatusKind,
    val message: String,
    val operationId: String?,
    /** On [SeatLayerSeasonStatusKind.Ready] only: the package's dates. */
    val dates: List<SeatLayerSeasonDate>?,
    /** Once the Season is read: its name, for the app's bar. */
    val seasonName: String?,
    /** Once the Season is read: the club's brand. */
    val branding: SeatLayerPickerBranding?,
)

/**
 * A Season hold, handed to your checkout. Your server books it by
 * [operationId] and charges at its own prices.
 */
public data class SeatLayerSeasonHandoff(
    val seasonKey: String,
    val planActivationId: String,
    /**
     * The caller-stable `sop_` id the hold was made under. Book by it, and
     * de-duplicate a second continue by it.
     */
    val operationId: String,
    val holdId: String,
    /** Epoch milliseconds. */
    val expiresAt: Double,
    /**
     * The whole handoff as the page sent it (allocations, seats and their
     * price types, policy), to forward to your server unchanged.
     */
    val json: JsonObject,
)

/** The held order as the page prices it. */
public data class SeatLayerSeasonHeldOrder(
    val operationId: String,
    /** Epoch milliseconds. */
    val expiresAt: Double,
    val currency: String,
    /** Each held seat as the page sent it. */
    val seats: List<JsonElement>,
    /** The total in minor units, or null when the page cannot price it. */
    val totalMinor: Long?,
)

/** How a close the app asked for ended. Open. */
@JvmInline
public value class SeatLayerSeasonCloseOutcome(public val raw: String) {
    /** Whether the screen closes on this outcome. */
    public val closes: Boolean
        get() = this != Stayed

    public companion object {
        /** Nothing was held: close the screen. */
        public val Closed: SeatLayerSeasonCloseOutcome = SeatLayerSeasonCloseOutcome("closed")

        /** The buyer released the seats: close the screen. */
        public val Released: SeatLayerSeasonCloseOutcome = SeatLayerSeasonCloseOutcome("released")

        /** The buyer kept the seats: they stay held until the hold runs out. */
        public val Kept: SeatLayerSeasonCloseOutcome = SeatLayerSeasonCloseOutcome("kept")

        /** Asked again while the question was up: stay. */
        public val Stayed: SeatLayerSeasonCloseOutcome = SeatLayerSeasonCloseOutcome("stayed")

        /**
         * The buyer chose release, but the server had booked the hold: close
         * as after a purchase.
         */
        public val Booked: SeatLayerSeasonCloseOutcome = SeatLayerSeasonCloseOutcome("booked")
    }
}

/**
 * How a close ended, and the hold it was about. Kept: reopen on it with
 * [SeatLayerSeasonConfiguration.initialOperationId].
 */
public data class SeatLayerSeasonClose(
    val outcome: SeatLayerSeasonCloseOutcome,
    val operationId: String? = null,
)

/** What `markBooked` found. Open. */
@JvmInline
public value class SeatLayerSeasonBookedStatus(public val raw: String) {
    public companion object {
        /** Booked now. */
        public val Booked: SeatLayerSeasonBookedStatus = SeatLayerSeasonBookedStatus("booked")

        /** This page saw it booked before. */
        public val AlreadyBooked: SeatLayerSeasonBookedStatus =
            SeatLayerSeasonBookedStatus("already_booked")

        /** Held here but not booked on the server yet: send again once it is. */
        public val Pending: SeatLayerSeasonBookedStatus = SeatLayerSeasonBookedStatus("pending")

        /** Nothing is held here, and the server has not booked the named operation. */
        public val NothingHeld: SeatLayerSeasonBookedStatus =
            SeatLayerSeasonBookedStatus("nothing_held")

        /** The page holds another operation, and the server has not booked the named one. */
        public val DifferentHold: SeatLayerSeasonBookedStatus =
            SeatLayerSeasonBookedStatus("different_hold")
    }
}

internal fun decodeSeasonDate(value: JsonElement?): SeatLayerSeasonDate? {
    val root = value as? JsonObject ?: return null
    return SeatLayerSeasonDate(
        position = exactPickerInteger(root["position"]) ?: return null,
        eventKey = root.string("eventKey") ?: return null,
        name = root.string("name") ?: return null,
        startsAt = finitePickerDouble(root["startsAt"]),
        startsAtLabel = root.string("startsAtLabel"),
        past = root.boolean("past") ?: false,
        cancelled = root.boolean("cancelled") ?: false,
    )
}

internal fun decodeSeasonStatus(value: JsonElement?): SeatLayerSeasonStatus? {
    val root = value as? JsonObject ?: return null
    return SeatLayerSeasonStatus(
        kind = SeatLayerSeasonStatusKind(root.string("kind") ?: return null),
        message = root.string("message").orEmpty(),
        operationId = root.string("operationId"),
        dates = root.array("dates")?.mapNotNull(::decodeSeasonDate),
        seasonName = root.objectValue("season")?.string("name"),
        branding = root.objectValue("branding")?.let(::decodePickerBranding),
    )
}

internal fun decodeSeasonHandoff(value: JsonElement?): SeatLayerSeasonHandoff? {
    val root = value as? JsonObject ?: return null
    return SeatLayerSeasonHandoff(
        seasonKey = root.string("seasonKey") ?: return null,
        planActivationId = root.string("planActivationId") ?: return null,
        operationId = root.string("operationId") ?: return null,
        holdId = root.string("holdId") ?: return null,
        expiresAt = finitePickerDouble(root["expiresAt"]) ?: return null,
        json = root,
    )
}

internal fun decodeSeasonHeldOrder(value: JsonElement?): SeatLayerSeasonHeldOrder? {
    val root = value as? JsonObject ?: return null
    return SeatLayerSeasonHeldOrder(
        operationId = root.string("operationId") ?: return null,
        expiresAt = finitePickerDouble(root["expiresAt"]) ?: return null,
        currency = root.string("currency") ?: return null,
        seats = root.array("seats").orEmpty(),
        totalMinor = root.long("totalMinor"),
    )
}
