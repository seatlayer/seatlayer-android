package io.seatlayer.android.compose

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import io.seatlayer.android.SeatLayerPickerMapView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Composable
public fun SeatLayerPickerMap(
    modifier: Modifier = Modifier,
    reloadKey: Any? = Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    val regions = LocalPickerBlockedRegions.current
    val reader = LocalPickerMapReader.current ?: remember(scope.stateHolder) { PickerMapReader() }
    val readable = pickerMapReadable(reader)
    var mapView by remember(scope.stateHolder) {
        mutableStateOf<SeatLayerPickerMapView?>(null)
    }
    // Three separate things, in this order: the engine is warmed, the surface
    // is laid out, and only THEN is the chart loaded into it. A page adopted
    // before the picker has a size is framed against nothing and re-fitted the
    // moment it gets one, which a buyer reads as the screen loading twice.
    var sized by remember(scope.stateHolder) { mutableStateOf(false) }
    key(scope.stateHolder) {
        AndroidView(
            modifier = modifier
                .testTag("seatlayer-picker-map")
                .onGloballyPositioned { coordinates ->
                    regions?.bindMap(coordinates)
                    if (coordinates.size.width > 0 && coordinates.size.height > 0) {
                        sized = true
                    }
                },
            factory = { context ->
                SeatLayerPickerMapView(context).also { view -> mapView = view }
            },
            update = { view ->
                if (mapView !== view) mapView = view
                // Without the page's buttons the map is ONE region (see
                // `pickerVenueMapRegion`): a canvas has nothing to explore.
                view.importantForAccessibility = if (readable) {
                    View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                } else {
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                }
            },
        )
    }

    LaunchedEffect(mapView, scope.stateHolder, reloadKey, sized) {
        if (!sized) return@LaunchedEffect
        mapView?.let { view ->
            try {
                view.load(scope.stateHolder)
            } catch (error: CancellationException) {
                throw error
            } catch (error: io.seatlayer.android.SeatLayerException) {
                scope.callbacks.onError(error)
            }
        }
    }
    PickerMapReaderEffect(reader)
    val activeMapView = mapView
    DisposableEffect(activeMapView) {
        reader.surface = activeMapView
        onDispose {
            regions?.bindMap(null)
            reader.surface = null
            activeMapView?.let { view ->
                CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
                    view.close()
                }
            }
        }
    }
}
