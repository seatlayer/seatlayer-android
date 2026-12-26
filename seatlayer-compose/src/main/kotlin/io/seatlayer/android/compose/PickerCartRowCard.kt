package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/**
 * The seats of one row on one card.
 *
 *     215 · Row 28                         4 × €80
 *     ( • 5 × ) ( • 6 × ) ( • 10 × ) ( • 11 × )
 *
 *     215 · Row 28 · 3 seats
 *     ( • 5 × ) ( • 6 × )                  2 × €80
 *     ( • 12 × )                               €60
 *
 * The heading says the section and the row once, and each seat is its number
 * with a × of its own. Where a seat has more to say, a note or a view to open,
 * the row lists its seats one under the other instead, each with its price.
 *
 * A seat that has gone leaves its place, which says by [onClosed] when it has
 * closed. The heading counts without it from the first moment.
 */
@Composable
internal fun PickerCartRowCard(
    card: PickerCartPlaceCard<PickerCartTicket>,
    /** The turns of the seats that have just come, by [PickerCartTicket.identity]. */
    turns: Map<Any, Int>,
    still: Boolean,
    onClosed: (PickerCartTicket) -> Unit,
) {
    val seats = card.tickets
    val hasGone = { ticket: PickerCartTicket -> !card.isGone && ticket.identity in card.gone }
    val tickets = seats.filterNot(hasGone)
    val first = tickets.first()
    val count = LocalSeatLayerPickerScope.current.strings.seatsFree(tickets.size)
    val listed = tickets.any { it.notes.isNotEmpty() || it.openView != null }
    val sets = if (listed) emptyList() else pickerCartSets(seats).filterNot { it.all(hasGone) }
    val placed: @Composable (PickerCartTicket, Boolean, @Composable () -> Unit) -> Unit = { ticket, across, drawn ->
        key(ticket.identity) {
            PickerCartPlace(hasGone(ticket), { onClosed(ticket) }, still, across = across) {
                Box(pickerCartArrival(turns[ticket.identity], still)) { drawn() }
            }
        }
    }
    // "4 × €80" beside the row has counted its seats already.
    val counted = sets.size == 1 && first.amount.isNotEmpty()
    val row = listOfNotNull(first.words.row)
    PickerCartCardBox(held = first.held) {
        Column(
            Modifier.padding(
                start = SeatLayerSizeTokens.CART_CARD_PAD_X.dp,
                top = SeatLayerSizeTokens.CART_ROW_PAD_Y.dp,
            ),
        ) {
            PickerCartEnded(
                price = if (counted) tickets else null,
                atTop = true,
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription =
                        (listOf(first.words.name) + row.map(PickerCartFact::text) + count).joinToString(", ")
                },
            ) {
                PickerCartText(
                    name = first.words.name,
                    facts = if (counted) row else row + PickerCartFact(count),
                    plain = true,
                )
            }
            Spacer(Modifier.height(SeatLayerSizeTokens.CART_ROW_GAP.dp))
            if (listed) {
                seats.forEach { ticket -> placed(ticket, false) { PickerCartSeatRow(ticket) } }
            } else {
                sets.forEach { set ->
                    PickerCartEnded(price = set.filterNot(hasGone).takeIf { sets.size > 1 }) {
                        PickerCartChips(set) { ticket -> placed(ticket, true) { PickerCartSeatChip(ticket) } }
                    }
                }
                // The row of targets is taller than the chips by the overhang on
                // each side, and the card ends as far under the chips as it
                // starts above its heading.
                Spacer(Modifier.height(SeatLayerSizeTokens.CART_ROW_PAD_Y.dp - OVERHANG))
            }
        }
    }
}

/**
 * The seats that cost the same, together: one price, one ticket type and one
 * offer, in the order their first seats stand in the row.
 */
private fun pickerCartSets(seats: List<PickerCartTicket>): List<List<PickerCartTicket>> =
    seats.groupBy { ticket -> Triple(ticket.amount, ticket.words.type, ticket.offer?.name) }
        .values
        .toList()

/** "4 × €80", with the ticket type before it and the mark of the offer behind. */
@Composable
private fun PickerCartSetPrice(tickets: List<PickerCartTicket>) {
    val first = tickets.first()
    val offer = first.offer?.takeIf { it.name != null }
    Row(verticalAlignment = Alignment.CenterVertically) {
        PickerCartAmount(
            text = if (tickets.size > 1 && first.priced) "${tickets.size} × ${first.amount}" else first.amount,
            modifier = Modifier.weight(1f, fill = false),
            lead = first.words.type,
        )
        if (offer != null) {
            Spacer(Modifier.width(OFFER_GAP))
            PickerOfferMark(offer.earlyBird, pickerOfferInk(LocalSeatLayerPickerScope.current.theme))
        }
    }
}

/**
 * [content], with the price of the [price] tickets at the end of its line. A
 * price longer than half of the line stands under [content], at the end of a
 * line of its own.
 */
