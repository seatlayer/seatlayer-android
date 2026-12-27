package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import io.seatlayer.android.SeatLayerPickerSnapshot

/**
 * What the picker says about an event whose tickets can not be bought now: one
 * reason, in the same words in every place.
 */
@Immutable
internal data class PickerSalesClosedWords(
    /** The cart's own line, and the statement's bold one. */
    val title: String,
    /** The line under it; empty when there is nothing to add. */
    val sentence: String,
    /** The header's short words. */
    val pill: String,
    /** The checkout button's words, while it can not be pressed. */
    val button: String,
    /** Said once, when the sale closes while the picker is open. */
    val toast: String,
    /** Said about a press that is given back. The sale may have closed long before it. */
    val press: String = toast,
)

/** Reads the reason from the event. [held] is the number of tickets the buyer holds. */
internal fun pickerSalesClosedWords(
    snapshot: SeatLayerPickerSnapshot?,
    strings: SeatLayerPickerStrings,
    held: Int = 0,
): PickerSalesClosedWords = when (snapshot?.event?.salesState) {
    "setup", "testable" -> PickerSalesClosedWords(
        title = strings.salesNotOpenPill,
        sentence = strings.salesNotOpenCopy,
        pill = strings.salesNotOpenPill,
        button = strings.salesNotOpenPill,
        toast = strings.salesNotOpenCopy,
    )
    "paused", "live" -> PickerSalesClosedWords(
        title = strings.salesCloseTitle,
        sentence = when {
            snapshot.hold.active && held > 0 -> strings.salesCloseHeld(held)
            snapshot.event.venueSelling -> strings.salesCloseVenue
            else -> ""
        },
        pill = strings.salesClosedPill,
        button = strings.salesClosedCta,
        toast = strings.salesCloseSwitch,
        press = strings.salesCloseTap,
    )
    EVENT_ENDED -> PickerSalesClosedWords(
        title = strings.eventEndedTitle,
        // The event's own date stands under the title and says when.
        sentence = "",
        pill = strings.eventEndedTitle,
        button = strings.salesClosedCta,
        toast = strings.eventEndedToast,
    )
    else -> PickerSalesClosedWords(
        title = strings.salesClosed,
        sentence = strings.salesClosedCopy,
        pill = strings.salesClosedPill,
        button = strings.salesClosedCta,
        toast = strings.salesClosedToast,
    )
}

/**
 * Whether there is nothing left to buy or to pay for. Seats held before online
 * sales closed can still be paid for; after the event they can not.
 */
internal fun pickerClosedForThisBuyer(snapshot: SeatLayerPickerSnapshot?): Boolean =
    snapshot?.event?.salesClosed == true &&
        (!snapshot.hold.active || snapshot.event.salesState == EVENT_ENDED)

/** Whether the picker says that sales are closed. Before a sale opens the waiting line speaks. */
@Composable
internal fun pickerSaysSalesClosed(): Boolean =
    LocalSeatLayerPickerScope.current.state.snapshot?.event?.salesClosed == true && !pickerLineSpeaks()

/** Tells once that the sale closed while the picker was open. */
@Composable
internal fun PickerSalesClosedMessages(queue: SeatLayerPickerToastQueue) {
    val scope = LocalSeatLayerPickerScope.current
    val currentScope by rememberUpdatedState(scope)
    val currentLineSpeaks by rememberUpdatedState(pickerLineSpeaks())
    val closed = scope.state.snapshot?.event?.salesClosed
    val before = remember(scope.stateHolder) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(scope.stateHolder, closed) {
        // Not while a waiting line speaks: that sale has not opened yet.
        if (closed == true && before.value == false && !currentLineSpeaks) {
            val words = pickerSalesClosedWords(currentScope.state.snapshot, currentScope.strings)
            queue.show(SeatLayerPickerToast(words.toast, SeatLayerPickerToastTone.Warning))
        }
        before.value = closed
    }
}

private const val EVENT_ENDED: String = "ended"
