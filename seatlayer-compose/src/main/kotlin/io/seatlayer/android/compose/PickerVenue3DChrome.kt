package io.seatlayer.android.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.seatlayer.android.SeatLayer3DTouchNavigation
import io.seatlayer.android.SeatLayerPickerImmersive
import io.seatlayer.android.SeatLayerPickerVenue3DAction
import io.seatlayer.android.supportsSeatList
import kotlinx.coroutines.launch

/**
 * Native controls that belong to the immersive venue scene.
 *
 * All of it wears the dark glass of §3.14 whatever the resolved mode is,
 * because it floats over a rendered venue. The runtime suppresses its own
 * words under the native chrome contract, so these are the only ones.
 */
@Composable
public fun SeatLayerVenue3D(modifier: Modifier = Modifier) {
    SeatLayerVenue3D(modifier, showSceneControls = true)
}

/**
 * The same controls where the map's own buttons may stand over the scene.
 *
 * With [showSceneControls] false the row of zoom buttons at the foot is left out
 * while no seat is the target. Pass it where [SeatLayerPickerMapControls] is
 * drawn too. With a page that does not name the scene's places, those buttons
 * stay on the map, and the row stays here.
 */
@Composable
public fun SeatLayerVenue3D(modifier: Modifier, showSceneControls: Boolean) {
    val scope = LocalSeatLayerPickerScope.current
    if (scope.state.seatView != null) return
    val snapshot = scope.state.snapshot ?: return
    val map = snapshot.map
    if (
        !map.isVenue3D ||
        !snapshot.capabilities.contains("venue3d") ||
        !scope.controller.supportsVenue3D
    ) return
    val neighbours = SeatLayerPickerImmersive.neighbours(snapshot)
    val target = neighbours.target
    // Sitting in an exact seat: the back pill is the way out of a SEAT, not
    // out of the scene, so it is drawn only here.
    val seated = neighbours.targetSeatId != null
    // The deck is the runtime's to advertise; without it there is a scene and
    // no navigation, which is a state rather than a failure.
    val deck = scope.controller.supportsCapability("venue-3d-controls-v1")
    val canSetMode = deck && scope.choosesWhatADragDoes &&
        scope.controller.supportsCommand("picker.setVenue3DNavigationMode")
    val panning = map.view3DNavigationMode == "pan"
    val corner = LocalPickerSceneFoot.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (seated) {
            // The pill keeps its height, so its words stop growing where they
            // still fit in it. So do the words of the chips below.
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp)
                    .pickerSceneWayBack(),
            ) {
                SeatLayerPickerTypeClamp(SeatLayerTypeTokens.SCALE_CLAMP_RAIL) {
                    PickerImmersiveBackPill(
                        // A look from a seat of the list goes back to the list.
                        label = if (map.view3DReturnsTo == null) {
                            scope.strings.backToVenue
                        } else {
                            scope.strings.back
                        },
                    ) {
                        scope.controller.venue3D(SeatLayerPickerVenue3DAction.Back)
                    }
                }
            }
        }

        if (canSetMode) {
            // Two states, one control, and the drag hint says what the gesture
            // will do rather than what the mode is called. On a map as low as on
            // a phone held sideways the column of buttons reaches this corner,
            // so the control takes the free one opposite.
            val opposite = corner?.columnFillsTheEdge(maxHeight) == true
            PickerImmersiveChip(
                label = if (panning) scope.strings.rotateVenue else scope.strings.moveVenue,
                glyph = if (panning) SeatLayerPickerGlyph.Orbit else SeatLayerPickerGlyph.Move,
                modifier = Modifier
                    .align(if (opposite) Alignment.TopStart else Alignment.TopEnd)
                    .padding(top = if (opposite || corner == null) 0.dp else corner.top)
                    .padding(SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp)
                    // Its touch target is wider than its glass: the glass ends in
                    // line with the control over it.
                    .offset(x = if (opposite) -MODE_CHIP_OVERHANG else MODE_CHIP_OVERHANG),
                showsLabel = false,
            ) {
                scope.controller.set3DNavigationMode(if (panning) "orbit" else "pan")
            }
        }

        // The ready-made picker's card rests where these stand. They are
        // drawn after it, so they leave: they would take the presses on its
        // answers even where nobody sees them.
        val cardUp = corner != null && scope.cardOverMap
        if (!cardUp && (seated || showSceneControls || map.scenePlaces == null)) Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .pickerSceneFoot()
                .padding(SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.MAP_ANCHOR_GAP.dp),
        ) {
            target?.let { seat ->
                PickerImmersiveCaption(
                    text = seat.buyerFacingLabel,
                    after = scope.strings.viewFromYourSeat,
                )
            }
            if (!deck) return@Column
            val panorama = scope.options.enableSeatView &&
                scope.controller.supportsSeatView &&
                snapshot.capabilities.contains("seatView")
            PickerImmersiveDeck(
                glyphs = if (seated) SEATED_ROUND_CHIPS else 0,
                words = if (seated && !panorama) 0 else 1,
            ) { word ->
                if (seated) {
                    // Seat-to-seat travel along the authored row. Section-to-
                    // section travel is NOT offered: the snapshot carries no
                    // stop list, and a control that cannot say where it goes
                    // is a door into an empty room (§4.9).
                    PickerImmersiveChip(
                        label = scope.strings.previousSeat,
                        glyph = SeatLayerPickerGlyph.Back,
                        enabled = neighbours.previousSeatId != null,
                        showsLabel = false,
                    ) { scope.controller.venue3D(SeatLayerPickerVenue3DAction.Previous) }
                    if (panorama) {
                        PickerImmersiveChip(
                            label = scope.strings.openVenue360,
                            glyph = SeatLayerPickerGlyph.Eye,
                            modifier = word,
                        ) {
                            neighbours.targetSeatId?.let { scope.controller.openSeatView(it) }
                        }
                    }
                    PickerImmersiveChip(
                        label = scope.strings.nextSeat,
                        glyph = SeatLayerPickerGlyph.Forward,
                        enabled = neighbours.nextSeatId != null,
                        showsLabel = false,
                    ) { scope.controller.venue3D(SeatLayerPickerVenue3DAction.Next) }
                    PickerImmersiveChip(
                        label = scope.strings.recentre,
                        glyph = SeatLayerPickerGlyph.Recentre,
                        showsLabel = false,
                    ) { scope.controller.venue3D(SeatLayerPickerVenue3DAction.Recenter) }
                } else {
                    // The way home from any depth, and it is never dimmed: the
                    // camera facts in a snapshot are only as fresh as the last
                    // state change, and a pinch changes no state. From a seat the
                    // back pill is that way, and the row has no room for a second one.
                    PickerImmersiveChip(
                        label = scope.strings.fitWholeVenue,
                        glyph = SeatLayerPickerGlyph.Fit,
                        modifier = word,
                    ) { scope.controller.venue3D(SeatLayerPickerVenue3DAction.Back) }
                }
            }
        }
    }
}

