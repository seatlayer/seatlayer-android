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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.seatlayer.android.SeatLayerPickerCartLine
import io.seatlayer.android.SeatLayerPickerProjections
import io.seatlayer.android.SeatLayerPickerSeatNote
import kotlin.math.roundToInt

/**
 * The tickets of the cart: the seats of one row share a card, and every other
 * ticket has one of its own. The cards are the same on every width.
 *
 * The section and the row are said once, so four seats beside each other take
 * the room that one of them took before. The open sheet caps the list, and
 * scrolls.
 *
 * A whole suite is one card however many seats it has, at its own price.
 */
@Composable
public fun SeatLayerPickerCartList(
    modifier: Modifier = Modifier,
    /** Retained for source compatibility: there is one design of the cards. */
    @Suppress("UNUSED_PARAMETER") compact: Boolean = false,
) {
    val scope = LocalSeatLayerPickerScope.current
    // The list's own, because a card is gone before the page has answered.
    val coroutineScope = rememberCoroutineScope()
    val confirmed = scope.state.presentation.confirmedCart(scope.state.snapshot)
    if (confirmed.items.isEmpty()) return
    val tickets = pickerSuitesAsOne(confirmed.items).mapIndexed { index, line ->
        // Keyed per TICKET, never on the runtime's `lineKey`: that key is
        // row-scoped, so both seats of row 102-A arrive under one `row_…`
        // string and a list keyed on it draws line 0 twice — the buyer's
        // second seat simply is not on the screen.
        val key = line.suiteId ?: SeatLayerPickerProjections.cartLineKey(line, index)
        key to scope.cartTicket(line, coroutineScope)
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.CART_CARD_GAP.dp),
    ) {
        pickerCartCards(tickets) { it.second.words }.forEach { card ->
            val (seat, ticket) = card.first()
            // A row keeps its card whichever of its seats comes and goes.
            key(ticket.words.row?.let { listOf(ticket.words.name, it.text) } ?: seat) {
                if (card.size == 1) {
                    PickerCartTicketCard(ticket)
                } else {
                    PickerCartRowCard(card)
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
 * Removing it gives back every seat of the suite.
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

/** The card of [ticket], which a swipe removes too. */
@Composable
private fun PickerCartTicketCard(ticket: PickerCartTicket, modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    val theme = scope.theme
    val reducedMotion = pickerReducedMotion()
    // Swipe travel is kept in pixels: it is compared against the card's own
    // measured width and moved by the finger, both of which arrive in pixels.
    var slide by remember(ticket.identity) { mutableFloatStateOf(0f) }
    var width by remember(ticket.identity) { mutableFloatStateOf(0f) }
    val swipeState = rememberDraggableState { delta ->
        slide = pickerRubberBand(slide - delta, 0f, width)
    }
    Box(modifier = modifier.fillMaxWidth()) {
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
                    glyph = SeatLayerPickerGlyph.Close,
                    color = Color.White,
                    modifier = Modifier
                        .padding(end = CartCardLiterals.SWIPE_GLYPH_INSET.dp)
                        .size(CartCardLiterals.SWIPE_GLYPH_SIZE.dp),
                )
            }
        }
        PickerCartCardBox(
            held = ticket.held,
            modifier = Modifier
                .offset { IntOffset(-slide.roundToInt(), 0) }
                .heightIn(
                    min = pickerScaledExtent(
                        SeatLayerSizeTokens.CART_CARD_MIN_HEIGHT,
                        SeatLayerTypeTokens.SCALE_CLAMP_SHEET,
                    ),
                )
                .alpha(if (ticket.removing) SeatLayerOpacityTokens.REMOVING else 1f)
                .onSizeChanged { width = it.width.toFloat() }
                .then(
                    if (ticket.swipes) {
                        Modifier.draggable(
                            state = swipeState,
                            orientation = Orientation.Horizontal,
                            onDragStopped = { velocity ->
                                if (pickerSwipeCommits(slide, width, -velocity)) {
                                    animate(slide, width) { value, _ -> slide = value }
                                    // Out first, and then faded in its place
                                    // until the page has answered.
                                    slide = 0f
                                    ticket.remove()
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
                )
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
 * accent and a warmer border say so without spending a column on a word.
 */
@Composable
internal fun PickerCartCardBox(
    held: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val theme = LocalSeatLayerPickerScope.current.theme
    fun washed(ground: Color, share: Float) = if (held) lerp(ground, theme.accent, share) else ground
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(SeatLayerSizeTokens.CART_CARD_RADIUS.dp),
        color = washed(theme.surface, CartCardLiterals.HELD_WASH),
        contentColor = theme.text,
        border = BorderStroke(1.dp, washed(theme.divider, CartCardLiterals.HELD_BORDER)),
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
                color = theme.divider.copy(alpha = CartCardLiterals.NOTE_HAIRLINE),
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
    const val NOTE_HAIRLINE = 0.6f
    const val HELD_BORDER = 0.45f
    const val SWIPE_GLYPH_SIZE = 16f
    const val SWIPE_GLYPH_INSET = 14f
}
