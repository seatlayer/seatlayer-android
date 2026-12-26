package io.seatlayer.android

import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The hold that a page loaded again takes up.
 *
 * A new page knows nothing of the hold the one before it had. It is asked for
 * that hold once it is ready, and not in its start: the hold may be gone by
 * then, and a page that cannot take up the hold it starts with does not open.
 */
internal class SeatLayerPickerReloadHold(initialHoldId: String?) {
    private var opened = false
    private var held: String? = initialHoldId

    /** The hold the page is still to be asked for. */
    @Volatile
    var waiting: String? = null
        private set

    /** The page is given up. [state] is what it said last. */
    fun leave(state: SeatLayerPickerState) {
        val snapshot = state.snapshot ?: return
        if (snapshot.hold.active) waiting = state.presentation.checkoutHandoff?.holdId ?: held
        opened = true
        held = null
    }

    /** [start] as it is for this page: only the first one begins on the app's own hold. */
    fun starting(start: JsonObject): JsonObject {
        val config = start.objectValue("config")
        if (!opened || config == null || "initialHoldId" !in config) return start
        return JsonObject(start + ("config" to JsonObject(config - "initialHoldId")))
    }

    /** The page answered for good, with the hold or without it. */
    fun answered(taken: Boolean) {
        if (taken) held = waiting
        waiting = null
    }
}

/**
 * Asks a page that replaced another for the hold the buyer had.
 *
 * Nobody pressed anything, so a hold that is gone is no error to show: the page
 * says itself what is free. A request that got no answer is made once more.
 */
internal suspend fun SeatLayerPickerController.takeUpHold(reload: SeatLayerPickerReloadHold) {
    val holdId = reload.waiting ?: return
    repeat(2) { attempt ->
        if (attempt > 0) delay(RESUME_AGAIN_MILLIS)
        // A hold the buyer made meanwhile is the buyer's.
        if (holdIsActive) return reload.answered(taken = false)
        try {
            answeredMutation("picker.resumeHold", jsonObject("holdId" to JsonPrimitive(holdId)))
            return reload.answered(taken = holdIsActive)
        } catch (error: SeatLayerException) {
            // The page that replaces this one asks for the hold itself.
            if (error is SeatLayerException.Destroyed) return
            if (!error.unanswered) return reload.answered(taken = false)
        }
    }
    reload.answered(taken = false)
}

private val SeatLayerPickerController.holdIsActive: Boolean
    get() = stateHolder.state.value.snapshot?.hold?.active == true

/**
 * No network, a time-out, a lost page. The page gives its own code to a request
 * that failed on the way; whatever the server answered carries its status.
 */
private val SeatLayerException.unanswered: Boolean
    get() = when (this) {
        is SeatLayerException.Timeout, is SeatLayerException.Transport -> true
        is SeatLayerException.Bridge -> code == "command_failed" &&
            (details.metadata as? JsonObject)?.get("status") == null
        else -> false
    }

private const val RESUME_AGAIN_MILLIS = 2_000L
