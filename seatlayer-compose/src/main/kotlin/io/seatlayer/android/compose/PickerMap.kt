package io.seatlayer.android.compose

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import io.seatlayer.android.SeatLayerPickerMapView
import io.seatlayer.android.SeatLayerPickerStateHolder
import io.seatlayer.android.SeatLayerPickerViewportInsets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The seat map itself, for a layout of your own.
 *
 * It loads its page when it first has a size, again on
 * `SeatLayerPickerController.retry()`, and for another [reloadKey]. Both at once
 * are one load.
 */
@Composable
public fun SeatLayerPickerMap(
    modifier: Modifier = Modifier,
    reloadKey: Any? = Unit,
) {
    PickerMapSurface(modifier, reloadKey, showVenueWhileLoading = false)
}

/**
 * The same map, which may show the venue's own blocks while it is built.
 *
 * With [showVenueWhileLoading], a page with `venue-sketch-v1` draws them in the
 * place the map will take. The ready-made picker does this. In a layout of your
 * own, a cover over the map has to go once
 * [SeatLayerPickerStateHolder.venueShown] is true, or nobody sees them;
 * [SeatLayerPickerLoadingView] goes by itself. The value is read when the page
 * loads. A theme whose map ground is see-through shows no blocks.
 */
@Composable
public fun SeatLayerPickerMap(
    showVenueWhileLoading: Boolean,
    modifier: Modifier = Modifier,
    reloadKey: Any? = Unit,
) {
    PickerMapSurface(modifier, reloadKey, showVenueWhileLoading)
}

/** The map. [venueInsets3D] is what a Map/3D control covers of it. */
@Composable
internal fun PickerMapSurface(
    modifier: Modifier,
    reloadKey: Any?,
    showVenueWhileLoading: Boolean,
    venueInsets3D: SeatLayerPickerViewportInsets? = null,
) {
    val scope = LocalSeatLayerPickerScope.current
    val venue = if (showVenueWhileLoading) pickerVenueSketch(scope.theme, venueInsets3D) else null
    // The page reads it once, when it opens. Another theme does not load it again.
    SideEffect { scope.stateHolder.venueSketch = venue }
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

    PickerMapLoads(mapView.takeIf { sized }, reloadKey) { view ->
        try {
            view.load(scope.stateHolder)
        } catch (error: CancellationException) {
            throw error
        } catch (error: io.seatlayer.android.SeatLayerException) {
            scope.callbacks.onError(error)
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

/**
 * Runs [load] for [page] once there is one, for another [reloadKey], and on each
 * request of the controller's `retry()`.
 *
 * An app may hear the same request and change its [reloadKey] for it. Both then
 * change before the next frame and restart one effect, so the page loads once.
 */
@Composable
internal fun <Page : Any> PickerMapLoads(
    page: Page?,
    reloadKey: Any?,
    load: suspend (Page) -> Unit,
) {
    val stateHolder = LocalSeatLayerPickerScope.current.stateHolder
    var requests by remember(stateHolder) { mutableIntStateOf(0) }
    LaunchedEffect(stateHolder) {
        stateHolder.reloadRequests.collect { requests += 1 }
    }
    LaunchedEffect(page, stateHolder, reloadKey, requests) {
        page?.let { load(it) }
    }
}
