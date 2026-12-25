package io.seatlayer.android

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Payloads recorded from a page with a waiting line, and from one with a suite. */
internal object RecordedPayloads {
    private val all: JsonObject by lazy {
        val bytes = requireNotNull(
            RecordedPayloads::class.java.getResourceAsStream("picker-line-and-suites.json"),
        ).use { it.readBytes() }
        bridgeJson.parseToJsonElement(bytes.decodeToString()) as JsonObject
    }

    operator fun get(name: String): JsonObject = all.getValue(name) as JsonObject

    fun snapshot(name: String): SeatLayerPickerSnapshot =
        requireNotNull(decodeSeatLayerPickerSnapshot(get(name)))
}

/** A picker session whose page answers from [answer], as an envelope would. */
internal class RecordedPage(
    private val capabilities: Set<String> = setOf(WAITING_LINE_CAPABILITY, WHOLE_SUITES_CAPABILITY),
    behavior: SeatLayerPickerBehavior = SeatLayerPickerBehavior(),
    layoutAsksForSuites: Boolean = false,
    venueSketch: SeatLayerVenueSketch? = null,
    private val answer: (command: String, payload: JsonElement?) -> Answer? = { _, _ -> Answer.Res() },
) {
    sealed interface Answer {
        data class Res(val payload: JsonElement = JsonObject(emptyMap())) : Answer
        data class Err(val payload: JsonElement) : Answer
    }

    val commands = mutableListOf<Pair<String, JsonObject?>>()

    /** What the page was opened with. */
    var opened: JsonObject? = null
        private set
    val holder = SeatLayerPickerStateHolder(SeatLayerConfiguration(event = "ev_demo"), behavior)
    val controller: SeatLayerPickerController = holder.controller
    val presentation: SeatLayerPickerPresentationState
        get() = holder.state.value.presentation
    private val session = SeatLayerPickerSession(holder)

    init {
        holder.layoutAsksForSuites = layoutAsksForSuites
        holder.venueSketch = venueSketch
        open()
    }

    /** Opens the page, or another one in its place. */
    fun open() {
        val profile = holder.bridgeProfile
        session.beginHandshake { envelope -> hear(envelope) }
        session.ingest(
            Envelope(
                kind = "hello",
                type = "hello",
                payload = JsonObject(
                    mapOf(
                        "bundle" to JsonPrimitive("test"),
                        "protocol" to profile.protocolRange.toJson(),
                        "capabilities" to strings(profile.requiredCapabilities + capabilities),
                        "events" to strings(profile.requiredEvents + "seat.retap"),
                        "commands" to strings(
                            profile.requiredCommands + JOIN_LINE_COMMAND + "picker.holdSelection" +
                                SET_PRICING_COMMAND + MARK_BOOKED_COMMAND + SCREEN_READER_COMMAND +
                                REQUEST_SUITE_COMMAND + SEAT_STILL_COMMAND +
                                SELECTION_FOCUS_COMMAND,
                        ),
                    ),
                ),
            ).encode(),
        )
    }

    /** The first snapshot, which makes the picker ready. */
    fun ready(snapshot: JsonElement): RecordedPage = apply {
        event(
            "sys.ready",
            JsonObject(
                mapOf(
                    "protocol" to JsonPrimitive(2),
                    "chart" to JsonObject(mapOf("event" to JsonPrimitive("ev_demo"))),
                    "snapshot" to snapshot,
                ),
            ),
        )
        check(holder.state.value.isReady)
    }

    fun event(name: String, payload: JsonElement) {
        session.ingest(Envelope(kind = "evt", type = name, payload = payload).encode())
    }

    fun snapshot(snapshot: JsonElement) =
        event("picker.snapshot", JsonObject(mapOf("snapshot" to snapshot)))

    /** Answers the last command the page left open. */
    fun answerLast(payload: String) {
        val open = requireNotNull(lastCommand)
        session.ingest(open.copy(kind = "res", payload = json(payload)).encode())
    }

    private var lastCommand: Envelope? = null

    private fun hear(envelope: Envelope) {
        if (envelope.kind == "init") opened = envelope.payload as? JsonObject
        if (envelope.kind != "cmd") return
        lastCommand = envelope
        commands += envelope.type to envelope.payload as? JsonObject
        val reply = when (val given = answer(envelope.type, envelope.payload)) {
            is Answer.Res -> envelope.copy(kind = "res", payload = given.payload)
            is Answer.Err -> envelope.copy(kind = "err", payload = given.payload)
            null -> return
        }
        session.ingest(reply.encode())
    }

    private fun strings(values: Collection<String>) = JsonArray(values.map(::JsonPrimitive))
}

/** This snapshot with [fields] in the place of its own, as revision [revision]. */
internal fun JsonObject.revised(
    revision: Int,
    vararg fields: Pair<String, JsonElement>,
): JsonObject = JsonObject(this + ("revision" to JsonPrimitive(revision)) + fields)
