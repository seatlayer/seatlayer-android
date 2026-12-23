package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerPickerCartLine
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPickerSuite

/*
 * Whole suites: a section sold as one, all of its seats to one buyer.
 *
 * The page keeps the seats together and writes the words. Here they are read
 * for the places that draw them as one thing: the seat card, the cart's card
 * and the line that sums the cart up.
 */

/**
 * One suite as the picker prints it.
 *
 * [told] is everything the page says of it. For a moment after a tap that can be
 * missing: only [name] and [guests] are known then, and no price is shown. The
 * price of one of its seats is a part, never the suite's.
 */
internal data class PickerSuiteFace(
    val id: String,
    val name: String,
    val guests: Int,
    val told: SeatLayerPickerSuite? = null,
) {
    /** Whether the page has yet to describe it. */
    val untold: Boolean get() = told == null

    /** "12 guests · Whole suite", or the number of its seats until the page has said more. */
    fun summary(strings: SeatLayerPickerStrings): String = when {
        told != null -> "${told.guestsText} · ${told.kindText}"
        guests > 0 -> "${strings.guestsWord} $guests"
        else -> ""
    }

    /** Where its seats are, then what comes with it, each only where the page says it. */
    val notes: List<String>
        get() = listOfNotNull(told?.placeText, told?.includedText)
}

/** The suite [seat] stands for, or null for a seat sold on its own. */
internal fun pickerSuiteBehind(
    seat: SeatLayerPickerSelectedSeat,
    snapshot: SeatLayerPickerSnapshot?,
): PickerSuiteFace? {
    val named = seat.suite ?: return null
    val told = snapshot?.suites?.firstOrNull { it.id == named.id }
    return PickerSuiteFace(
        id = named.id,
        name = told?.name ?: named.name,
        guests = told?.guests ?: named.seats,
        told = told,
    )
}

/** The suite [line] is one seat of, or null for a ticket of its own. */
internal fun pickerSuiteBehind(
    line: SeatLayerPickerCartLine,
    snapshot: SeatLayerPickerSnapshot?,
): PickerSuiteFace? {
    val id = line.suiteId ?: line.suite?.id ?: return null
    val told = snapshot?.suites?.firstOrNull { it.id == id }
    val named = line.suite
        ?: snapshot?.selection?.firstNotNullOfOrNull { seat -> seat.suite?.takeIf { it.id == id } }
    return PickerSuiteFace(
        id = id,
        name = told?.name ?: named?.name ?: line.sectionLabel ?: line.displayLabel ?: line.label,
        guests = told?.guests
            ?: named?.seats
            ?: snapshot?.cartLines.orEmpty().count { it.suiteId == id },
        told = told,
    )
}

/**
 * [lines] with one line for each suite, where the first of its seats stood.
 *
 * Any one of a suite's lines gives back the whole of it, so the first is all a
 * card needs.
 */
internal fun pickerSuitesAsOne(
    lines: List<SeatLayerPickerCartLine>,
): List<SeatLayerPickerCartLine> {
    val seen = mutableSetOf<String>()
    return lines.filter { line ->
        val id = line.suiteId ?: line.suite?.id
        id == null || seen.add(id)
    }
}

/** What the buyer knows each seat of a suite as, by the seat's own label. */
internal fun pickerSuiteNames(snapshot: SeatLayerPickerSnapshot?): Map<String, String> {
    snapshot ?: return emptyMap()
    return buildMap {
        snapshot.suites.forEach { suite -> suite.labels.forEach { put(it, suite.name) } }
        snapshot.selection.forEach { seat ->
            seat.suite?.let { putIfAbsent(seat.label, it.name) }
        }
    }
}

/** The two cells a suite's card names it with: its name and its guests. */
internal fun pickerSuiteCells(
    suite: PickerSuiteFace,
    strings: SeatLayerPickerStrings,
): List<SeatLayerIdentityCell> = listOfNotNull(
    SeatLayerIdentityCell(
        eyebrow = strings.sectionWord,
        value = suite.name,
        longSection = suite.name.length > SeatLayerSizeTokens.CONFIRM_SECTION_SHORT_MAX,
    ),
    SeatLayerIdentityCell(eyebrow = strings.guestsWord, value = suite.guests.toString())
        .takeIf { suite.guests > 0 },
)
