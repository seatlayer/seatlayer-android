package io.seatlayer.android.compose

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import io.seatlayer.android.SeatLayerPickerCartLine
import io.seatlayer.android.SeatLayerPickerSeatNote
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerSnapshot

/*
 * What a cart card says: the name on its first line, and under it where in that
 * place the ticket is.
 */

/**
 * One fact about a ticket: the word that says what it is, and its value. Either
 * may be empty: "2 tickets" is all word, a bare label all value.
 */
internal data class PickerCartFact(val word: String, val value: String = "") {
    /** How the fact is written and read out: "Row D". */
    val text: String
        get() = listOf(word, value).filter(String::isNotEmpty).joinToString(" ")
}

/** The two lines of one cart card, and the third a suite may have. */
internal data class PickerCartWords(
    val name: String,
    val facts: List<PickerCartFact>,
    val place: String? = null,
)

/**
 * The words of [line]. [seat] is the seat behind it, where the map has one.
 *
 * A seat says its row and its number, a table booked as one its guests, a whole
 * suite the page's own words, a standing area how many tickets it holds. The
 * ticket type follows where the buyer had one to choose. The category is left
 * out: its colour leads the card.
 */
internal fun pickerCartWords(
    line: SeatLayerPickerCartLine,
    seat: SeatLayerPickerSelectedSeat?,
    snapshot: SeatLayerPickerSnapshot?,
    strings: SeatLayerPickerStrings,
): PickerCartWords {
    pickerSuiteBehind(line, snapshot)?.let { suite ->
        return PickerCartWords(
            name = suite.name,
            facts = suite.facts(strings),
            place = suite.told?.placeText?.takeIf(String::isNotBlank),
        )
    }
    val type = pickerChosenTier(line, seat)?.let(::PickerCartFact)
    val label = line.displayLabel ?: line.label
    if (line.objectType == "ga") {
        // A standing area is a place of its own, and the line names it.
        return PickerCartWords(
            name = label,
            facts = listOfNotNull(PickerCartFact(strings.ticketCount(line.quantity)), type),
        )
    }
    // The line's own address first, the seat's second: a ticket the buyer never
    // tapped has no seat on the map behind it.
    val section = firstWord(line.sectionLabel, seat?.sectionLabel)
    val rowLabel = firstWord(line.rowLabel, seat?.rowLabel)
    if (line.objectType == "table" && !seat?.bookingMode.isNullOrBlank()) {
        val table = rowLabel ?: firstWord(line.displayLabel, seat?.displayLabel) ?: line.label
        return PickerCartWords(
            name = "${strings.tableWord} $table",
            facts = listOfNotNull(
                PickerCartFact(pickerWordInSentence(strings.guestsWord), line.quantity.toString()),
                type,
            ),
        )
    }
    val category = snapshot?.categories?.firstOrNull { it.key == line.categoryKey }?.label
    val name = section ?: category ?: label
    val row = pickerRowLabel(rowLabel, section, pickerSectionCode(snapshot, section))
    val number = firstWord(line.seatNumber, seat?.seatNumber)
    val place = listOfNotNull(
        row.takeIf(String::isNotEmpty)?.let {
            PickerCartFact(seat?.let { seatLayerRowWord(seat, strings) } ?: strings.rowWord, it)
        },
        when {
            number != null -> PickerCartFact(
                seat?.let { seatLayerPlaceWord(seat, strings) }
                    ?: pickerWordInSentence(strings.seatWord),
                number,
            )
            // A label that is not a number stands without the word for a seat.
            label != name -> PickerCartFact(word = "", value = label)
            else -> null
        },
    )
    return PickerCartWords(name = name, facts = place + listOfNotNull(type))
}

private fun firstWord(vararg words: String?): String? =
    words.firstNotNullOfOrNull { it?.trim()?.takeIf(String::isNotEmpty) }

