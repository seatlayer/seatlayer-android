package io.seatlayer.android.compose

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * How a card shares its height out between its parts, and its last row between its
 * buttons.
 */

/** How much of a card is the view on top of it. */
internal class PickerCardViewSize(
    /** How tall the view is where the card has room for all of it. */
    val height: Dp,
    /** The height past which a card with a view covers the seat it asks about. */
    val room: Dp,
    /** How far its frame is open: 1, and on the way to 0 once no picture comes. */
    val open: () -> Float,
    /** Whether it is worth its place at any height. A frame that folds is. */
    val folds: Boolean,
    /** Told the height the card had when there was no place for the view. */
    val onNoPlace: (Int) -> Unit,
)

/**
 * The view from the seat, what the card says and its buttons, from top to bottom, with
 * the way out over the top corner.
 *
 * The buttons always have their height, and the words theirs as long as there is room.
 * The view gives way first, down to the least it is worth showing at; where the words
 * would still have to scroll, the card goes without it. Only then do the words scroll.
 */
@Composable
internal fun PickerSeatCardColumn(
    view: (@Composable () -> Unit)?,
    size: PickerCardViewSize,
    close: @Composable () -> Unit,
    closeInset: Dp,
    foot: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    body: @Composable () -> Unit,
) {
    Layout(contents = listOf(view ?: {}, body, foot, close), modifier = modifier) { parts, constraints ->
        val (views, bodies, feet) = parts
        val width = constraints.maxWidth
        val room = constraints.maxHeight
        val across = Constraints.fixedWidth(width)
        val go = feet.first().measure(across)
        // Never taller than what the buttons leave, whether or not there is a view.
        val left = if (constraints.hasBoundedHeight) max(0, room - go.height) else room
        val words = bodies.first().measure(across.copy(maxHeight = left))
        val open = size.open()
        val whole = size.height.roundToPx()
        val over = min(room, if (size.room.value.isFinite()) size.room.roundToPx() else room) -
            go.height - words.height
        val least = if (size.folds || open < 1f) 0 else min(whole, VIEW_LEAST.roundToPx())
        val placed = views.isNotEmpty() && over >= least
        val tall = if (placed) min(over, (whole * open).roundToInt()) else 0
        val top = if (placed) views.first().measure(Constraints.fixed(width, tall)) else null
        if (views.isNotEmpty() && !placed && !size.folds) size.onNoPlace(room)
        val out = parts[CLOSE].first().measure(Constraints())
        layout(width, (tall + words.height + go.height).coerceIn(constraints.minHeight, constraints.maxHeight)) {
            top?.place(0, 0)
            words.place(0, tall)
            go.place(0, tall + words.height)
            val inset = closeInset.roundToPx()
            // At the end of the line: the left of a card that is read from right to left.
            out.placeRelative(width - inset - out.width, inset)
        }
    }
}

private val VIEW_LEAST: Dp = SeatLayerSizeTokens.CONFIRM_VIEW_MIN_HEIGHT.dp
private const val CLOSE = 3

/**
 * The card's last row: its [answer], and before it the way to [look] where no view
 * carries it.
 *
 * The two share the row in proportion to their words. Where they do not fit beside
 * each other each has a row of its own, the answer at the foot. No word is cut, and
 * none is drawn smaller. [labels] is every word the answer may show, and [receipt] the
 * one it shows under a tick: the row keeps its shape when one takes the place of
 * another.
 */
@Composable
internal fun PickerCardGo(
    look: PickerCardLook?,
    labels: List<String>,
    receipt: String?,
    modifier: Modifier = Modifier,
    answer: @Composable () -> Unit,
) {
    val strong = pickerCardButtonStyle(SeatLayerSizeTokens.CONFIRM_PRIMARY_FONT_SIZE, FontWeight.W700)
    val quiet = pickerCardButtonStyle(SeatLayerSizeTokens.CONFIRM_QUIET_FONT_SIZE)
    val measurer = rememberTextMeasurer()
    fun width(words: String, style: TextStyle): Int =
        measurer.measure(words, style, softWrap = false, maxLines = 1).size.width
    val words = labels.maxOf { width(it, strong) }
    val told = receipt?.let { width(it, strong) } ?: 0
    val looks = look?.let { width(it.label, quiet) } ?: 0
    val under = LocalPickerCardRoom.current?.foot ?: 0.dp
    Layout(
        contents = listOf(
            { if (look != null) PickerCardLookButton(look, onPicture = false) },
            answer,
        ),
        modifier = modifier.padding(
            start = SeatLayerSizeTokens.CONFIRM_BODY_PAD_X.dp,
            end = SeatLayerSizeTokens.CONFIRM_BODY_PAD_X.dp,
            top = SeatLayerSizeTokens.CONFIRM_ACTION_PAD_TOP.dp,
            bottom = max(SeatLayerSizeTokens.CONFIRM_ACTION_PAD_BOTTOM.dp, under + FOOT_AIR),
        ),
    ) { (others, answers), constraints ->
        val row = constraints.maxWidth
        val gap = SeatLayerSizeTokens.CONFIRM_ACTION_GAP.dp.roundToPx()
        val wants = max(words, told + PICKER_TICK_ROOM.roundToPx()) +
            2 * SeatLayerSizeTokens.CONFIRM_BODY_PAD_X.dp.roundToPx()
        val other = others.firstOrNull()
        val least = if (other == null) 0 else looks + (look?.chrome ?: 0f).dp.roundToPx()
        val spare = row - gap - wants - least
        if (other != null && spare >= 0) {
            val beside = other.measure(Constraints.fixedWidth(least + spare / 2))
            val go = answers.first().measure(Constraints.fixedWidth(row - gap - beside.width))
            val height = max(beside.height, go.height)
            layout(row, height) {
                beside.placeRelative(0, (height - beside.height) / 2)
                go.placeRelative(beside.width + gap, (height - go.height) / 2)
            }
        } else {
            val over = other?.measure(Constraints.fixedWidth(row))
            val go = answers.first().measure(Constraints.fixedWidth(row))
            val top = if (over == null) 0 else over.height + gap
            layout(row, top + go.height) {
                over?.place(0, 0)
                go.place(0, top)
            }
        }
    }
}

/** The air between the last button and the system's own bar under it. */
private val FOOT_AIR: Dp = 8.dp
