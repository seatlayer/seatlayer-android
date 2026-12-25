package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerCartLanding
import io.seatlayer.android.SeatLayerPickerHapticCue
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.seatsSoldWith
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What a seat card asks: which seat, to add it or to remove it, and what is set on it. */
internal data class PickerSeatAsk(
    val seat: SeatLayerPickerSelectedSeat,
    val intent: SeatLayerPickerCardIntent,
    val question: PickerSeatQuestion,
    /** Whether its seats are in the cart, and the card is about to go. */
    val answered: Boolean = false,
) {
    val removing: Boolean get() = intent == SeatLayerPickerCardIntent.Remove
}

/** The chip that carries what was added to the cart: what it says, and starting it. */
internal class PickerSeatFlight(val start: (seats: List<SeatLayerPickerSelectedSeat>) -> Unit)

/** Carries out the answers to a seat card, in every layout that shows one. */
@Composable
internal fun rememberPickerSeatAnswers(): PickerSeatAnswers {
    val coroutineScope = rememberCoroutineScope()
    val holder = LocalSeatLayerPickerScope.current.stateHolder
    return remember(coroutineScope, holder) { PickerSeatAnswers(coroutineScope) }
}

/**
 * One answer at a time.
 *
 * It outlives the card, which may leave the screen before the server has answered: the
 * host still hears what became of the seat.
 */
@Stable
internal class PickerSeatAnswers(private val coroutineScope: CoroutineScope) {
    /** Counts the cards that were closed: the same seat pressed again is a new question. */
    var closed: Int by mutableIntStateOf(0)
        private set

    /** The card whose seats are in the cart, for as long as its button says so. */
    var taken: PickerSeatAsk? by mutableStateOf(null)
        private set

    /**
     * Gives the answer [ask] is there for. A second press while one is on its way does
     * nothing.
     *
     * [flight] is null where no chip travels to the cart: the card then leaves at once.
     */
    fun give(scope: SeatLayerPickerScope, ask: PickerSeatAsk, flight: PickerSeatFlight? = null) {
        if (ask.question.answering || taken != null) return
        ask.question.answering = true
        coroutineScope.launch {
            try {
                withContext(NonCancellable) {
                    if (ask.removing) scope.remove(ask.seat) else scope.add(ask, flight)
                }
            } finally {
                ask.question.answering = false
            }
        }
    }

    private suspend fun SeatLayerPickerScope.add(ask: PickerSeatAsk, flight: PickerSeatFlight?) {
        controller.emitHaptic(SeatLayerPickerHapticCue.SeatConfirmed)
        // The count swells when the chip lands, so it waits from before it changes.
        if (flight != null) controller.setCartLanding(SeatLayerPickerCartLanding.Flying)
        // While the card says "Added" the seats are no longer asked about.
        if (flight != null) taken = ask.copy(answered = true)
        var flown = false
        try {
            val seats = take(ask) ?: return
            seats.forEach(callbacks.onSeatSelected)
            if (flight == null) return
            delay(SeatLayerMotionTokens.PRESS_SWEEP.toLong())
            flight.start(seats)
            flown = true
        } finally {
            taken = null
            if (flight != null && !flown) {
                controller.setCartLanding(SeatLayerPickerCartLanding.Released)
            }
        }
    }

    /** Leaves the card of [ask] without an answer, and says whether it is left. */
    suspend fun close(scope: SeatLayerPickerScope, ask: PickerSeatAsk): Boolean {
        if (ask.question.answering || taken != null) return false
        ask.question.answering = true
        return coroutineScope.async {
            try {
                withContext(NonCancellable) { scope.leave(ask.removing) }.also { if (it) closed += 1 }
            } finally {
                ask.question.answering = false
            }
        }.await()
    }
}

/**
 * Puts the seats of [ask] in the cart, in the ticket type chosen on the card, and says
 * which they are. Null where they are not: the card stays, with the reason on the
 * picker's state.
 */
private suspend fun SeatLayerPickerScope.take(ask: PickerSeatAsk): List<SeatLayerPickerSelectedSeat>? {
    // A press on the plus and one on the button right after it: these are the seats the
    // page has answered with, not the ones from before.
    ask.question.seatsAreKnown()
    val now = stateHolder.state.value.presentation.candidateSeat
    // Somebody else has it by now, and the card is about to go.
    if (now?.id != ask.seat.id) return null
    val tierId = ask.question.tierId?.takeIf { id -> now.tiers.any { it.id == id } }
        ?: now.pickerTierId()
    if (!performAnswered { controller.confirmPending(tierId) }) return null
    // As the map now has them: the server prices the chosen ticket type.
    return pickerSeatsAsked(now, ask.intent, stateHolder.state.value.snapshot)
        .map { if (it.suite == null) it.soldAs(tierId) else it }
}

private suspend fun SeatLayerPickerScope.remove(seat: SeatLayerPickerSelectedSeat) {
    controller.emitHaptic(SeatLayerPickerHapticCue.TicketRemoved)
    val leaving = stateHolder.state.value.snapshot?.seatsSoldWith(seat) ?: listOf(seat)
    if (!performActionResult { controller.removeObject(seat.label) }) return
    leaving.forEach(callbacks.onSeatRemoved)
    controller.dismissSeatRemoval()
}

/** One that was pressed goes back; one that is in the cart ([removing]) stays there. */
private suspend fun SeatLayerPickerScope.leave(removing: Boolean): Boolean {
    controller.emitHaptic(SeatLayerPickerHapticCue.CardCancelled)
    if (!removing) return performAnswered { controller.cancelPending() }
    controller.dismissSeatRemoval()
    return true
}

/** The ticket type this seat is sold in before the buyer has chosen one. */
internal fun SeatLayerPickerSelectedSeat.pickerTierId(): String? =
    tierId?.takeIf { id -> tiers.any { it.id == id } } ?: tiers.firstOrNull()?.id
