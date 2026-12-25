package io.seatlayer.android.compose

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * The card's one filled button.
 *
 * It stands still until it is pressed. Then its own ink fills it from the start under
 * a tick that is being drawn: the ticket is in the cart already, so this is a receipt
 * and no progress bar. A [quiet] one is drawn without the accent: taking a seat back
 * is nothing the card recommends.
 */
@Composable
internal fun PickerSeatCardPrimary(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    answered: Boolean = false,
    quiet: Boolean = false,
) {
    val scope = LocalSeatLayerPickerScope.current
    val ground = if (quiet) pickerQuietGround(scope.theme) else scope.theme.accent
    val ink = if (quiet) scope.theme.text else scope.theme.onAccent
    val still = pickerReducedMotion()
    val press = remember { Animatable(0f) }
    LaunchedEffect(answered, still) {
        when {
            !answered -> press.snapTo(0f)
            still -> press.snapTo(1f)
            else -> press.animateTo(
                1f,
                tween(SeatLayerMotionTokens.PRESS_SWEEP, easing = SEATLAYER_EASE_ENTER),
            )
        }
    }
    val arrival = remember { FocusRequester() }
    // Under a finger a button takes no focus, so a target around it holds the place
    // for a keyboard or a switch that comes later.
    val input = LocalInputModeManager.current
    val holder = remember {
        if (input.inputMode == InputMode.Touch) Modifier.focusable() else Modifier
    }
    // A keyboard and a switch land on the answer the card is there to collect. A card
    // that is not attached yet has nothing to focus.
    LaunchedEffect(Unit) { runCatching { arrival.requestFocus() } }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(scope.styles.radiusOr(SeatLayerRadiusTokens.CONFIRM_PRIMARY.dp)))
            .background(ground)
            .drawBehind { drawPress(press.value, ink) }
            .focusRequester(arrival)
            .then(holder)
            .clickable(enabled = !answered, role = Role.Button, onClick = onClick)
            .heightIn(min = SeatLayerSizeTokens.CONFIRM_ACTION_HEIGHT.dp)
            .padding(horizontal = SeatLayerSizeTokens.CONFIRM_BODY_PAD_X.dp, vertical = PAD_Y),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (answered) {
                Spacer(Modifier.size(TICK).drawBehind { drawTick(press.value, ink) })
                Spacer(Modifier.size(TICK_GAP))
            }
            SeatLayerPickerText(
                label,
                style = pickerCardButtonStyle(
                    SeatLayerSizeTokens.CONFIRM_PRIMARY_FONT_SIZE,
                    FontWeight.W700,
                ).copy(color = ink, textAlign = TextAlign.Center),
            )
        }
    }
}

/** The press, [far] across the button from where its words begin. */
private fun DrawScope.drawPress(far: Float, ink: Color) {
    if (far <= 0f) return
    val width = size.width * far
    val start = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
    drawRect(ink.copy(alpha = PRESS_INK), Offset(start, 0f), Size(width, size.height))
}

/** A tick, drawn as far as [drawn] in one stroke. */
private fun DrawScope.drawTick(drawn: Float, ink: Color) {
    val unit = size.width / 24f
    val from = Offset(4f, 12f) * unit
    val foot = Offset(9f, 17f) * unit
    val top = Offset(20f, 6f) * unit
    val down = (foot - from).getDistance()
    val up = (top - foot).getDistance()
    val far = (down + up) * drawn
    val width = TICK_WIDTH * unit
    if (far <= 0f) return
    drawLine(ink, from, from + (foot - from) * (far / down).coerceAtMost(1f), width, StrokeCap.Round)
    if (far > down) drawLine(ink, foot, foot + (top - foot) * ((far - down) / up), width, StrokeCap.Round)
}

/** What the tick takes beside the word: itself, and the gap after it. */
internal val PICKER_TICK_ROOM: Dp get() = TICK + TICK_GAP

private val TICK = 16.dp
private val TICK_GAP = 7.dp
private const val TICK_WIDTH = 2.8f
private val PAD_Y = 8.dp
private const val PRESS_INK = 0.2f
