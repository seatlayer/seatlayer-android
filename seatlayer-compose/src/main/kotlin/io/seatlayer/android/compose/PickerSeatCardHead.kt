package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerSnapshot

/*
 * The first lines of the seat card: which seat this is, what it costs, and the
 * category it belongs to.
 */

/** Joins the facts of one place: "Stalls D · Row D · Seat 6". */
internal const val PICKER_FACT_SEPARATOR: String = " · "

/** Joins a word to its value, so no line ever ends between "Row" and "D". */
private const val NO_BREAK_SPACE = '\u00a0'

/**
 * A place in the two halves it is read in: the section, or the suite's name,
 * and where in it. Either may be empty.
 */
internal data class PickerSeatPlace(val section: String, val place: String) {
    /** Both halves on one line. */
    val sentence: String
        get() = listOf(section, place).filter(String::isNotEmpty)
            .joinToString(PICKER_FACT_SEPARATOR)
}

/**
 * Where [seat] is, for the card's first line. A fact the page left empty is
 * left out, and a whole suite is named by itself and the guests it holds.
 */
internal fun pickerSeatPlace(
    seat: SeatLayerPickerSelectedSeat,
    snapshot: SeatLayerPickerSnapshot?,
    strings: SeatLayerPickerStrings,
    inCart: Boolean = false,
): PickerSeatPlace {
    val suite = pickerSuiteBehind(seat, snapshot)
    val told = suite?.told?.guestsText.orEmpty()
    val cells = seatLayerCardCells(seat, snapshot, strings, inCart)
    val facts = if (told.isNotEmpty()) {
        listOf(told)
    } else {
        cells.filterNot { it.names(strings) || it.isEmpty }.map(SeatLayerIdentityCell::words)
    }
    return PickerSeatPlace(
        section = cells.firstOrNull { it.names(strings) && !it.isEmpty }?.value.orEmpty(),
        place = facts.joinToString(PICKER_FACT_SEPARATOR) { it.replace(' ', NO_BREAK_SPACE) },
    )
}

private fun SeatLayerIdentityCell.names(strings: SeatLayerPickerStrings): Boolean =
    eyebrow == strings.sectionWord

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
 * The card's name for a seat, and the category's colour and name with it. Read
 * out in the order of the question: the seat, its price, then its category.
 * [priceWords] stands after the category where no [price] is shown.
 */
@Composable
internal fun SeatLayerSeatCardHead(
    place: PickerSeatPlace,
    spoken: String,
    color: Color,
    category: String?,
    modifier: Modifier = Modifier,
    price: String? = null,
    priceWords: String? = null,
) {
    val scope = LocalSeatLayerPickerScope.current
    val name = pickerCardNameStyle()
    Row(
        modifier = modifier
            .pickerReadingOrderGroup()
            .fillMaxWidth()
            .heightIn(min = SeatLayerSizeTokens.CONFIRM_IDENTITY_HEIGHT.dp)
            .padding(
                start = SeatLayerSizeTokens.CONFIRM_HEAD_PAD_X.dp,
                end = SeatLayerSizeTokens.CONFIRM_HEAD_PAD_X.dp,
                top = SeatLayerSizeTokens.CONFIRM_HEAD_PAD_TOP.dp,
            ),
    ) {
        PickerFirstLine(name) {
            PickerCategoryDot(color, SeatLayerSizeTokens.CONFIRM_DOT.dp)
        }
        Spacer(Modifier.width(SeatLayerSizeTokens.CONFIRM_HEAD_GAP.dp))
        Column(Modifier.weight(1f)) {
            PickerPlaceText(
                place,
                name,
                Modifier.clearAndSetSemantics {
                    contentDescription = spoken
                    traversalIndex = 0f
                },
            )
            PickerCategoryLine(category, priceWords)
        }
        if (price != null) {
            Spacer(Modifier.width(PRICE_GAP))
            SeatLayerPickerText(
                price,
                modifier = Modifier.semantics { traversalIndex = 1f },
                color = scope.theme.text,
                fontSize = SeatLayerSizeTokens.CONFIRM_PRICE_FONT_SIZE.sp,
                fontWeight = FontWeight.W800,
                maxLines = 1,
                softWrap = false,
                style = LocalTextStyle.current.copy(
                    lineHeight = LINE_HEIGHT.em,
                    lineHeightStyle = PICKER_WHOLE_LINES,
                    fontFeatureSettings = TABULAR_FIGURES,
                ),
            )
        }
    }
}

