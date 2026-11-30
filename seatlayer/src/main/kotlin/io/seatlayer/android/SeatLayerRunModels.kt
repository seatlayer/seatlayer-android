package io.seatlayer.android

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** How the buyer chooses seats across the run's performances. Open: a newer page may name another mode. */
@JvmInline
public value class SeatLayerRunSelectionMode(public val raw: String) {
    public companion object {
        /** The same seat at every performance. */
        public val SameSeat: SeatLayerRunSelectionMode = SeatLayerRunSelectionMode("same_seat")

        /** Seats chosen performance by performance. */
        public val PerPerformance: SeatLayerRunSelectionMode =
            SeatLayerRunSelectionMode("per_performance")
    }
}

/** One performance of the run. */
public data class SeatLayerRunPerformance(
    val position: Int,
    val eventKey: String,
    val name: String,
    /** Epoch milliseconds. */
    val startsAt: Double?,
    /** The date as the page writes it, in its own language and time zone. */
    val startsAtLabel: String?,
    val salesState: String?,
)

/** The run the page opened. */
public data class SeatLayerRunDescriptor(
    val key: String,
    val name: String,
    val performances: List<SeatLayerRunPerformance>,
    val state: String?,
    /** `test` or `live`. */
    val mode: String?,
    val currency: String?,
    val venue: String?,
    /** The page's whole description, for fields this build predates. */
    val json: JsonObject,
)

/** What the run page is showing in place of seats. Open. */
@JvmInline
public value class SeatLayerRunStatusKind(public val raw: String) {
    public companion object {
        public val Idle: SeatLayerRunStatusKind = SeatLayerRunStatusKind("idle")
        public val Pending: SeatLayerRunStatusKind = SeatLayerRunStatusKind("pending")
        public val RecoveryFailed: SeatLayerRunStatusKind = SeatLayerRunStatusKind("recovery_failed")
        public val SalesClosed: SeatLayerRunStatusKind = SeatLayerRunStatusKind("sales_closed")
        public val RevisionChanged: SeatLayerRunStatusKind = SeatLayerRunStatusKind("revision_changed")
        public val SessionEnded: SeatLayerRunStatusKind = SeatLayerRunStatusKind("session_ended")
    }
}

public data class SeatLayerRunStatus(
    val kind: SeatLayerRunStatusKind,
    /** The page's own words for it. */
    val message: String,
    val reference: String?,
    val branding: SeatLayerPickerBranding?,
)

/** A hold the buyer made across the run's performances. */
public data class SeatLayerRunHandoff(
    val operationId: String,
    val holdId: String,
    /** Epoch milliseconds. */
    val expiresAt: Double,
    val performanceKeys: List<String>,
    val seatLabels: List<String>,
    val selectionMode: SeatLayerRunSelectionMode?,
    /** Whether the page reports it booked. */
    val booked: Boolean,
    /** The page's whole handoff, for your server. */
    val json: JsonObject,
)

/** What `markBooked` found. Open. */
@JvmInline
public value class SeatLayerRunBookedStatus(public val raw: String) {
    public companion object {
        /** The server has not booked it yet. */
        public val Pending: SeatLayerRunBookedStatus = SeatLayerRunBookedStatus("pending")
        public val Booked: SeatLayerRunBookedStatus = SeatLayerRunBookedStatus("booked")
    }
}

internal fun decodeRunPerformance(value: JsonElement?): SeatLayerRunPerformance? {
    val root = value as? JsonObject ?: return null
    return SeatLayerRunPerformance(
        position = exactPickerInteger(root["position"]) ?: return null,
        eventKey = root.string("eventKey") ?: return null,
        name = root.string("name") ?: return null,
        startsAt = finitePickerDouble(root["startsAt"]),
        startsAtLabel = root.string("startsAtLabel"),
        salesState = root.string("salesState"),
    )
}

internal fun decodeRunDescriptor(value: JsonElement?): SeatLayerRunDescriptor? {
    val root = value as? JsonObject ?: return null
    return SeatLayerRunDescriptor(
        key = root.string("key") ?: return null,
        name = root.string("name") ?: return null,
        performances = root.array("performances").orEmpty().mapNotNull(::decodeRunPerformance),
        state = root.string("state"),
        mode = root.string("mode"),
        currency = root.string("currency"),
        venue = root.string("venue"),
        json = root,
    )
}

internal fun decodeRunStatus(value: JsonElement?): SeatLayerRunStatus? {
    val root = value as? JsonObject ?: return null
    return SeatLayerRunStatus(
        kind = SeatLayerRunStatusKind(root.string("kind") ?: return null),
        message = root.string("message").orEmpty(),
        reference = root.string("reference"),
        branding = root.objectValue("branding")?.let(::decodePickerBranding),
    )
}

internal fun decodeRunHandoff(value: JsonElement?): SeatLayerRunHandoff? {
    val root = value as? JsonObject ?: return null
    return SeatLayerRunHandoff(
        operationId = root.string("operationId") ?: return null,
        holdId = root.string("holdId") ?: return null,
        expiresAt = finitePickerDouble(root["expiresAt"]) ?: return null,
        performanceKeys = root.array("performanceKeys").orEmpty().strings(),
        seatLabels = root.array("seatLabels").orEmpty().strings(),
        selectionMode = root.string("selectionMode")?.let(::SeatLayerRunSelectionMode),
        booked = root.string("bookingState") == "booked",
        json = root,
    )
}

private fun List<JsonElement>.strings(): List<String> = mapNotNull {
    (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
}
