package io.seatlayer.android.compose

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max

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
 * The wide layout's seat card.
 *
 * On the map it stands beside its seat and the map keeps its colours: the seat is
 * right there to see. Without a point for the seat it stands in the middle, over a
 * wash. In the 3D venue the seat is the picture, so the card rests at the foot of
 * the scene, as on the phone.
 */
@Composable
internal fun BoxScope.WideSeatCard(builders: SeatLayerPickerBuilders) {
    val scope = LocalSeatLayerPickerScope.current
    if (!scope.options.chrome.showConfirmCard || scope.state.seatView != null) return
    val venue3D = scope.state.snapshot?.map?.isVenue3D == true
    val seat = scope.state.presentation.candidateSeat.takeIf { scope.suiteOnCard == null }

    // Naming the seat to the page marks it among the others, and has the page say
    // where it stands on every camera frame. The scene's card names its own; back
    // on the map nothing else would take that name away again.
    var named by remember(scope.stateHolder) { mutableStateOf(false) }
    LaunchedEffect(seat?.id, venue3D, scope.stateHolder) {
        val id = seat?.id
        if (venue3D) {
            named = true
        } else if (id != null) {
            named = true
            runCatching { scope.controller.setSelectionFocus(id) }
        } else if (named) {
            named = false
            runCatching { scope.controller.forgetSelectionFocus() }
        }
    }

    if (venue3D) {
        SeatLayerConfirmCardLayer(bottomBand = 0.dp, immersive = true) {
                seat, intent, answered, onAnswered ->
            SeatLayerPickerPart(
                SeatLayerPickerPart.SeatConfirmation,
                builders[SeatLayerPickerPart.SeatConfirmation],
            ) {
                SeatLayerConfirmCardBody(
                    seat = seat,
                    intent = intent,
                    answered = answered,
                    onAnswered = onAnswered,
                    modifier = Modifier.pickerSceneCardWidth(),
                    style = scope.styles[SeatLayerPickerPart.SeatConfirmation],
                    immersive = true,
                )
            }
        }
        return
    }
    if (seat == null) return
    val focusPoint = scope.stateHolder.focusPoint.collectAsState()
    val placed = remember(seat, focusPoint) {
        derivedStateOf { seatLayerSpotlightCentre(seat, 0f, focusPoint.value) != null }
    }
    PickerBesideSeat(
        seat = { seatLayerSpotlightCentre(seat, 0f, focusPoint.value) },
        modifier = if (placed.value) Modifier else Modifier.background(scope.confirmScrim()),
    ) {
        PickerMapChromeRegion {
            SeatLayerPickerPart(
                SeatLayerPickerPart.SeatConfirmation,
                builders[SeatLayerPickerPart.SeatConfirmation],
            ) { SeatLayerPickerSeatConfirmation() }
        }
    }
}

/** The card inside the scene is narrower than the room a wide map would give it. */
internal fun Modifier.pickerSceneCardWidth(): Modifier =
    widthIn(max = SeatLayerSizeTokens.CONFIRM_CARD_IMMERSIVE_MAX_WIDTH.dp)
