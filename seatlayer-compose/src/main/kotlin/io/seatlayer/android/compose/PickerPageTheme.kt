package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import io.seatlayer.android.SeatLayerPickerMapTheme
import io.seatlayer.android.SeatLayerPickerThemeMode
import io.seatlayer.android.opensWithTheme

/**
 * Keeps the page in the picker's mode and colours: it opens with them, and an
 * open page hears each change.
 *
 * The page builds its 3D view anew for a change. The organizer's accent is known
 * only once the page is open, and all it colours there is the mark of a chosen
 * seat, so a change of that colour alone waits until the 3D view is closed.
 */
@Composable
internal fun PickerPageTheme(
    scope: SeatLayerPickerScope,
    mode: SeatLayerPickerThemeMode,
    mapTheme: SeatLayerPickerMapTheme,
) {
    val stateHolder = scope.stateHolder
    val told = remember(stateHolder) { mutableStateOf<SeatLayerPickerMapTheme?>(null) }
    val toldMode = remember(stateHolder) { mutableStateOf<String?>(null) }
    val ready = scope.state.isReady
    val in3D = scope.state.snapshot?.map?.isVenue3D == true
    SideEffect {
        if (ready) return@SideEffect
        stateHolder.opensWithTheme(mode, mapTheme)
        told.value = mapTheme
        toldMode.value = mode.raw
    }
    LaunchedEffect(stateHolder, ready, mode.raw, mapTheme, in3D) {
        if (!ready) return@LaunchedEffect
        val known = told.value
        val onlyTheMark = toldMode.value == mode.raw && known != mapTheme &&
            known?.copy(selection = mapTheme.selection) == mapTheme
        if (in3D && onlyTheMark) return@LaunchedEffect
        scope.performAction {
            stateHolder.controller.setThemeMode(mode = mode, mapTheme = mapTheme)
        }
        told.value = mapTheme
        toldMode.value = mode.raw
    }
}
