package io.seatlayer.android

import android.os.SystemClock

/**
 * Answers a page that the system ended after it was ready, mostly to free
 * memory or because its process failed. The page is loaded again: at once while
 * the app is in front, and otherwise when it comes back.
 *
 * Two pages ended within a minute are replaced; the third is not. A page that
 * cannot stay up ends in the error view with its "Try again", and not in a
 * reload that never stops.
 */
internal class SeatLayerPageRecovery(
    private val nowMillis: () -> Long = { SystemClock.elapsedRealtime() },
) {
    private val recent = ArrayDeque<Long>()
    private var waiting = false
    private var replacing = false

    /** Whether the page that ended now is replaced. */
    fun lost(): Boolean {
        val now = nowMillis()
        recent.removeAll { now - it >= WINDOW_MILLIS }
        recent.addLast(now)
        waiting = recent.size <= LIMIT
        return waiting
    }

    /** Whether to load the replacement now, which is answered with yes once. */
    fun replaceNow(shown: Boolean): Boolean {
        if (!waiting || !shown) return false
        waiting = false
        replacing = true
        return true
    }

    /** A load begins. One that the buyer or the app asked for starts the count again. */
    fun loading() {
        if (!replacing) recent.clear()
        waiting = false
        replacing = false
    }

    private companion object {
        const val WINDOW_MILLIS = 60_000L
        const val LIMIT = 2
    }
}
