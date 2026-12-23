package io.seatlayer.android.compose

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Whether the checkout button stands in the phone's cart row and takes its measures. */
internal val LocalPickerCartBarRow: ProvidableCompositionLocal<Boolean> =
    compositionLocalOf { false }

/** The button as the row draws it. */
@Immutable
internal data class PickerCartBarFit(
    val buttonWidth: Dp,
    val textWidth: Dp,
    val style: TextStyle,
)

/** [label]'s button in a row of [inner], which goes under the words where it has to. */
@Composable
internal fun rememberPickerCartBarFit(
    inner: Dp,
    label: String,
    waits: Boolean,
): PickerCartBarFit {
    val strings = LocalSeatLayerPickerScope.current.strings
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val base = LocalTextStyle.current.merge(
        TextStyle(
            fontWeight = FontWeight(SeatLayerTypeTokens.BOOK_BUTTON_WEIGHT),
            letterSpacing = 0.sp,
            lineHeight = SeatLayerSizeTokens.CART_BAR_BUTTON_LINE_HEIGHT.em,
            textAlign = TextAlign.Center,
            // Digits of one width, or a countdown shifts its own words every second.
            fontFeatureSettings = if (waits) "tnum" else null,
        ),
    )
    val own = listOf(
        strings.findBestSeatsCta,
        strings.holdAndCheckout,
        strings.continueToCheckout,
    )
    return remember(inner, label, base, density, own, measurer) {
        val styles = PICKER_CART_BAR_LETTERS.map { base.copy(fontSize = it.sp) }
        val labelIsOwn = label in own
        val plan = pickerCartBarPlan(
            inner = inner.value,
            own = own.map { measurer.widthsOf(it, styles.first(), density) },
            label = (if (labelIsOwn) styles.take(1) else styles)
                .map { measurer.widthsOf(label, it, density) },
            labelIsOwn = labelIsOwn,
        )
        PickerCartBarFit(
            buttonWidth = plan.buttonWidth.dp,
            textWidth = plan.textWidth.dp,
            style = styles[plan.letters],
        )
    }
}

/** How wide [text] is drawn on one line, in dp. */
internal fun TextMeasurer.widthOf(text: String, style: TextStyle, density: Density): Float =
    if (text.isEmpty()) {
        0f
    } else {
        measure(text, style, softWrap = false, maxLines = 1, density = density)
            .size.width / density.density
    }

private fun TextMeasurer.widthsOf(
    label: String,
    style: TextStyle,
    density: Density,
) = PickerCartBarWidths(
    whole = widthOf(label, style, density),
    parts = pickerCartBarParts(label).map { widthOf(it, style, density) },
)
