package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * The builders of the ready-made picker around this part.
 *
 * For the parts that stand inside another public part, where the layout does not
 * reach them. Empty in a layout of the app's own.
 */
internal val LocalPickerBuilders: ProvidableCompositionLocal<SeatLayerPickerBuilders> =
    staticCompositionLocalOf { SeatLayerPickerBuilders() }

/** The notice that a hold ran out, or the app's own, while there is one to show. */
@Composable
internal fun PickerHoldLapsePart(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    if (!scope.options.announceHoldLapse || scope.state.holdLapse == null) return
    Box(modifier) {
        SeatLayerPickerPart(
            SeatLayerPickerPart.HoldLapse,
            LocalPickerBuilders.current[SeatLayerPickerPart.HoldLapse],
        ) { SeatLayerHoldLapseNotice() }
    }
}

/** The red line of a refused action, or the app's own, while there is one to show. */
@Composable
internal fun PickerActionErrorPart(modifier: Modifier = Modifier) {
    val error = LocalSeatLayerPickerScope.current.state.presentation.lastActionError ?: return
    if (pickerToldBesideTheButton(error)) return
    Box(modifier) {
        SeatLayerPickerPart(
            SeatLayerPickerPart.ActionError,
            LocalPickerBuilders.current[SeatLayerPickerPart.ActionError],
        ) { SeatLayerPickerActionError() }
    }
}
