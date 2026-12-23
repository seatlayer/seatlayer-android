package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** How far the circle's press reaches past what is drawn. */
private const val DISC_REACH =
    (SeatLayerSizeTokens.MINIMUM_HIT_TARGET - SeatLayerSizeTokens.CART_BAR_DISC) / 2f

/**
 * The phone's foot, in both states of the sheet: what the buyer has to be told,
 * the cart's row and the by-line.
 *
 * The hairline above it appears only when there are tickets above it to separate.
 */
@Composable
internal fun PickerCartBarFoot(
    showHairline: Boolean,
    open: Boolean,
    asking: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    button: @Composable () -> Unit,
) {
    val hairline = LocalSeatLayerPickerScope.current.theme.divider
    // The row is a fixed band with a price in it, so it stops growing sooner
    // than the sheet above it.
    SeatLayerPickerTypeClamp(SeatLayerTypeTokens.SCALE_CLAMP_PEEK) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .drawBehind {
                    if (showHairline) {
                        drawLine(hairline, Offset(0f, 0f), Offset(size.width, 0f), 1f)
                    }
                }
                .padding(bottom = SeatLayerSizeTokens.FOOT_MIN_INSET.dp),
        ) {
            Column(Modifier.padding(horizontal = SeatLayerSizeTokens.CART_BAR_PAD_X.dp)) {
                val above = Modifier.padding(top = SeatLayerSizeTokens.CART_BAR_PAD_Y.dp)
                SeatLayerPickerLineNote(above)
                SeatLayerHoldLapseNotice(above)
                SeatLayerPickerActionError(above)
            }
            PickerCartBar(open = open, asking = asking, onToggle = onToggle, button = button)
            SeatLayerPickerAttribution(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = SeatLayerSizeTokens.FOOT_PAD_TOP.dp),
                compact = true,
            )
        }
    }
}

/**
 * The cart in one row: the circle that opens the list, what the cart holds and
 * what it comes to, and the way on.
 *
 * [button] stands at the end of the row where it takes less than half of it, as
 * the ready-made one does. A wider one, or an app's own that fills its width,
 * goes under the words.
 */
@Composable
internal fun PickerCartBar(
    open: Boolean,
    asking: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    button: @Composable () -> Unit,
) {
    val snapshot = LocalSeatLayerPickerScope.current.state.snapshot
    // The sale is over and no seat is held: the row says so, and a button that
    // could do nothing is not drawn.
    val closed = snapshot?.event?.salesClosed == true &&
        !snapshot.hold.active &&
        !pickerLineSpeaks()
    PickerCartBarLayout(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = (SeatLayerSizeTokens.CART_BAR_PAD_X - DISC_REACH).dp,
                end = SeatLayerSizeTokens.CART_BAR_PAD_X.dp,
                top = SeatLayerSizeTokens.CART_BAR_PAD_Y.dp,
            )
            .alpha(if (asking) SeatLayerOpacityTokens.CART_BAR_ASKING else 1f),
        words = {
            Row(
                modifier = Modifier.heightIn(min = SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (asking) {
                    // Its place is kept, so that nothing moves when the card goes.
                    Spacer(Modifier.size(SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp))
                } else {
                    PickerCartBarDisc(open = open, onToggle = onToggle)
                }
                Spacer(Modifier.width((SeatLayerSizeTokens.CART_BAR_GAP - DISC_REACH).dp))
                PickerCartBarWords(
                    closed = closed,
                    onPress = onToggle.takeUnless { asking },
                    modifier = Modifier.weight(1f),
                )
            }
        },
        button = {
            CompositionLocalProvider(LocalPickerCartBarRow provides true) {
                if (!closed) button()
            }
        },
    )
}

/** The words, and the button beside or under them as its own width allows. */
@Composable
private fun PickerCartBarLayout(
    words: @Composable () -> Unit,
    button: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        contents = listOf({ Box { words() } }, { Box { button() } }),
        modifier = modifier,
    ) { (wordsPart, buttonPart), constraints ->
        val reach = DISC_REACH.dp.roundToPx()
        val gap = SeatLayerSizeTokens.CART_BAR_GAP.dp.roundToPx()
        val inner = max(0, constraints.maxWidth - reach)
        val way = buttonPart.first().measure(Constraints(maxWidth = inner))
        val drawn = way.width > 0 && way.height > 0
        val most = (inner * SeatLayerSizeTokens.CART_BAR_BUTTON_MAX_SHARE).roundToInt() + 1
        val beside = drawn && way.width <= most
        val room = constraints.maxWidth - if (beside) way.width + gap else 0
        val said = wordsPart.first().measure(Constraints.fixedWidth(max(0, room)))
        val under = if (drawn && !beside) SeatLayerSizeTokens.CART_BAR_UNDER_GAP.dp.roundToPx() else 0
        val height = if (beside) max(said.height, way.height) else said.height + under + way.height
        layout(constraints.maxWidth, height) {
            if (beside) {
                said.placeRelative(0, (height - said.height) / 2)
                way.placeRelative(constraints.maxWidth - way.width, (height - way.height) / 2)
            } else {
                said.placeRelative(0, 0)
                way.placeRelative(reach, said.height + under)
            }
        }
    }
}

/**
 * The row's circle: the one named control that opens and closes the list.
 *
 * Its arrow points up while the list is shut and turns over when it opens, so
 * the state and the control that changes it are one thing.
 */
