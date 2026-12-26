package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * What a ticket has on a card of its own and on the card of its row: the line of
 * words, the mark that leads it, the price and the actions that end it.
 */

/**
 * The line of a ticket on a card of its own.
 *
 * The price and the actions stand in the middle of the card's height, however
 * many lines the words take.
 */
@Composable
internal fun PickerCartCardLine(ticket: PickerCartTicket) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .padding(
                    start = SeatLayerSizeTokens.CART_CARD_PAD_X.dp,
                    top = SeatLayerSizeTokens.CART_CARD_PAD_Y.dp,
                    bottom = SeatLayerSizeTokens.CART_CARD_PAD_Y.dp,
                ),
        ) {
            PickerCartFirstLine { PickerCardMark(ticket.held, ticket.color) }
            Spacer(Modifier.width(SeatLayerSizeTokens.CART_CARD_MARK_GAP.dp))
            Column {
                PickerCartText(
                    name = ticket.words.name,
                    facts = ticket.words.facts,
                    offer = ticket.offer,
                )
                ticket.words.place?.let { PickerCartText(facts = listOf(PickerCartFact(it))) }
            }
        }
        Spacer(Modifier.width(SeatLayerSizeTokens.CART_CARD_MARK_GAP.dp))
        PickerCartAmount(ticket.amount)
        PickerCartActions(ticket)
    }
}

/** [content] in the middle of the first line of the words beside it. */
@Composable
internal fun PickerCartFirstLine(content: @Composable () -> Unit) {
    Box(
        Modifier.height(pickerCartLineExtent()),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** How tall one line of words draws at the text size in force here. */
@Composable
internal fun pickerCartLineExtent(): Dp =
    with(LocalDensity.current) { SeatLayerSizeTokens.CART_LINE_HEIGHT.sp.toDp() }

/**
 * The price at the end of a line. It is never cut: what stands before the
 * amount wraps above it.
 */
@Composable
internal fun PickerCartAmount(
    text: String,
    modifier: Modifier = Modifier,
    /** The ticket type of the seats that cost it. */
    lead: String = "",
) {
    Text(
        text = if (lead.isEmpty()) text else "$lead\u00a0· ${text.replace(' ', '\u00a0')}",
        modifier = modifier,
        color = LocalSeatLayerPickerScope.current.theme.text,
        textAlign = TextAlign.End,
        softWrap = lead.isNotEmpty(),
        style = pickerCartLineStyle(
            size = SeatLayerTypeTokens.CART_AMOUNT_SIZE,
            weight = SeatLayerTypeTokens.CART_AMOUNT_WEIGHT,
        ),
    )
}

/** The eye and the × of [ticket], or the card's own padding where it has neither. */
@Composable
internal fun PickerCartActions(ticket: PickerCartTicket) {
    val openView = ticket.openView
    if (openView != null) {
        PickerCartActionButton(
            glyph = SeatLayerPickerGlyph.Eye,
            label = LocalSeatLayerPickerScope.current.strings.viewFromHere,
            onClick = openView,
        )
    }
    if (ticket.removeLabel != null) {
        PickerCartActionButton(
            glyph = SeatLayerPickerGlyph.Close,
            label = ticket.removeLabel,
            enabled = !ticket.removing,
            onClick = ticket.remove,
        )
    } else if (openView == null) {
        Spacer(Modifier.width(SeatLayerSizeTokens.CART_CARD_PAD_X.dp))
    }
}

/**
 * One of a ticket's actions: the glyph stays small, the target does not. Its box
 * is tight to the touch floor, not the platform's own 48.
 */
@Composable
internal fun PickerCartActionButton(
    glyph: SeatLayerPickerGlyph,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    glyphSize: Dp = SeatLayerSizeTokens.CART_ACTION_ICON_SIZE.dp,
    shape: Shape = RoundedCornerShape(ACTION_RADIUS),
) {
    Box(
        modifier = Modifier
            .size(SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp)
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = label
            },
        contentAlignment = Alignment.Center,
    ) {
        SeatLayerPickerIcon(
            glyph = glyph,
            color = LocalSeatLayerPickerScope.current.theme.mutedText,
            modifier = Modifier.size(glyphSize),
        )
    }
}

/** How wide the mark at the head of a ticket is. */
internal fun pickerCardMarkSize(held: Boolean): Dp =
    (if (held) CartCardLiterals.LOCK_DISC_SIZE else CartCardLiterals.DOT_SIZE).dp

/** A lock is not a colour: a held card gets a mark that survives greyscale. */
@Composable
internal fun PickerCardMark(held: Boolean, color: Color?) {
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
            .background(color ?: theme.accent, CircleShape)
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

private val ACTION_RADIUS = 8.dp
