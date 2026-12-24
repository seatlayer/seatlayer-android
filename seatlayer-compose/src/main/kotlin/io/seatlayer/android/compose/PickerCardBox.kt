package io.seatlayer.android.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The box of a card over the map, and the type in it.
 *
 * It is a dialog: it names itself with [name], it is traversed first, and
 * [answers] are also actions a rotor can reach without hunting for the buttons.
 */
@Composable
internal fun PickerCardBox(
    name: String,
    answers: List<CustomAccessibilityAction>,
    maxWidth: Float,
    style: SeatLayerPickerPartStyle,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val theme = LocalSeatLayerPickerScope.current.theme
    PickerCardType {
        Surface(
            // The largest width goes first: after fillMaxWidth it has no effect.
            modifier = modifier
                .widthIn(max = maxWidth.dp)
                .fillMaxWidth()
                .semantics {
                    dialog()
                    isTraversalGroup = true
                    traversalIndex = -1f
                    paneTitle = name
                    customActions = answers
                },
            shape = RoundedCornerShape(
                style.cornerRadius ?: SeatLayerRadiusTokens.CONFIRM_CARD.dp,
            ),
            color = style.containerColor ?: theme.surface,
            contentColor = style.contentColor ?: theme.text,
            border = BorderStroke(Dp.Hairline, theme.divider),
            shadowElevation = style.elevation ?: SeatLayerElevationTokens.CONFIRM_CARD.dp,
        ) {
            Column(Modifier.fillMaxWidth(), content = content)
        }
    }
}

/**
 * The card's own type: it grows with the reader's text size as far as the card
 * has room, and its letters stand as close as the font draws them, so a whole
 * place more often stays on one line.
 */
@Composable
private fun PickerCardType(content: @Composable () -> Unit) {
    SeatLayerPickerTypeClamp(SeatLayerTypeTokens.SCALE_CLAMP_CARD) {
        ProvideTextStyle(TextStyle(letterSpacing = 0.sp), content)
    }
}

/** The card's own gutter: the boxes inside it stand this far from its edge. */
internal val PICKER_CARD_GUTTER: Dp = 10.dp

/** The gap over each part under the card's first lines. */
internal val PICKER_CARD_PART_GAP: Dp = SeatLayerSizeTokens.CONFIRM_HEAD_GAP_BELOW.dp
