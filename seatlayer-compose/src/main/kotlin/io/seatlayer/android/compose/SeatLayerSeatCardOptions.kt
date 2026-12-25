package io.seatlayer.android.compose

import androidx.compose.runtime.Immutable
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerSelectedSeat

/**
 * What the seat card shows, and your own words on it.
 *
 * It shows everything it knows by default. The same choices hold on every width,
 * in 3D, and for a [SeatLayerConfirmCard] in a layout of your own.
 */
@Immutable
public data class SeatLayerSeatCardOptions(
    /** Whether the card says what a seat costs. */
    val showPrice: Boolean = true,
    /** Whether the card names the seat's category, with its colour. */
    val showCategory: Boolean = true,
    /**
     * Whether the card opens with the view from the seat. The button that opens
     * the view stays; [SeatLayerPickerOptions.enableSeatView] takes it away too.
     */
    val showView: Boolean = true,
    /** Whether the buyer can take the free seats beside the pressed one with it. */
    val showSeatsTogether: Boolean = true,
    /** Whether the card names the way in to the seat. */
    val showEntrance: Boolean = true,
    /**
     * Your own words for the card of a seat: one line or two, or null for none.
     *
     * The first line is the one read at a glance. Two lines are drawn, each of at
     * most 160 letters. The second argument says whether the card asks to add the
     * seat or to remove it. A function that throws is a card without them.
     */
    val text: ((SeatLayerPickerSelectedSeat, SeatLayerPickerCardIntent) -> List<String>?)? = null,
)
