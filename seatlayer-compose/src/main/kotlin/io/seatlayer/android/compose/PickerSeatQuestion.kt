package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerController
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.seatsSoldWith
import io.seatlayer.android.seatsTogetherWith
import io.seatlayer.android.setSelectionFocus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * One question of a seat card, and what the buyer has set on it so far.
 *
 * It lives beside the card rather than in it: a buyer who comes back from the view
 * from the seat finds the card as they left it.
 */
@Stable
internal class PickerSeatQuestion(
    /** Runs what the card starts. It outlives the card, which may go before the page answers. */
    val coroutineScope: CoroutineScope,
) {
    /** The ticket type the buyer has chosen on the card, or null for the seat's own. */
    var tierId: String? by mutableStateOf(null)

    /** How many guests the buyer has asked for at the table, or null for the number it has. */
    var guests: Int? by mutableStateOf(null)

    /**
     * How many the cart had the table for, from the press that changes that: the page
     * says the new number before it has answered.
     */
    var had: Int? by mutableStateOf(null)

    /** Why the last answer about a table was refused. */
    val refusal: PickerAnswerRefusal = PickerAnswerRefusal()

    /** The pictures the card has had, by where they come from. */
    val pictures: MutableMap<String, ImageBitmap> = mutableStateMapOf()

    /** Where it has asked for a picture and got none. */
    val missed: MutableList<String> = mutableStateListOf()

    /** Whether an answer is on its way, so that a second press does nothing. */
    var answering: Boolean by mutableStateOf(false)

    /** How many seats the buyer has asked for, while the page has yet to say which. */
    var askedSeats: Int? by mutableStateOf(null)
        private set

    private var asking: Job? = null

    /**
     * Asks for one seat more ([step] 1) or one less (-1), of at most [most].
     *
     * It counts from the last number asked for, else from the [told] seats the page has
     * named, and never from what the card shows: the next press can come before the card
     * is drawn again.
     */
    fun stepSeats(
        controller: SeatLayerPickerController,
        seatId: String,
        step: Int,
        told: Int,
        most: Int,
    ) {
        val now = askedSeats ?: told
        val next = (now + step).coerceAtMost(most).coerceAtLeast(1)
        if (next != now) askSeats(controller, seatId, next)
    }

    /** Asks the page for [count] seats together, the one named [seatId] among them. */
    private fun askSeats(controller: SeatLayerPickerController, seatId: String, count: Int) {
        askedSeats = count
        val before = asking
        val request = coroutineScope.launch {
            // One after the other: the last number the page hears is the one that counts.
            before?.join()
            // Refused, the seats stay as the page last named them.
            runCatching { controller.setSelectionFocus(seatId, count) }
        }
        asking = request
        request.invokeOnCompletion { if (asking === request) askedSeats = null }
    }

    /** Waits until the page has said which seats the last number stands for. */
    suspend fun seatsAreKnown() {
        asking?.join()
    }
}

/**
 * What the card about [seat] and [intent] has been told, and nothing of the one before.
 *
 * [closed] counts the cards that were answered or closed: a seat that is given back
 * and pressed again is a new question, also where no state showed it gone.
 */
@Composable
internal fun rememberPickerSeatQuestion(
    seat: SeatLayerPickerSelectedSeat?,
    intent: SeatLayerPickerCardIntent,
    closed: Int,
): PickerSeatQuestion {
    val coroutineScope = rememberCoroutineScope()
    val holder = LocalSeatLayerPickerScope.current.stateHolder
    return remember(holder, seat?.id, seat?.label, intent, closed) {
        PickerSeatQuestion(coroutineScope)
    }
}

/** Every seat the card about [pressed] asks about, that one first. */
internal fun pickerSeatsAsked(
    pressed: SeatLayerPickerSelectedSeat,
    intent: SeatLayerPickerCardIntent,
    snapshot: SeatLayerPickerSnapshot?,
): List<SeatLayerPickerSelectedSeat> {
    val together = snapshot?.seatsTogetherWith(pressed.id).orEmpty()
        .takeIf { intent == SeatLayerPickerCardIntent.Add }.orEmpty()
    val now = together.firstOrNull { it.id == pressed.id }
    return when {
        now != null -> listOf(now) + together.filterNot { it.id == pressed.id }
        snapshot != null && pressed.resale != null -> snapshot.seatsSoldWith(pressed)
        else -> listOf(pressed)
    }
}
