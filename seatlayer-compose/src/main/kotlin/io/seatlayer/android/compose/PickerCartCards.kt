package io.seatlayer.android.compose

import androidx.compose.animation.core.animate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.seatlayer.android.SeatLayerPickerCartLine
import io.seatlayer.android.SeatLayerPickerSeatNote
import io.seatlayer.android.SeatLayerPickerTicketIdentity
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The tickets of the cart: the seats of one row share a card, and every other
 * ticket has one of its own. The cards are the same on every width.
 *
 * The section and the row are said once, so four seats beside each other take
 * the room that one of them took before. The open sheet caps the list, and
 * scrolls.
 *
 * A whole suite is one card however many seats it has, at its own price. So are
 * the standing tickets of one area that are the same, with their number.
 */
@Composable
public fun SeatLayerPickerCartList(
    modifier: Modifier = Modifier,
    /** Retained for source compatibility: there is one design of the cards. */
    @Suppress("UNUSED_PARAMETER") compact: Boolean = false,
    /**
     * Puts "Change" on a table that a party of another size could have. It raises
     * [SeatLayerConfirmCard] about that table, so it is for a layout that has the card.
     */
    changesGuests: Boolean = false,
) {
    val scope = LocalSeatLayerPickerScope.current
    // The list's own, because a card is gone before the page has answered.
    val coroutineScope = rememberCoroutineScope()
    val confirmed = scope.state.presentation.confirmedCart(scope.state.snapshot)
    if (confirmed.items.isEmpty()) return
    // Another event has another cart: nothing of this one closes in it.
    val event = scope.state.snapshot?.event?.key
    val leaving = remember(event) { mutableStateListOf<SeatLayerPickerTicketIdentity>() }
    val tickets = pickerStandingAsOne(pickerSuitesAsOne(confirmed.items))
        .map { scope.cartTicket(it, coroutineScope, changesGuests, leaving) }
    val still = pickerReducedMotion()
    val places = remember(event) { PickerCartPlaces(PickerCartTicket::identity, PickerCartTicket::words) }
    val arrivals = remember(event) { PickerCartArrivals() }
    val turns = arrivals.of(tickets.map(PickerCartTicket::identity))
    // A place that has closed is one the page says nothing about.
    var closings by remember { mutableIntStateOf(0) }
    val cards = key(closings) { places.of(pickerCartCards(tickets, PickerCartTicket::held, PickerCartTicket::words), still) }
    // The first card that stays has no gap over it, also while the one that
    // stood over it goes.
    val top = cards.indexOfFirst { !it.isGone }
    val gap = SeatLayerSizeTokens.CART_CARD_GAP.dp
    Column(modifier.fillMaxWidth()) {
        cards.forEachIndexed { index, card ->
            // A row keeps its card whichever of its seats comes and goes.
            key(card.key) {
                PickerCartPlace(
                    gone = card.isGone,
                    onClosed = {
                        places.closed(card.key)
                        closings += 1
                    },
                    still = still,
                ) {
                    val over = if (index > top) gap else 0.dp
                    val under = if (index < top) gap else 0.dp
                    Box(Modifier.padding(top = over, bottom = under)) {
                        if (card.tickets.size == 1) {
                            val ticket = card.tickets.single()
                            PickerCartTicketCard(
                                ticket = ticket,
                                modifier = pickerCartArrival(turns[ticket.identity], still),
                                leaving = card.isGone,
                            )
                        } else {
                            PickerCartRowCard(
                                card = card,
                                turns = turns,
                                still = still,
                                onClosed = { seat ->
                                    places.closed(card.key, seat)
                                    closings += 1
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * One ticket on a card of its own: a line of words, its price and its actions.
 *
 * A text too long for the line wraps, and nothing is cut. A [line] of a whole
 * suite draws the suite: its name, its guests, where they sit and its price.
 * Removing it gives back every seat of the suite. A line of standing tickets that
 * says their number removes as many of them.
 */
@Composable
public fun SeatLayerCartCard(
    line: SeatLayerPickerCartLine,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    PickerCartTicketCard(
        ticket = LocalSeatLayerPickerScope.current.cartTicket(line, coroutineScope),
        modifier = modifier,
    )
}

/** How a finger let go of a card it swiped away: how far out, and how fast. */
private class PickerCartThrow(val from: Float, val velocity: Float)

/**
 * The card of [ticket], which a swipe removes too.
 *
 * A card swiped away stays out of sight until its ticket has gone, and comes
 * back when the ticket stays in the cart. [leaving] is a ticket that has gone.
 */
@Composable
private fun PickerCartTicketCard(
    ticket: PickerCartTicket,
    modifier: Modifier = Modifier,
    leaving: Boolean = false,
) {
    val scope = LocalSeatLayerPickerScope.current
    val theme = scope.theme
    val reducedMotion = pickerReducedMotion()
    // Swipe travel is kept in pixels: it is compared against the card's own
    // measured width and moved by the finger, both of which arrive in pixels.
    var slide by remember(ticket.identity) { mutableFloatStateOf(0f) }
    var width by remember(ticket.identity) { mutableFloatStateOf(0f) }
    // Set from the release that asks for the ticket until the card is back.
    var thrown by remember(ticket.identity) { mutableStateOf<PickerCartThrow?>(null) }
    // The card leaves the way the line is read back: to the left, or to the right
    // where one reads from there.
    val toward = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f else -1f
    val swipeState = rememberDraggableState { delta ->
        slide = pickerRubberBand(slide + delta * toward, 0f, width)
    }
    val asked by rememberUpdatedState(ticket.removing || leaving)
    LaunchedEffect(thrown) {
        val out = thrown ?: return@LaunchedEffect
        val leaves = launch {
            animate(slide, width, out.velocity, pickerSheetSettleSpec(reducedMotion)) { value, _ -> slide = value }
        }
        // The page is asked in the frame after the release.
        withFrameNanos {}
        do {
            withFrameNanos {}
            snapshotFlow { asked }.first { !it }
            withFrameNanos {}
        } while (asked)
        leaves.cancelAndJoin()
        animate(slide, 0f, animationSpec = pickerSheetSettleSpec(reducedMotion)) { value, _ -> slide = value }
        thrown = null
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            // The card and the red under it fade out while the card leaves.
            .pickerFadesOut { thrown?.let { ((slide - it.from) / (width - it.from)).coerceIn(0f, 1f) } ?: 0f }
            // The place stands still while the card moves, so the way of the
            // finger is measured on the place.
            .then(
                if (ticket.swipes) {
                    Modifier.draggable(
                        state = swipeState,
                        orientation = Orientation.Horizontal,
                        onDragStopped = { velocity ->
                            if (pickerSwipeCommits(slide, width, velocity * toward)) {
                                ticket.remove()
                                if (reducedMotion) {
                                    slide = 0f
                                } else {
                                    thrown = PickerCartThrow(slide.coerceAtMost(width - 1f), velocity * toward)
                                }
                            } else {
                                animate(
                                    initialValue = slide,
                                    targetValue = 0f,
                                    animationSpec = pickerSheetSettleSpec(reducedMotion),
                                ) { value, _ -> slide = value }
                            }
                        },
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        if (slide > 0f) {
            // The one place in the picker that is never the accent.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(SeatLayerSizeTokens.CART_CARD_RADIUS.dp))
                    .background(theme.error),
                contentAlignment = Alignment.CenterEnd,
            ) {
                SeatLayerPickerIcon(
                    glyph = SeatLayerPickerGlyph.Bin,
                    color = Color.White,
                    modifier = Modifier
                        .padding(end = CartCardLiterals.SWIPE_GLYPH_INSET.dp)
                        .size(CartCardLiterals.SWIPE_GLYPH_SIZE.dp),
                )
            }
        }
        PickerCartCardBox(
            held = ticket.held,
            dashed = ticket.unheld,
            modifier = Modifier
                .offset { IntOffset(-slide.roundToInt(), 0) }
                .heightIn(
                    min = pickerScaledExtent(
                        SeatLayerSizeTokens.CART_CARD_MIN_HEIGHT,
                        SeatLayerTypeTokens.SCALE_CLAMP_SHEET,
                    ),
                )
                .alpha(if (ticket.removing && thrown == null) SeatLayerOpacityTokens.REMOVING else 1f)
                .onSizeChanged { width = it.width.toFloat() }
                .pickerShowsOnMap(ticket)
                .semantics(mergeDescendants = true) { contentDescription = ticket.spoken },
        ) {
            PickerCartCardLine(ticket)
            if (ticket.notes.isNotEmpty()) {
                PickerCardNotes(
                    ticket.notes,
                    Modifier.padding(
                        start = SeatLayerSizeTokens.CART_CARD_PAD_X.dp + pickerCardMarkSize(ticket.held) +
                            SeatLayerSizeTokens.CART_CARD_MARK_GAP.dp,
                        end = SeatLayerSizeTokens.CART_CARD_PAD_X.dp,
                        bottom = SeatLayerSizeTokens.CART_CARD_PAD_Y.dp,
                    ),
                )
            }
        }
    }
}

/**
 * The box of a cart card.
 *
 * A held card is inventory the server has already set aside. A wash of the
 * accent and a warmer border say so without spending a column on a word. A
 * [dashed] one is a ticket that nobody keeps for the buyer yet.
 */
@Composable
internal fun PickerCartCardBox(
    held: Boolean,
    modifier: Modifier = Modifier,
    dashed: Boolean = false,
    content: @Composable () -> Unit,
) {
    val theme = LocalSeatLayerPickerScope.current.theme
    fun washed(ground: Color, share: Float) = if (held) lerp(ground, theme.accent, share) else ground
    val dashes = if (dashed) {
        Modifier.pickerDashedOutline(theme.mutedText, SeatLayerSizeTokens.CART_CARD_RADIUS.dp)
    } else {
        Modifier
    }
    Surface(
        modifier = modifier.fillMaxWidth().then(dashes),
        shape = RoundedCornerShape(SeatLayerSizeTokens.CART_CARD_RADIUS.dp),
        color = washed(theme.surface, CartCardLiterals.HELD_WASH),
        contentColor = theme.text,
        border = BorderStroke(1.dp, washed(theme.divider, CartCardLiterals.HELD_BORDER)).takeUnless { dashed },
    ) {
        Column(verticalArrangement = Arrangement.Center) { content() }
    }
}

/** A press on what is drawn of [ticket] takes the map to its seat. */
@Composable
internal fun Modifier.pickerShowsOnMap(ticket: PickerCartTicket): Modifier {
    val show by rememberUpdatedState(ticket.showOnMap)
    if (ticket.showOnMap == null) return this
    return pointerInput(ticket.identity) { detectTapGestures { show?.invoke() } }
}

/** What the organizer said about the seat, said once and in words. */
@Composable
internal fun PickerCardNotes(
    notes: List<SeatLayerPickerSeatNote>,
    modifier: Modifier = Modifier,
    /** Whether a hairline parts them from the line above. */
    divided: Boolean = true,
) {
    val scope = LocalSeatLayerPickerScope.current
    val theme = scope.theme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                top = if (divided) {
                    SeatLayerSizeTokens.CART_NOTE_PAD_TOP.dp
                } else {
                    SeatLayerSizeTokens.CART_NOTE_GAP.dp
                },
            ),
        verticalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.CART_NOTE_GAP.dp),
    ) {
        if (divided) {
            HorizontalDivider(
                modifier = Modifier.padding(bottom = SeatLayerSizeTokens.CART_NOTE_PAD_TOP.dp),
                color = theme.divider,
            )
        }
        notes.forEach { note ->
            val title = seatLayerSeatNoteTitle(note.labelKey, scope.strings)
            Text(
                text = if (note.note.isNullOrBlank()) title else "$title ${note.note}",
                color = theme.mutedText,
                fontSize = SeatLayerTypeTokens.CART_NOTE_TEXT_SIZE.sp,
                fontWeight = FontWeight(SeatLayerTypeTokens.CART_NOTE_TEXT_WEIGHT),
            )
        }
    }
}

/**
 * Fades everything it holds as one picture, by [gone] from 0 to 1. A layer would
 * cut off the part of the card that is already outside its place.
 */
private fun Modifier.pickerFadesOut(gone: () -> Float): Modifier = drawWithContent {
    val faded = gone()
    if (faded <= 0f) return@drawWithContent drawContent()
    val canvas = drawContext.canvas
    canvas.saveLayer(Rect(-size.width, 0f, 2 * size.width, size.height), Paint().apply { alpha = 1f - faded })
    drawContent()
    canvas.restore()
}

/** A swipe commits past a share of the card's width, or on a throw. */
internal fun pickerSwipeCommits(slide: Float, width: Float, velocity: Float): Boolean {
    if (width <= 0f) return false
    if (slide >= width * SeatLayerPhysicsTokens.SWIPE_COMMIT_FRACTION) return true
    return velocity >= SeatLayerPhysicsTokens.SWIPE_FLING_VELOCITY && slide > 0f
}

@Composable
internal fun PickerDivider() {
    HorizontalDivider(color = LocalSeatLayerPickerTheme.current.divider)
}

/** Card-local numbers the design source keeps as literals. */
internal object CartCardLiterals {
    const val DOT_SIZE = 9f
    const val DOT_RING_ALPHA = 0.22f
    const val LOCK_DISC_SIZE = 17f
    const val LOCK_DISC_WASH = 0.18f
    const val LOCK_GLYPH_SIZE = 10f
    const val HELD_WASH = 0.07f
    const val HELD_BORDER = 0.45f
    const val SWIPE_GLYPH_SIZE = 16f
    const val SWIPE_GLYPH_INSET = 14f
}
