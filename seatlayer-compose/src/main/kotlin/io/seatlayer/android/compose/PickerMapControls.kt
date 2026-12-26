package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import io.seatlayer.android.SeatLayerPickerMapState
import kotlinx.coroutines.launch

/**
 * The controls that sit on the map itself.
 *
 * On a phone they go to the map's anchor regions — one column bottom-right
 * holding the ♿ filter disc, then `+`, then the whole venue.
 *
 * The ♿ disc HEADS the column, on both layouts: a buyer already looks to this
 * corner for whatever acts on the map, and a control about who can sit where is
 * an earlier question than how close the camera is. There is no `−` on the
 * phone — a `−` that only sometimes had a step to take read as a control that
 * sometimes worked. Pinch steps out; the disc below goes home.
 *
 * The wide layout keeps its vertical rail, where there is room for both.
 */
@Composable
public fun SeatLayerPickerMapControls(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    edgeInset: Dp = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp,
    bottomInset: Dp = 0.dp,
    includeViewModeControl: Boolean = true,
    accessibilityControl: (@Composable () -> Unit)? = null,
) {
    if (compact) {
        Box(modifier) {
            PickerCornerControls(
                edgeInset = edgeInset,
                bottomInset = bottomInset,
                includeViewModeControl = includeViewModeControl,
                accessibilityControl = accessibilityControl,
            )
        }
    } else {
        PickerRailControls(modifier, accessibilityControl)
    }
}

/** How the standalone control stack was arranged before the map anchors. */
public enum class SeatLayerPickerMapControlsLayout { Vertical, Horizontal }

@Deprecated(
    "The map controls now take the map's own anchor regions.",
    ReplaceWith("SeatLayerPickerMapControls(modifier)"),
)
@Composable
public fun SeatLayerPickerMapControls(
    modifier: Modifier = Modifier,
    layout: SeatLayerPickerMapControlsLayout,
) {
    @Suppress("UNUSED_EXPRESSION")
    layout
    SeatLayerPickerMapControls(modifier = modifier, compact = false)
}

/** Where a disc may start under the Map/3D control, from the map's top. */
internal val PICKER_UNDER_VIEW_MODE: Dp = (
    SeatLayerSizeTokens.MAP_ANCHOR_INSET +
        SeatLayerSizeTokens.MAP_CONTROL_SIZE +
        SeatLayerSizeTokens.ZOOM_COLUMN_GAP
    ).dp

/**
 * The phone placement: four anchors, and nothing free-floating between them.
 *
 * The column of discs ends at [ceiling], from the map's top, where something else
 * stands over it.
 */
@Composable
internal fun PickerCornerControls(
    edgeInset: Dp,
    bottomInset: Dp,
    includeViewModeControl: Boolean,
    accessibilityControl: (@Composable () -> Unit)?,
    ceiling: Dp = 0.dp,
) {
    val scope = LocalSeatLayerPickerScope.current
    val chrome = scope.options.chrome
    val snapshot = scope.state.snapshot
    // Inside a 3D scene that does not name its places there is nothing to
    // filter and the 3D chrome owns that corner. Only the way back stays.
    val onMap = snapshot?.map?.isVenue3D != true
    val columnShown = onMap ||
        (scope.state.seatView == null && snapshot?.map?.scenePlaces != null)
    val has3D = includeViewModeControl &&
        chrome.showViewModeControl &&
        scope.options.enable3D &&
        snapshot?.capabilities?.contains("venue3d") == true
    Box(Modifier.fillMaxSize()) {
        if (has3D) {
            PickerMapAnchorRegion(PickerMapAnchor.TopEnd, inset = edgeInset) {
                SeatLayerPickerViewModeControl(compact = true)
            }
        }
        if (columnShown && chrome.colorblindControlFor(phone = true)) {
            PickerMapAnchorRegion(
                anchor = PickerMapAnchor.BottomStart,
                inset = edgeInset,
                bottomInset = bottomInset,
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(
                        SeatLayerSizeTokens.MAP_ANCHOR_GAP.dp,
                    ),
                    horizontalAlignment = Alignment.Start,
                ) { SeatLayerPickerColorblindControl() }
            }
        }
        if (columnShown) {
            PickerMapAnchorRegion(
                anchor = PickerMapAnchor.BottomEnd,
                inset = edgeInset,
                bottomInset = bottomInset,
            ) {
                PickerFlowingColumn(
                    taken = max(ceiling, if (has3D) PICKER_UNDER_VIEW_MODE else 0.dp) - edgeInset,
                    gap = SeatLayerSizeTokens.ZOOM_COLUMN_GAP.dp,
                ) {
                    // THE ♿ DISC HEADS THE COLUMN. The stepper that walks the
                    // sections holding matching spaces rides beside it rather
                    // than above it: they are one subject, and it draws nothing
                    // at all until a filter is on and the runtime answers the
                    // tour.
                    if (chrome.showAccessibilityControl) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(
                                SeatLayerSizeTokens.ACCESS_STEP_GAP.dp,
                            ),
                        ) {
                            SeatLayerPickerAccessibleStepper()
                            if (accessibilityControl != null) {
                                accessibilityControl()
                            } else {
                                SeatLayerPickerAccessibilityFilters(compact = true)
                            }
                        }
                    }
                    // `+` and the whole-venue disc, nothing between them. `+`
                    // fades among the seats or at the zoom ceiling and keeps its
                    // place: the column is anchored at its foot, so a disc that
                    // left would move the ♿ disc under a reaching thumb.
                    if (chrome.zoomControlsFor(phone = true)) {
                        SeatLayerPickerZoomInButton()
                    }
                    if (chrome.zoomToFitControlFor(phone = true)) {
                        SeatLayerPickerShowWholeVenueButton()
                    }
                }
            }
        }
        // Back to the venue is a different question from the zoom ladder: it
        // only has an answer while a section is actually framed.
        if (
            onMap &&
            chrome.overviewControlFor(phone = true) &&
            snapshot?.map?.focusedSection != null
        ) {
            PickerMapAnchorRegion(PickerMapAnchor.TopStart, inset = edgeInset) {
                SeatLayerPickerOverviewButton()
            }
        }
    }
}

