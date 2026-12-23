package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.delay

/** How long a hold or a search for seats may take before the picker says so. */
internal const val SLOW_PRESS_AFTER_MILLIS: Long = 10_000L

/** The buyer's presses that wait for an answer, shared by the parts of one picker. */
@Stable
internal class PickerPresses {
    /** A press on checkout, until the app's own checkout has answered it. */
    var securing: Boolean by mutableStateOf(false)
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
        securing = true
        val answered = begin()
        try {
            scope.performAction {
                scope.controller.handoffCheckout { handoff ->
                    // The seats are held: from here on the time is the app's own.
                    answered()
                    scope.callbacks.onCheckout(handoff)
                }
            }
            scope.callbacks.onContinue()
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
 * The presses of the ready-made picker, which tells a long one in its small
 * message. Null for parts placed in a layout of the app's own.
 */
internal val LocalPickerPresses = staticCompositionLocalOf<PickerPresses?> { null }

/** Tells a press that takes long. */
@Composable
internal fun PickerPressMessages(queue: SeatLayerPickerToastQueue) {
    val presses = LocalPickerPresses.current ?: return
    val scope = LocalSeatLayerPickerScope.current
    val currentScope by rememberUpdatedState(scope)
    LaunchedEffect(presses.waiting, queue) {
        if (!presses.waiting) return@LaunchedEffect
        delay(SLOW_PRESS_AFTER_MILLIS)
        queue.show(SeatLayerPickerToast(currentScope.strings.takingLonger))
    }
}
