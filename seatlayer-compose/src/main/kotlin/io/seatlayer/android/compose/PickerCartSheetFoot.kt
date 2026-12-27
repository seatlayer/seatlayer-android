package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The wide panel's foot: the cart's line over a button as wide as the panel. It
 * is there with an empty cart too.
 */
@Composable
internal fun PickerPanelFoot(modifier: Modifier = Modifier) {
    // In the ready-made panel the cards over it name the seats, and the
    // best-seats card is the way to the first one. An app's own layout may have
    // neither.
    val inPanel = LocalPickerWideLayout.current
    // It takes its height from the tickets, so it stops growing sooner than they do.
    SeatLayerPickerTypeClamp(SeatLayerTypeTokens.SCALE_CLAMP_PEEK) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(
                    start = SeatLayerSizeTokens.WIDE_PANEL_PAD_X.dp,
                    end = SeatLayerSizeTokens.WIDE_PANEL_PAD_X.dp,
                    top = SeatLayerSizeTokens.WIDE_PANEL_GAP.dp,
                    bottom = SeatLayerSizeTokens.FOOT_MIN_INSET.dp,
                ),
        ) {
            PickerHoldLapsePart()
            PickerActionErrorPart()
            PickerTotalLine(
                // Where a ticket in the air is going: the amount, which it has just
                // changed, or the place of it before the first ticket.
                modifier = Modifier.pickerFlightTarget(
                    LocalSeatLayerPickerFlight.current,
                    fromEnd = with(LocalDensity.current) { AMOUNT_MIDDLE.toPx() },
                    direction = LocalLayoutDirection.current,
                ),
                names = !inPanel,
            )
            Spacer(Modifier.height(SeatLayerSizeTokens.FOOT_TOTAL_GAP.dp))
            CompositionLocalProvider(LocalPickerCartBarRow provides false) {
                PickerBookButton(namesFinder = inPanel)
            }
        }
    }
}

/** How far from the end of its line the middle of an amount is. */
private val AMOUNT_MIDDLE = 28.dp

/**
 * The panel's count and total, each at its own end of the line, over the seats'
 * names where [names] asks for them.
 */
@Composable
internal fun PickerTotalLine(modifier: Modifier = Modifier, names: Boolean = true) {
    val scope = LocalSeatLayerPickerScope.current
    val summary = pickerCartSummary()
    val swell = pickerLandingSwell(summary.count + summary.total)
    val ink = lerp(scope.theme.text, scope.theme.accent, swell)
    val scale = 1f + CartSheetLiterals.SWELL_SCALE * swell
    // Each of the two grows away from its own end of the line.
    val start = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f else 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                contentDescription = summary.spoken
            },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = summary.count,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(end = CartSheetLiterals.COUNT_GAP.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(start, 0.5f)
                    },
                color = ink,
                fontSize = SeatLayerTypeTokens.FOOT_TOTAL_LABEL_SIZE.sp,
                fontWeight = FontWeight(SeatLayerTypeTokens.FOOT_TOTAL_LABEL_WEIGHT),
                maxLines = if (summary.wraps) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (summary.total.isNotEmpty()) {
                Text(
                    text = summary.total,
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(1f - start, 0.5f)
                    },
                    color = ink,
                    fontSize = SeatLayerTypeTokens.FOOT_TOTAL_AMOUNT_SIZE.sp,
                    fontWeight = FontWeight(SeatLayerTypeTokens.FOOT_TOTAL_AMOUNT_WEIGHT),
                    maxLines = 1,
                )
            }
        }
        summary.seats?.takeIf { names }?.let { seats ->
            Text(
                text = seats,
                modifier = Modifier.padding(top = CartSheetLiterals.SEAT_LINE_PAD_TOP.dp),
                color = scope.theme.mutedText,
                fontSize = CartSheetLiterals.SEAT_LINE_FONT_SIZE.sp,
                fontWeight = FontWeight(CartSheetLiterals.SEAT_LINE_WEIGHT),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
