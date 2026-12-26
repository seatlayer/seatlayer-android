package io.seatlayer.android.compose

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max

/*
 * Where a card at the foot of the map stands, how tall it may be, and what it covers.
 *
 * The card has one home, the foot, for every seat, so its buttons are under the same
 * thumb every time. It is the map that moves, to keep the seat above the card.
 */

/** What a card with much to say leaves of the map above it. */
private val MAP_STRIP: Dp = 72.dp

/**
 * What a card with a view leaves free under the chrome at the map's top: two hit
 * targets, where the seat it asks about comes to stand.
 */
private val SEAT_STRIP: Dp = (SeatLayerSizeTokens.MINIMUM_HIT_TARGET * 2).dp

private val TOP_INSET: Dp = SeatLayerSizeTokens.CONFIRM_CARD_TOP_INSET.dp

/** How tall a card may be: with its words alone, and with a view over them. */
internal data class PickerCardRoom(
    val words: Dp,
    val withView: Dp,
    /** Whether the card stands on the foot of the screen, from side to side. */
    val docked: Boolean,
    /** How much of the card lies under the system's own bar at the foot of the screen. */
    val foot: Dp = 0.dp,
)

/** The room of the card below. Null in a layout of the app's own. */
internal val LocalPickerCardRoom = compositionLocalOf<PickerCardRoom?> { null }

/**
 * The room in an area [height] tall, over the chrome at its foot ([bottomInset]) and
 * the daylight under a card that floats ([rest]). [foot] of it lies under the system's
 * own bar.
 *
 * The chrome at the top is idle while a card asks, so words may stand over it. A
 * picture is no reason to hide the seat: with one the card stops under that chrome
 * and the strip for the seat.
 */
internal fun pickerCardRoom(
    height: Dp,
    topInset: Dp,
    bottomInset: Dp,
    rest: Dp,
    docked: Boolean,
    foot: Dp = 0.dp,
): PickerCardRoom {
    val over = height - bottomInset - rest
    return PickerCardRoom(
        words = (over - MAP_STRIP).coerceAtLeast(0.dp),
        withView = (over - topInset - SEAT_STRIP).coerceAtLeast(0.dp),
        docked = docked,
        foot = foot,
    )
}

/**
 * Where the top edge of a card [card] tall belongs in an area [height] tall.
 *
 * A card taller than the room under the chrome at the top keeps its place at the
 * foot and rises over that chrome.
 */
internal fun pickerCardTop(card: Dp, height: Dp, topInset: Dp, bottomInset: Dp, rest: Dp): Dp {
    val top = height - bottomInset - rest - card
    return if (top < topInset + TOP_INSET) max(TOP_INSET, top) else top
}

/** How much smaller a card is drawn that is taller than all of its area. */
internal fun pickerCardScale(card: Dp, height: Dp, bottomInset: Dp, rest: Dp): Float {
    val most = height - TOP_INSET - bottomInset - rest
    return if (card > most && most > 0.dp) most / card else 1f
}

/**
 * What a card whose top edge is at [cardTop] covers of a map [mapHeight] tall, from
 * the map's foot, with some daylight above it.
 *
 * 0 for a card that covers none of the map, and for one that reaches the chrome at the
 * map's top ([topInset]): there is no place then to bring the seat to.
 */
internal fun pickerCardBand(cardTop: Dp, mapHeight: Dp, topInset: Dp): Dp {
    if (cardTop >= mapHeight || cardTop <= topInset) return 0.dp
    return mapHeight - cardTop + SeatLayerSizeTokens.CONFIRM_CARD_SEAT_GAP.dp
}

/**
 * How far into the band the page frames in the seat is asked to sit, or null where
 * the card covers nothing of the map.
 *
 * The page knows the chrome at the top and at the foot, and nothing of the card: a
 * band reported as an inset would have it frame the whole section again and change
 * the zoom, and the buyer did not ask for another zoom by pressing a seat. So the
 * card is folded into the fraction.
 *
 * Where less than the daylight is left between the chrome and the card, as on a phone
 * held sideways, the seat goes as high as the page can bring it.
 */
internal fun pickerCardLiftFraction(
    mapHeight: Dp,
    topInset: Dp,
    bottomInset: Dp,
    band: Dp,
): Double? {
    val framed = mapHeight - topInset - bottomInset
    val clear = mapHeight - topInset - band
    if (band <= 0.dp || framed <= 0.dp) return null
    if (clear <= -SeatLayerSizeTokens.CONFIRM_CARD_SEAT_GAP.dp) return null
    return (SEATLAYER_SHEET_LIFT_FRACTION * (clear / framed)).coerceIn(0.0, 1.0)
}
