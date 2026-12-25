package io.seatlayer.android.compose

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/*
 * How a card over the map comes and goes: it fades, and moves a short way that is the
 * same however tall it is.
 */

/** The curves of what arrives, and of what leaves. */
internal val SEATLAYER_EASE_ENTER = CubicBezierEasing(
    SeatLayerCurveTokens.EASE_ENTER_X1,
    SeatLayerCurveTokens.EASE_ENTER_Y1,
    SeatLayerCurveTokens.EASE_ENTER_X2,
    SeatLayerCurveTokens.EASE_ENTER_Y2,
)
internal val SEATLAYER_EASE_EXIT = CubicBezierEasing(
    SeatLayerCurveTokens.EASE_EXIT_X1,
    SeatLayerCurveTokens.EASE_EXIT_Y1,
    SeatLayerCurveTokens.EASE_EXIT_X2,
    SeatLayerCurveTokens.EASE_EXIT_Y2,
)

/**
 * A card that is up, or on its way out.
 *
 * [ask] is what it is about. A card on its way out keeps what it said last, for the
 * picker may have moved on: [scope] is the picker as the card last knew it.
 */
internal class PickerCardStand<T : Any>(
    val ask: T,
    val scope: SeatLayerPickerScope,
    val leaving: Boolean,
    /** 0 before the card has come and once it has gone, 1 while it stands. */
    val shown: () -> Float,
)

/** The card about [ask], or null for none. It outlives [ask] by its way out. */
@Composable
internal fun <T : Any> rememberPickerCardStand(ask: T?): PickerCardStand<T>? {
    val scope = LocalSeatLayerPickerScope.current
    val still = pickerReducedMotion()
    val last = remember(scope.stateHolder) { PickerLastCard<T>() }
    val way = remember(scope.stateHolder) { Animatable(0f) }
    var gone by remember(scope.stateHolder) { mutableStateOf(true) }
    if (ask != null) {
        last.ask = ask
        last.scope = scope
    }
    LaunchedEffect(ask != null, still, scope.stateHolder) {
        if (ask != null) {
            gone = false
            if (still) {
                way.snapTo(1f)
            } else {
                way.animateTo(1f, tween(SeatLayerMotionTokens.CARD_ENTER, easing = SEATLAYER_EASE_ENTER))
            }
        } else {
            if (!still && !gone) {
                way.animateTo(0f, tween(SeatLayerMotionTokens.EXIT, easing = SEATLAYER_EASE_EXIT))
            }
            way.snapTo(0f)
            gone = true
        }
    }
    val leaving = ask == null
    if (leaving && (gone || still)) return null
    val about = last.ask ?: return null
    return PickerCardStand(
        ask = about,
        scope = last.scope ?: scope,
        leaving = leaving,
        shown = { if (still) 1f else way.value },
    )
}

private class PickerLastCard<T : Any> {
    var ask: T? = null
    var scope: SeatLayerPickerScope? = null
}

/** Draws [content] with the picker as this card knows it, anew for another [question]. */
@Composable
internal fun PickerCardStand<*>.Content(question: Any?, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalSeatLayerPickerScope provides scope) {
        key(question) { content() }
    }
}

/**
 * Fades everything in this with the card. It belongs on a box as large as the area the
 * card stands in: the fade is cut at the edges of its box, and the shadow is not in
 * the card's own.
 */
internal fun Modifier.pickerCardFades(card: PickerCardStand<*>): Modifier =
    graphicsLayer { alpha = card.shown() }

/** Moves the card itself its short way. One that leaves is no longer pressed, nor read out. */
internal fun Modifier.pickerCardRises(card: PickerCardStand<*>): Modifier = this
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            placeable.place(0, (TRAVEL.toPx() * (1f - card.shown())).roundToInt())
        }
    }
    .then(
        if (card.leaving) {
            Modifier.pickerSwallowTouches(true).clearAndSetSemantics { }
        } else {
            Modifier
        },
    )

private val TRAVEL: Dp = 14.dp
