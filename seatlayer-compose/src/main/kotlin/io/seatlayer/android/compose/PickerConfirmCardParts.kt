package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerSnapshot

/*
 * The seat card's own pieces: what the buyer reads before deciding.
 *
 * Split out of the card itself so that file stays a legible top-to-bottom
 * description of the question it asks. These are the parts that answer "where
 * is the seat, and what does it cost".
 */

/** One fact of a seat's identity: the word for it, and its value. */
internal data class SeatLayerIdentityCell(
    val eyebrow: String,
    val value: String,
) {
    /** Whether the chart named the fact but left it empty. */
    val isEmpty: Boolean get() = value.isBlank() || value == EMPTY_CELL

    /** "Row D". */
    fun words(): String = "$eyebrow $value"
}

/** The em dash a cell holds where the chart named the fact but left it empty. */
private const val EMPTY_CELL = "—"

/**
 * How many guests [seat] is paid for: a table booked as one has its price for
 * each of them, and everything else is one ticket.
 */
internal fun seatLayerGuestsOf(seat: SeatLayerPickerSelectedSeat): Int {
    val mode = seat.bookingMode?.trim().orEmpty()
    if (seat.objectType != "table" || mode.isEmpty()) return 1
    return (seat.quantity ?: (if (mode == "variable") seat.minOccupancy else seat.capacity) ?: 1).coerceAtLeast(1)
}

/**
 * The cells a table booked as one (`objectType` table with a `bookingMode`)
 * names itself with after the section: its party size and its name, "Guests 4"
 * and "Table T2", or null for anything else. A party table gives its range
 * ("Guests 2–6"); with [inCart], the party it carries ("Guests 3"). Before the
 * buyer chooses, the runtime sends the least as the count, so only a table
 * already in the cart names one.
 *
 * The runtime sends such a table with its name as the row and no seat number,
 * so the row and place cells would print the name twice. The name is a cell
 * with or without a section.
 */
internal fun seatLayerTableIdentityCells(
    seat: SeatLayerPickerSelectedSeat,
    strings: SeatLayerPickerStrings,
    inCart: Boolean = false,
): List<SeatLayerIdentityCell>? {
    val mode = seat.bookingMode?.trim().orEmpty()
    if (seat.objectType != "table" || mode.isEmpty()) return null
    val min = seat.minOccupancy
    val max = seat.maxOccupancy
    val party = seat.quantity
    val chosen = inCart && party != null && party > 0 &&
        (min == null || party >= min) && (max == null || party <= max)
    val guests = when {
        mode == "variable" && chosen -> party.toString()
        mode == "variable" && min != null && max != null ->
            if (min == max) "$min" else "$min\u2013$max"
        else -> seat.capacity?.toString()
    }
    val name = listOf(seat.rowLabel, seat.displayLabel)
        .map { it?.trim().orEmpty() }
        .firstOrNull(String::isNotEmpty)
        ?: seat.buyerFacingLabel.trim()
    return listOfNotNull(
        guests?.let { SeatLayerIdentityCell(eyebrow = strings.guestsWord, value = it) },
        SeatLayerIdentityCell(
            eyebrow = strings.tableWord,
            value = name.takeIf(String::isNotEmpty) ?: EMPTY_CELL,
        ),
    )
}

/**
 * What the chart calls a row, where it called it anything.
 *
 * The decoder folds the row's own word and the object's display type into one
 * field, so a chart that names neither leaves the OBJECT's word standing where
 * the row's should be — and a seat card then reads "Seat A · Seat 12". A word
 * that merely repeats the object type is therefore not a row word.
 */
internal fun seatLayerRowWord(
    seat: SeatLayerPickerSelectedSeat,
    strings: SeatLayerPickerStrings,
): String {
    val named = seat.displayType?.trim()?.takeIf(String::isNotEmpty) ?: return strings.rowWord
    if (named.equals(seat.objectType?.trim(), ignoreCase = true)) return strings.rowWord
    return named
}

/** A booth holds places rather than seats, and says so. */
internal fun seatLayerPlaceWord(
    seat: SeatLayerPickerSelectedSeat,
    strings: SeatLayerPickerStrings,
): String = pickerWordInSentence(
    if (seat.objectType == "booth") strings.placeWord else strings.seatWord,
)

/**
 * A word the way it is written inside a sentence. Some languages give the word
 * for a place in capitals, for use as a heading.
 */
internal fun pickerWordInSentence(word: String): String =
    if (word.length > 1 && word == word.uppercase() && word != word.lowercase()) {
        word.lowercase().replaceFirstChar(Char::uppercaseChar)
    } else {
        word
    }

/**
 * A row label with the section's own name taken off the front.
 *
 * A chart that names its rows `Stalls D` inside a section called `Stalls`
 * leaves the card reading `Stalls · Row Stalls D`. Three prefixes are stripped:
 * the section's whole name, the section's id, and a leading all-caps token that
 * abbreviates the section. Anything else is left exactly as authored — a row
 * sharing no prefix keeps its whole name, and a bare `A` is never mistaken for
 * a code.
 */
internal fun pickerRowLabel(
    rowLabel: String?,
    sectionLabel: String?,
    sectionCode: String? = null,
): String {
    val row = rowLabel?.trim().orEmpty()
    val section = sectionLabel?.trim().orEmpty()
    if (row.isEmpty()) return row
    if (section.isNotEmpty() && row.lowercase().startsWith(section.lowercase())) {
        val rest = row.substring(section.length).withoutLeadingSeparator()
        if (rest.isNotEmpty()) return rest
    }
    val separator = row.indexOfFirst { it in ROW_PREFIX_SEPARATORS }
    if (separator < 0) return row
    val head = row.substring(0, separator)
    val rest = row.substring(separator).withoutLeadingSeparator()
    if (rest.isEmpty()) return row
    return if (namesSection(head, section, sectionCode)) rest else row
}

private fun String.withoutLeadingSeparator(): String {
    var rest = trim()
    while (rest.isNotEmpty() && rest[0] in ROW_PREFIX_SEPARATORS) {
        rest = rest.substring(1).trim()
    }
    return rest
}

private fun namesSection(head: String, section: String, code: String?): Boolean {
    if (head.isEmpty()) return false
    val upper = head.uppercase()
    val trimmedCode = code?.trim().orEmpty()
    if (trimmedCode.isNotEmpty() && upper == trimmedCode.uppercase()) return true
    if (section.isEmpty()) return false
    if (upper == section.uppercase()) return true
    // An abbreviation, and only an abbreviation: a mixed-case token is a place
    // name in its own right, and one letter is a row group far more often than
    // it is a section code.
    if (head != upper || head.length < 2) return false
    if (head.none { it in 'A'..'Z' }) return false
    return section.uppercase().replace(" ", "").startsWith(upper)
}

private val ROW_PREFIX_SEPARATORS = charArrayOf('-', '–', '—', '_', ' ', '.', '/')

/** The code the snapshot gave the section named [sectionLabel], if any. */
internal fun pickerSectionCode(
    snapshot: SeatLayerPickerSnapshot?,
    sectionLabel: String?,
): String? {
    val label = sectionLabel?.trim()?.lowercase()?.takeIf(String::isNotEmpty) ?: return null
    return snapshot?.sections?.firstOrNull { section ->
        section.label.trim().lowercase() == label ||
            section.displayLabel?.trim()?.lowercase() == label
    }?.id
}
