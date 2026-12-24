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
import io.seatlayer.android.SeatLayerPickerHapticCue
import io.seatlayer.android.SeatLayerPickerProjections
import io.seatlayer.android.SeatLayerPickerRemovalPhase
import io.seatlayer.android.SeatLayerPickerSeatNote
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.priceOfferOf
import io.seatlayer.android.seatLayerPickerSeatNotes
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * One card per ticket, and the same card on every width.
 *
 * The phone used to draw a second cart — a bordered plate of hairline-divided
 * lines with consecutive seats folded into runs behind a "+N more". It saved
 * pixels and cost the sheet its coherence, and a row a buyer cannot act on
 * directly is not a shorter list. The open sheet caps the list at three cards,
 * and scrolls.
 *
 * A whole suite is one card however many seats it has, at its own price.
 */
@Composable
public fun SeatLayerPickerCartList(
    modifier: Modifier = Modifier,
    /** Retained for source compatibility: there is one card design. */
    @Suppress("UNUSED_PARAMETER") compact: Boolean = false,
) {
    val scope = LocalSeatLayerPickerScope.current
    val snapshot = scope.state.snapshot
    val confirmed = scope.state.presentation.confirmedCart(snapshot)
    if (confirmed.items.isEmpty()) return
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.CART_CARD_GAP.dp),
    ) {
        // Keyed per TICKET, never on the runtime's `lineKey`: that key is
        // row-scoped, so both seats of row 102-A arrive under one `row_…`
        // string and a list keyed on it draws line 0 twice — the buyer's
        // second seat simply is not on the screen.
        pickerSuitesAsOne(confirmed.items).forEachIndexed { index, line ->
            key(line.suiteId ?: SeatLayerPickerProjections.cartLineKey(line, index)) {
                SeatLayerCartCard(line)
            }
        }
    }
}