@Composable
private fun PickerCartEnded(
    price: List<PickerCartTicket>?,
    modifier: Modifier = Modifier,
    atTop: Boolean = false,
    content: @Composable () -> Unit,
) {
    Layout(
        content = {
            Box { content() }
            if (price != null) Box { PickerCartSetPrice(price) }
        },
        modifier = modifier
            .fillMaxWidth()
            .padding(end = SeatLayerSizeTokens.CART_CARD_PAD_X.dp),
    ) { parts, constraints ->
        val room = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val end = parts.getOrNull(1)
        val beside = end != null && end.maxIntrinsicWidth(Constraints.Infinity) <= room / 2
        val ending = end?.measure(loose)
        val taken = if (beside && ending != null) {
            ending.width + SeatLayerSizeTokens.CART_CARD_MARK_GAP.dp.roundToPx()
        } else {
            0
        }
        val words = parts.first().measure(loose.copy(maxWidth = (room - taken).coerceAtLeast(0)))
        val under = ending?.takeIf { !beside }?.height ?: 0
        val height = maxOf(words.height + under, ending?.height ?: 0)
        layout(room, height) {
            words.placeRelative(0, if (atTop || !beside) 0 else (height - words.height) / 2)
            ending?.placeRelative(
                x = room - ending.width,
                y = when {
                    !beside -> words.height
                    atTop -> 0
                    else -> (height - ending.height) / 2
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickerCartChips(seats: List<PickerCartTicket>, chip: @Composable (PickerCartTicket) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.CART_CHIP_GAP.dp - OVERHANG),
    ) {
        seats.forEach { chip(it) }
    }
}

/**
 * One seat as a chip: its colour, its number and its ×.
 *
 * The chip is lower than a touch target, and the target reaches past it on every
 * side. The number's half is wide enough for a finger as well, so that a press
 * meant for the number does not land on the ×.
 */
@Composable
private fun PickerCartSeatChip(ticket: PickerCartTicket) {
    val theme = LocalSeatLayerPickerScope.current.theme
    val ending = if (ticket.removeLabel == null) {
        CHIP_PAD_X + OVERHANG
    } else {
        SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp
    }
    Box(Modifier.alpha(if (ticket.removing) SeatLayerOpacityTokens.REMOVING else 1f)) {
        Box(
            Modifier
                .matchParentSize()
                .padding(top = OVERHANG, end = OVERHANG, bottom = OVERHANG)
                .background(theme.surface, CircleShape)
                .then(
                    if (ticket.unheld) {
                        Modifier.pickerDashedOutline(theme.mutedText, SeatLayerSizeTokens.CART_CHIP_HEIGHT.dp / 2)
                    } else {
                        Modifier.border(1.dp, theme.divider, CircleShape)
                    },
                ),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .pickerShowsOnMap(ticket)
                    .semantics(mergeDescendants = true) { contentDescription = ticket.spoken }
                    .widthIn(min = SeatLayerSizeTokens.CART_CHIP_MIN_WIDTH.dp + OVERHANG - ending)
                    .heightIn(min = SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp)
                    .padding(start = CHIP_PAD_X),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PickerCardMark(ticket.held, ticket.color)
                Spacer(Modifier.width(CHIP_MARK_GAP))
                PickerCartText(name = ticket.words.seatNumber.orEmpty())
            }
            if (ticket.removeLabel == null) {
                Spacer(Modifier.width(ending))
            } else {
                PickerCartActionButton(
                    glyph = SeatLayerPickerGlyph.Close,
                    label = ticket.removeLabel,
                    onClick = ticket.remove,
                    enabled = !ticket.removing,
                    glyphSize = SeatLayerSizeTokens.CART_CHIP_ICON_SIZE.dp,
                    shape = CircleShape,
                )
            }
        }
    }
}

/**
 * One seat as a line of its row's card, under a hairline: its number, its price
 * and its actions, and what the organizer said about it.
 */
@Composable
private fun PickerCartSeatRow(ticket: PickerCartTicket) {
    val theme = LocalSeatLayerPickerScope.current.theme
    Column(
        Modifier
            .alpha(if (ticket.removing) SeatLayerOpacityTokens.REMOVING else 1f)
            .pickerShowsOnMap(ticket)
            .semantics(mergeDescendants = true) { contentDescription = ticket.spoken },
    ) {
        val hairline = Modifier.padding(end = SeatLayerSizeTokens.CART_CARD_PAD_X.dp)
        if (ticket.unheld) {
            PickerDashedLine(theme.mutedText, hairline)
        } else {
            HorizontalDivider(modifier = hairline, color = theme.divider)
        }
        Row {
            Row(
                Modifier
                    .weight(1f)
                    .padding(vertical = LINE_PAD_Y),
            ) {
                PickerCartFirstLine { PickerCardMark(ticket.held, ticket.color) }
                Spacer(Modifier.width(SeatLayerSizeTokens.CART_CARD_MARK_GAP.dp))
                Column {
                    // The heading has said the row.
                    PickerCartText(facts = ticket.words.facts.drop(1), offer = ticket.offer)
                    if (ticket.notes.isNotEmpty()) PickerCardNotes(ticket.notes, divided = false)
                }
            }
            Spacer(Modifier.width(SeatLayerSizeTokens.CART_CARD_MARK_GAP.dp))
            // Beside the seat's number, whatever stands under it.
            Row(
                modifier = Modifier.heightIn(min = pickerCartLineExtent() + LINE_PAD_Y * 2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PickerCartAmount(ticket.amount)
                PickerCartActions(ticket)
            }
        }
    }
}

/** How far a chip's touch target reaches past the chip, on every side. */
private val OVERHANG = ((SeatLayerSizeTokens.MINIMUM_HIT_TARGET - SeatLayerSizeTokens.CART_CHIP_HEIGHT) / 2).dp

/**
 * Over and under the words of one seat's line: with a line of them it is as high
 * as a touch target.
 */
private val LINE_PAD_Y = ((SeatLayerSizeTokens.MINIMUM_HIT_TARGET - SeatLayerSizeTokens.CART_LINE_HEIGHT) / 2).dp

private val CHIP_PAD_X = 11.dp
private val CHIP_MARK_GAP = 6.dp

/** Between a price and the mark of the offer that sets it. */
private val OFFER_GAP = 4.dp
