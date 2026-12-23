package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerPickerNotice
import io.seatlayer.android.SeatLayerPickerStateHolder
import io.seatlayer.android.SeatLayerWaitingLine
import kotlinx.coroutines.flow.MutableSharedFlow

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

private fun SeatLayerPickerStateHolder.field(name: String): Any =
    SeatLayerPickerStateHolder::class.java.getDeclaredField(name).run {
        isAccessible = true
        requireNotNull(get(this@field))
    }
