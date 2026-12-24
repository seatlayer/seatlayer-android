package io.seatlayer.android.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil

/*
 * How the seat card's answers share one row: a square that closes the card, the
 * way to look at the seat first, and the primary answer in what is left.
 */

/** The daylight between two buttons of the answer row, in dp. */
internal const val SEATLAYER_ANSWER_GAP: Float = 8f

/** What the primary answer adds to its word: its padding, its mark and their gap. */
internal const val SEATLAYER_PRIMARY_CHROME: Float = 47f

/** The same for an answer without a mark. */
internal const val SEATLAYER_PRIMARY_CHROME_BARE: Float = 24f

/** How far the primary answer's word may shrink before the answers stack. */
internal const val SEATLAYER_PRIMARY_LEAST_SCALE: Float = 0.7f

/** What the answer row looks like in the room it has. */
internal data class SeatLayerAnswerLayout(
    /** The primary answer stands over the others, across the whole card. */
    val stacked: Boolean,
    /** The way to look keeps its words rather than its glyph alone. */
    val words: Boolean,
)

/**
 * Lays the answers out in [available].
 *
 * The primary answer takes what the others leave. The way to look ([action] wide
 * with its words, null for none) keeps its words while the primary answer still
 * draws at full size beside them; then it is its glyph alone, and the primary
 * answer's word may shrink to 70 %. Where even that does not fit, the answers
 * stack. [squares] is what the square buttons and their gaps take, [square] one
 * more of them, and [primary] the primary answer's word at full size, beside
 * which it needs [chrome].
 */
internal fun seatLayerAnswerLayout(
    available: Float,
    squares: Float,
    square: Float,
    action: Float?,
    primary: Float,
    chrome: Float = SEATLAYER_PRIMARY_CHROME,
): SeatLayerAnswerLayout {
    val word = ceil(primary)
    val room = available - squares
    val least = word * SEATLAYER_PRIMARY_LEAST_SCALE + chrome
    if (action == null) return SeatLayerAnswerLayout(stacked = room < least, words = false)
    if (room - action - SEATLAYER_ANSWER_GAP >= word + chrome) {
        return SeatLayerAnswerLayout(stacked = false, words = true)
    }
    if (room - square - SEATLAYER_ANSWER_GAP >= least) {
        return SeatLayerAnswerLayout(stacked = false, words = false)
    }
    return SeatLayerAnswerLayout(stacked = true, words = room >= action)
}

/** A way to look at the seat before answering. A null [onClick] is a busy picker. */
internal data class SeatLayerCardLook(
    val glyph: SeatLayerPickerGlyph,
    val label: String,
    val spoken: String,
    val onClick: (() -> Unit)?,
)

/**
 * The card's one row of answers, or two rows where one is too narrow.
 *
 * [primaryLabels] is every word the primary answer may show, so the row keeps
 * its shape when one replaces another. [primary] is given how far its word
 * shrinks to stay whole.
 */
