package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerCheckoutHandoff
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long a hold or a search for seats may take before the picker says so. */
internal const val SLOW_PRESS_AFTER_MILLIS: Long = 10_000L

/** The command of the checkout press. */
private const val CHECKOUT_COMMAND = "picker.continue"

/** The buyer's presses that wait for an answer, shared by the parts of one picker. */
@Stable
internal class PickerPresses {
    /** A press on checkout, until the app's own checkout has answered it. */
    var securing: Boolean by mutableStateOf(false)
        private set

    /** Whether the buyer has pressed the picker's own checkout button. */
    var checkoutPressed: Boolean = false
        private set

    private var unanswered: Int by mutableIntStateOf(0)

    /** Whether a hold or a search for seats has no answer yet. */
    val waiting: Boolean get() = unanswered > 0

    /** Counts one press as waiting until the returned function is first called. */
    fun begin(): () -> Unit {
        unanswered += 1
        var over = false
        return {
            if (!over) {
                over = true
                unanswered -= 1
            }
        }
    }

    suspend fun checkout(scope: SeatLayerPickerScope) {
        checkoutPressed = true
        securing = true
        val answered = begin()
        var taken: SeatLayerPickerCheckoutHandoff? = null
        try {
            scope.performAction {
                scope.controller.handoffCheckout { handoff ->
                    // The seats are held: from here on the time is the app's own.
                    answered()
                    scope.callbacks.onCheckout(handoff)
                    taken = handoff
                }
            }
            taken?.let(scope.callbacks.onContinue)
        } finally {
            answered()
            securing = false
        }
    }
}

/** Runs [press], and counts it as waiting while it has no answer. */
internal suspend fun PickerPresses?.waitingFor(press: suspend () -> Unit) {
    val answered = this?.begin()
    try {
        press()
    } finally {
        answered?.invoke()
    }
}

/**
 * The presses of the ready-made picker, which tells a press without an answer
 * in its small message. Null for parts placed in a layout of the app's own:
 * there may be no small message there, so the red line says it.
 */
internal val LocalPickerPresses = staticCompositionLocalOf<PickerPresses?> { null }

/** Whether the small message by the button tells [error], rather than the red line. */
@Composable
internal fun pickerToldBesideTheButton(error: SeatLayerException): Boolean =
    LocalPickerPresses.current != null &&
        LocalSeatLayerPickerScope.current.state.isReady &&
        pickerFailureKind(error) != PickerFailureKind.Refusal

/** The sentence for a press that met no refusal, or null where it was refused. */
internal fun pickerPressWords(
    error: SeatLayerException,
    command: String?,
    strings: SeatLayerPickerStrings,
): String? = when (pickerFailureKind(error)) {
    PickerFailureKind.Refusal -> null
    PickerFailureKind.Connection -> strings.checkConnection
    PickerFailureKind.ServerFault ->
        if (pickerSecuresSeats(command)) strings.couldNotReachCheckout else strings.checkConnection
}

/**
 * Tells a press that got no answer, or that the server failed, and one that
 * takes long.
 *
 * "Try again" is offered only for the checkout the buyer started with the
 * picker's own button, and it is that same press once more: it sends the hold
 * once, and does nothing where the button itself could not be pressed.
 */
@Composable
internal fun PickerPressMessages(queue: SeatLayerPickerToastQueue) {
    val presses = LocalPickerPresses.current ?: return
    val scope = LocalSeatLayerPickerScope.current
    val currentScope by rememberUpdatedState(scope)
    val coroutineScope = rememberCoroutineScope()
    val button by rememberUpdatedState(
        rememberCheckoutCtaState(
            label = scope.strings.holdAndCheckout,
            securing = presses.securing,
            canOfferFind = false,
        ),
    )
    val error = scope.state.presentation.lastActionError.takeIf { scope.state.isReady }
    LaunchedEffect(error, queue) {
        if (error == null) return@LaunchedEffect
        val strings = currentScope.strings
        val command = currentScope.state.presentation.lastActionFailure?.command
        val words = pickerPressWords(error, command, strings) ?: return@LaunchedEffect
        val again = command == CHECKOUT_COMMAND &&
            presses.checkoutPressed &&
            pickerFailureKind(error) == PickerFailureKind.ServerFault
        // A second press is answered for the full time again, in the same place.
        queue.dismiss()
        queue.show(
            SeatLayerPickerToast(
                message = words,
                tone = SeatLayerPickerToastTone.Warning,
                actionLabel = strings.retry.takeIf { again },
                onAction = {
                    queue.dismiss()
                    if (button.enabled && !button.busy) {
                        coroutineScope.launch { presses.checkout(currentScope) }
                    }
                }.takeIf { again },
            ),
        )
    }
    LaunchedEffect(presses.waiting, queue) {
        if (!presses.waiting) return@LaunchedEffect
        delay(SLOW_PRESS_AFTER_MILLIS)
        queue.show(SeatLayerPickerToast(currentScope.strings.takingLonger))
    }
}
