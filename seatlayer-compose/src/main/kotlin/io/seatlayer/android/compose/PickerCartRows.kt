package io.seatlayer.android.compose

/*
 * Which tickets of the cart share a card, and in what order they stand on it.
 */

/**
 * The cards of the cart: the seats of one row together, where the first of them
 * stood, and every other ticket on its own.
 *
 * The seats of a row stand in the order of their numbers. Those that are [held]
 * by the host and those that are not stand on two cards.
 */
internal fun <T> pickerCartCards(
    tickets: List<T>,
    held: (T) -> Boolean = { false },
    words: (T) -> PickerCartWords,
): List<List<T>> {
    val rows = mutableMapOf<Triple<String, String, Boolean>, MutableList<T>>()
    val cards = mutableListOf<MutableList<T>>()
    tickets.forEach { ticket ->
        val said = words(ticket)
        val key = said.row?.let { Triple(said.name, it.text, held(ticket)) }
        val row = key?.let(rows::get)
        if (row != null) {
            row += ticket
        } else {
            val card = mutableListOf(ticket)
            if (key != null) rows[key] = card
            cards += card
        }
    }
    return cards.map { card ->
        card.sortedWith { one, other ->
            pickerCompareSeats(words(one).seatNumber.orEmpty(), words(other).seatNumber.orEmpty())
        }
    }
}

private val NUMBERS_AND_WORDS = Regex("[0-9]+|[^0-9]+")

/** Seat 6 before seat 10, and 10 before 10A. */
internal fun pickerCompareSeats(one: String, other: String): Int {
    val left = NUMBERS_AND_WORDS.findAll(one).map(MatchResult::value).toList()
    val right = NUMBERS_AND_WORDS.findAll(other).map(MatchResult::value).toList()
    left.zip(right).forEach { (a, b) ->
        val first = a.toLongOrNull()
        val second = b.toLongOrNull()
        val order = if (first != null && second != null) first.compareTo(second) else a.compareTo(b)
        if (order != 0) return order
    }
    return left.size.compareTo(right.size)
}
