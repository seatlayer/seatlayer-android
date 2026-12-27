package io.seatlayer.android.compose

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.min
import kotlin.math.roundToInt

/** The order in which the tickets that have just come into the cart land there. */
internal class PickerCartArrivals {
    private var seen = emptySet<Any>()
    private var turns = emptyMap<Any, Int>()

    /** The turn of each of [tickets] that was not there before. */
    fun of(tickets: List<Any>): Map<Any, Int> {
        val here = tickets.toSet()
        if (here != seen) {
            turns = tickets.filterNot(seen::contains).withIndex().associate { (turn, ticket) -> ticket to turn }
            seen = here
        }
        return turns
    }
}

/**
 * How a ticket lands in the cart when its [turn] comes: it fades in and grows a
 * little. Several at once land one after the other, and a large set takes no
 * longer than a small one. One without a turn was there before.
 */
@Composable
internal fun pickerCartArrival(turn: Int?, still: Boolean): Modifier {
    // Kept from the first frame: a ticket that has landed stays where it is.
    val first = remember { turn.takeUnless { still } } ?: return Modifier
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val wait = first * SeatLayerMotionTokens.STAGGER
        val whole = min(SeatLayerMotionTokens.POP + wait, SeatLayerMotionTokens.FLY)
        val delay = min(wait, (whole * LATEST_START).roundToInt())
        shown.animateTo(1f, tween(whole - delay, delay, SEATLAYER_EASE_ENTER))
    }
    val start = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f else 0f
    return Modifier.graphicsLayer {
        alpha = shown.value
        scaleX = ARRIVING_SCALE + (1f - ARRIVING_SCALE) * shown.value
        scaleY = scaleX
        transformOrigin = TransformOrigin(start, 0.5f)
    }
}

/** The last of a set still has this much of the time left to land in. */
private const val LATEST_START = 0.9f
private const val ARRIVING_SCALE = 0.94f
