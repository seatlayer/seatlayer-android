package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max

/*
 * What a ticket has on a card of its own and on the card of its row: the line of
 * words, the mark that leads it, the price and the actions that end it.
 */

/**
 * The line of a ticket on a card of its own.
 *
 * The price and the actions stand in the middle of the card's height, however
 * many lines the words take. "Change" follows the words.
 */
@Composable
internal fun PickerCartCardLine(ticket: PickerCartTicket) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PickerCartWordsAndChange(
            modifier = Modifier.weight(1f),
            indent = SeatLayerSizeTokens.CART_CARD_PAD_X.dp + pickerCardMarkSize(ticket.held) +
                SeatLayerSizeTokens.CART_CARD_MARK_GAP.dp - CHANGE_PAD,
            change = { PickerCartChange(ticket) },
        ) {
            Row(
                Modifier.padding(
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
        }
        Spacer(Modifier.width(SeatLayerSizeTokens.CART_CARD_MARK_GAP.dp))
        PickerCartAmount(ticket.amount)
        PickerCartActions(ticket)
    }
}

/**
 * [words], and [change] behind them. Where that would break a word, or the words over
 * more than one line more, it stands under them, [indent] from the start.
 */
@Composable
private fun PickerCartWordsAndChange(
    modifier: Modifier,
    indent: Dp,
    change: @Composable () -> Unit,
    words: @Composable () -> Unit,
) {
    val lineHeight = pickerCartLineExtent()
    Layout(contents = listOf(words, change), modifier = modifier) { (said, buttons), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val line = said.first()
        val button = buttons.firstOrNull()?.measure(loose)
        val beside = max(0, constraints.maxWidth - (button?.width ?: 0))
        val most = line.minIntrinsicHeight(constraints.maxWidth) + lineHeight.roundToPx()
        val fits = button == null || line.minIntrinsicWidth(Constraints.Infinity) <= beside &&
            line.minIntrinsicHeight(beside) <= most
        val text = line.measure(if (fits) loose.copy(maxWidth = beside) else loose)
        val under = button?.height.takeUnless { fits } ?: 0
        val height = max(text.height + under, button?.height ?: 0)
        layout(constraints.maxWidth, height) {
            text.placeRelative(0, (height - under - text.height) / 2)
            button?.placeRelative(
                x = if (fits) text.width else indent.roundToPx(),
                y = if (fits) (height - button.height) / 2 else text.height,
            )
        }
    }
}

/** "Change", behind the guests of a table: a small outlined button in a whole target. */
@Composable
private fun PickerCartChange(ticket: PickerCartTicket) {
    val change = ticket.change ?: return
    val scope = LocalSeatLayerPickerScope.current
    val label = ticket.changeLabel(scope.strings)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(ACTION_RADIUS))
            .clickable(enabled = !ticket.removing, role = Role.Button, onClick = change)
            .semantics { contentDescription = label }
            .heightIn(min = SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp)
            .padding(horizontal = CHANGE_PAD),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = scope.strings.changeWord,
            modifier = Modifier
                .clearAndSetSemantics { }
                .border(1.dp, scope.theme.divider, RoundedCornerShape(SeatLayerRadiusTokens.PILL.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp),
            color = scope.theme.text,
            maxLines = 1,
            softWrap = false,
            style = pickerCartLineStyle(size = SeatLayerTypeTokens.CART_TEXT_SIZE - 1, weight = 600),
        )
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

/** A held card's mark instead of its category dot, and the header's beside closed sales. */
@Composable
internal fun PickerLockGlyph(color: Color, modifier: Modifier = Modifier) {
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
        // Down into the body: an arch that ends over it is an open lock.
        for (x in listOf(0.28f, 0.72f)) {
            drawLine(
                color = color,
                start = Offset(size.width * x, size.height * 0.38f),
                end = Offset(size.width * x, bodyTop + stroke / 2),
                strokeWidth = stroke,
            )
        }
    }
}

private val ACTION_RADIUS = 8.dp

/** The room beside "Change", which takes a press as well. */
private val CHANGE_PAD = 7.dp