@Composable
internal fun SeatLayerCardAnswers(
    cancelLabel: String,
    enabled: Boolean,
    onCancel: () -> Unit,
    primaryLabels: List<String>,
    modifier: Modifier = Modifier,
    look: SeatLayerCardLook? = null,
    extra: SeatLayerCardLook? = null,
    primaryChrome: Float = SEATLAYER_PRIMARY_CHROME,
    primary: @Composable (modifier: Modifier, wordScale: Float) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val height = SeatLayerSizeTokens.CONFIRM_ACTION_HEIGHT.dp * density.fontScale.coerceAtLeast(1f)
    val quiet = pickerCardActionStyle(SeatLayerSizeTokens.CONFIRM3D_FONT_SIZE)
    val strong = pickerCardActionStyle(SeatLayerSizeTokens.CONFIRM_PRIMARY_FONT_SIZE)
    fun width(text: String, style: TextStyle): Float = with(density) {
        ceil(measurer.measure(text, style, softWrap = false, maxLines = 1).size.width.toDp().value)
    }
    val glyphSide = pickerCardGlyphSide()
    val word = primaryLabels.maxOf { width(it, strong) }
    val action = look?.let {
        SeatLayerSizeTokens.CONFIRM3D_PAD_X * 2 + glyphSide.value +
            SeatLayerSizeTokens.CONFIRM3D_GAP + width(it.label, quiet)
    }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val side = height.value
        val squares = (if (extra == null) 1 else 2) * (side + SEATLAYER_ANSWER_GAP)
        val available = maxWidth.value
        val layout = seatLayerAnswerLayout(available, squares, side, action, word, primaryChrome)
        val taken = when {
            layout.stacked -> 0f
            action == null -> squares
            layout.words -> squares + action + SEATLAYER_ANSWER_GAP
            else -> squares + side + SEATLAYER_ANSWER_GAP
        }
        val wordScale = ((available - taken - primaryChrome) / word).coerceIn(
            SEATLAYER_PRIMARY_LEAST_SCALE,
            1f,
        )
        val close = @Composable { button: Modifier ->
            SeatLayerCardAction(
                glyph = SeatLayerPickerGlyph.Close,
                spoken = cancelLabel,
                onClick = onCancel,
                enabled = enabled,
                filled = true,
                modifier = button.fillMaxHeight(),
            )
        }
        val other = @Composable { way: SeatLayerCardLook, words: Boolean, button: Modifier ->
            SeatLayerCardAction(
                glyph = way.glyph,
                spoken = way.spoken,
                label = way.label.takeIf { words },
                onClick = way.onClick ?: {},
                enabled = enabled && way.onClick != null,
                modifier = button.fillMaxHeight(),
            )
        }
        if (layout.stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(SEATLAYER_ANSWER_GAP.dp)) {
                primary(Modifier.fillMaxWidth().height(height), wordScale)
                Row(
                    Modifier.fillMaxWidth().height(height),
                    horizontalArrangement = Arrangement.spacedBy(SEATLAYER_ANSWER_GAP.dp),
                ) {
                    val lone = look == null && extra == null
                    close(if (lone) Modifier.weight(1f) else Modifier.width(height))
                    extra?.let {
                        other(it, false, if (look == null) Modifier.weight(1f) else Modifier.width(height))
                    }
                    look?.let { other(it, layout.words, Modifier.weight(1f)) }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().height(height),
                horizontalArrangement = Arrangement.spacedBy(SEATLAYER_ANSWER_GAP.dp),
            ) {
                close(Modifier.width(height))
                extra?.let { other(it, false, Modifier.width(height)) }
                look?.let {
                    other(
                        it,
                        layout.words,
                        Modifier.width(if (layout.words) (action ?: side).dp else height),
                    )
                }
                primary(Modifier.weight(1f).fillMaxHeight(), wordScale)
            }
        }
    }
}

/**
 * One of the quiet buttons beside the primary answer: a glyph, and its words
 * where the row has room for them. Without [label] the button is a square and
 * [spoken] alone names it.
 */
@Composable
private fun SeatLayerCardAction(
    glyph: SeatLayerPickerGlyph,
    spoken: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier,
    label: String? = null,
    filled: Boolean = false,
) {
    val theme = LocalSeatLayerPickerScope.current.theme
    val resting = if (filled) theme.mutedText else theme.text
    val ink = if (enabled) resting else resting.copy(alpha = resting.alpha * DISABLED_INK)
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.semantics {
            contentDescription = spoken
            role = Role.Button
        },
        shape = RoundedCornerShape(SeatLayerRadiusTokens.BUTTON.dp),
        color = if (filled) {
            theme.divider.copy(alpha = theme.divider.alpha * CLOSE_GROUND)
        } else {
            Color.Transparent
        },
        contentColor = ink,
        border = BorderStroke(1.dp, theme.divider),
    ) {
        Box(
            Modifier.clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = if (label == null) {
                    Modifier
                } else {
                    Modifier.padding(horizontal = SeatLayerSizeTokens.CONFIRM3D_PAD_X.dp)
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SeatLayerPickerIcon(glyph, ink, Modifier.size(pickerCardGlyphSide()))
                if (label != null) {
                    Spacer(Modifier.width(SeatLayerSizeTokens.CONFIRM3D_GAP.dp))
                    SeatLayerPickerText(
                        label,
                        color = ink,
                        maxLines = 1,
                        softWrap = false,
                        style = pickerCardActionStyle(SeatLayerSizeTokens.CONFIRM3D_FONT_SIZE),
                    )
                }
            }
        }
    }
}

/** How the buttons of the answer row write their words. */
@Composable
internal fun pickerCardActionStyle(size: Float): TextStyle = LocalTextStyle.current.copy(
    fontSize = size.sp,
    fontWeight = FontWeight.W700,
    fontFamily = LocalSeatLayerPickerScope.current.theme.fontFamily,
)

/** The side of a quiet button's glyph, which grows with the text beside it. */
@Composable
private fun pickerCardGlyphSide(): Dp =
    SeatLayerSizeTokens.CONFIRM_ACTION_ICON_SIZE.dp *
        LocalDensity.current.fontScale.coerceAtLeast(1f)

private const val DISABLED_INK = 0.5f

/** The close button's ground: the divider's own colour at less than half strength. */
private const val CLOSE_GROUND = 0.44f
