package io.seatlayer.android.compose

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/*
 * The places the cart's cards and seats stand in.
 *
 * A ticket that has gone from the cart leaves its place behind for a moment, and
 * the place closes. Without it the cards under it jumped up in one frame, which
 * on a phone is under the finger that pressed the ×.
 */

/** One card of the list: its tickets, and which of them have gone. */
internal class PickerCartPlaceCard<T>(
    /**
     * Stays with the card while the tickets on it change, so that a row of two
     * seats is the same card when one is left.
     */
    val key: List<Any>,
    /** What the card draws, the tickets that have gone among them. */
    val tickets: List<T>,
    val gone: Set<Any> = emptySet(),
) {
    /** Whether all of it has gone. */
    val isGone: Boolean get() = gone.size == tickets.size
}

/** What the list draws: the cards of the cart, and what has just left them. */
internal class PickerCartPlaces<T>(
    /** Tells one ticket from another, whatever the page has changed about it. */
    private val identity: (T) -> Any,
    private val words: (T) -> PickerCartWords,
) {
    private var drawn = emptyList<PickerCartPlaceCard<T>>()

    /**
     * The cards to draw for a cart of [cards]. With [still] nothing is left
     * behind by a ticket that has gone: the buyer asked for less movement.
     */
    fun of(cards: List<List<T>>, still: Boolean): List<PickerCartPlaceCard<T>> {
        val before = if (still || cards.isEmpty()) emptyList() else drawn
        val taken = mutableSetOf<List<Any>>()
        val now = cards.map { tickets ->
            val key = keyOf(tickets.first(), taken)
            withPlaces(key, tickets, before.firstOrNull { it.key == key })
        }.toMutableList()
        var at = 0
        before.forEach { card ->
            val index = now.indexOfFirst { it.key == card.key }
            if (index >= 0) {
                at = index + 1
            } else {
                now.add(at++, PickerCartPlaceCard(card.key, card.tickets, card.tickets.map(identity).toSet()))
            }
        }
        return now.toList().also { drawn = it }
    }

    /** The place of [ticket] has closed, or without one that of the whole card. */
    fun closed(key: List<Any>, ticket: T? = null) {
        drawn = drawn.mapNotNull { card ->
            when {
                card.key != key -> card
                ticket == null -> null
                else -> PickerCartPlaceCard(
                    key = key,
                    tickets = card.tickets.filterNot { identity(it) == identity(ticket) && identity(it) in card.gone },
                    gone = card.gone - identity(ticket),
                )
            }
        }
    }

    private fun keyOf(first: T, taken: MutableSet<List<Any>>): List<Any> {
        val said = words(first)
        val place = said.row?.let { listOf(said.name, it.text, said.atTable) } ?: listOf(identity(first))
        return generateSequence(1) { it + 1 }
            .map { again -> if (again == 1) place else place + again }
            .first(taken::add)
    }

    private fun withPlaces(key: List<Any>, tickets: List<T>, before: PickerCartPlaceCard<T>?): PickerCartPlaceCard<T> {
        val here = tickets.map(identity).toSet()
        // One seat is a card of another shape, with no place for a second.
        val left = before?.tickets.orEmpty().filter { tickets.size > 1 && identity(it) !in here }
        if (left.isEmpty()) return PickerCartPlaceCard(key, tickets)
        return PickerCartPlaceCard(
            key = key,
            tickets = (tickets + left).sortedWith { one, other ->
                pickerCompareSeats(words(one).seatNumber.orEmpty(), words(other).seatNumber.orEmpty())
            },
            gone = left.map(identity).toSet(),
        )
    }
}

/**
 * The place one card or one seat stands in.
 *
 * It closes when [gone] becomes true, in its width where it stands [across] from
 * others, says so by [onClosed], and opens again if the ticket is back first. A
 * place that gets other tickets goes to its new height instead of jumping there,
 * unless it is to stand [still].
 */
@Composable
internal fun PickerCartPlace(
    gone: Boolean,
    onClosed: () -> Unit,
    still: Boolean,
    modifier: Modifier = Modifier,
    across: Boolean = false,
    content: @Composable () -> Unit,
) {
    val room = remember { Animatable(1f) }
    val coroutineScope = rememberCoroutineScope()
    val height = remember { PickerCartPlaceHeight(coroutineScope) }
    val closed by rememberUpdatedState(onClosed)
    LaunchedEffect(gone) {
        if (gone || room.value < 1f) room.animateTo(if (gone) 0f else 1f, PLACE_SPEC)
        if (gone) closed()
    }
    Box(
        modifier = modifier
            .then(if (gone) Modifier.pickerIsOver() else Modifier)
            .graphicsLayer {
                alpha = room.value
                // A card under the finger reaches past its place.
                clip = room.value < 1f || height.moves
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val tall = if (still) placeable.height else height.of(placeable.height, constraints.maxWidth)
                layout(
                    width = if (across) (placeable.width * room.value).roundToInt() else placeable.width,
                    height = if (across) tall else (tall * room.value).roundToInt(),
                ) { placeable.placeRelative(0, 0) }
            },
    ) { content() }
}

/** How high a place is on its way from one height to the next. */
private class PickerCartPlaceHeight(private val coroutineScope: CoroutineScope) {
    private var natural = -1
    private var width = -1

    /** What the place is higher than its card, until it has got there. */
    private val surplus = Animatable(0f)

    /** The [surplus] to start from, until the movement has taken it. */
    private var start: Float? = null

    val moves: Boolean get() = surplus.value != 0f

    fun of(measured: Int, room: Int): Int {
        // Another width is another layout, and no ticket that came or went.
        val from = if (natural < 0 || width != room) measured else natural + (start ?: surplus.value).roundToInt()
        val changed = measured != natural
        natural = measured
        width = room
        if (changed && from != measured) {
            val way = (from - measured).toFloat()
            start = way
            coroutineScope.launch {
                surplus.snapTo(way)
                start = null
                surplus.animateTo(0f, PLACE_SPEC)
            }
        }
        return from
    }
}

/** Nothing to press and nothing to read out: only the place is left. */
private fun Modifier.pickerIsOver(): Modifier = clearAndSetSemantics {}
    .pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        }
    }

private val PLACE_SPEC = tween<Float>(SeatLayerMotionTokens.SHEET, easing = SEATLAYER_EASE_ENTER)
