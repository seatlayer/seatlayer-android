package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerSnapshot
import java.text.BreakIterator

/*
 * What the seat card says: the seat's name and where it is, the numbers of several
 * seats, what they cost, and the app's own lines.
 */

/** Joins the facts of one place: "Stalls D · Standard". */
internal const val PICKER_FACT_SEPARATOR: String = " · "

/**
 * What a card is about, in two lines: where it is ("Stalls D · Standard", may be
 * empty), and what it is called ("Row D, seats 3 to 5").
 */
internal data class PickerSeatCardNames(val place: String, val title: String)

/**
 * The names on the card about [seats], the first of which was pressed.
 *
 * [category] is the category's name, or null where the card leaves it out. For a
 * whole [suite] that is what kind of a sale it is.
 */
internal fun pickerSeatCardNames(
    seats: List<SeatLayerPickerSelectedSeat>,
    snapshot: SeatLayerPickerSnapshot?,
    strings: SeatLayerPickerStrings,
    category: String?,
    suite: PickerSuiteFace? = null,
    inCart: Boolean = false,
): PickerSeatCardNames {
    val seat = seats.first()
    val kind = category?.trim().orEmpty()
    if (suite != null) {
        val guests = suite.told?.guestsText?.ifEmpty { null }
            ?: "${strings.guestsWord} ${suite.guests}".takeIf { suite.guests > 0 }
        return PickerSeatCardNames(
            place = pickerFacts(kind, guests),
            title = suite.name.trim().ifEmpty { seat.buyerFacingLabel },
        )
    }
    val section = seat.sectionLabel?.trim().orEmpty()
    val named = kind.takeUnless { it.equals(section, ignoreCase = true) }
    // A ticket in the cart has its type already, where there was one to choose.
    val bought = seat.tiers.takeIf { inCart && it.size > 1 }
        ?.firstOrNull { it.id == seat.tierId }?.name
    val table = seatLayerTableIdentityCells(seat, strings, inCart)
        ?: return PickerSeatCardNames(
            place = pickerFacts(section, named, bought),
            title = pickerSeatTitle(seats, snapshot, strings),
        )
    val party = table.dropLast(1).filterNot(SeatLayerIdentityCell::isEmpty)
        .map(SeatLayerIdentityCell::words)
    return PickerSeatCardNames(
        place = pickerFacts(section, named, bought, *party.toTypedArray()),
        title = table.last().words(),
    )
}

/** What there is of [facts], on one line. */
internal fun pickerFacts(vararg facts: String?): String =
    facts.filterNot(String?::isNullOrBlank).joinToString(PICKER_FACT_SEPARATOR)

private fun pickerSeatTitle(
    seats: List<SeatLayerPickerSelectedSeat>,
    snapshot: SeatLayerPickerSnapshot?,
    strings: SeatLayerPickerStrings,
): String {
    val seat = seats.first()
    val number = seat.seatNumber?.trim().orEmpty()
    if (seat.objectType == "booth" || number.isEmpty()) {
        return seat.displayLabel ?: seat.rowLabel ?: seat.label
    }
    val several = seats.size > 1
    val numbers = if (several) {
        pickerSeatNumbers(
            seats.map { it.seatNumber?.trim()?.ifEmpty { null } ?: it.buyerFacingLabel },
            strings,
        )
    } else {
        number
    }
    val row = pickerRowLabel(
        seat.rowLabel,
        seat.sectionLabel,
        pickerSectionCode(snapshot, seat.sectionLabel),
    )
    if (row.isEmpty()) {
        return if (several) strings.seatsAlone(numbers) else strings.seatAlone(numbers)
    }
    // The sentence has the word for a row in it. A box, a bench or a chart's own
    // word stands in its place.
    val sentence = if (several) strings.rowSeats(row, numbers) else strings.rowSeat(row, numbers)
    val word = seatLayerRowWord(seat, strings)
    if (word.equals(strings.rowWord, ignoreCase = true) || sentence.contains(word, ignoreCase = true)) {
        return sentence
    }
    val place = "$word $row"
    return if (several) strings.placeSeats(place, numbers) else strings.placeSeat(place, numbers)
}

