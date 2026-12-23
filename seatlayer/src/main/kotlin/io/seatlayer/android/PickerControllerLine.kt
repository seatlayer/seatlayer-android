package io.seatlayer.android

import kotlinx.coroutines.CompletableDeferred
import kotlinx.serialization.json.JsonObject

/**
 * The one press on the waiting line's button.
 *
 * Joining is asked for once a press: whoever asks again while it waits shares
 * its answer.
 */
internal class SeatLayerJoinLineFlight(
    private val controller: SeatLayerPickerController,
) {
    private val lock = Any()
    private var flight: CompletableDeferred<Boolean>? = null

    suspend fun join(): Boolean {
        val holder = controller.stateHolder
        if (holder.behavior.readOnly || !controller.supportsWaitingLine) return false
        val (current, leader) = synchronized(lock) {
            flight?.let { it to false }
                ?: CompletableDeferred<Boolean>().also { flight = it }.let { it to true }
        }
        if (!leader) return current.await()

        holder.setJoiningLine(true)
        try {
            val answer = controller.request(JOIN_LINE_COMMAND) as? JsonObject
            val joined = answer?.boolean("joined") == true
            current.complete(joined)
            return joined
        } catch (error: Throwable) {
            current.completeExceptionally(error)
            throw error
        } finally {
            val latest = synchronized(lock) {
                (flight === current).also { if (it) flight = null }
            }
            if (latest) holder.setJoiningLine(false)
        }
    }

    fun reset() = synchronized(lock) {
        flight?.cancel()
        flight = null
    }
}
