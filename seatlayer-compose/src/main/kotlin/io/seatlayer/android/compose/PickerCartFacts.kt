package io.seatlayer.android.compose

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.seatlayer.android.SeatLayerPickerCartLine
import io.seatlayer.android.SeatLayerPickerCategory
import io.seatlayer.android.SeatLayerPickerSeatNote
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPriceOffer

/*
 * What the cart says about a ticket: the place it is in, and where in that place.
 */

/**
 * One fact about a ticket: the word that says what it is, and its value. Either
 * may be empty: "2 tickets" is all word, a bare label all value.
 */
internal data class PickerCartFact(
    val word: String,
    val value: String = "",
    /** Whether a line never breaks inside it, as in "4 guests". */
    val whole: Boolean = false,
) {
    /** How the fact is written and read out: "Row D". */
    val text: String
        get() = listOf(word, value).filter(String::isNotEmpty).joinToString(" ")
}

/** What one ticket says: "Stalls B · Row C · Seat 9". */
internal data class PickerCartWords(
    val name: String,
    val facts: List<PickerCartFact>,
    /** Where a suite sits, on a line of its own. */
    val place: String? = null,
    /** The row or the table of a numbered seat, first of its [facts]. Its seats share a card. */
    val row: PickerCartFact? = null,
    /** Whether that is a table: one with the number of a row is another place. */
    val atTable: Boolean = false,
    /** The number of a seat that has a [row]. */
    val seatNumber: String? = null,
    /** The ticket type, last of the [facts], where the buyer had one to choose. */
    val type: String = "",
)

/** "Table 7" for a table booked as one, which has no row and no seat. Null for every other ticket. */
internal fun pickerCartTableName(
    line: SeatLayerPickerCartLine,
    seat: SeatLayerPickerSelectedSeat?,
    strings: SeatLayerPickerStrings,
): String? {
    if (line.objectType != "table" || seat?.bookingMode.isNullOrBlank()) return null
    val name = firstWord(line.rowLabel, seat?.rowLabel)
        ?: firstWord(line.displayLabel, seat?.displayLabel)
        ?: line.label
    return pickerTableName(name, strings)
}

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
    val category = snapshot?.categories?.firstOrNull { it.key == line.categoryKey }
    val type = pickerChosenTier(line, seat, category)?.let(::PickerCartFact)
    val label = line.displayLabel ?: line.label
    if (line.objectType == "ga") {
        // A standing area is a place of its own, and the line names it.
        return PickerCartWords(
            name = label,
            facts = listOfNotNull(PickerCartFact(strings.ticketCount(line.quantity), whole = true), type),
        )
    }
    // The line's own address first, the seat's second: a ticket the buyer never
    // tapped has no seat on the map behind it.
    val section = firstWord(line.sectionLabel, seat?.sectionLabel)
    val rowLabel = firstWord(line.rowLabel, seat?.rowLabel)
    pickerCartTableName(line, seat, strings)?.let { table ->
        return PickerCartWords(
            name = table,
            facts = listOfNotNull(PickerCartFact(strings.guestCount(line.quantity), whole = true), type),
        )
    }
    val name = section ?: category?.label ?: label
    val row = pickerRowLabel(rowLabel, section, pickerSectionCode(snapshot, section))
        .takeIf(String::isNotEmpty)
        ?.let { PickerCartFact(seat?.let { seatLayerRowWord(seat, strings) } ?: strings.rowWord, it) }
    val number = firstWord(line.seatNumber, seat?.seatNumber)
    val place = listOfNotNull(
        row,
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
    return PickerCartWords(
        name = name,
        facts = place + listOfNotNull(type),
        row = row.takeIf { number != null },
        atTable = line.objectType == "table" || seat?.objectType == "table",
        seatNumber = number.takeIf { row != null },
        type = type?.word.orEmpty(),
    )
}

private fun firstWord(vararg words: String?): String? =
    words.firstNotNullOfOrNull { it?.trim()?.takeIf(String::isNotEmpty) }

