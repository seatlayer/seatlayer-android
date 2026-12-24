package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import io.seatlayer.android.SeatLayerPriceOffer

/*
 * The two lines of a cart card, what leads them and what ends them.
 */

/** One of a card's actions: the glyph stays small, the target does not. */
internal class PickerCartAction(
    val glyph: SeatLayerPickerGlyph,
    val label: String,
    val enabled: Boolean,
    val onClick: () -> Unit,
)

/**
 * A card's name, then where in it the ticket is with the price and the actions
 * at the end.
 *
 * The actions stand over the lines, not between them: each is a whole touch
 * target, which is taller than a line, and in the row it would set the row's
 * height.
 */
@Composable
internal fun PickerCartCardLines(
    words: PickerCartWords,
    amount: String,
    offer: SeatLayerPriceOffer?,
    mark: @Composable () -> Unit,
    actions: List<PickerCartAction>,
) {
    val theme = LocalSeatLayerPickerScope.current.theme
    val name = pickerCartLineStyle(
        size = SeatLayerTypeTokens.CART_CARD_NAME_SIZE,
        weight = SeatLayerTypeTokens.CART_CARD_NAME_WEIGHT,
        line = SeatLayerSizeTokens.CART_NAME_LINE_HEIGHT,
    )
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(
                start = SeatLayerSizeTokens.CART_CARD_PAD_X.dp,
                top = SeatLayerSizeTokens.CART_CARD_PAD_Y.dp,
                bottom = SeatLayerSizeTokens.CART_CARD_PAD_Y.dp,
            ),
        ) {
            Box(
                Modifier.height(pickerLineExtent(SeatLayerSizeTokens.CART_NAME_LINE_HEIGHT)),
                contentAlignment = Alignment.Center,
            ) { mark() }
            Spacer(Modifier.width(SeatLayerSizeTokens.CART_CARD_MARK_GAP.dp))
            Column(Modifier.weight(1f)) {
                PickerCartName(
                    name = words.name,
                    offer = offer,
                    style = name,
                    modifier = Modifier.padding(end = SeatLayerSizeTokens.CART_CARD_PAD_X.dp),
                )
                Spacer(Modifier.height(SeatLayerSizeTokens.CART_CARD_LINE_GAP.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        PickerCartFactsLine(words.facts)
                        words.place?.let { PickerCartFactsLine(listOf(PickerCartFact(it))) }
                    }
                    Spacer(Modifier.width(AMOUNT_GAP))
                    Text(
                        text = amount,
                        color = theme.text,
                        maxLines = 1,
                        softWrap = false,
                        style = pickerCartLineStyle(
                            size = SeatLayerTypeTokens.CART_CARD_AMOUNT_SIZE,
                            weight = SeatLayerTypeTokens.CART_CARD_AMOUNT_WEIGHT,
                            line = SeatLayerSizeTokens.CART_FACT_LINE_HEIGHT,
                        ),
                    )
                    Spacer(
                        Modifier.width(
                            if (actions.isEmpty()) {
                                SeatLayerSizeTokens.CART_CARD_PAD_X.dp
                            } else {
                                (SeatLayerSizeTokens.MINIMUM_HIT_TARGET * actions.size).dp
                            },
                        ),
                    )
                }
            }
        }
        if (actions.isNotEmpty()) {
            Row(Modifier.align(Alignment.BottomEnd)) {
                actions.forEach { PickerCartActionButton(it) }
            }
        }
    }
}

/**
 * A card's name, and after its last word the mark of the ticket offer that sets
 * the price. A name of more than one line keeps the mark in its text.
 */
@Composable
private fun PickerCartName(
    name: String,
    offer: SeatLayerPriceOffer?,
    style: TextStyle,
    modifier: Modifier,
) {
    val theme = LocalSeatLayerPickerScope.current.theme
    val offerName = offer?.name
    if (offerName == null) {
        Text(text = name, modifier = modifier, color = theme.text, style = style)
        return
    }
    val extent = with(LocalDensity.current) { SeatLayerSizeTokens.OFFER_MARK_SIZE.dp.toSp() }
    Text(
        text = buildAnnotatedString {
            append(name)
            append('\u00a0')
            appendInlineContent(OFFER_MARK, offerName)
        },
        modifier = modifier,
        color = theme.text,
        style = style,
        inlineContent = mapOf(
            OFFER_MARK to InlineTextContent(
                Placeholder(extent, extent, PlaceholderVerticalAlign.TextCenter),
            ) { PickerOfferMark(offer.earlyBird, pickerOfferInk(theme)) },
        ),
    )
}

/** How tall a line of [height] draws at the text size in force here. */
@Composable
private fun pickerLineExtent(height: Float): Dp =
    with(LocalDensity.current) { height.sp.toDp() }

/**
 * A press box that is tight to the touch floor, not the platform's own 48. It
 * ends at the card's own edge, and its glyph stands on the middle of the card's
 * last line.
 */
@Composable
private fun PickerCartActionButton(action: PickerCartAction) {
    val theme = LocalSeatLayerPickerScope.current.theme
    val target = SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp
    // The middle of the last line, from the bottom of the target.
    val middle = SeatLayerSizeTokens.CART_CARD_PAD_Y.dp +
        pickerLineExtent(SeatLayerSizeTokens.CART_FACT_LINE_HEIGHT) / 2
    Box(
        modifier = Modifier
            .size(target)
            .clip(RoundedCornerShape(ACTION_RADIUS))
            .clickable(enabled = action.enabled, onClick = action.onClick)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = action.label
            }
            .padding(top = max(0.dp, target - middle * 2)),
        contentAlignment = Alignment.Center,
    ) {
        SeatLayerPickerIcon(
            glyph = action.glyph,
            color = theme.mutedText,
            modifier = Modifier.size(SeatLayerSizeTokens.CART_ACTION_ICON_SIZE.dp),
        )
    }
}

/** A lock is not a colour: a held card gets a mark that survives greyscale. */
@Composable
internal fun PickerCardMark(held: Boolean, color: Color) {
    val theme = LocalSeatLayerPickerTheme.current
    if (held) {
        Box(
            modifier = Modifier
                .size(CartCardLiterals.LOCK_DISC_SIZE.dp)
                .background(
                    lerp(theme.surface, theme.accent, CartCardLiterals.LOCK_DISC_WASH),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            PickerLockGlyph(
                color = theme.accent,
                modifier = Modifier.size(CartCardLiterals.LOCK_GLYPH_SIZE.dp),
            )
        }
        return
    }
    val ring = theme.text.copy(alpha = CartCardLiterals.DOT_RING_ALPHA)
    Box(
        modifier = Modifier
            .size(CartCardLiterals.DOT_SIZE.dp)
            .background(color, CircleShape)
            .drawBehind {
                drawCircle(
                    color = ring,
                    radius = size.minDimension / 2f,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1f),
                )
            },
    )
}

/** The mark a held card wears instead of its category dot. */
@Composable
private fun PickerLockGlyph(color: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.14f
        val bodyTop = size.height * 0.44f
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.14f, bodyTop),
            size = androidx.compose.ui.geometry.Size(
                size.width * 0.72f,
                size.height * 0.44f,
            ),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(stroke),
        )
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(size.width * 0.28f, size.height * 0.16f),
            size = androidx.compose.ui.geometry.Size(
                size.width * 0.44f,
                size.height * 0.44f,
            ),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
        )
    }
}

private const val OFFER_MARK = "offer"

/** The gap before a card's price. */
private val AMOUNT_GAP = 8.dp
private val ACTION_RADIUS = 8.dp
