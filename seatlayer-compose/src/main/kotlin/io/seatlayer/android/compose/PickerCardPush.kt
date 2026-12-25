package io.seatlayer.android.compose

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * Pushing a card down to be rid of it: how far it follows the finger, and when letting
 * go is an answer.
 */

/**
 * Follows a finger down, and is away with it where the push was meant.
 *
 * [onAway] leaves the card without an answer and says whether it is left; null while
 * the picker is busy. The words of the card may scroll: pulled down past their first
 * line, they push the card. One that stands on the foot of the screen ([docked]) does
 * not follow a finger up, for there is nothing under it to show.
 */
@Composable
internal fun Modifier.pickerPushedAway(
    key: Any,
    docked: Boolean,
    onAway: (suspend () -> Boolean)?,
): Modifier {
    val density = LocalDensity.current.density
    val still = pickerReducedMotion()
    val push = remember(key, density) { PickerCardPush(density) }
    val away by rememberUpdatedState(onAway)
    val settle: suspend (Float) -> Unit = { velocity -> push.settle(velocity, still, away) }
    val currentSettle by rememberUpdatedState(settle)
    val words = remember(push) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // A card that is on its way down comes back before its words scroll.
                if (push.pushed <= 0f || available.y >= 0f) return Offset.Zero
                return Offset(0f, push.by(max(available.y, -push.pushed * density)))
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                val pulled = source == NestedScrollSource.UserInput && available.y > 0f && away != null
                return if (pulled) Offset(0f, push.by(available.y)) else Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (push.pushed <= 0f) return Velocity.Zero
                currentSettle(available.y)
                return available
            }
        }
    }
    return this
        .offset {
            val far = pickerCardPushed(push.pushed)
            IntOffset(0, ((if (docked) max(0f, far) else far) * density).roundToInt())
        }
        .nestedScroll(words)
        .draggable(
            state = rememberDraggableState { push.by(it) },
            orientation = Orientation.Vertical,
            enabled = onAway != null,
            onDragStopped = { velocity -> settle(velocity) },
        )
}

/** How far a card has been pushed, in dp. */
private class PickerCardPush(private val density: Float) {
    var pushed: Float by mutableFloatStateOf(0f)
        private set

    fun by(pixels: Float): Float {
        pushed += pixels / density
        return pixels
    }

    /** Lets go of the card at [velocity] pixels a second. */
    suspend fun settle(velocity: Float, still: Boolean, away: (suspend () -> Boolean)?) {
        val meant = pickerCardPushedAway(pushed, velocity / density)
        if (meant && away != null && away()) return
        if (still) {
            pushed = 0f
        } else {
            animate(pushed, 0f) { value, _ -> pushed = value }
        }
    }
}

/**
 * How far the card moves when it has been pushed [drag] dp.
 *
 * With the finger until it is far enough down to let go of, and a third of that
 * afterwards. Upward it barely moves: there is nothing above to drag it towards.
 */
internal fun pickerCardPushed(drag: Float): Float = when {
    drag <= 0f -> drag / 6
    drag <= PUSHED_AWAY -> drag
    else -> PUSHED_AWAY + (drag - PUSHED_AWAY) / 3
}

/** Whether a card let go of after [drag] dp, at [velocity] dp a second, leaves. */
internal fun pickerCardPushedAway(drag: Float, velocity: Float): Boolean =
    drag >= PUSHED_AWAY || velocity >= FLICKED_AWAY

/** Farther than a thumb resting on the card drifts, and still one easy flick. */
private const val PUSHED_AWAY = 72f
private const val FLICKED_AWAY = 700f