/**
 * The ticket type of [line], where the buyer had more than one to choose from. A
 * line without a seat of its own has the types of its [category].
 */
private fun pickerChosenTier(
    line: SeatLayerPickerCartLine,
    seat: SeatLayerPickerSelectedSeat?,
    category: SeatLayerPickerCategory?,
): String? {
    val tiers = seat?.tiers ?: category?.tiers.orEmpty()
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
 * [name] and [facts] as one run of words. The place and the values are in the
 * ink. A text too long for its card wraps between two facts and never inside one.
 */
internal fun pickerCartText(
    name: String,
    facts: List<PickerCartFact>,
    ink: SpanStyle,
    /** Writes the words of the facts in the ink too. */
    plain: Boolean = false,
    /** What stands behind the name, or behind the facts where there is none: the mark of an offer. */
    mark: AnnotatedString.Builder.() -> Unit = {},
): AnnotatedString = buildAnnotatedString {
    val words = if (plain) ink else SpanStyle()
    if (name.isNotEmpty()) {
        withStyle(ink) { append(name) }
        mark()
    }
    facts.forEachIndexed { index, fact ->
        if (index > 0 || name.isNotEmpty()) append("\u00a0· ")
        if (fact.value.isEmpty()) {
            withStyle(words) { append(if (fact.whole) fact.word.replace(' ', '\u00a0') else fact.word) }
        } else {
            if (fact.word.isNotEmpty()) {
                withStyle(words) { append(fact.word.replace(' ', '\u00a0') + "\u00a0") }
            }
            withStyle(ink) { append(fact.value) }
        }
    }
    if (name.isEmpty()) mark()
}

/**
 * A place, and where in it: "Stalls B · Row C · Seat 9". Behind the name stands
 * the mark of the [offer] that sets the price.
 */
@Composable
internal fun PickerCartText(
    modifier: Modifier = Modifier,
    name: String = "",
    facts: List<PickerCartFact> = emptyList(),
    offer: SeatLayerPriceOffer? = null,
    /** Whether all of it is in the ink, as the heading of a row's card. */
    plain: Boolean = false,
) {
    if (name.isEmpty() && facts.isEmpty()) return
    val theme = LocalSeatLayerPickerScope.current.theme
    val offerName = offer?.name
    val extent = with(LocalDensity.current) { SeatLayerSizeTokens.OFFER_MARK_SIZE.dp.toSp() }
    Text(
        text = pickerCartText(
            name = name,
            facts = facts,
            ink = SpanStyle(
                color = theme.text,
                fontWeight = FontWeight(SeatLayerTypeTokens.CART_VALUE_WEIGHT),
            ),
            plain = plain,
        ) {
            if (offerName != null) {
                append('\u00a0')
                appendInlineContent(OFFER_MARK, offerName)
            }
        },
        modifier = modifier,
        color = theme.mutedText,
        style = pickerCartLineStyle(
            size = SeatLayerTypeTokens.CART_TEXT_SIZE,
            weight = SeatLayerTypeTokens.CART_TEXT_WEIGHT,
        ),
        inlineContent = if (offerName == null) {
            emptyMap()
        } else {
            mapOf(
                OFFER_MARK to InlineTextContent(
                    Placeholder(extent, extent, PlaceholderVerticalAlign.TextCenter),
                ) { PickerOfferMark(offer.earlyBird, pickerOfferInk(theme)) },
            )
        },
    )
}

/** The type of one line of a cart card. */
@Composable
internal fun pickerCartLineStyle(size: Float, weight: Int): TextStyle =
    LocalTextStyle.current.copy(
        fontSize = size.sp,
        fontWeight = FontWeight(weight),
        fontFamily = LocalSeatLayerPickerScope.current.theme.fontFamily,
        lineHeight = SeatLayerSizeTokens.CART_LINE_HEIGHT.sp,
        letterSpacing = 0.sp,
        lineHeightStyle = PICKER_WHOLE_LINES,
        fontFeatureSettings = TABULAR_FIGURES,
    )

private const val OFFER_MARK = "offer"