/** The way out of a seat: top-left, on the control glass, at the pill height. */
@Composable
private fun PickerImmersiveBackPill(
    label: String,
    modifier: Modifier = Modifier,
    action: suspend () -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    val glass = pickerControlGlass()
    val coroutineScope = rememberCoroutineScope()
    Surface(
        onClick = { coroutineScope.launch { scope.performAction(action) } },
        modifier = modifier
            .height(SeatLayerSizeTokens.IMMERSIVE_BACK_PILL_HEIGHT.dp)
            .semantics {
                role = Role.Button
                contentDescription = label
            },
        color = glass.ground,
        contentColor = glass.ink,
        shape = RoundedCornerShape(SeatLayerRadiusTokens.PILL.dp),
        border = BorderStroke(1.dp, glass.line),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = SeatLayerSizeTokens.IMMERSIVE_NAV_CHIP_PADDING_X.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SeatLayerPickerIcon(
                SeatLayerPickerGlyph.Back,
                glass.ink,
                Modifier
                    .size(SeatLayerSizeTokens.IMMERSIVE_BACK_ICON_SIZE.dp)
                    .clearAndSetSemantics { },
            )
            Spacer(Modifier.width(BACK_PILL_GAP.dp))
            Text(
                label,
                color = glass.ink,
                fontSize = SeatLayerSizeTokens.IMMERSIVE_BACK_FONT_SIZE.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = scope.theme.fontFamily,
            )
        }
    }
}