/** The category, then what stands for a price in the ink of one; nothing without either. */
@Composable
private fun PickerCategoryLine(category: String?, priceWords: String?) {
    val theme = LocalSeatLayerPickerScope.current.theme
    val modifier = Modifier
        .semantics { traversalIndex = 2f }
        .padding(top = SeatLayerSizeTokens.CONFIRM_META_GAP.dp)
    val style = LocalTextStyle.current.copy(lineHeight = 1.3.em)
    if (!priceWords.isNullOrEmpty()) {
        Text(
            text = buildAnnotatedString {
                if (!category.isNullOrEmpty()) append(category + PICKER_FACT_SEPARATOR)
                withStyle(SpanStyle(color = theme.text)) { append(priceWords) }
            },
            modifier = modifier,
            color = theme.mutedText,
            fontSize = SeatLayerSizeTokens.CONFIRM_META_FONT_SIZE.sp,
            fontWeight = FontWeight.W600,
            fontFamily = theme.fontFamily,
            style = style,
        )
    } else if (category != null) {
        SeatLayerPickerText(
            category,
            modifier = modifier,
            color = theme.mutedText,
            fontSize = SeatLayerSizeTokens.CONFIRM_META_FONT_SIZE.sp,
            fontWeight = FontWeight.W600,
            style = style,
        )
    }
}

/** How the card writes the seat's name. */
@Composable
private fun pickerCardNameStyle(): TextStyle {
    val scope = LocalSeatLayerPickerScope.current
    return LocalTextStyle.current.copy(
        color = scope.theme.text,
        fontSize = SeatLayerSizeTokens.CONFIRM_NAME_FONT_SIZE.sp,
        fontWeight = FontWeight.W700,
        fontFamily = scope.theme.fontFamily,
        lineHeight = LINE_HEIGHT.em,
        lineHeightStyle = PICKER_WHOLE_LINES,
    )
}

/** Every line, the first and the last too, takes its whole height. */
internal val PICKER_WHOLE_LINES: LineHeightStyle =
    LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/**
 * The section and the place in it: one sentence where it fits, else the section
 * with the place whole under it. Nothing is cut; a longer name wraps.
 */
@Composable
internal fun PickerPlaceText(
    place: PickerSeatPlace,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val fits = place.section.isEmpty() || place.place.isEmpty() ||
            measurer.measure(place.sentence, style, softWrap = false, maxLines = 1)
                .size.width <= constraints.maxWidth
        if (fits) {
            SeatLayerPickerText(place.sentence, style = style)
        } else {
            Column {
                SeatLayerPickerText(place.section, style = style)
                SeatLayerPickerText(place.place, style = style)
            }
        }
    }
}

/** Centres [content] on the first line of text drawn in [style], at any text size. */
@Composable
internal fun PickerFirstLine(style: TextStyle, content: @Composable () -> Unit) {
    val line = with(LocalDensity.current) {
        (style.fontSize.value * LINE_HEIGHT).sp.toDp()
    }
    Box(Modifier.height(line), contentAlignment = Alignment.Center) { content() }
}

/** The category's colour, with a thin ring that keeps a pale colour visible. */
@Composable
internal fun PickerCategoryDot(color: Color, size: Dp, modifier: Modifier = Modifier) {
    val theme = LocalSeatLayerPickerScope.current.theme
    // The ring stands outside the dot and takes no room of its own.
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .requiredDot(size + DOT_RING * 2)
                .background(theme.divider.copy(alpha = theme.divider.alpha * RING_STRENGTH)),
        )
        Box(Modifier.requiredDot(size + DOT_GAP * 2).background(theme.surface))
        Box(Modifier.requiredDot(size).background(color))
    }
}

private fun Modifier.requiredDot(size: Dp): Modifier = requiredSize(size).clip(CircleShape)

private val PRICE_GAP: Dp = 10.dp
private val DOT_GAP: Dp = 2.dp
private val DOT_RING: Dp = 3.dp
private const val RING_STRENGTH = 0.8f
private const val LINE_HEIGHT = 1.25f

/** Every digit takes the same width, so prices line up. */
internal const val TABULAR_FIGURES: String = "tnum"
