package io.seatlayer.android.compose

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * The card of a suite without a price, at the foot of the map on every width.
 *
 * The page reports no point for the suite's seats, so the card never stands
 * beside them. The map is panned clear of it, and keeps its colours and its
 * gestures: a press on another place is answered there and then.
 */
@Composable
internal fun BoxScope.PickerSuiteRequestLayer(
    builders: SeatLayerPickerBuilders,
    bottomBand: Dp,
    modifier: Modifier = Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    val suite = scope.suiteOnCard
    val immersive = scope.state.snapshot?.map?.isVenue3D == true

    // On a phone the next seat's card takes the lift over. Beside a wide map's
    // panel no card borrows one, so nothing else would give this back.
    val wide = LocalPickerWideLayout.current
    var lifted by remember(scope.stateHolder) { mutableStateOf(false) }
    LaunchedEffect(suite?.id, scope.stateHolder) {
        if (suite != null) {
            lifted = true
        } else if (lifted) {
            lifted = false
            val next = scope.state.presentation.candidateSeat
            if (wide || next == null) scope.controller.restoreSeatLift()
        }
    }

    var mapHeight by remember { mutableFloatStateOf(0f) }
    var cardHeight by remember(suite?.id) { mutableFloatStateOf(0f) }
    Box(Modifier.matchParentSize().onSizeChanged { mapHeight = it.height.toFloat() })
    if (suite == null) return
    PickerLiftOverCard(suite.seatId, cardHeight, mapHeight, bottomBand, immersive)
    Box(
        modifier = modifier
            .align(Alignment.BottomCenter)
            .onSizeChanged { cardHeight = it.height.toFloat() }
            .padding(
                start = SeatLayerSizeTokens.CONFIRM_CARD_GUTTER.dp,
                end = SeatLayerSizeTokens.CONFIRM_CARD_GUTTER.dp,
                top = SeatLayerSizeTokens.CONFIRM_CARD_TOP_INSET.dp,
                bottom = bottomBand + if (immersive) {
                    SeatLayerSizeTokens.CONFIRM_CARD_IMMERSIVE_REST_INSET.dp
                } else {
                    SeatLayerSizeTokens.CONFIRM_CARD_REST_INSET.dp
                },
            ),
    ) {
        PickerMapChromeRegion {
            SeatLayerPickerPart(
                SeatLayerPickerPart.SuiteRequest,
                builders[SeatLayerPickerPart.SuiteRequest],
            ) { SeatLayerSuiteRequestCard() }
        }
    }
}

/**
 * Takes the suite's card down after a press on the map beside it.
 *
 * It only looks on: the map gets the press as well, and may answer it with the
 * card of another place.
 */
@Composable
internal fun Modifier.pickerLeavesSuiteOnPress(): Modifier {
    val scope = LocalSeatLayerPickerScope.current
    val coroutineScope = rememberCoroutineScope()
    if (scope.suiteOnCard == null) return this
    return pointerInput(scope.stateHolder) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (liftedInPlace(down)) {
                coroutineScope.launch {
                    scope.performAction { scope.controller.leaveSuiteRequest() }
                }
            }
        }
    }
}

/** Whether the finger of [down] left alone and where it came, and so pressed rather than dragged. */
private suspend fun AwaitPointerEventScope.liftedInPlace(down: PointerInputChange): Boolean {
    while (true) {
        val changes = awaitPointerEvent(PointerEventPass.Initial).changes
        val finger = changes.singleOrNull()?.takeIf { it.id == down.id } ?: return false
        if ((finger.position - down.position).getDistance() > viewConfiguration.touchSlop) return false
        if (finger.changedToUpIgnoreConsumed()) return true
    }
}
