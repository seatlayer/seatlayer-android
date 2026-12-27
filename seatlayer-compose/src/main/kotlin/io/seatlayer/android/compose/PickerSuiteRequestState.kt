package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerHapticCue
import io.seatlayer.android.SeatLayerPickerSuiteRequest
import io.seatlayer.android.SeatLayerSuiteRequestAnswer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The suite without a price whose card is up. The view from a seat covers the card. */
internal val SeatLayerPickerScope.suiteOnCard: SeatLayerPickerSuiteRequest?
    get() = state.presentation.suiteRequest
        ?.takeIf { !options.readOnly && state.seatView == null }

/**
 * Whether a card stands over the map: a seat's, one that asks how many, or that of a
 * suite without a price.
 */
internal val SeatLayerPickerScope.cardOverMap: Boolean
    get() = suiteOnCard != null || state.presentation.activePrompt != null ||
        (options.chrome.showConfirmCard && state.presentation.candidateSeat != null)

/**
 * Whether the cart waits for the answer of a card. A suite's is no question about
 * the cart, but on a phone it stands right over it.
 */
@Composable
internal fun SeatLayerPickerScope.cartWaitsForCard(): Boolean =
    state.presentation.candidateSeat != null || state.presentation.activePrompt != null ||
        (suiteOnCard != null && !LocalPickerWideLayout.current)

/**
 * What the buyer has typed for one suite, and what became of it.
 *
 * It lives with the suite rather than with the form, so Back and a press beside
 * the form lose nothing. The next suite has its own.
 */
@Stable
internal class PickerSuiteFormState(private val coroutineScope: CoroutineScope) {
    var name: String by mutableStateOf("")
        private set
    var email: String by mutableStateOf("")
        private set
    var phone: String by mutableStateOf("")
        private set
    var message: String by mutableStateOf("")
        private set

    /** Whether the form is over the picker. */
    var open: Boolean by mutableStateOf(false)

    /** Whether the page is asking the organizer now. */
    var sending: Boolean by mutableStateOf(false)
        private set

    /** What came of the last try. */
    var answer: SeatLayerSuiteRequestAnswer by mutableStateOf(NOT_SENT)
        private set

    /** How many tries were answered: the same answer twice is news twice. */
    var answers: Int by mutableIntStateOf(0)
        private set

    /** Whether the organizer has it. */
    val sent: Boolean get() = answer.sent

    private var request: Job? = null

    /** Typing in a field takes away what was wrong with it. Nothing changes while it is sent. */
    fun typeName(text: String) = type {
        name = text
        answer = answer.copy(nameText = null)
    }

    fun typeEmail(text: String) = type {
        email = text
        answer = answer.copy(emailText = null)
    }

    fun typePhone(text: String) = type { phone = text }
    fun typeMessage(text: String) = type { message = text }

    private inline fun type(change: () -> Unit) {
        if (!sending && !sent) change()
    }

    /**
     * Asks the organizer for the suite of [scope] with what was typed.
     *
     * Sent after the buyer had gone back to the card, it opens the form again:
     * they are told all the same.
     */
    fun send(scope: SeatLayerPickerScope) {
        if (sending || sent) return
        sending = true
        request = coroutineScope.launch {
            answer = try {
                scope.controller.sendSuiteRequest(
                    name = name.trim(),
                    email = email.trim(),
                    phone = phone.trim(),
                    message = message.trim(),
                )
            } catch (error: SeatLayerException) {
                scope.callbacks.onError(error)
                NOT_SENT.copy(messageText = pickerErrorWords(error, scope.strings).message)
            }
            sending = false
            answers += 1
            if (sent) {
                open = true
                scope.controller.emitHaptic(SeatLayerPickerHapticCue.SeatConfirmed)
            }
        }
    }

    /** The suite is asked for no longer: its answer belongs to no card. */
    fun leave() {
        request?.cancel()
    }

    private companion object {
        val NOT_SENT = SeatLayerSuiteRequestAnswer(sent = false)
    }
}

/** What is typed for the suite of [scope], and nothing of the one before it. */
@Composable
internal fun rememberPickerSuiteForm(scope: SeatLayerPickerScope): PickerSuiteFormState {
    val coroutineScope = rememberCoroutineScope()
    val suite = scope.state.presentation.suiteRequest?.id
    val form = remember(scope.stateHolder, suite) { PickerSuiteFormState(coroutineScope) }
    DisposableEffect(form) {
        onDispose { form.leave() }
    }
    return form
}

/** The form of the ready-made picker around this. In a layout of the host's own the card has its own. */
internal val LocalPickerSuiteForm = compositionLocalOf<PickerSuiteFormState?> { null }

/**
 * [typed] cut to [limit], which counts as the page does, in UTF-16 units.
 *
 * A field that is full keeps what it holds, or a letter typed in the middle
 * would push out the last one. No character is cut in half.
 */
internal fun pickerWithinLimit(before: String, typed: String, limit: Int): String = when {
    typed.length <= limit -> typed
    before.length == limit -> before
    typed[limit - 1].isHighSurrogate() -> typed.take(limit - 1)
    else -> typed.take(limit)
}
