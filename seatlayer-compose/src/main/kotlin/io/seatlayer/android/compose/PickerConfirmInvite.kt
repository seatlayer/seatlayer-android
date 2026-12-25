package io.seatlayer.android.compose

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/*
 * How the primary answer asks for a press: a light crosses it once, then a ring
 * around it breathes until the buyer touches the card.
 */

/** How far the ring reaches past the button's own edge. */
private val INVITE_RING: Dp = 6.dp

/** How deep the ring's colour goes, at the top of a breath. */
private const val INVITE_RING_INK = 0.35f

/** How deep the light goes. */
private const val INVITE_LIGHT_INK = 0.24f

/** The curve of each half of a breath. */
private val EASE_BREATH = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)

/**
 * Where the invitation stands. Both values are read while drawing and nowhere
 * else, so a frame of it is a repaint and composes nothing.
 */
@Stable
internal class SeatLayerInvite {
    /** How far the light has crossed: 0 before it, 1 after it. */
    internal val light = Animatable(0f)

    /** 0 at rest, 1 at the top of a breath. */
    internal val breath = Animatable(0f)
}

/** The invitation, running while [inviting] and at rest from the moment it ends. */
@Composable
internal fun rememberSeatLayerInvite(inviting: Boolean): SeatLayerInvite {
    val invite = remember { SeatLayerInvite() }
    LaunchedEffect(invite, inviting) {
        invite.light.snapTo(0f)
        invite.breath.snapTo(0f)
        if (!inviting) return@LaunchedEffect
        launch {
            invite.light.animateTo(
                1f,
                tween(
                    durationMillis = SeatLayerMotionTokens.INVITE_SWEEP,
                    delayMillis = SeatLayerMotionTokens.INVITE_DELAY,
                    easing = SEATLAYER_EASE_ENTER,
                ),
            )
        }
        launch {
            invite.breath.animateTo(
                1f,
                infiniteRepeatable(
                    animation = tween(
                        durationMillis = SeatLayerMotionTokens.INVITE_BREATHE / 2,
                        easing = EASE_BREATH,
                    ),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset(SeatLayerMotionTokens.INVITE_BREATHE_DELAY),
                ),
            )
        }
    }
    return invite
}

/** The breath, in a ring of the button's own [color] around it. */
internal fun Modifier.seatLayerInviteRing(invite: SeatLayerInvite, color: Color): Modifier =
    drawBehind { drawInviteRing(invite.breath.value, color) }

/** The light in the button's own [ink]; it stands behind the words. */
internal fun Modifier.seatLayerInviteLight(invite: SeatLayerInvite, ink: Color): Modifier =
    drawBehind { drawInviteLight(invite.light.value, ink) }

/** The ring keeps its size and fades in and out; the button inside it stands still. */
internal fun DrawScope.drawInviteRing(breath: Float, color: Color) {
    if (breath <= 0f) return
    val ring = INVITE_RING.toPx()
    drawRoundRect(
        color = color.copy(alpha = INVITE_RING_INK * breath),
        topLeft = Offset(-ring / 2, -ring / 2),
        size = Size(size.width + ring, size.height + ring),
        cornerRadius = CornerRadius(SeatLayerRadiusTokens.BUTTON.dp.toPx() + ring / 2),
        style = Stroke(ring),
    )
}

/**
 * A soft band as wide as the button. It comes in at one end and goes out at the
 * other, and is drawn only on its way.
 */
internal fun DrawScope.drawInviteLight(crossed: Float, ink: Color) {
    if (crossed <= 0f || crossed >= 1f) return
    val clear = ink.copy(alpha = 0f)
    val light = ink.copy(alpha = INVITE_LIGHT_INK)
    val start = size.width * (2f * crossed - 1f)
    drawRect(
        Brush.horizontalGradient(
            0f to clear,
            0.32f to light,
            0.68f to light,
            1f to clear,
            startX = start,
            endX = start + size.width,
        ),
    )
}
