package io.seatlayer.android

import kotlinx.coroutines.CompletableDeferred

/** One request at a time: whoever asks again while it waits shares its answer. */
internal class SeatLayerSharedFlight<T> {
    private val lock = Any()
    private var flight: CompletableDeferred<T>? = null

    suspend fun share(work: suspend () -> T): T {
        val (current, leader) = synchronized(lock) {
            flight?.let { it to false }
                ?: CompletableDeferred<T>().also { flight = it }.let { it to true }
        }
        if (!leader) return current.await()

        try {
            val answer = work()
            current.complete(answer)
            return answer
        } catch (error: Throwable) {
            current.completeExceptionally(error)
            throw error
        } finally {
            synchronized(lock) {
                if (flight === current) flight = null
            }
        }
    }

    /** Leaves whoever still waits without an answer: the page they asked is gone. */
    fun cancel(): Unit = synchronized(lock) {
        flight?.cancel()
        flight = null
    }
}
