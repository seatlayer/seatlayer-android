package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
 * [count] is what the buyer has asked for and [most] how many there can be. [onStep] hears
 * of each press, 1 for one more and -1 for one less, and not of the number it makes: that
 * can be ahead of [count]. Null, it is a card that has been answered.
 */
@Composable
internal fun PickerSeatsTogetherRow(
    count: Int,
    most: Int,
    onStep: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val strings = LocalSeatLayerPickerScope.current.strings
    PickerCountRow(
        words = PickerCountWords(
            title = strings.seatsTogether,
            fewer = strings.fewerSeats,
            more = strings.moreSeats,
        ),
        count = count,
        range = 1..most,
        onStep = onStep,
        modifier = modifier,
    )
}

/** What a row that counts says: what it counts, and what its two buttons do. */
internal data class PickerCountWords(
    val title: String,
    val fewer: String,
    val more: String,
    /** A small line under [title]: how many there are, or why there can be no more. */
    val detail: String? = null,
)

/**
 * How many of something the card asks for: [count], and a step either way inside [range].
 *
 * Where there is only one number the row says it and has no buttons.
 */
@Composable
internal fun PickerCountRow(
    words: PickerCountWords,
    count: Int,
    range: IntRange,
    onStep: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
    keys: Boolean = range.first < range.last,
) {
    fun press(step: Int): (() -> Unit)? =
        if (onStep == null || count + step !in range) null else ({ onStep(step) })
    Row(
        modifier = modifier.fillMaxWidth().semantics { isTraversalGroup = true },
        horizontalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.CONFIRM_STEP_GAP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            SeatLayerPickerText(
                words.title,
                modifier = Modifier.fillMaxWidth(),
                style = togetherStyle(
                    SeatLayerSizeTokens.CONFIRM_TOGETHER_FONT_SIZE,
                    FontWeight.W500,
                ),
            )
            if (!words.detail.isNullOrBlank()) {
                SeatLayerPickerText(
                    words.detail,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = DETAIL_GAP)
                        // It changes at the last number, and says why that is the last.
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    style = togetherStyle(
                        SeatLayerSizeTokens.CONFIRM_META_FONT_SIZE,
                        FontWeight.W400,
                    ).copy(
                        color = LocalSeatLayerPickerScope.current.theme.mutedText,
                        lineHeight = 1.3.em,
                    ),
                )
            }
        }
        if (keys) Step(SeatLayerPickerGlyph.Minus, words.fewer, press(-1))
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
        if (keys) Step(SeatLayerPickerGlyph.Plus, words.more, press(1))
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

/** The gap between a title and the small line under it. */
private val DETAIL_GAP = 2.dp