private const val BACK_PILL_GAP: Float = 6f

/** Map, 3D and List as one segmented control: 3D where the venue has it, List where the page does. */
@Composable
public fun SeatLayerPickerViewModeControl(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val scope = LocalSeatLayerPickerScope.current
    val map = scope.state.snapshot?.map ?: return
    val has3D = scope.offersVenue3D
    val hasList = scope.controller.supportsSeatList
    if (!has3D && !hasList) return
    val coroutineScope = rememberCoroutineScope()
    fun show(view: String) {
        coroutineScope.launch { scope.performAction { scope.controller.setBuyerView(view) } }
    }
    Box(
        modifier = modifier.then(
            if (compact) Modifier.height(SeatLayerSizeTokens.MAP_CONTROL_SIZE.dp) else Modifier,
        ),
        contentAlignment = Alignment.Center,
    ) {
        PickerMapPlateSurface {
            PickerSegments {
                ViewSegment(
                    scope.strings.mapView,
                    selected = !map.isVenue3D && !map.isList,
                    compact = compact,
                ) { show("map") }
                if (has3D) {
                    ViewSegment(scope.strings.venue3D, selected = map.isVenue3D, compact = compact) {
                        show("venue3d")
                    }
                }
                if (hasList) {
                    ViewSegment(
                        scope.strings.listView,
                        selected = map.isList,
                        compact = compact,
                        spoken = scope.strings.chooseFromList,
                    ) { show("list") }
                }
            }
        }
    }
}

/** Only the earlier gestures ask the buyer what a finger does. */
private val SeatLayerPickerScope.choosesWhatADragDoes: Boolean
    get() = options.touchNavigation3D == SeatLayer3DTouchNavigation.Classic

/**
 * What a drag does inside the 3D venue. It belongs to the scene, on its dark glass.
 *
 * It draws nothing unless [SeatLayerPickerOptions.touchNavigation3D] is
 * [SeatLayer3DTouchNavigation.Classic]: otherwise a finger always moves the view
 * and a two-finger twist turns the venue.
 */
@Composable
public fun SeatLayerPicker3DNavigationControl(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    val map = scope.state.snapshot?.map ?: return
    if (!map.isVenue3D || !scope.controller.supportsVenue3D || !scope.choosesWhatADragDoes) return
    val coroutineScope = rememberCoroutineScope()
    val glass = pickerControlGlass()
    PickerGlassSurface(
        glass = glass,
        modifier = modifier,
        shape = RoundedCornerShape(SeatLayerRadiusTokens.PILL.dp),
    ) {
        PickerSegments {
            ViewSegment(
                scope.strings.orbitMode,
                map.view3DNavigationMode != "pan",
                ink = glass.ink,
            ) {
                coroutineScope.launch {
                    scope.performAction { scope.controller.set3DNavigationMode("orbit") }
                }
            }
            ViewSegment(
                scope.strings.panMode,
                map.view3DNavigationMode == "pan",
                ink = glass.ink,
            ) {
                coroutineScope.launch {
                    scope.performAction { scope.controller.set3DNavigationMode("pan") }
                }
            }
        }
    }
}

@Composable
private fun PickerSegments(content: @Composable () -> Unit) {
    // The segments keep their height, so their words stop growing where they
    // still fit in it.
    SeatLayerPickerTypeClamp(SeatLayerTypeTokens.SCALE_CLAMP_RAIL) {
        Row(
            modifier = Modifier.padding(SEGMENT_INSET).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(SEGMENT_GAP),
        ) { content() }
    }
}

