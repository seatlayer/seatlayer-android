package io.seatlayer.android.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** What can be done with a card, whichever button or gesture does it. */
internal class PickerCardWays(
    /** What the card's own button says. */
    val answer: String,
    val onAnswer: () -> Unit,
    /** Leaves the card without an answer, and says whether it is left. Null while the picker is busy. */
    val onClose: (suspend () -> Boolean)?,
)

/**
 * A card over the map that asks one question, around whatever it asks.
 *
 * In the ready-made picker of a phone it is a sheet on the foot of the screen, and a
 * card with corners all round anywhere else. [wide] is the card of the wide layout,
 * which stands beside its seat and is not pushed away. [content] is given how to leave
 * the card.
 *
 * It is a dialog. [name] is its question as one sentence, it is read first, and its two
 * answers are also actions a rotor can reach without hunting for the buttons.
 */
@Composable
internal fun PickerCardShell(
    question: Any,
    name: String,
    ways: PickerCardWays,
    style: SeatLayerPickerPartStyle,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    content: @Composable (onClose: (() -> Unit)?) -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    val theme = scope.theme
    val cancel = scope.strings.cancel
    val coroutineScope = rememberCoroutineScope()
    val room = LocalPickerCardRoom.current
    val docked = !wide && room?.docked == true
    val close = ways.onClose
    val leave: (() -> Unit)? = close?.let { { coroutineScope.launch { it() } } }
    val corner = style.cornerRadius ?: if (docked) {
        SeatLayerRadiusTokens.CONFIRM_SHEET.dp
    } else {
        SeatLayerRadiusTokens.CONFIRM_CARD.dp
    }
    // Never less than its first lines, one more and its button need.
    val least = pickerScaledExtent(
        SeatLayerSizeTokens.MINIMUM_HIT_TARGET * 4,
        SeatLayerTypeTokens.SCALE_CLAMP_CARD,
    )
    val most = room?.words ?: (LocalConfiguration.current.screenHeightDp.dp * SCREEN_SHARE)
    SeatLayerPickerTypeClamp(SeatLayerTypeTokens.SCALE_CLAMP_CARD) {
        // Letters stand as close as the font draws them, so that a name more often
        // stays on one line.
        ProvideTextStyle(TextStyle(letterSpacing = 0.sp)) {
            Surface(
                // The largest width goes first: after fillMaxWidth it has no effect.
                modifier = modifier
                    .widthIn(
                        max = when {
                            docked -> SeatLayerSizeTokens.CONFIRM_SHEET_MAX_WIDTH.dp
                            wide -> SeatLayerSizeTokens.CONFIRM_CARD_WIDE_MAX_WIDTH.dp
                            else -> SeatLayerSizeTokens.CONFIRM_CARD_MAX_WIDTH.dp
                        },
                    )
                    .fillMaxWidth()
                    .heightIn(max = max(least, most))
                    .then(if (wide) Modifier else Modifier.pickerPushedAway(question, docked, close))
                    .semantics {
                        dialog()
                        isTraversalGroup = true
                        traversalIndex = -1f
                        paneTitle = name
                        customActions = listOf(
                            CustomAccessibilityAction(ways.answer) {
                                ways.onAnswer()
                                true
                            },
                            CustomAccessibilityAction(cancel) {
                                leave?.invoke()
                                leave != null
                            },
                        )
                    },
                shape = if (docked) {
                    RoundedCornerShape(topStart = corner, topEnd = corner)
                } else {
                    RoundedCornerShape(corner)
                },
                color = style.containerColor ?: theme.surface,
                contentColor = style.contentColor ?: theme.text,
                border = if (docked) null else BorderStroke(Dp.Hairline, theme.divider),
                shadowElevation = style.elevation ?: SeatLayerElevationTokens.CONFIRM_CARD.dp,
            ) {
                PickerSheetEdge(theme.divider.takeIf { docked }, corner) { content(leave) }
            }
        }
    }
}

/** [content] under a hairline in [color] along its top edge, round its corners; null for none. */
@Composable
private fun PickerSheetEdge(color: Color?, corner: Dp, content: @Composable () -> Unit) {
    Box(
        if (color == null) {
            Modifier
        } else {
            Modifier.drawWithContent {
                drawContent()
                val round = corner.toPx()
                // The sides and the foot of the outline lie outside what is drawn.
                clipRect(bottom = round.coerceAtLeast(1f)) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(HALF_LINE, HALF_LINE),
                        size = Size(size.width - 2 * HALF_LINE, size.height + round),
                        cornerRadius = CornerRadius(round),
                        style = Stroke(2 * HALF_LINE),
                    )
                }
            }
        },
    ) { content() }
}

/** Half of the thinnest line the screen can draw, in pixels. */
private const val HALF_LINE = 0.5f

/** The share of the screen a card may take where no map gives it a room. */
private const val SCREEN_SHARE = 0.72f
