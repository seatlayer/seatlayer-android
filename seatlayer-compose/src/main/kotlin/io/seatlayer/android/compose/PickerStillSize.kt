package io.seatlayer.android.compose

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import kotlinx.coroutines.delay

/*
 * The picker behind its own form, which the keyboard must not move.
 *
 * The window reports the keyboard as an inset, and a host's layout may give the
 * picker the room above it. The map would fit itself to that strip and back
 * again behind the form, and the buyer would find another picture than the one
 * they left.
 */

/** Whether the picker keeps its size: while [formOpen], and while the keyboard still leaves. */
@Composable
internal fun pickerStandsStill(formOpen: Boolean): Boolean {
    var leaving by remember { mutableStateOf(false) }
    LaunchedEffect(formOpen) {
        if (formOpen) {
            leaving = true
        } else if (leaving) {
            delay(KEYBOARD_LEAVES_MILLIS)
            leaving = false
        }
    }
    return formOpen || leaving
}

/** Clear of the system's bars and the keyboard; of the bars alone while [still]. */
@Composable
internal fun Modifier.pickerSafeDrawing(still: Boolean): Modifier = windowInsetsPadding(
    if (still) WindowInsets.systemBars.union(WindowInsets.displayCutout) else WindowInsets.safeDrawing,
)

/** Keeps the height this had before while [still], however much of it the keyboard takes. */
@Composable
internal fun Modifier.pickerStillSize(still: Boolean): Modifier {
    val size = remember { PickerStillHeight() }
    return layout { measurable, constraints ->
        if (!constraints.hasBoundedHeight) {
            val placeable = measurable.measure(constraints)
            return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }
        val height = size.of(constraints.maxWidth, constraints.maxHeight, still)
        val placeable = measurable.measure(
            constraints.copy(
                minHeight = constraints.minHeight.coerceAtMost(height),
                maxHeight = height,
            ),
        )
        layout(placeable.width, placeable.height.coerceAtMost(constraints.maxHeight)) {
            placeable.place(0, 0)
        }
    }
}

internal class PickerStillHeight {
    private var width = -1
    private var height = -1

    /** Turned on its side, or grown, it has a size of its own, not the keyboard's. */
    fun of(width: Int, height: Int, still: Boolean): Int {
        if (!still || width != this.width || height > this.height) {
            this.width = width
            this.height = height
        }
        return this.height
    }
}

/** How long the keyboard may take to leave after the form has gone. */
private const val KEYBOARD_LEAVES_MILLIS = 700L
