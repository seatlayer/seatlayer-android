package io.seatlayer.android.compose

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * The two answers, and the choreography of pressing one.
 */

/** The mark before the primary answer's word, and the gap after it. */
private val PRIMARY_MARK: Dp = 16.dp
private val PRIMARY_MARK_GAP: Dp = 7.dp

internal val SEATLAYER_EASE_ENTER = CubicBezierEasing(
    SeatLayerCurveTokens.EASE_ENTER_X1,
    SeatLayerCurveTokens.EASE_ENTER_Y1,
    SeatLayerCurveTokens.EASE_ENTER_X2,
    SeatLayerCurveTokens.EASE_ENTER_Y2,
)

/**
 * Closing the card, the ways to look at the seat first, and the primary answer.
 *
 * [sweep] runs 0 → 1 while the press is being acknowledged; the primary fills
 * with its own ink from the leading edge under a mark that draws itself, and
 * the label turns to the past tense. Nothing here waits for the inventory
 * command: the cart has already been told.
 *
 * Without [mark] the primary answer is its word alone: it opens something and
 * settles nothing.
 */
@Composable
internal fun SeatLayerConfirmActions(
    primaryLabel: String,
    primaryLabels: List<String>,
    cancelLabel: String,
    destructive: Boolean,
    answered: Boolean,
    sweep: Float,
    invite: Boolean,
    enabled: Boolean,
    onCancel: () -> Unit,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    look: SeatLayerCardLook? = null,
    extra: SeatLayerCardLook? = null,
    primaryFocus: FocusRequester? = null,
    mark: Boolean = true,
) {
    SeatLayerCardAnswers(
        cancelLabel = cancelLabel,
        enabled = enabled,
        onCancel = onCancel,
        primaryLabels = primaryLabels,
        modifier = modifier,
        look = look,
        extra = extra,
        primaryChrome = if (mark) SEATLAYER_PRIMARY_CHROME else SEATLAYER_PRIMARY_CHROME_BARE,
    ) { box, wordScale ->
        SeatLayerPrimaryAnswerButton(
            label = primaryLabel,
            destructive = destructive,
            answered = answered,
            sweep = sweep,
            invite = invite,
            enabled = enabled,
            onClick = onPrimary,
            focusRequester = primaryFocus,
            wordScale = wordScale,
            modifier = box,
            marked = mark,
        )
    }
}

@Composable
private fun SeatLayerPrimaryAnswerButton(
    label: String,
    destructive: Boolean,
    answered: Boolean,
    sweep: Float,
    invite: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester?,
    wordScale: Float,
    modifier: Modifier,
    marked: Boolean,
) {
    val scope = LocalSeatLayerPickerScope.current
    val ground = if (destructive) scope.theme.error else scope.theme.accent
    val ink = if (destructive) pickerInkOnError(ground) else scope.theme.onAccent
    val invitation = rememberSeatLayerInvite(invite && !pickerReducedMotion())
    // The ring is drawn OUTSIDE the button's own clip, which would cut it off.
    Box(modifier = modifier.seatLayerInviteRing(invitation, ground)) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .fillMaxSize()
                .semantics { role = Role.Button }
                .then(
                    focusRequester?.let {
                        // A focus target of its own: the card asks for this
                        // button on arrival, and a requester with nothing to
                        // land on asks for nothing.
                        Modifier.focusRequester(it).focusable()
                    } ?: Modifier,
                ),
            shape = RoundedCornerShape(SeatLayerRadiusTokens.BUTTON.dp),
            color = ground,
            contentColor = ink,
        ) {
            Box(
                Modifier.clipToBounds().seatLayerInviteLight(invitation, ink),
                contentAlignment = Alignment.Center,
            ) {
                if (sweep > 0f) {
                    // The button filling with its OWN ink: the acknowledgement
                    // is a change of weight, not a change of colour.
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(sweep)
                            .background(ink.copy(alpha = 0.22f))
                            .align(Alignment.CenterStart),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    val mark = Modifier.size(
                        PRIMARY_MARK * LocalDensity.current.fontScale.coerceAtLeast(1f) * wordScale,
                    )
                    if (destructive) {
                        SeatLayerPickerIcon(SeatLayerPickerGlyph.Bin, ink, mark)
                    } else if (marked) {
                        // Whole at rest; a press writes it again.
                        SeatLayerAnswerMark(
                            progress = if (answered) sweep else 1f,
                            color = ink,
                            modifier = mark,
                        )
                    }
                    if (marked) Spacer(Modifier.width(PRIMARY_MARK_GAP))
                    SeatLayerPickerText(
                        label,
                        modifier = if (marked) {
                            Modifier
                        } else {
                            Modifier.padding(horizontal = (SEATLAYER_PRIMARY_CHROME_BARE / 2).dp)
                        },
                        color = ink,
                        // Without a mark it is a sentence, which may need two lines.
                        maxLines = if (marked) 1 else 2,
                        softWrap = !marked,
                        style = pickerCardActionStyle(
                            SeatLayerSizeTokens.CONFIRM_PRIMARY_FONT_SIZE * wordScale,
                        ).let { if (marked) it else it.copy(textAlign = TextAlign.Center) },
                    )
                }
            }
        }
    }
}

/** A tick, drawn as far as [progress] has reached. */
@Composable
internal fun SeatLayerAnswerMark(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.Canvas(modifier.clearAndSetSemantics { }) {
        drawAnswerMark(progress.coerceIn(0f, 1f), color)
    }
}

private fun DrawScope.drawAnswerMark(progress: Float, color: Color) {
    val width = size.minDimension * 0.12f
    fun point(x: Float, y: Float) = Offset(size.width * x, size.height * y)
    fun between(from: Offset, to: Offset, t: Float) =
        Offset(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t)
    // Two legs: the first is drawn over the first 40 % of the sweep and the
    // second over the rest, so the tick appears to be written.
    val first = (progress / 0.4f).coerceIn(0f, 1f)
    val second = ((progress - 0.4f) / 0.6f).coerceIn(0f, 1f)
    val a = point(0.18f, 0.52f)
    val b = point(0.4f, 0.74f)
    val c = point(0.82f, 0.26f)
    if (first > 0f) drawLine(color, a, between(a, b, first), width, StrokeCap.Round)
    if (second > 0f) drawLine(color, b, between(b, c, second), width, StrokeCap.Round)
}

/**
 * The press sweep, run once and then held.
 *
 * The card's departure waits on this; the cart does not. Under reduced motion
 * it completes at once, so nothing is left waiting on a beat that never plays.
 */
@Composable
internal fun rememberPressSweep(
    answered: Boolean,
    animate: Boolean,
): Float {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(answered, animate) {
        if (!answered) {
            progress.snapTo(0f)
            return@LaunchedEffect
        }
        if (!animate) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.animateTo(
            1f,
            animationSpec = tween(
                durationMillis = SeatLayerMotionTokens.PRESS_SWEEP,
                easing = SEATLAYER_EASE_ENTER,
            ),
        )
    }
    return progress.value
}
