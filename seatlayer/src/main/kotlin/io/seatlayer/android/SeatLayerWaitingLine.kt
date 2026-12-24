package io.seatlayer.android

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/*
 * The waiting line of a big on-sale, as the page words it.
 *
 * The page runs the line: it joins, waits, and holds the buyer's turn. The
 * picker draws what it says, in the page's own words. A snapshot carries the
 * line, and `picker.line` carries the same object whenever it changes, once a
 * second during a countdown, with no snapshot. The last of the two received is
 * the truth.
 */

/** The capability under which a page reports its line and takes `picker.joinLine`. */
internal const val WAITING_LINE_CAPABILITY: String = "waiting-line-v1"

/** The page's report that the line says something else now. */
internal const val WAITING_LINE_EVENT: String = "picker.line"

/** The page's message to show for a moment. */
internal const val NOTICE_EVENT: String = "picker.notice"

/** A tap past the ticket limit of one order, which selected nothing. */
internal const val SELECTION_LIMIT_EVENT: String = "selection.limit"

/** The press on the line's button, where the button offers to join. */
internal const val JOIN_LINE_COMMAND: String = "picker.joinLine"

/**
 * What the waiting line of an event says right now.
 *
 * Every text is in the page's language and ready to print. A part that is null
 * is one the page has nothing to say in.
 */
public data class SeatLayerWaitingLine(
    /** Takes the place of the checkout button's own words while no seats are held. */
    val button: SeatLayerWaitingLineButton? = null,
    /** The box above the cart. */
    val note: SeatLayerWaitingLineNote? = null,
    /** The buyer's turn, and when it ends. */
    val turn: SeatLayerWaitingLineTurn? = null,
) {
    /**
     * Whether the line has words on the button or in the note.
     *
     * The sale has then not opened yet for this buyer, which is not the same as
     * closed.
     */
    public val speaks: Boolean get() = button != null || note != null
}

/** The checkout button while the buyer waits. */
public data class SeatLayerWaitingLineButton(
    /** "320 ahead of you", "Opens in 12:05". */
    val words: String,
    /** How far the buyer has come, from 0 to 100, or null for no measure. */
    val fill: Double? = null,
    /** Whether a press joins the line. Otherwise the button cannot be pressed. */
    val joins: Boolean = false,
)

/** The box above the cart while the buyer waits. Either text can be empty. */
public data class SeatLayerWaitingLineNote(
    /** "Tickets go on sale today at 18:30". */
    val heading: String,
    /** "Keep this page open. It opens by itself." */
    val sentence: String,
)

/** The buyer's turn: until [endsAt] they may hold seats. */
public data class SeatLayerWaitingLineTurn(
    /** "Your turn". */
    val words: String,
    /** When it ends, in milliseconds since the epoch on this device's clock. */
    val endsAt: Double,
)

/** How a [SeatLayerPickerNotice] is meant. */
@JvmInline
public value class SeatLayerPickerNoticeTone(public val raw: String) {
    public companion object {
        public val Neutral: SeatLayerPickerNoticeTone = SeatLayerPickerNoticeTone("neutral")
        public val Success: SeatLayerPickerNoticeTone = SeatLayerPickerNoticeTone("success")
        public val Warning: SeatLayerPickerNoticeTone = SeatLayerPickerNoticeTone("warning")
    }
}

/** A message the page asks the picker to show for a moment: "It’s your turn". */
public data class SeatLayerPickerNotice(
    val message: String,
    val tone: SeatLayerPickerNoticeTone = SeatLayerPickerNoticeTone.Neutral,
)

/** `snapshot.line`, or null for no line and for anything that is not one. */
internal fun decodeSeatLayerWaitingLine(value: JsonElement?): SeatLayerWaitingLine? {
    val root = value as? JsonObject ?: return null
    return SeatLayerWaitingLine(
        button = decodeLineButton(root.objectValue("button")),
        note = decodeLineNote(root.objectValue("note")),
        turn = decodeLineTurn(root.objectValue("turn")),
    )
}

private fun decodeLineButton(root: JsonObject?): SeatLayerWaitingLineButton? {
    val words = root.words("words") ?: return null
    return SeatLayerWaitingLineButton(
        words = words,
        fill = finitePickerDouble(root?.get("fill"))?.coerceIn(0.0, 100.0),
        joins = root?.boolean("joins") == true,
    )
}

private fun decodeLineNote(root: JsonObject?): SeatLayerWaitingLineNote? {
    val heading = root.words("heading")
    val sentence = root.words("sentence")
    if (heading == null && sentence == null) return null
    return SeatLayerWaitingLineNote(heading.orEmpty(), sentence.orEmpty())
}

private fun decodeLineTurn(root: JsonObject?): SeatLayerWaitingLineTurn? {
    val words = root.words("words") ?: return null
    val endsAt = finitePickerDouble(root?.get("endsAt")) ?: return null
    return SeatLayerWaitingLineTurn(words, endsAt)
}

/** `picker.notice`; a tone this build does not know is a neutral one. */
internal fun decodeSeatLayerPickerNotice(value: JsonElement?): SeatLayerPickerNotice? {
    val root = value as? JsonObject
    val message = root.words("message") ?: return null
    val tone = when (root?.string("tone")) {
        SeatLayerPickerNoticeTone.Success.raw -> SeatLayerPickerNoticeTone.Success
        SeatLayerPickerNoticeTone.Warning.raw -> SeatLayerPickerNoticeTone.Warning
        else -> SeatLayerPickerNoticeTone.Neutral
    }
    return SeatLayerPickerNotice(message, tone)
}

/** The limit a `selection.limit` names, or null when it names none. */
internal fun decodeSelectionLimit(value: JsonElement?): Int? =
    exactPickerInteger((value as? JsonObject)?.get("maxSelection"))?.takeIf { it > 0 }

/** The page's own words under [key]; null for none and for blank ones. */
internal fun JsonObject?.words(key: String): String? =
    this?.string(key)?.trim()?.takeIf(String::isNotEmpty)

/**
 * The newest line heard, and whether a press on its button still waits.
 *
 * Flows of their own, apart from the picker state, so a countdown redraws the
 * button once a second and not the picker around it.
 */
internal class SeatLayerWaitingLineFeed {
    private val mutableLine = MutableStateFlow<SeatLayerWaitingLine?>(null)
    private val mutableJoining = MutableStateFlow(false)

    val line: StateFlow<SeatLayerWaitingLine?> = mutableLine.asStateFlow()
    val joining: StateFlow<Boolean> = mutableJoining.asStateFlow()

    fun accept(line: SeatLayerWaitingLine?) {
        mutableLine.value = line
    }

    /** A `picker.line` payload; one without a line in it changes nothing. */
    fun hear(payload: JsonElement?) {
        val said = (payload as? JsonObject)?.get("line") ?: return
        if (said is JsonObject || said is JsonNull) accept(decodeSeatLayerWaitingLine(said))
    }

    fun setJoining(joining: Boolean) {
        mutableJoining.value = joining
    }

    fun reset() {
        mutableLine.value = null
        mutableJoining.value = false
    }
}
