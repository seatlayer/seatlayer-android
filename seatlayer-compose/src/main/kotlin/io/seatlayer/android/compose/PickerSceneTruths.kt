package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * What the picker says over the 3D venue as it does over the map: that these are no real
 * tickets, and that the connection is lost.
 *
 * They share the scene's top line with the Map / 3D control, which [line] measures. While
 * the buyer looks from a seat the way back to the venue stands at the start of that line,
 * and they go under it.
 */
@Composable
internal fun BoxScope.PickerSceneTruths(line: PickerMapTopLine, wide: Boolean) {
    val map = LocalSeatLayerPickerScope.current.state.snapshot?.map ?: return
    val seated = map.view3DTargetSeatId != null
    val inset = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp
    val gap = SeatLayerSizeTokens.MAP_ANCHOR_GAP.dp
    val taken = when {
        seated -> inset + SeatLayerSizeTokens.IMMERSIVE_BACK_PILL_HEIGHT.dp
        line.end > 0 -> inset + SeatLayerSizeTokens.MAP_CONTROL_SIZE.dp
        else -> 0.dp
    }
    Box(
        Modifier
            .align(Alignment.TopStart)
            .onSizeChanged {
                line.start = it.width
                line.below = it.height
            }
            .then(if (seated) Modifier else Modifier.pickerClearOfSwitch(line)),
    ) {
        SeatLayerPickerTestModeIndicator(
            modifier = Modifier.padding(start = inset, top = if (seated) taken + gap else inset),
            compact = !wide,
        )
    }
    PickerConnectionStatusOnMap(
        line = line,
        startTaken = seated,
        under = taken,
        maxWidth = if (wide) CONNECTION_STATUS_WIDE_MAX.dp else Dp.Unspecified,
    )
}