/**
 * [content] from the foot up, against the end edge.
 *
 * One column where it leaves the uppermost [taken] of its room free. On a shorter map,
 * as on a phone held sideways, the discs that would climb past that go on in a second
 * column beside the first, at full size and in the same order from the foot.
 */
@Composable
private fun PickerFlowingColumn(taken: Dp, gap: Dp, content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        val free = Constraints(maxWidth = constraints.maxWidth, maxHeight = constraints.maxHeight)
        val discs = measurables.map { it.measure(free) }
        val space = gap.roundToPx()
        val room = if (constraints.hasBoundedHeight) {
            constraints.maxHeight - max(taken, 0.dp).roundToPx()
        } else {
            Int.MAX_VALUE
        }
        val columns = pickerDiscColumns(discs.map { it.height }, room, space)
        val of = discs.indices.groupBy { columns[it] }.toSortedMap().values
        val widths = of.map { column -> column.maxOf { discs[it].width } }
        val heights = of.map { column ->
            column.sumOf { discs[it].height } + space * (column.size - 1)
        }
        val height = heights.maxOrNull() ?: 0
        val width = widths.sum() + space * maxOf(0, widths.size - 1)
        layout(width, height) {
            var end = width
            of.forEachIndexed { index, column ->
                var top = height - heights[index]
                column.forEach {
                    discs[it].placeRelative(end - discs[it].width, top)
                    top += discs[it].height + space
                }
                end -= widths[index] + space
            }
        }
    }
}

/**
 * Which column each disc stands in, 0 at the edge, for their [heights] from the head
 * down: each is filled from its foot until the next disc does not fit into [room].
 */
internal fun pickerDiscColumns(heights: List<Int>, room: Int, gap: Int): List<Int> {
    var column = 0
    var filled = 0
    return heights.asReversed().map { height ->
        if (filled > 0 && filled + gap + height > room) {
            column += 1
            filled = height
        } else {
            filled += height + if (filled > 0) gap else 0
        }
        column
    }.asReversed()
}

/**
 * The wide placement: one vertical rail, which has room for `−` as well.
 *
 * [dragModes] is false where the scene has its own button for what a drag does.
 */
