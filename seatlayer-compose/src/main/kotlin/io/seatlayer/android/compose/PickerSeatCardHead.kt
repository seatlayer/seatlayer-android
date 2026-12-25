package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/*
 * The first lines of a card: where the seat is, then what it is called and what it
 * costs.
 */

/**
 * Says [names] and [price].
 *
 * [color] is the category's own, or null for a card that leaves it out. A price
 * that is a sentence of its own ("Price on request", [priceQuiet]) stands in a small
 * line under the name. [besideClose] is a card without a view: the way out then
 * stands at the end of the first line.
 */
@Composable
internal fun PickerSeatCardHead(
    names: PickerSeatCardNames,
    color: Color?,
    price: PickerSeatCardPrice?,
    besideClose: Boolean,
    modifier: Modifier = Modifier,
    priceQuiet: Boolean = false,
) {
    val each = price?.each.takeUnless { priceQuiet }
    Column(modifier.fillMaxWidth()) {
        if (names.place.isNotEmpty() || each != null) {
            PlaceLine(
                place = names.place,
                color = color,
                each = each,
                modifier = Modifier.padding(
                    end = if (besideClose) CLOSE_ROOM else 0.dp,
                    bottom = SeatLayerSizeTokens.CONFIRM_META_GAP.dp,
                ),
            )
        }
        NameLine(names.title, price?.whole.takeUnless { priceQuiet })
        if (priceQuiet && !price?.whole.isNullOrEmpty()) {
            SeatLayerPickerText(
                price?.whole.orEmpty(),
                modifier = Modifier.padding(top = SeatLayerSizeTokens.CONFIRM_META_GAP.dp),
                style = placeStyle(),
            )
        }
    }
}

/** "● Stalls D · Standard", and at its end what one of several seats costs. */
@Composable
private fun PlaceLine(place: String, color: Color?, each: String?, modifier: Modifier) {
    val style = placeStyle()
    Row(modifier.fillMaxWidth()) {
        Row(Modifier.weight(1f).alignBy(LastBaseline)) {
            if (place.isNotEmpty()) {
                if (color != null) {
                    PickerFirstLine(style) { PickerCategoryDot(color) }
                    Spacer(Modifier.width(SeatLayerSizeTokens.CONFIRM_HEAD_GAP.dp))
                }
                SeatLayerPickerText(place, style = style)
            }
        }
        if (each != null) {
            Spacer(Modifier.width(SeatLayerSizeTokens.CONFIRM_PRICE_GAP.dp))
            SeatLayerPickerText(
                each,
                modifier = Modifier.alignBy(LastBaseline),
                maxLines = 1,
                softWrap = false,
                style = style.copy(
                    fontWeight = FontWeight.W400,
                    fontFeatureSettings = TABULAR_FIGURES,
                ),
            )
        }
    }
}

/**
 * The name, and the price at its end. A name that does not fit beside the price is
 * drawn smaller and wraps: nothing is ever cut, and the price gives up nothing. Where
 * not even one of its words fits, the price stands under it.
 */
@Composable
private fun NameLine(name: String, price: String?) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val large = nameStyle(SeatLayerSizeTokens.CONFIRM_NAME_FONT_SIZE, NAME_LINE)
    val small = nameStyle(SeatLayerSizeTokens.CONFIRM_NAME_LONG_FONT_SIZE, LONG_NAME_LINE)
    val figures = nameStyle(SeatLayerSizeTokens.CONFIRM_PRICE_FONT_SIZE, NAME_LINE)
        .copy(fontFeatureSettings = TABULAR_FIGURES)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        fun width(text: String, style: TextStyle): Int =
            measurer.measure(text, style, softWrap = false, maxLines = 1).size.width
        val taken = if (price == null) {
            0
        } else {
            width(price, figures) +
                with(density) { SeatLayerSizeTokens.CONFIRM_PRICE_GAP.dp.roundToPx() }
        }
        val left = constraints.maxWidth - taken
        val fits = width(name, large) <= left
        val under = !fits && price != null &&
            measurer.measure(name, small).multiParagraph.minIntrinsicWidth > left
        val said: @Composable (Modifier) -> Unit = { modifier ->
            SeatLayerPickerText(
                name,
                // Said again when the buyer takes more seats or fewer.
                modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = if (fits) large else small,
            )
        }
        if (under) {
            Column(Modifier.fillMaxWidth()) {
                said(Modifier)
                SeatLayerPickerText(
                    price.orEmpty(),
                    modifier = Modifier.align(Alignment.End),
                    maxLines = 1,
                    softWrap = false,
                    style = figures,
                )
            }
        } else {
            // By the baseline: a script with tall letters has a taller line than a price.
            Row {
                said(Modifier.weight(1f).alignBy(LastBaseline))
                if (price != null) {
                    Spacer(Modifier.width(SeatLayerSizeTokens.CONFIRM_PRICE_GAP.dp))
                    SeatLayerPickerText(
                        price,
                        modifier = Modifier.alignBy(LastBaseline),
                        maxLines = 1,
                        softWrap = false,
                        style = figures,
                    )
                }
            }
        }
    }
}

@Composable
private fun placeStyle(): TextStyle {
    val theme = LocalSeatLayerPickerScope.current.theme
    return LocalTextStyle.current.copy(
        color = theme.mutedText,
        fontSize = SeatLayerSizeTokens.CONFIRM_META_FONT_SIZE.sp,
        fontWeight = FontWeight.W500,
        fontFamily = theme.fontFamily,
        lineHeight = PLACE_LINE.em,
        lineHeightStyle = PICKER_WHOLE_LINES,
    )
}

@Composable
private fun nameStyle(size: Float, line: Float): TextStyle {
    val theme = LocalSeatLayerPickerScope.current.theme
    return LocalTextStyle.current.copy(
        color = theme.text,
        fontSize = size.sp,
        fontWeight = FontWeight.W700,
        fontFamily = theme.fontFamily,
        letterSpacing = NAME_SPACING.em,
        lineHeight = line.em,
        lineHeightStyle = PICKER_WHOLE_LINES,
    )
}

/** Every line, the first and the last too, takes its whole height. */
internal val PICKER_WHOLE_LINES: LineHeightStyle =
    LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/**
 * Centres [content] on the first line of text drawn in [style], at any text size.
 * The style says its line height in ems.
 */
@Composable
internal fun PickerFirstLine(style: TextStyle, content: @Composable () -> Unit) {
    val line = with(LocalDensity.current) { (style.fontSize * style.lineHeight.value).toDp() }
    Box(Modifier.height(line), contentAlignment = Alignment.Center) { content() }
}

/** The category's own colour, as a dot. */
@Composable
internal fun PickerCategoryDot(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(SeatLayerSizeTokens.CONFIRM_DOT.dp).background(color, CircleShape))
}

/** Every digit takes the same width, so prices line up. */
internal const val TABULAR_FIGURES: String = "tnum"

/** What the first line leaves for the way out of the card, which reaches into the margin. */
private val CLOSE_ROOM: Dp =
    (SeatLayerSizeTokens.CONFIRM_CLOSE_SIZE - SeatLayerSizeTokens.CONFIRM_VIEW_INSET).dp

private const val PLACE_LINE = 1.3f
private const val NAME_LINE = 1.2f
private const val LONG_NAME_LINE = 25f / SeatLayerSizeTokens.CONFIRM_NAME_LONG_FONT_SIZE
private const val NAME_SPACING = -0.015f
