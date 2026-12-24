package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Draws nothing. Kept so an app that mounts it still builds. */
@Deprecated("The picker draws no SeatLayer credit. Remove it.")
@Suppress("UNUSED_PARAMETER")
@Composable
public fun SeatLayerPickerAttribution(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
}