@Composable
internal fun PickerRailControls(
    modifier: Modifier,
    accessibilityControl: (@Composable () -> Unit)?,
    dragModes: Boolean = true,
) {
    val scope = LocalSeatLayerPickerScope.current
    val chrome = scope.options.chrome
    val snapshot = scope.state.snapshot
    val map = snapshot?.map
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(PICKER_RAIL_GAP),
    ) {
        // The way back joins the top, so nothing under it moves. In 3D the
        // whole-venue disc stands there: the scene has no depths to step through.
        if (map?.scenePlaces != null) {
            if (chrome.zoomToFitControlFor(phone = false)) SeatLayerPickerShowWholeVenueButton()
        } else if (chrome.overviewControlFor(phone = false) && map?.focusedSection != null) {
            SeatLayerPickerOverviewButton()
        }
        if (
            chrome.showViewModeControl &&
            scope.options.enable3D &&
            snapshot?.capabilities?.contains("venue3d") == true
        ) {
            SeatLayerPickerViewModeControl(compact = true)
        }
        if (dragModes && map?.isVenue3D == true) {
            SeatLayerPicker3DNavigationControl()
        }
        if (chrome.colorblindControlFor(phone = false)) {
            SeatLayerPickerColorblindControl()
        }
        if (chrome.showAccessibilityControl) {
            if (accessibilityControl != null) {
                accessibilityControl()
            } else {
                SeatLayerPickerAccessibilityFilters(compact = true)
            }
        }
        if (chrome.zoomControlsFor(phone = false)) {
            SeatLayerPickerZoomInButton()
            SeatLayerPickerZoomOutButton()
        }
    }
}

/** The gap the wide rail keeps between its controls. */
internal val PICKER_RAIL_GAP: Dp = 7.dp

/**
 * The last rung of the ladder on its own, reached from any depth.
 *
 * It sends `picker.overview` rather than a fit, so a framed section is released
 * by the same press that fits the chart.
 *
 * ALWAYS live. The camera facts in a snapshot are only as fresh as the last
 * state change, and a pinch changes no state: dimming this disc on a stale
 * "already at the venue" reading stranded a buyer with no way out. At the venue
 * already, the press is a harmless no-op.
 */
@Composable
public fun SeatLayerPickerShowWholeVenueButton(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    val coroutineScope = rememberCoroutineScope()
    PickerMapControlDisc(
        modifier = modifier,
        label = scope.strings.fitWholeVenue,
        glyph = SeatLayerPickerGlyph.Fit,
    ) {
        coroutineScope.launch { scope.performAction { scope.controller.overview() } }
    }
}

/** Back to the whole venue from a framed section. */
@Composable
public fun SeatLayerPickerOverviewButton(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    val coroutineScope = rememberCoroutineScope()
    PickerMapControlDisc(
        modifier = modifier,
        label = scope.strings.backToVenue,
        glyph = SeatLayerPickerGlyph.Back,
    ) {
        coroutineScope.launch { scope.performAction { scope.controller.overview() } }
    }
}

/**
 * One rung in.
 *
 * Among the seats or at the zoom ceiling it has nothing to do: it fades and
 * keeps its place, so the column above it never moves under a reaching thumb.
 * [keepsSlotWhenRetired] stays for apps that already pass it; the button keeps
 * its place either way. Over a 3D scene that names its places it is always
 * live: the scene has no rungs.
 */
@Composable
public fun SeatLayerPickerZoomInButton(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") keepsSlotWhenRetired: Boolean = true,
) {
    val scope = LocalSeatLayerPickerScope.current
    val map = scope.state.snapshot?.map
    val coroutineScope = rememberCoroutineScope()
    PickerMapControlDisc(
        modifier = modifier,
        label = scope.strings.zoomIn,
        glyph = SeatLayerPickerGlyph.Plus,
        enabled = map?.scenePlaces != null || (map?.rung != "seats" && map?.canZoomIn != false),
    ) {
        coroutineScope.launch { scope.performAction { scope.controller.zoomIn() } }
    }
}

/**
 * One rung out — the wide rail only.
 *
 * Live only once the buyer is in among the seats: at a section's own frame the
 * only step back is the whole venue, and that is a different control. Over a 3D
 * scene that names its places it is always live, as `+` is.
 */
@Composable
public fun SeatLayerPickerZoomOutButton(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    val map = scope.state.snapshot?.map
    val coroutineScope = rememberCoroutineScope()
    PickerMapControlDisc(
        modifier = modifier,
        label = scope.strings.zoomOut,
        glyph = SeatLayerPickerGlyph.Minus,
        enabled = map != null &&
            (map.scenePlaces != null || (map.canStepBack && map.rung == "seats")),
    ) {
        coroutineScope.launch { scope.performAction { scope.controller.zoomOut() } }
    }
}

/**
 * Whether the ladder has a rung left going out.
 *
 * `atVenueFit` is a POSE, not a scale, and it is present-only: absent is a
 * third answer and never a `false`. The fallback matters because `canZoomOut`
 * is computed from whether seats are the visible layer, so every camera a pinch
 * leaves between the venue fit and the seats reads as "already home".
 */
internal val SeatLayerPickerMapState.canStepBack: Boolean
    get() = when {
        focusedSectionId != null || focusedSection != null -> true
        else -> atVenueFit?.not() ?: canZoomOut
    }