@Composable
private fun PickerCartBarDisc(open: Boolean, onToggle: () -> Unit) {
    val scope = LocalSeatLayerPickerScope.current
    val name = if (open) scope.strings.collapseCart else scope.strings.expandCart
    Box(
        modifier = Modifier
            .size(SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp)
            .clip(CircleShape)
            .clickable(onClickLabel = name, role = Role.Button, onClick = onToggle)
            .semantics {
                contentDescription = name
                // The platform says "expanded"/"collapsed" in the buyer's own
                // language, so the state needs no string of its own.
                if (open) {
                    collapse { onToggle(); true }
                } else {
                    expand { onToggle(); true }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(SeatLayerSizeTokens.CART_BAR_DISC.dp)
                .background(scope.theme.background, CircleShape)
                .border(1.dp, scope.theme.divider, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            SeatLayerPickerIcon(
                glyph = SeatLayerPickerGlyph.ChevronUp,
                color = scope.theme.text,
                modifier = Modifier
                    .size(SeatLayerSizeTokens.CART_BAR_CHEVRON.dp)
                    .rotate(if (open) HALF_TURN else 0f),
            )
        }
    }
}

private const val HALF_TURN = 180f

/**
 * The count and the total, and the names of the seats under them.
 *
 * "2 tickets" alone tells a buyer that they have bought something and not what.
 * A press opens the list as the circle does; a screen reader is given the circle
 * for it, and reads these as a line.
 */
@Composable
internal fun PickerCartBarWords(
    closed: Boolean,
    onPress: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    // Keyed on nothing, so that a row drawn again under a finger keeps the press.
    val currentOnPress by rememberUpdatedState(onPress)
    val summary = if (closed) {
        PickerCartSummary(scope.strings.salesClosed, total = "", seats = null, wraps = true)
    } else {
        pickerCartSummary()
    }
    BoxWithConstraints(
        modifier = modifier
            .pickerFlightTarget(LocalSeatLayerPickerFlight.current)
            .then(
                if (onPress == null) {
                    Modifier
                } else {
                    Modifier.pointerInput(Unit) { detectTapGestures { currentOnPress?.invoke() } }
                },
            )
            .heightIn(min = SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp)
            // Announced when the sentence changes, which it does with the cart.
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                contentDescription = summary.spoken
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        PickerCartBarLines(summary, room = maxWidth)
    }
}

@Composable
private fun PickerCartBarLines(summary: PickerCartSummary, room: Dp) {
    val scope = LocalSeatLayerPickerScope.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val base = LocalTextStyle.current.merge(
        TextStyle(letterSpacing = 0.sp, lineHeight = SeatLayerSizeTokens.CART_BAR_LINE_HEIGHT.sp),
    )
    val countStyle = base.copy(
        fontSize = SeatLayerTypeTokens.CART_BAR_COUNT_SIZE.sp,
        fontWeight = FontWeight(SeatLayerTypeTokens.CART_BAR_COUNT_WEIGHT),
    )
    val totalStyle = base.copy(
        fontSize = SeatLayerTypeTokens.CART_BAR_TOTAL_SIZE.sp,
        fontWeight = FontWeight(SeatLayerTypeTokens.CART_BAR_TOTAL_WEIGHT),
        fontFeatureSettings = "tnum",
    )
    val countWidth = measurer.widthOf(summary.count, countStyle, density)
    val totalWidth = measurer.widthOf(summary.total, totalStyle, density)
    val line = countWidth + SeatLayerSizeTokens.CART_BAR_TOTAL_GAP + totalWidth
    // A long count or a long total takes the names' line.
    val beside = summary.total.isEmpty() || line <= room.value

    val swell = pickerLandingSwell(summary.count + summary.total)
    val ink = lerp(scope.theme.text, scope.theme.accent, swell)
    // Never past the words' own room.
    val most = if (beside && line > 0f) max(1f, min(1f + CartSheetLiterals.SWELL_SCALE, room.value / line)) else 1f
    val start = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f else 0f
    val swelling = Modifier.graphicsLayer {
        val scale = 1f + (most - 1f) * swell
        scaleX = scale
        scaleY = scale
        transformOrigin = TransformOrigin(start, 0.5f)
    }
    val count: @Composable (Modifier) -> Unit = { modifier ->
        Text(
            text = summary.count,
            modifier = modifier,
            color = ink,
            maxLines = if (summary.wraps) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            style = countStyle,
        )
    }
    val total: @Composable (Modifier, TextStyle) -> Unit = { modifier, style ->
        Text(
            text = summary.total,
            modifier = modifier,
            color = ink,
            maxLines = 1,
            softWrap = false,
            style = style,
        )
    }
    Column {
        if (beside) {
            Row(swelling) {
                count(if (summary.total.isEmpty()) Modifier else Modifier.alignByBaseline())
                if (summary.total.isNotEmpty()) {
                    Spacer(Modifier.width(SeatLayerSizeTokens.CART_BAR_TOTAL_GAP.dp))
                    total(Modifier.alignByBaseline(), totalStyle)
                }
            }
            summary.seats?.let { seats ->
                Text(
                    text = seats,
                    color = scope.theme.mutedText,
                    fontSize = SeatLayerTypeTokens.CART_BAR_NAMES_SIZE.sp,
                    fontWeight = FontWeight(SeatLayerTypeTokens.CART_BAR_NAMES_WEIGHT),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = base,
                )
            }
        } else {
            count(Modifier)
            // A total is never cut: a longer one is drawn smaller.
            val fits = min(1f, room.value / totalWidth)
            total(Modifier, totalStyle.copy(fontSize = totalStyle.fontSize * fits))
        }
    }
}
