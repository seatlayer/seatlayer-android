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
    val presses = LocalPickerPresses.current
    return remember(coroutineScope, holder, presses) { PickerSeatAnswers(coroutineScope, presses) }
}

/**
 * One answer at a time.
 *
 * It outlives the card, which may leave the screen before the server has answered: the
 * host still hears what became of the seat.
 */
@Stable
internal class PickerSeatAnswers(
    private val coroutineScope: CoroutineScope,
    private val presses: PickerPresses? = null,
) {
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
    fun give(scope: SeatLayerPickerScope, ask: PickerSeatAsk, flight: PickerSeatFlight? = null) =
        send(scope, ask) {
            // The newest number, which may not be on the button yet.
            val party = ask.party(scope.stateHolder.state.value.snapshot)
            ask.question.guests = party?.guests
            when {
                !ask.removing -> scope.add(ask, flight)
                party?.chooses == true -> presses.waitingFor { scope.change(ask, party) }
                else -> scope.remove(ask)
            }
        }

    /** Takes the table of [ask] out of the cart, where its own button changes the guests. */
    fun remove(scope: SeatLayerPickerScope, ask: PickerSeatAsk) = send(scope, ask) { scope.remove(ask) }

    private fun send(
        scope: SeatLayerPickerScope,
        ask: PickerSeatAsk,
        answer: suspend () -> Unit,
    ) {
        if (ask.question.answering || taken != null) return
        ask.question.answering = true
        ask.question.refusal.forget(scope)
        coroutineScope.launch {
            try {
                withContext(NonCancellable) { answer() }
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
            val table = ask.seat.isVariableTable && ask.seat.suite == null
            val seats = (if (table) takeTable(ask) else take(ask)) ?: return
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

    /** Takes the table of [ask] for its guests. The card stays where the page refuses. */
    private suspend fun SeatLayerPickerScope.takeTable(ask: PickerSeatAsk): List<SeatLayerPickerSelectedSeat>? {
        var seats: List<SeatLayerPickerSelectedSeat>? = null
        presses.waitingFor { seats = seatTheGuests(ask) }
        return seats
    }

    /** Leaves the card of [ask] without an answer, and says whether it is left. */
    suspend fun close(scope: SeatLayerPickerScope, ask: PickerSeatAsk): Boolean {
        if (ask.question.answering || taken != null) return false
        ask.question.answering = true
        ask.question.refusal.forget(scope)
        return coroutineScope.async {
            try {
                withContext(NonCancellable) { scope.leave(ask) }.also { if (it) closed += 1 }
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

/**
 * Puts the table of [ask] in the cart for the guests on the card, and says how the page
 * has it then. Null where it is not: the card stays, and says why.
 */
private suspend fun SeatLayerPickerScope.seatTheGuests(ask: PickerSeatAsk): List<SeatLayerPickerSelectedSeat>? {
    fun asked() = stateHolder.state.value.presentation
    val table = listOfNotNull(asked().pendingTable, asked().candidateSeat)
        .firstOrNull { it.id == ask.seat.id } ?: return null
    val guests = ask.question.guests ?: return null
    val tierId = ask.question.tierId?.takeIf { id -> table.tiers.any { it.id == id } }
        ?: table.pickerTierId()
    val seated = performActionResult {
        if (tierId != null && tierId != table.tierId) controller.setSeatTier(table.id, tierId)
        controller.setTableQuantity(table.label, guests, options.holdTtlMillis)
    }
    if (!seated) {
        ask.question.refusal.note(this)
        return null
    }
    if (asked().pendingTable?.id == table.id) controller.confirmPendingTable() else controller.confirmPending()
    val now = stateHolder.state.value.snapshot?.selection?.firstOrNull { it.id == table.id }
    return listOf((now ?: table.copy(quantity = guests)).soldAs(tierId))
}

/** Tells the page how many come to a table of the cart now, and leaves the card. */
private suspend fun SeatLayerPickerScope.change(ask: PickerSeatAsk, party: PickerTableParty) {
    controller.emitHaptic(SeatLayerPickerHapticCue.SeatConfirmed)
    if (party.guests != party.had) {
        ask.question.had = party.had
        val changed = performActionResult {
            controller.setTableQuantity(ask.seat.label, party.guests, options.holdTtlMillis)
        }
        if (!changed) {
            ask.question.had = null
            ask.question.refusal.note(this)
            return
        }
    }
    controller.dismissSeatRemoval()
}

private suspend fun SeatLayerPickerScope.remove(ask: PickerSeatAsk) {
    val seat = ask.seat
    controller.emitHaptic(SeatLayerPickerHapticCue.TicketRemoved)
    val leaving = stateHolder.state.value.snapshot?.seatsSoldWith(seat) ?: listOf(seat)
    if (!performActionResult { controller.removeObject(seat.label) }) {
        if (seat.isTableSoldAsOne) ask.question.refusal.note(this)
        return
    }
    leaving.forEach(callbacks.onSeatRemoved)
    controller.dismissSeatRemoval()
}

/** One that was pressed goes back; one that is in the cart stays there. */
private suspend fun SeatLayerPickerScope.leave(ask: PickerSeatAsk): Boolean {
    controller.emitHaptic(SeatLayerPickerHapticCue.CardCancelled)
    if (ask.removing) {
        controller.dismissSeatRemoval()
        return true
    }
    val table = stateHolder.state.value.presentation.pendingTable?.id == ask.seat.id
    return performAnswered {
        if (table) controller.cancelPendingTable() else controller.cancelPending()
    }
}

/** The ticket type this seat is sold in before the buyer has chosen one. */
internal fun SeatLayerPickerSelectedSeat.pickerTierId(): String? =
    tierId?.takeIf { id -> tiers.any { it.id == id } } ?: tiers.firstOrNull()?.id
