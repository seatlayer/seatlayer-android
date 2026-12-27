package io.seatlayer.android.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

/** What a card has to say, in the order it is drawn. */
internal class PickerCardContent(
    /** The first lines. They are told whether the way out stands beside them. */
    val head: @Composable (besideClose: Boolean) -> Unit,
    /** What stands under them, from top to bottom. */
    val parts: List<@Composable () -> Unit>,
    /** The card's own button. */
    val answer: @Composable () -> Unit,
    /** Every word [answer] may show before it is given. */
    val labels: List<String>,
    /** What [answer] says once it is given, under a tick. */
    val receipt: String? = null,
    /** The way to look first: on the view, or beside [answer] without one. */
    val look: PickerCardLook? = null,
    /** A second answer beside [answer], where there is one. */
    val other: PickerCardLook? = null,
    /** The view from the seat, which is given what stands on it. Null is a card without one. */
    val view: (@Composable (look: PickerCardLook?) -> Unit)? = null,
    /** How tall [view] is where there is room for all of it. */
    val viewHeight: Dp = SeatLayerSizeTokens.CONFIRM_PHOTO_HEIGHT.dp,
    /** Whether the seat is on the map behind the card, and has to stay in sight. */
    val overMap: Boolean = false,
)

/**
 * The face of a card: the view on top, the words, the buttons, and the way out.
 *
 * [ground] is the card's own colour, into which a list of words fades that goes on.
 */
@Composable
internal fun PickerCardFace(
    content: PickerCardContent,
    ground: Color,
    onClose: (() -> Unit)?,
) {
    val room = LocalPickerCardRoom.current
    // The height in which the view had no place beside the words. In a greater one it
    // is tried again.
    var noPlaceIn by remember { mutableStateOf<Int?>(null) }
    var height by remember { mutableStateOf<Int?>(null) }
    val squeezed by remember {
        derivedStateOf {
            val least = noPlaceIn
            val now = height
            least != null && now != null && now <= least
        }
    }
    val view = content.view.takeUnless { squeezed }
    val up = view != null
    // The frame of a picture that does not come folds. One that has no room is gone at
    // once: the card has only just been measured.
    val open = animateFloatAsState(
        targetValue = if (up) 1f else 0f,
        animationSpec = if (squeezed || pickerReducedMotion()) {
            snap()
        } else {
            tween(SeatLayerMotionTokens.THUMB_OUT, easing = SEATLAYER_EASE_EXIT)
        },
        label = "seatlayer-seat-view",
    )
    val folding by remember { derivedStateOf { open.value > 0f } }
    val last = remember { PickerLastView() }
    if (view != null) last.view = view
    val drawn = view ?: last.view.takeIf { folding && !squeezed }
    PickerSeatCardColumn(
        view = drawn?.let { frame -> { frame(content.look.takeIf { up }) } },
        size = PickerCardViewSize(
            height = content.viewHeight,
            room = room?.withView?.takeIf { content.overMap } ?: Dp.Infinity,
            open = { open.value },
            folds = !up,
            onNoPlace = { noPlaceIn = it },
        ),
        close = {
            PickerCardClose(
                name = LocalSeatLayerPickerScope.current.strings.cancel,
                onPicture = up,
                onClick = onClose,
            )
        },
        closeInset = if (up) SeatLayerSizeTokens.CONFIRM_VIEW_INSET.dp else BARE_CLOSE_INSET,
        foot = {
            PickerCardGo(
                look = content.other ?: content.look.takeUnless { up },
                labels = content.labels,
                receipt = content.receipt,
                answer = content.answer,
            )
        },
        modifier = Modifier.layout { measurable, constraints ->
            if (constraints.hasBoundedHeight) height = constraints.maxHeight
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        },
    ) {
        PickerCardScroll(rememberScrollState(), ground) {
            Column(
                Modifier.layout { measurable, constraints ->
                    // Under a view the words begin a little nearer to it than to the
                    // edge of a card without one. The two meet while a frame folds.
                    val side = SeatLayerSizeTokens.CONFIRM_BODY_PAD_X.dp.roundToPx()
                    val bare = SeatLayerSizeTokens.CONFIRM_BODY_PAD_TOP_BARE
                    val top = (bare - open.value * (bare - SeatLayerSizeTokens.CONFIRM_BODY_PAD_TOP))
                        .dp.toPx().roundToInt()
                    val foot = SeatLayerSizeTokens.CONFIRM_BODY_PAD_BOTTOM.dp.roundToPx()
                    val across = max(0, constraints.maxWidth - 2 * side)
                    val placeable = measurable.measure(
                        constraints.copy(minWidth = across, maxWidth = across),
                    )
                    layout(constraints.maxWidth, placeable.height + top + foot) {
                        placeable.place(side, top)
                    }
                },
                verticalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.CONFIRM_BODY_GAP.dp),
            ) {
                content.head(!up)
                content.parts.forEach { part -> part() }
            }
        }
    }
}

/** The last view a card had, which is drawn while its frame folds. */
private class PickerLastView {
    var view: (@Composable (look: PickerCardLook?) -> Unit)? = null
}

/** How far the way out stands from the edges of a card without a view. */
private val BARE_CLOSE_INSET: Dp = 4.dp
