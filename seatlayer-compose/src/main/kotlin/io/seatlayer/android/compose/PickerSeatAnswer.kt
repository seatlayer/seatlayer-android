package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerHapticCue
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Carries out the answers to a seat card, in every layout that shows one. */
@Composable
internal fun rememberSeatCardAnswers(): SeatCardAnswers {
    val coroutineScope = rememberCoroutineScope()
    return remember(coroutineScope) { SeatCardAnswers(coroutineScope) }
}

/**
 * One answer at a time.
 *
 * The seat of a Remove card stays a candidate until the server has let it go,
 * so a second press on the same button would ask for it, and tell the host of
 * it, twice.
 */
internal class SeatCardAnswers(private val coroutineScope: CoroutineScope) {
    private var answering = false

    /**
     * Answers [intent] about [seat], or returns false while an answer is on its way.
     *
     * [seat] is the seat as the buyer answered it, with the ticket type chosen
     * on the card. [onTaking] runs before the picker is asked, so a ticket can
     * leave with the press.
     */
    fun give(
        scope: SeatLayerPickerScope,
        seat: SeatLayerPickerSelectedSeat,
        intent: SeatLayerPickerCardIntent,
        onTaking: () -> Unit = {},
    ): Boolean {
        if (answering) return false
        answering = true
        coroutineScope.launch {
            try {
                // The card may leave the screen before the server has answered,
                // and the host still hears what became of the seat.
                withContext(NonCancellable) { scope.answerSeatCard(seat, intent, onTaking) }
            } finally {
                answering = false
            }
        }
        return true
    }
}

/**
 * The host hears of a seat only when the picker took the answer; a refused one
 * leaves the card up, with the reason on the picker's state.
 */
private suspend fun SeatLayerPickerScope.answerSeatCard(
    seat: SeatLayerPickerSelectedSeat,
    intent: SeatLayerPickerCardIntent,
    onTaking: () -> Unit,
) {
    if (intent == SeatLayerPickerCardIntent.Remove) {
        controller.emitHaptic(SeatLayerPickerHapticCue.TicketRemoved)
        if (!performActionResult { controller.removeObject(seat.label) }) return
        callbacks.onSeatRemoved(seat)
        controller.dismissSeatRemoval()
        return
    }
    controller.emitHaptic(SeatLayerPickerHapticCue.SeatConfirmed)
    onTaking()
    if (!performAnswered { controller.confirmPending(seat.tierId) }) return
    // As the map now has it: the server prices the chosen ticket type.
    val taken = stateHolder.state.value.snapshot?.selection
        ?.firstOrNull { it.id == seat.id && it.tierId == seat.tierId }
    callbacks.onSeatSelected(taken ?: seat)
}
