package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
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
}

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
 * On the map it stands in the middle over a wash. In the 3D venue the seat is
 * the picture, so the card rests at the foot of the scene, as on the phone.
 */
@Composable
internal fun BoxScope.WideSeatCard(builders: SeatLayerPickerBuilders) {
    val scope = LocalSeatLayerPickerScope.current
    if (!scope.options.chrome.showConfirmCard || scope.state.seatView != null) return
    val venue3D = scope.state.snapshot?.map?.isVenue3D == true

    // The scene's card names its seat to the page. Back on the map nothing else
    // would take that name away again.
    var named by remember(scope.stateHolder) { mutableStateOf(false) }
    LaunchedEffect(venue3D, scope.stateHolder) {
        if (!venue3D && named) runCatching { scope.controller.forgetSelectionFocus() }
        named = venue3D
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
    if (scope.state.presentation.candidateSeat == null) return
    Box(
        modifier = Modifier.fillMaxSize().background(scope.confirmScrim()),
        contentAlignment = Alignment.Center,
    ) {
        SeatLayerPickerPart(
            SeatLayerPickerPart.SeatConfirmation,
            builders[SeatLayerPickerPart.SeatConfirmation],
        ) {
            SeatLayerPickerSeatConfirmation(Modifier.width(WIDE_CARD_WIDTH.dp))
        }
    }
}

/** The card inside the scene is narrower than the room a wide map would give it. */
internal fun Modifier.pickerSceneCardWidth(): Modifier =
    widthIn(max = SeatLayerSizeTokens.CONFIRM_CARD_IMMERSIVE_MAX_WIDTH.dp)

private const val WIDE_CARD_WIDTH = 420f
