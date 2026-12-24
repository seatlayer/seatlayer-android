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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.seatlayer.android.SeatLayerPickerCategory
import io.seatlayer.android.SeatLayerPriceOffer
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
    val snapshot = scope.state.snapshot ?: return
    val categories = snapshot.categories.filterNot(SeatLayerPickerCategory::notForSale)
    if (categories.isEmpty()) return
    val style = scope.styles[SeatLayerPickerPart.Legend]
    // Only a page that counts can say that nothing is left.
    val counted = scope.controller.supportsCapability("category-availability-v1")
    val chosen = snapshot.map.categoryFilter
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
            categories.forEach { category ->
                val amount = pickerCategoryAmount(category, snapshot.currency, scope.moneyFormatter)
                val soldOut = counted && category.free == 0
                val selected = category.key in chosen
                PriceRow(
                    name = category.label,
                    amount = amount,
                    spoken = pickerPriceRowSpoken(category, amount, counted, scope.strings.soldOutTitle),
                    color = parseColor(category.color) ?: scope.theme.accent,
                    ink = style.contentColor ?: scope.theme.text,
                    selected = selected,
                    soldOut = soldOut,
                    // What nobody can buy any more is on no offer.
                    offer = category.onOffer.takeUnless { soldOut },
                    before = pickerPriceBefore(
                        category.onOffer.takeUnless { soldOut || amount == null },
                        snapshot.currency,
                        scope.moneyFormatter,
                    ),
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

/**
 * What a screen reader says for a row: the name, the price, the offer that sets
 * it and how many are left.
 */
internal fun pickerPriceRowSpoken(
    category: SeatLayerPickerCategory,
    amount: String?,
    counted: Boolean,
    soldOut: String,
): String = if (counted && category.free == 0) {
    listOfNotNull(
        listOfNotNull(category.label, amount).joinToString(" — "),
        category.onOffer?.name,
        soldOut,
    ).joinToString(", ")
} else {
    pickerCategorySpoken(category, amount, counted)
}

@Composable
private fun PriceRow(
    name: String,
    amount: String?,
    spoken: String,
    color: Color,
    ink: Color,
    selected: Boolean,
    soldOut: Boolean,
    /** The ticket offer that sets the price. */
    offer: SeatLayerPriceOffer?,
    /** The price before it. */
    before: String?,
    onClick: () -> Unit,
) {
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
        Box(
            Modifier
                .size(SeatLayerSizeTokens.WIDE_PRICE_DOT_SIZE.dp)
                .alpha(if (soldOut) SeatLayerOpacityTokens.LEGEND_SOLD_OUT else 1f)
                .clip(CircleShape)
                .background(if (soldOut) theme.mutedText else color),
        )
        Spacer(Modifier.width(SeatLayerSizeTokens.WIDE_PRICE_DOT_GAP.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            SeatLayerPickerText(
                name,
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
        if (before != null) {
            Spacer(Modifier.width(SeatLayerSizeTokens.WIDE_PRICE_DOT_GAP.dp))
            SeatLayerPickerText(
                before,
                color = theme.mutedText,
                fontSize = BEFORE_SIZE,
                maxLines = 1,
                softWrap = false,
                style = style.copy(textDecoration = TextDecoration.LineThrough),
            )
        }
        if (amount != null) {
            Spacer(Modifier.width(SeatLayerSizeTokens.WIDE_PRICE_DOT_GAP.dp))
            SeatLayerPickerText(
                amount,
                fontWeight = FontWeight.W800,
                maxLines = 1,
                softWrap = false,
                style = if (soldOut) style.copy(textDecoration = TextDecoration.LineThrough) else style,
            )
        }
    }
}

private const val CHOSEN_WASH = 0.09f
private val MARK_GAP = 5.dp
private val BEFORE_SIZE = 11.sp
