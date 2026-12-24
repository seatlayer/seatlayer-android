package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * The prices of the wide layout's side panel: a row for each, with its colour,
 * its name and its price.
 *
 * A row does what a chip does on the phone: the first press shows only its seats
 * on the map, the second shows them all again. A price with nothing left is
 * struck through and stays a button, so a buyer who chose it can let it go. A
 * long list scrolls inside its own bound and leaves the tickets their room.
 */
@Composable
internal fun PickerPriceList(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    val lines = scope.pickerPriceLines()
    if (lines.isEmpty()) return
    val style = scope.styles[SeatLayerPickerPart.Legend]
    val chosen = scope.state.snapshot?.map?.categoryFilter.orEmpty()
    val coroutineScope = rememberCoroutineScope()
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = style.containerColor ?: scope.theme.surface,
        contentColor = style.contentColor ?: scope.theme.text,
        tonalElevation = style.elevation ?: 0.dp,
        shape = RoundedCornerShape(style.cornerRadius ?: 0.dp),
    ) {
        Column(
            Modifier
                .heightIn(max = SeatLayerSizeTokens.WIDE_PRICE_LIST_MAX_HEIGHT.dp)
                .verticalScroll(rememberScrollState())
                .padding(
                    // The words, not the pressed row's ground, stand in line with
                    // the headings.
                    horizontal = style.horizontalPadding
                        ?: (SeatLayerSizeTokens.WIDE_PANEL_PAD_X - SeatLayerSizeTokens.WIDE_PRICE_ROW_PAD_X).dp,
                    vertical = style.verticalPadding ?: 0.dp,
                ),
        ) {
            lines.forEach { line ->
                val category = line.category
                val selected = category.key in chosen
                PriceRow(
                    line = line,
                    spoken = line.spoken(line.range, scope.strings.soldOutTitle),
                    color = parseColor(category.color) ?: scope.theme.accent,
                    ink = style.contentColor ?: scope.theme.text,
                    selected = selected,
                ) {
                    coroutineScope.launch {
                        scope.performAction {
                            scope.controller.setCategoryFilter(
                                if (selected) emptyList() else listOf(category.key),
                                // Both ways: without it the map stays where the
                                // first press took it.
                                focus = true,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceRow(
    line: PickerPriceLine,
    spoken: String,
    color: Color,
    ink: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val amount = line.range
    val before = line.before
    val soldOut = line.soldOut
    // What nobody can buy any more is on no offer.
    val offer = line.offer.takeUnless { soldOut }
    val theme = LocalSeatLayerPickerScope.current.theme
    val ground = pickerWash(theme.accent, CHOSEN_WASH, theme.surface)
    val words = when {
        soldOut -> theme.mutedText
        selected -> pickerReadableAccent(theme.accent, theme.text, theme.surface, ground)
        else -> ink
    }
    val style = LocalTextStyle.current.merge(
        TextStyle(
            color = words,
            fontSize = SeatLayerSizeTokens.WIDE_PRICE_FONT_SIZE.sp,
            letterSpacing = 0.sp,
            fontFeatureSettings = TABULAR_FIGURES,
        ),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(SeatLayerRadiusTokens.CONTROL.dp))
            .background(if (selected) ground else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                this.selected = selected
                contentDescription = spoken
            }
            .heightIn(min = SeatLayerSizeTokens.WIDE_PRICE_ROW_HEIGHT.dp)
            .padding(horizontal = SeatLayerSizeTokens.WIDE_PRICE_ROW_PAD_X.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NameAndPrice(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(SeatLayerSizeTokens.WIDE_PRICE_DOT_SIZE.dp)
                        .alpha(if (soldOut) SeatLayerOpacityTokens.LEGEND_SOLD_OUT else 1f)
                        .clip(CircleShape)
                        .background(if (soldOut) theme.mutedText else color),
                )
                Spacer(Modifier.width(SeatLayerSizeTokens.WIDE_PRICE_DOT_GAP.dp))
                SeatLayerPickerText(
                    line.label,
                    modifier = Modifier.weight(1f, fill = false),
                    fontWeight = FontWeight.W600,
                    maxLines = 1,
                    style = style,
                )
                if (offer?.name != null) {
                    Spacer(Modifier.width(MARK_GAP))
                    PickerOfferMark(
                        earlyBird = offer.earlyBird,
                        color = pickerOfferInk(theme, if (selected) ground else theme.surface),
                    )
                }
            }
            if (amount != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (before != null) {
                        SeatLayerPickerText(
                            before,
                            color = theme.mutedText,
                            fontSize = BEFORE_SIZE,
                            maxLines = 1,
                            softWrap = false,
                            style = style.copy(textDecoration = TextDecoration.LineThrough),
                        )
                        Spacer(Modifier.width(SeatLayerSizeTokens.WIDE_PRICE_DOT_GAP.dp))
                    }
                    SeatLayerPickerText(
                        amount,
                        fontWeight = FontWeight.W800,
                        style = if (soldOut) style.copy(textDecoration = TextDecoration.LineThrough) else style,
                    )
                }
            }
        }
    }
}

/**
 * The name, and its price at the end of the same line. Where large text and a
 * long price leave the name too little of the line, the price goes under it: a
 * price says nothing without its name.
 */
@Composable
private fun NameAndPrice(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { parts, constraints ->
        val width = constraints.maxWidth
        val name = parts[0]
        val price = parts.getOrNull(1)?.measure(Constraints(maxWidth = width))
        val taken = if (price == null) 0 else price.width + SeatLayerSizeTokens.WIDE_PRICE_DOT_GAP.dp.roundToPx()
        val needed = minOf(name.maxIntrinsicWidth(Constraints.Infinity), (width * NAME_LEAST_SHARE).roundToInt())
        if (price == null || width - taken >= needed) {
            val named = name.measure(Constraints(maxWidth = width - taken))
            val height = maxOf(named.height, price?.height ?: 0)
            layout(width, height) {
                named.placeRelative(0, (height - named.height) / 2)
                price?.placeRelative(width - price.width, (height - price.height) / 2)
            }
        } else {
            val named = name.measure(Constraints(maxWidth = width))
            layout(width, named.height + price.height) {
                named.placeRelative(0, 0)
                price.placeRelative(width - price.width, named.height)
            }
        }
    }
}

private const val CHOSEN_WASH = 0.09f
private val MARK_GAP = 5.dp
private val BEFORE_SIZE = 11.sp

/** What a long name and its colour keep of the line before the price goes under them. */
private const val NAME_LEAST_SHARE = 0.4f