/** The ticket type of [line], where the buyer had more than one to choose from. */
private fun pickerChosenTier(
    line: SeatLayerPickerCartLine,
    seat: SeatLayerPickerSelectedSeat?,
): String? {
    val tiers = seat?.tiers.orEmpty()
    if (tiers.size < 2) return null
    val id = line.tierId ?: seat?.tierId
    return tiers.firstOrNull { it.id == id }?.name?.trim()?.takeIf(String::isNotEmpty)
}

private fun PickerSuiteFace.facts(strings: SeatLayerPickerStrings): List<PickerCartFact> = when {
    told != null -> listOf(told.guestsText, told.kindText)
        .filter(String::isNotBlank)
        .map { PickerCartFact(it) }
    guests > 0 -> listOf(
        PickerCartFact(pickerWordInSentence(strings.guestsWord), guests.toString()),
    )
    else -> emptyList()
}

/** The whole card as one sentence, for a reader who cannot see the columns. */
internal fun pickerCartSpokenLabel(
    words: PickerCartWords,
    categoryLabel: String?,
    amount: String,
    notes: List<SeatLayerPickerSeatNote>,
    strings: SeatLayerPickerStrings,
    /** The name of the ticket offer that sets the price. */
    offer: String? = null,
): String = buildList {
    // On a chart with no sections the category is the card's name already.
    categoryLabel
        ?.takeIf { it.isNotBlank() && !it.equals(words.name, ignoreCase = true) }
        ?.let(::add)
    add(strings.seatIdentity(listOf(words.name) + words.facts.map(PickerCartFact::text)))
    words.place?.let(::add)
    offer?.let(::add)
    if (amount.isNotEmpty()) add(amount)
    notes.forEach { note ->
        val title = seatLayerSeatNoteTitle(note.labelKey, strings)
        add(if (note.note.isNullOrBlank()) title else "$title: ${note.note}")
    }
}.joinToString(separator = ", ")

/**
 * [facts] as one line of words. The words are quiet and the values in the ink. A
 * line too long for its card wraps between two facts and never inside one.
 */
internal fun pickerCartFactsText(
    facts: List<PickerCartFact>,
    value: SpanStyle,
): AnnotatedString = buildAnnotatedString {
    facts.forEachIndexed { index, fact ->
        if (index > 0) append("\u00a0· ")
        if (fact.value.isEmpty()) {
            append(fact.word)
        } else {
            if (fact.word.isNotEmpty()) append(fact.word.replace(' ', '\u00a0') + "\u00a0")
            withStyle(value) { append(fact.value) }
        }
    }
}

/** The second line of a cart card. */
@Composable
internal fun PickerCartFactsLine(facts: List<PickerCartFact>, modifier: Modifier = Modifier) {
    if (facts.isEmpty()) return
    val theme = LocalSeatLayerPickerScope.current.theme
    Text(
        text = pickerCartFactsText(
            facts,
            SpanStyle(
                color = theme.text,
                fontWeight = FontWeight(SeatLayerTypeTokens.CART_CARD_VALUE_WEIGHT),
            ),
        ),
        modifier = modifier,
        color = theme.mutedText,
        style = pickerCartLineStyle(
            size = SeatLayerTypeTokens.CART_CARD_POSITION_SIZE,
            weight = SeatLayerTypeTokens.CART_CARD_POSITION_WEIGHT,
            line = SeatLayerSizeTokens.CART_FACT_LINE_HEIGHT,
        ),
    )
}

/** The type of one line of a cart card. */
@Composable
internal fun pickerCartLineStyle(size: Float, weight: Int, line: Float): TextStyle =
    LocalTextStyle.current.copy(
        fontSize = size.sp,
        fontWeight = FontWeight(weight),
        fontFamily = LocalSeatLayerPickerScope.current.theme.fontFamily,
        lineHeight = line.sp,
        letterSpacing = 0.sp,
        lineHeightStyle = PICKER_WHOLE_LINES,
        fontFeatureSettings = TABULAR_FIGURES,
    )