/**
 * One ticket, resolved from the cart line and the seat behind it.
 *
 * Two lines. The name has the first to itself, so a long one wraps instead of
 * being cut. The second starts under the name and ends in the price and the
 * actions, so the seat's own number is whole too.
 *
 * A [line] of a whole suite draws the suite: its name, its guests, where they
 * sit and its price. Removing it gives back every seat of the suite.
 */
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod")
public fun SeatLayerCartCard(
    line: SeatLayerPickerCartLine,
    modifier: Modifier = Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    val snapshot = scope.state.snapshot
    val theme = scope.theme
    val coroutineScope = rememberCoroutineScope()
    val reducedMotion = pickerReducedMotion()
    val seat = pickerSeatBehind(line, snapshot?.selection.orEmpty())
    val category = snapshot?.categories?.firstOrNull { it.key == line.categoryKey }
    val suite = pickerSuiteBehind(line, snapshot)
    val words = pickerCartWords(line, seat, snapshot, scope.strings)
    // A line of a suite carries a part of the price, so until the page has said
    // the whole of it the card says none.
    val amount = when {
        suite == null -> scope.moneyFormatter.format(line.total, line.currency)
        suite.told == null -> ""
        else -> scope.moneyFormatter.format(suite.told.price, suite.told.currency)
    }
    // A whole suite has a price of its own, which no category's offer sets.
    val offer = snapshot?.priceOfferOf(line.categoryKey, line.tierId).takeIf { suite == null }
    val held = snapshot?.hold?.owner == "host"
    val removable = !scope.options.readOnly
    val undo = scope.state.presentation.removalUndo
    val identity = SeatLayerPickerProjections.ticketIdentity(line)
    val removing = undo != null &&
        (
            SeatLayerPickerProjections.sameTicket(undo.line, line) ||
                suite != null && undo.line.suiteId == suite.id
            ) &&
        undo.phase == SeatLayerPickerRemovalPhase.AwaitingRemove
    // What the organizer said about one seat of a suite is not about the suite.
    val notes = seat?.takeIf { suite == null }?.let {
        seatLayerPickerSeatNotes(it.accessibility, it.wheelchairSpaceType, it.commercial)
    }.orEmpty()
    val ground = if (held) {
        lerp(theme.surface, theme.accent, CartCardLiterals.HELD_WASH)
    } else {
        theme.surface
    }
    val border = if (held) {
        lerp(theme.divider, theme.accent, CartCardLiterals.HELD_BORDER)
    } else {
        theme.divider
    }
    val spoken = pickerCartSpokenLabel(
        words = words,
        categoryLabel = category?.label.takeIf { suite == null },
        amount = amount,
        notes = notes,
        strings = scope.strings,
        offer = offer?.name,
    )

    // Swipe travel is kept in pixels: it is compared against the card's own
    // measured width and moved by the finger, both of which arrive in pixels.
    var slide by remember(identity) { mutableFloatStateOf(0f) }
    var width by remember(identity) { mutableFloatStateOf(0f) }
    // A host-owned hold is not the picker's to change — unless the host has
    // said the checkout came back, which is what excuses the whole gate.
    val swipeEnabled = removable &&
        scope.state.presentation.canMutateCart(snapshot) &&
        !removing
    val swipeState = rememberDraggableState { delta ->
        slide = pickerRubberBand(slide - delta, 0f, width)
    }

    fun remove() {
        if (removing) return
        scope.controller.emitHaptic(SeatLayerPickerHapticCue.TicketRemoved)
        coroutineScope.launch {
            val removed = scope.performAnswered { scope.controller.removeWithUndo(line) }
            // The host is told which seat left, and only where the runtime
            // named one: a line with no seat behind it — a best-available
            // result, a resumed hold — has no seat to hand over.
            if (removed && seat != null) scope.callbacks.onSeatRemoved(seat)
        }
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
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(-slide.roundToInt(), 0) }
                .heightIn(
                    min = pickerScaledExtent(
                        SeatLayerSizeTokens.CART_CARD_MIN_HEIGHT,
                        SeatLayerTypeTokens.SCALE_CLAMP_SHEET,
                    ),
                )
                .alpha(if (removing) SeatLayerOpacityTokens.REMOVING else 1f)
                .onSizeChanged { width = it.width.toFloat() }
                .then(
                    if (swipeEnabled) {
                        Modifier.draggable(
                            state = swipeState,
                            orientation = Orientation.Horizontal,
                            onDragStopped = { velocity ->
                                val commit = pickerSwipeCommits(slide, width, -velocity)
                                if (commit) {
                                    animate(slide, width) { value, _ -> slide = value }
                                    remove()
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
                .then(
                    if (seat != null) {
                        Modifier.pointerInput(seat.id) {
                            detectTapGestures {
                                // The map pans the seat into the middle of the
                                // band the chrome leaves, and the sheet stays
                                // where the buyer put it: checking one seat
                                // after another should not cost four taps.
                                coroutineScope.launch {
                                    scope.performAction {
                                        scope.controller.frameSeat(
                                            seatId = seat.id,
                                            fraction = SEATLAYER_SHEET_RESTORE_FRACTION,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    },
                )
                .semantics(mergeDescendants = true) { contentDescription = spoken },
            shape = RoundedCornerShape(SeatLayerSizeTokens.CART_CARD_RADIUS.dp),
            color = ground,
            contentColor = theme.text,
            border = BorderStroke(1.dp, border),
        ) {
            val mark = if (held) CartCardLiterals.LOCK_DISC_SIZE else CartCardLiterals.DOT_SIZE
            Column(verticalArrangement = Arrangement.Center) {
                PickerCartCardLines(
                    words = words,
                    amount = amount,
                    offer = offer,
                    mark = {
                        PickerCardMark(
                            held = held,
                            color = parseColor(category?.color.orEmpty()) ?: theme.accent,
                        )
                    },
                    actions = listOfNotNull(
                        if (suite == null && pickerCanOpenSeatView(seat)) {
                            PickerCartAction(
                                glyph = SeatLayerPickerGlyph.Eye,
                                label = scope.strings.viewFromHere,
                                enabled = true,
                            ) {
                                val seatId = seat?.id ?: return@PickerCartAction
                                coroutineScope.launch {
                                    scope.performAction { scope.controller.openSeatView(seatId) }
                                }
                            }
                        } else {
                            null
                        },
                        if (removable) {
                            PickerCartAction(
                                glyph = SeatLayerPickerGlyph.Close,
                                // Named down to the seat: three cards in one section
                                // all reading "Remove seat" is three identical buttons.
                                label = pickerCartRemoveLabel(line, suite, words, scope.strings),
                                enabled = !removing,
                                onClick = ::remove,
                            )
                        } else {
                            null
                        },
                    ),
                )
                if (notes.isNotEmpty()) {
                    PickerCardNotes(
                        notes,
                        Modifier.padding(
                            start = SeatLayerSizeTokens.CART_CARD_PAD_X.dp + mark.dp +
                                SeatLayerSizeTokens.CART_CARD_MARK_GAP.dp,
                            end = SeatLayerSizeTokens.CART_CARD_PAD_X.dp,
                            bottom = SeatLayerSizeTokens.CART_CARD_PAD_Y.dp,
                        ),
                    )
                }
            }
        }
    }
}

/** What the × of a card is called: the words for removing, and what it removes. */
private fun pickerCartRemoveLabel(
    line: SeatLayerPickerCartLine,
    suite: PickerSuiteFace?,
    words: PickerCartWords,
    strings: SeatLayerPickerStrings,
): String = if (suite != null) {
    "${suite.told?.removeText ?: strings.removeSeat} ${words.name}"
} else {
    listOfNotNull(
        strings.removeSeat,
        words.name,
        (line.seatNumber ?: line.displayLabel ?: line.label).takeIf { it != words.name },
    ).joinToString(separator = " ")
}

/** The eye's three gates: the host allows it, the runtime offers it, the seat has one. */
@Composable
internal fun pickerCanOpenSeatView(seat: SeatLayerPickerSelectedSeat?): Boolean {
    val scope = LocalSeatLayerPickerScope.current
    return seat?.seatViewThumbnail != null &&
        scope.options.enableSeatView &&
        scope.controller.supportsSeatView &&
        scope.controller.supportsSeatViewThumbnail
}

/** What the organizer said about the seat, said once and in words. */
@Composable
private fun PickerCardNotes(
    notes: List<SeatLayerPickerSeatNote>,
    modifier: Modifier = Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    val theme = scope.theme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = SeatLayerSizeTokens.CART_NOTE_PAD_TOP.dp),
        verticalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.CART_NOTE_GAP.dp),
    ) {
        HorizontalDivider(
            modifier = Modifier.padding(bottom = SeatLayerSizeTokens.CART_NOTE_PAD_TOP.dp),
            color = theme.divider.copy(alpha = SeatLayerOpacityTokens.NOTE_HAIRLINE),
        )
        notes.forEach { note ->
            val title = pickerSeatNoteTitle(scope.strings, note.labelKey)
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

/**
 * The seat a cart line is about.
 *
 * Best-available results and resumed holds are in no renderer selection, so a
 * line legitimately finds nothing and the card simply offers less.
 */
internal fun pickerSeatBehind(
    line: SeatLayerPickerCartLine,
    selection: List<SeatLayerPickerSelectedSeat>,
): SeatLayerPickerSelectedSeat? = selection.firstOrNull { it.id == line.seatId }
    ?: selection.firstOrNull { it.label == line.label }
    ?: selection.firstOrNull { it.objectId == line.objectId }
    ?: selection.firstOrNull { it.id == line.objectId }

/** One note row's title, in the buyer's own language. */
internal fun pickerSeatNoteTitle(strings: SeatLayerPickerStrings, labelKey: String): String =
    when (labelKey) {
        "emptyWheelchairSpace" -> strings.emptyWheelchairSpace
        "accessiblePhysicalSeat" -> strings.accessiblePhysicalSeat
        "restrictedView" -> strings.restrictedView
        "obstructedView" -> strings.obstructedView
        "premiumSeat" -> strings.premiumSeat
        "organizerNote" -> strings.organizerNote
        else -> strings.accessNeed(labelKey)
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
