package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * "Seats together": how many seats beside each other the card asks about.
 *
 * [count] is what the buyer has asked for and [most] how many there can be. A null
 * [onCount] is a card that has been answered.
 */
@Composable
internal fun PickerSeatsTogetherRow(
    count: Int,
    most: Int,
    onCount: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val strings = LocalSeatLayerPickerScope.current.strings
    fun to(next: Int): (() -> Unit)? =
        if (onCount == null || next < 1 || next > most) null else ({ onCount(next) })
    Row(
        modifier = modifier.fillMaxWidth().semantics { isTraversalGroup = true },
        horizontalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.CONFIRM_STEP_GAP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SeatLayerPickerText(
            strings.seatsTogether,
            modifier = Modifier.weight(1f),
            style = togetherStyle(SeatLayerSizeTokens.CONFIRM_TOGETHER_FONT_SIZE, FontWeight.W500),
        )
        Step(SeatLayerPickerGlyph.Minus, strings.fewerSeats, to(count - 1))
        SeatLayerPickerText(
            count.toString(),
            modifier = Modifier
                .widthIn(min = SeatLayerSizeTokens.CONFIRM_TOGETHER_COUNT_WIDTH.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            style = togetherStyle(
                SeatLayerSizeTokens.CONFIRM_TOGETHER_COUNT_FONT_SIZE,
                FontWeight.W700,
            ).copy(textAlign = TextAlign.Center),
        )
        Step(SeatLayerPickerGlyph.Plus, strings.moreSeats, to(count + 1))
    }
}

/** The minus or the plus. A null [onClick] is one that has nowhere to go. */
@Composable
private fun Step(glyph: SeatLayerPickerGlyph, name: String, onClick: (() -> Unit)?) {
    val scope = LocalSeatLayerPickerScope.current
    val ground = pickerQuietGround(scope.theme)
    Box(
        modifier = Modifier
            .size(SeatLayerSizeTokens.CONFIRM_STEP_SIZE.dp)
            .clip(RoundedCornerShape(scope.styles.radiusOr(SeatLayerRadiusTokens.CONFIRM_TIER.dp)))
            .background(ground)
            .clickable(enabled = onClick != null, role = Role.Button) { onClick?.invoke() }
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        SeatLayerPickerIcon(
            glyph,
            if (onClick == null) pickerWash(scope.theme.text, IDLE_INK, ground) else scope.theme.text,
            Modifier.size(SeatLayerSizeTokens.CONFIRM_STEP_FONT_SIZE.dp),
        )
    }
}

@Composable
private fun togetherStyle(size: Float, weight: FontWeight): TextStyle {
    val theme = LocalSeatLayerPickerScope.current.theme
    return LocalTextStyle.current.copy(
        color = theme.text,
        fontSize = size.sp,
        fontWeight = weight,
        fontFamily = theme.fontFamily,
        fontFeatureSettings = TABULAR_FIGURES,
        lineHeight = 1.2.em,
        lineHeightStyle = PICKER_WHOLE_LINES,
    )
}

/** The ink of a step past the first seat or the last one. */
private const val IDLE_INK = 0.45f
