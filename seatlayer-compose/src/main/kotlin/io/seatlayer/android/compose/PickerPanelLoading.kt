package io.seatlayer.android.compose

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * The side panel until the first snapshot: grey bars where the prices, the total
 * and the button will stand, so nothing in it jumps when they come. They say
 * nothing to a screen reader, because the map beside them announces the load.
 */
@Composable
internal fun PickerPanelLoading() {
    val scope = LocalSeatLayerPickerScope.current
    val strength = rememberLoadingBreath()
    Column(Modifier.fillMaxHeight()) {
        PickerPanelHeading(
            words = scope.strings.ticketPrices,
            above = SeatLayerSizeTokens.WIDE_PANEL_HEADING_PAD_TOP,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = strength.value }
                .padding(horizontal = SeatLayerSizeTokens.WIDE_PANEL_PAD_X.dp, vertical = BARS_PAD_Y),
            verticalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.WIDE_PANEL_PLACEHOLDER_BAR_GAP.dp),
        ) {
            PRICE_BARS.forEach { PlaceholderBar(it) }
        }
        Spacer(Modifier.weight(1f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = strength.value }
                .padding(
                    start = SeatLayerSizeTokens.WIDE_PANEL_PAD_X.dp,
                    end = SeatLayerSizeTokens.WIDE_PANEL_PAD_X.dp,
                    top = SeatLayerSizeTokens.WIDE_PANEL_GAP.dp,
                    bottom = SeatLayerSizeTokens.FOOT_MIN_INSET.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.WIDE_PANEL_PLACEHOLDER_BAR_GAP.dp),
        ) {
            PlaceholderBar(FOOT_BAR)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(SeatLayerSizeTokens.WIDE_PANEL_PLACEHOLDER_BUTTON_HEIGHT.dp)
                    .clip(RoundedCornerShape(SeatLayerRadiusTokens.PEEK_BUTTON.dp))
                    .background(scope.theme.divider),
            )
        }
    }
}

@Composable
private fun PlaceholderBar(share: Float) {
    Box(
        Modifier
            .fillMaxWidth(share)
            .height(SeatLayerSizeTokens.WIDE_PANEL_PLACEHOLDER_BAR_HEIGHT.dp)
            .clip(RoundedCornerShape(SeatLayerRadiusTokens.PILL.dp))
            .background(LocalSeatLayerPickerScope.current.theme.divider),
    )
}

/** The bars' strength: a slow breath, or full where the buyer asked for less motion. */
@Composable
private fun rememberLoadingBreath(): State<Float> {
    if (pickerReducedMotion()) return remember { mutableFloatStateOf(1f) }
    return rememberInfiniteTransition(label = "seatlayer-panel-loading").animateFloat(
        initialValue = 1f,
        targetValue = FAINT,
        animationSpec = infiniteRepeatable(
            animation = tween(SeatLayerMotionTokens.LOADING_BREATH, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "seatlayer-panel-loading-strength",
    )
}

/** Each price bar's share of the panel's inner width, from the top. */
private val PRICE_BARS = listOf(0.70f, 0.55f, 0.62f)
private const val FOOT_BAR = 0.40f
private const val FAINT = 0.55f
private val BARS_PAD_Y = 4.dp