@Composable
private fun ViewSegment(
    label: String,
    selected: Boolean,
    compact: Boolean = false,
    ink: Color = LocalSeatLayerPickerScope.current.theme.mutedText,
    /** What a screen reader says instead of [label]. */
    spoken: String? = null,
    onClick: () -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    Surface(
        onClick = onClick,
        modifier = Modifier
            .height(
                if (compact) {
                    SeatLayerSizeTokens.VIEW_MODE_BUTTON_HEIGHT.dp
                } else {
                    SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp
                },
            )
            .widthIn(min = SeatLayerSizeTokens.VIEW_MODE_BUTTON_MIN_WIDTH.dp)
            .semantics {
                role = Role.Tab
                this.selected = selected
                if (spoken != null) contentDescription = spoken
            },
        shape = RoundedCornerShape(SeatLayerRadiusTokens.PILL.dp),
        color = if (selected) scope.theme.accent else Color.Transparent,
        contentColor = if (selected) scope.theme.onAccent else ink,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = if (compact) 10.dp else 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                fontSize = if (compact) 12.sp else 13.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = scope.theme.fontFamily,
                maxLines = 1,
            )
        }
    }
}

@Composable
public fun SeatLayerPickerFitControl(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    PickerRoundAction(
        label = scope.strings.fitVenue,
        glyph = SeatLayerPickerGlyph.Fit,
        modifier = modifier,
    ) { scope.controller.zoomToFit() }
}

@Composable
public fun SeatLayerPickerOverviewControl(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    PickerRoundAction(
        label = scope.strings.overview,
        glyph = SeatLayerPickerGlyph.Back,
        modifier = modifier,
    ) { scope.controller.overview() }
}

/** One semantic 2D step outward; it never jumps straight to full overview. */
@Composable
public fun SeatLayerPickerStepOutControl(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    val canStepOut = scope.state.snapshot?.map?.canZoomOut == true &&
        scope.controller.supportsCommand("picker.zoomOut")
    PickerRoundAction(
        label = scope.strings.backToVenue,
        glyph = SeatLayerPickerGlyph.Back,
        modifier = modifier,
        enabled = canStepOut,
    ) { scope.controller.zoomOut() }
}

@Composable
public fun SeatLayerPickerColorblindControl(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    val enabled = scope.state.snapshot?.map?.colorblindSafe == true
    PickerRoundAction(
        label = scope.strings.colorblindSafe,
        glyph = SeatLayerPickerGlyph.Eye,
        modifier = modifier,
        checked = enabled,
    ) { scope.controller.setColorblindSafe(!enabled) }
}

@Composable
public fun SeatLayerPickerLimitedViewControl(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    val enabled = scope.state.snapshot?.map?.hideLimitedView == true
    PickerRoundAction(
        label = scope.strings.hideLimitedView,
        glyph = SeatLayerPickerGlyph.Eye,
        modifier = modifier,
        checked = enabled,
    ) { scope.controller.setLimitedViewHidden(!enabled) }
}

/** A round button on the map that runs one command of the picker. */
@Composable
private fun PickerRoundAction(
    label: String,
    glyph: SeatLayerPickerGlyph,
    modifier: Modifier = Modifier,
    checked: Boolean? = null,
    enabled: Boolean = true,
    action: suspend () -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    val coroutineScope = rememberCoroutineScope()
    PickerMapControlDisc(
        label = label,
        glyph = glyph,
        modifier = modifier,
        enabled = enabled,
        active = checked == true,
        checked = checked,
    ) {
        if (!scope.state.presentation.actionInFlight) {
            coroutineScope.launch { scope.performAction(action) }
        }
    }
}

/** The seat before, the seat after and back to the middle. */
private const val SEATED_ROUND_CHIPS = 3
private val MODE_CHIP_OVERHANG = 4.dp
private val SEGMENT_INSET = 4.dp
private val SEGMENT_GAP = 2.dp
