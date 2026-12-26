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

    /** Why the last answer was refused, until the buyer changes something. */
    var refused: PickerRefusedAnswer? by mutableStateOf(null)
        private set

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
        forgetRefusal(scope)
    }

    /** The number stays when the ticket type changes. */
    fun choose(scope: SeatLayerPickerScope, tierId: String) {
        if (answering) return
        this.tierId = tierId
        forgetRefusal(scope)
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
        answering = true
        forgetRefusal(scope)
        scope.controller.emitHaptic(cue)
        coroutineScope.launch {
            try {
                withContext(NonCancellable) {
                    presses.waitingFor {
                        if (!scope.performActionResult(send)) refused = scope.lastRefusal()
                    }
                }
            } finally {
                answering = false
            }
        }
    }

    /** Leaves the card without an answer, and says whether it is left. */
    fun leave(scope: SeatLayerPickerScope): Boolean {
        if (answering) return false
        forgetRefusal(scope)
        scope.controller.emitHaptic(SeatLayerPickerHapticCue.CardCancelled)
        return true
    }

    /** What the card has said is not said again in the cart. */
    private fun forgetRefusal(scope: SeatLayerPickerScope) {
        val told = refused ?: return
        refused = null
        if (scope.stateHolder.state.value.presentation.lastActionError === told.error) {
            scope.controller.dismissError()
        }
    }
}

private fun SeatLayerPickerScope.lastRefusal(): PickerRefusedAnswer? {
    val presentation = stateHolder.state.value.presentation
    return presentation.lastActionError?.let {
        PickerRefusedAnswer(it, presentation.lastActionFailure)
    }
}

/** What the card about [place] has been told, and nothing of the one before. */
@Composable
internal fun rememberPickerPlacesQuestion(place: Any?): PickerPlacesQuestion {
    val coroutineScope = rememberCoroutineScope()
    val holder = LocalSeatLayerPickerScope.current.stateHolder
    return remember(holder, place) { PickerPlacesQuestion(coroutineScope) }
}