/** "3", "3 and 4", "3 to 5", and "1, 3, and 5" where the row counts in twos. */
internal fun pickerSeatNumbers(numbers: List<String>, strings: SeatLayerPickerStrings): String {
    val ranks = numbers.mapNotNull(::seatRank)
    val counts = ranks.size == numbers.size
    val sorted = if (counts) numbers.sortedBy(::seatRank) else numbers
    return when {
        sorted.size < 2 -> sorted.firstOrNull().orEmpty()
        sorted.size == 2 -> strings.listPair(sorted[0], sorted[1])
        counts && ranks.sorted().zipWithNext().all { (one, next) -> next - one == 1L } ->
            strings.seatRange(sorted.first(), sorted.last())
        else -> {
            val before = sorted.subList(1, sorted.size - 1).fold(sorted.first(), strings::listMiddle)
            strings.listLast(before, sorted.last())
        }
    }
}

/** Where a seat's number stands in a count: 7 for "7", 67 for "C"; null for one that counts nothing. */
private fun seatRank(number: String): Long? = when {
    number.isNotEmpty() && number.all { it in '0'..'9' } -> number.toLongOrNull()
    number.length == 1 && number[0].uppercaseChar() in 'A'..'Z' -> number[0].uppercaseChar().code.toLong()
    else -> null
}

/** What a seat card says a purchase costs: all of it, and one of several at the same price. */
internal data class PickerSeatCardPrice(val whole: String, val each: String? = null)

/**
 * What [seats] cost in the ticket type [tierId], or null where the page has not
 * said it. A [suite] has one price, which no one seat of it knows.
 */
internal fun SeatLayerPickerScope.pickerSeatCardPrice(
    seats: List<SeatLayerPickerSelectedSeat>,
    tierId: String?,
    suite: PickerSuiteFace?,
): PickerSeatCardPrice? {
    if (suite != null) {
        val told = suite.told ?: return null
        return PickerSeatCardPrice(pickerMoney(told.price, told.currency))
    }
    // A table that is sold whole costs its price for each guest, as in the cart.
    val prices = seats.flatMap { seat ->
        List(seatLayerGuestsOf(seat)) { seat.tiers.firstOrNull { it.id == tierId }?.price ?: seat.price }
    }
    val pressed = seats.first()
    val currency = pressed.tiers.firstOrNull { it.id == tierId }?.currency ?: pressed.currency
    val same = prices.size > 1 && prices.distinct().size == 1
    return PickerSeatCardPrice(
        whole = pickerMoney(prices.sum(), currency),
        each = if (same) strings.priceEach(pickerMoney(prices.first(), currency)) else null,
    )
}

/** This seat in the ticket type [tierId], at that type's price; itself where it has no such type. */
internal fun SeatLayerPickerSelectedSeat.soldAs(tierId: String?): SeatLayerPickerSelectedSeat {
    val tier = tiers.firstOrNull { it.id == tierId } ?: return this
    if (tier.id == this.tierId) return this
    return copy(tierId = tier.id, price = tier.price, currency = tier.currency ?: currency)
}

/** The app's own lines for the card about [seat]. A function that throws is a card without them. */
internal fun SeatLayerSeatCardOptions.ownWords(
    seat: SeatLayerPickerSelectedSeat,
    intent: SeatLayerPickerCardIntent,
): List<String> = runCatching { text?.invoke(seat, intent) }.getOrNull().orEmpty()
    .map(String::trim)
    .filter(String::isNotEmpty)
    .take(OWN_LINES)
    .map(::cutToRoom)

/** [line], cut between two letters where it is longer than the card has room for. */
private fun cutToRoom(line: String): String {
    if (line.length <= OWN_LETTERS) return line
    val letters = BreakIterator.getCharacterInstance().apply { setText(line) }
    val ends = generateSequence { letters.next().takeIf { it != BreakIterator.DONE } }
        .take(OWN_LETTERS + 1)
        .toList()
    return if (ends.size <= OWN_LETTERS) line else line.substring(0, ends[OWN_LETTERS - 2]).trimEnd() + "…"
}

private const val OWN_LINES = 2
private const val OWN_LETTERS = 160
