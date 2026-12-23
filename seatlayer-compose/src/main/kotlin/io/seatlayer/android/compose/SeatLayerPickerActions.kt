package io.seatlayer.android.compose

import kotlinx.coroutines.CancellationException

internal suspend fun SeatLayerPickerScope.performAction(
    action: suspend () -> Unit,
) {
    try {
        action()
    } catch (error: CancellationException) {
        throw error
    } catch (error: io.seatlayer.android.SeatLayerException) {
        callbacks.onError(error)
    }
}

/**
 * Runs an action that reports its own refusal and only answers yes or no.
 *
 * The refusal is already on the picker's state for the buyer to read, so all
 * that is left is to hand the error itself to the host, once.
 */
internal suspend fun SeatLayerPickerScope.performAnswered(
    action: suspend () -> Boolean,
): Boolean {
    val before = stateHolder.state.value.presentation.lastActionError
    val done = action()
    val refused = stateHolder.state.value.presentation.lastActionError
    if (!done && refused != null && refused !== before) callbacks.onError(refused)
    return done
}

internal suspend fun SeatLayerPickerScope.performActionResult(
    action: suspend () -> Unit,
): Boolean = try {
    action()
    true
} catch (error: CancellationException) {
    throw error
} catch (error: io.seatlayer.android.SeatLayerException) {
    callbacks.onError(error)
    false
}
