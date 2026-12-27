package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerActionFailure
import io.seatlayer.android.SeatLayerPickerAmounts
import io.seatlayer.android.SeatLayerPickerHapticCue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Why an answer was refused, with the command it was refused to. */
internal class PickerRefusedAnswer(
    val error: SeatLayerException,
    val failure: SeatLayerPickerActionFailure?,
)

/** Why the last answer of a card was refused, until the buyer changes something. */
@Stable
internal class PickerAnswerRefusal {
    var told: PickerRefusedAnswer? by mutableStateOf(null)
        private set

    /** Keeps what the picker's state says about the answer that has just been refused. */
    fun note(scope: SeatLayerPickerScope) {
        val presentation = scope.stateHolder.state.value.presentation
        told = presentation.lastActionError?.let {
            PickerRefusedAnswer(it, presentation.lastActionFailure)
        }
    }

    /** What the card has said is not said again in the cart. */
    fun forget(scope: SeatLayerPickerScope) {
        val refused = told ?: return
        told = null
        if (scope.stateHolder.state.value.presentation.lastActionError === refused.error) {
            scope.controller.dismissError()
        }
    }
}

/**
 * One question of the card that asks how many, and what the buyer has set on it so far.
 *
 * It lives beside the card, which may go before the page has answered.
 */
@Stable
internal class PickerPlacesQuestion(private val coroutineScope: CoroutineScope) {
    private var asked: Int? by mutableStateOf(null)

    /** The ticket type the buyer has chosen, or null for the first one. */
    var tierId: String? by mutableStateOf(null)
        private set

    /** Whether an answer is on its way, so that a second press does nothing. */
    var answering: Boolean by mutableStateOf(false)
        private set

    val refusal: PickerAnswerRefusal = PickerAnswerRefusal()

    private var offered: SeatLayerPickerAmounts? = null

    /**
     * What the card offers: [now], and while an answer is on its way what it was given
     * to. The hold may have taken the last places by then.
     */
    fun amounts(now: SeatLayerPickerAmounts?): SeatLayerPickerAmounts? {
        if (!answering) offered = now
        return offered
    }

    /** The number the card shows: the buyer's own, as far as the page still offers it. */
    fun count(amounts: SeatLayerPickerAmounts, first: Int = amounts.least): Int =
        (asked ?: first).coerceIn(amounts.least, amounts.most)

    /** One more ([by] 1) or one less (-1), from the number asked for last. */
    fun step(
        scope: SeatLayerPickerScope,
        by: Int,
        amounts: SeatLayerPickerAmounts,
        first: Int = amounts.least,
    ) {
        if (answering) return
        asked = (count(amounts, first) + by).coerceIn(amounts.least, amounts.most)
        refusal.forget(scope)
    }

    /** The number stays when the ticket type changes. */
    fun choose(scope: SeatLayerPickerScope, tierId: String) {
        if (answering) return
        this.tierId = tierId
        refusal.forget(scope)
    }

    /**
     * Sends an answer with [send], which throws where it is refused. The card says why,
     * and the numbers on it stay.
     */
    fun answer(
        scope: SeatLayerPickerScope,
        presses: PickerPresses?,
        cue: SeatLayerPickerHapticCue = SeatLayerPickerHapticCue.SeatConfirmed,
        send: suspend () -> Unit,
    ) {
        if (answering) return
        refusal.forget(scope)
        scope.controller.emitHaptic(cue)
        start {
            presses.waitingFor {
                if (!scope.performActionResult(send)) refusal.note(scope)
            }
        }
    }

    /** Runs [send], and takes no other answer until it is over. */
    fun start(send: suspend () -> Unit) {
        answering = true
        coroutineScope.launch {
            try {
                withContext(NonCancellable) { send() }
            } finally {
                answering = false
            }
        }
    }

    /** Leaves the card without an answer, and says whether it is left. */
    fun leave(scope: SeatLayerPickerScope): Boolean {
        if (answering) return false
        refusal.forget(scope)
        scope.controller.emitHaptic(SeatLayerPickerHapticCue.CardCancelled)
        return true
    }
}

/** What the card about [place] has been told, and nothing of the one before. */
@Composable
internal fun rememberPickerPlacesQuestion(place: Any?): PickerPlacesQuestion {
    val coroutineScope = rememberCoroutineScope()
    val holder = LocalSeatLayerPickerScope.current.stateHolder
    return remember(holder, place) { PickerPlacesQuestion(coroutineScope) }
}
