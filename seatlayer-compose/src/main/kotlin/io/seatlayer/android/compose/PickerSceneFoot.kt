package io.seatlayer.android.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.round
import io.seatlayer.android.SeatLayerPickerVenue3DAction
import kotlinx.coroutines.launch

/*
 * What stands on the picture while the buyer is inside it: the 3D venue, or the
 * view from one seat. The controls of both stand at the foot of the map, where
 * the picker also speaks, so they say how much of the foot they take.
 */

/** How tall the controls at the foot of a scene are, their insets included. */
@Stable
internal class PickerSceneFoot {
    var height: Dp by mutableStateOf(0.dp)

    /** What the picker itself takes of the scene's upper end corner. */
    var top: Dp by mutableStateOf(0.dp)

    /** How tall the map's own column of buttons over the scene is, its inset included. */
    var column: Dp by mutableStateOf(0.dp)

    /** Where the way back from a seat to the venue stands, in the window; null without one. */
    var wayBack: Rect? by mutableStateOf(null)

    /** Whether that column reaches into the upper end corner of a map as low as this. */
    fun columnFillsTheEdge(map: Dp): Boolean =
        column > 0.dp && map < top + SCENE_CORNER_BAND.dp + column
}

/** What one button in the scene's upper corner takes, its inset included. */
private const val SCENE_CORNER_BAND =
    SeatLayerSizeTokens.MAP_ANCHOR_INSET + SeatLayerSizeTokens.MINIMUM_HIT_TARGET

/** Null outside the ready-made picker, where nothing asks for the height. */
internal val LocalPickerSceneFoot = staticCompositionLocalOf<PickerSceneFoot?> { null }

/** Reports this element's height as the scene's foot for as long as it is drawn. */
@Composable
internal fun Modifier.pickerSceneFoot(): Modifier {
    val foot = LocalPickerSceneFoot.current ?: return this
    val density = LocalDensity.current.density
    DisposableEffect(foot) { onDispose { foot.height = 0.dp } }
    return onSizeChanged { foot.height = (it.height / density).dp }
}

/** Reports where the way back from a seat to the venue stands, for as long as it is drawn. */
@Composable
internal fun Modifier.pickerSceneWayBack(): Modifier {
    val foot = LocalPickerSceneFoot.current ?: return this
    DisposableEffect(foot) { onDispose { foot.wayBack = null } }
    return onGloballyPositioned { foot.wayBack = it.boundsInWindow() }
}

/**
 * The way back to the venue while a card is up: the card's layer lies over the scene, and
 * a press beside the card closes it. So the layer has a button of its own where the
 * scene draws the way back, and the card stays.
 */
@Composable
internal fun PickerWayBackOverCard() {
    val scope = LocalSeatLayerPickerScope.current
    val drawn = LocalPickerSceneFoot.current?.wayBack ?: return
    var origin by remember { mutableStateOf(Offset.Zero) }
    val coroutineScope = rememberCoroutineScope()
    val size = with(LocalDensity.current) { drawn.size.toDpSize() }
    Box(
        Modifier.fillMaxSize().onGloballyPositioned { origin = it.boundsInWindow().topLeft },
        contentAlignment = AbsoluteAlignment.TopLeft,
    ) {
        Box(
            Modifier
                .absoluteOffset { (drawn.topLeft - origin).round() }
                .size(size)
                .clip(RoundedCornerShape(SeatLayerRadiusTokens.PILL.dp))
                .clickable(role = Role.Button) {
                    coroutineScope.launch {
                        scope.performAction {
                            scope.controller.venue3D(SeatLayerPickerVenue3DAction.Back)
                        }
                    }
                }
                .semantics { contentDescription = scope.strings.backToVenue },
        )
    }
}

/**
 * How far up a message stands so that it covers none of the scene's controls.
 *
 * The page keeps its own close control in the lowest band of the view from a
 * seat, also where the picker draws no words over it.
 */
internal fun pickerNoticeInset(
    mapInset: Dp,
    sceneFoot: Dp,
    panorama: Boolean,
): Dp = max(mapInset, if (panorama) max(sceneFoot, SEAT_VIEW_RUNTIME_BAND.dp) else sceneFoot)

/**
 * The wide layout's cards.
 *
 * On the map a seat's card stands beside its seat, and one that asks how many in the
 * middle. In the 3D venue the seat is the
 * picture, so the card rests at the foot of the scene, as the card of a suite without a
 * price does everywhere.
 */
@Composable
internal fun WideCards(
    builders: SeatLayerPickerBuilders,
    stage: PickerMapStage,
    modifier: Modifier = Modifier,
) {
    val inScene = LocalSeatLayerPickerScope.current.state.snapshot?.map?.isVenue3D == true
    val density = LocalDensity.current.density
    Box(
        modifier
            .fillMaxSize()
            .onSizeChanged { stage.mapHeight = (it.height / density).dp },
    ) {
        val place = PickerCardPlace(stage, beside = !inScene)
        PickerSeatCardLayer(place, SeatLayerPickerPart.SeatConfirmation, builders)
        PickerPromptLayer(place, builders)
        PickerSuiteRequestLayer(PickerCardPlace(stage), builders)
    }
}
