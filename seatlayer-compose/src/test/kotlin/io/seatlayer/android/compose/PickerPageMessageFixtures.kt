package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerConnectionShown
import io.seatlayer.android.SeatLayerPickerNotice
import io.seatlayer.android.SeatLayerPickerStateHolder
import io.seatlayer.android.SeatLayerWaitingLine
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/*
 * What the page reports beside its snapshots, put where the holder keeps it.
 *
 * The core module decodes these and tests that; here only the drawing is asked.
 */

/** The line as `picker.line` reports it, with no snapshot. */
internal fun SeatLayerPickerStateHolder.hearLine(line: SeatLayerWaitingLine?) {
    val feed = field("lineFeed")
    feed.javaClass.getMethod("accept", SeatLayerWaitingLine::class.java).invoke(feed, line)
}

internal suspend fun SeatLayerPickerStateHolder.hearNotice(notice: SeatLayerPickerNotice) {
    @Suppress("UNCHECKED_CAST")
    (field("mutableNotices") as MutableSharedFlow<SeatLayerPickerNotice>).emit(notice)
}

internal suspend fun SeatLayerPickerStateHolder.hearSelectionLimit(limit: Int) {
    @Suppress("UNCHECKED_CAST")
    (field("mutableSelectionLimits") as MutableSharedFlow<Int>).emit(limit)
}

/** What the connection watch says after its waits. */
internal fun SeatLayerPickerStateHolder.showConnection(shown: SeatLayerConnectionShown) {
    @Suppress("UNCHECKED_CAST")
    (field("connectionWatch").part("mutableShown") as MutableStateFlow<SeatLayerConnectionShown>)
        .value = shown
}

/** What `picker.venueShown` says, or that a new page has no venue yet. */
internal fun SeatLayerPickerStateHolder.showVenue(shown: Boolean = true) {
    @Suppress("UNCHECKED_CAST")
    (field("mutableVenueShown") as MutableStateFlow<Boolean>).value = shown
}

/** How many load the map again on `retry()`. */
internal fun SeatLayerPickerStateHolder.reloadListeners(): Int =
    (field("mutableReloadRequests") as MutableSharedFlow<*>).subscriptionCount.value

private fun SeatLayerPickerStateHolder.field(name: String): Any = part(name)

private fun Any.part(name: String): Any = javaClass.getDeclaredField(name).run {
    isAccessible = true
    requireNotNull(get(this@part))
}
