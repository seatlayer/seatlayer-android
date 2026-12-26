package io.seatlayer.android.compose

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.seatlayer.android.SeatLayerConnectionShown
import kotlinx.coroutines.delay

/**
 * The connection status: "You’re offline", "Updating…" and "Back online".
 *
 * Draws what `SeatLayerPickerController.connectionShown` says, and nothing on a
 * page that does not report its connection. It takes no touches: the map under
 * it still pans and zooms. The ready-made picker puts it on the map's top line;
 * a layout of your own puts it where it likes.
 */
@Composable
public fun SeatLayerPickerConnectionStatus(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    val shown by scope.controller.connectionShown.collectAsStateWithLifecycle()
    // What is drawn: the last thing said, kept while the status fades out.
    var drawn by remember(scope.stateHolder) { mutableStateOf(shown) }
    if (shown != SeatLayerConnectionShown.None && drawn != shown) drawn = shown
    val reduced = pickerReducedMotion()
    val presence by animateFloatAsState(
        targetValue = if (shown == SeatLayerConnectionShown.None) 0f else 1f,
        animationSpec = tween(
            // Reduced motion keeps a short fade: a status that blinks in and out
            // is harder to notice than one that fades.
            if (reduced) SeatLayerMotionTokens.CROSSFADE else SeatLayerMotionTokens.CONNECTION_IN,
            easing = CONNECTION_EASING,
        ),
        label = "connectionStatus",
    )
    // Gone once it has faded out, so nothing is left for a screen reader.
    if (shown == SeatLayerConnectionShown.None && presence == 0f) return
    if (drawn == SeatLayerConnectionShown.None) return

    val held = drawn == SeatLayerConnectionShown.Offline && pickerHeldWithTimeLeft()
    ConnectionCard(
        shown = drawn,
        line = if (held) scope.strings.stillHeld else null,
        reduced = reduced,
        modifier = modifier.graphicsLayer {
            alpha = presence
            if (!reduced) {
                translationY = (1f - presence) *
                    SeatLayerSizeTokens.CONNECTION_STATUS_RISE.dp.toPx()
            }
        },
    )
}

/**
 * Whether a hold the server confirmed still has time on its clock. From 0:00 the
 * seats are not known to be held until the server has said so.
 */
@Composable
private fun pickerHeldWithTimeLeft(): Boolean {
    val hold = LocalSeatLayerPickerScope.current.state.snapshot?.hold
    val expiresAt = hold?.expiresAt?.takeIf { hold.active }?.let(::seatLayerNormalizeEpochMillis)
    val now = LocalSeatLayerPickerClock.current
    var held by remember(expiresAt) { mutableStateOf(expiresAt != null && expiresAt > now()) }
    LaunchedEffect(expiresAt) {
        while (expiresAt != null && held) {
            delay(HELD_CHECK_MILLIS)
            held = expiresAt > now()
        }
    }
    return held
}

@Composable
private fun ConnectionCard(
    shown: SeatLayerConnectionShown,
    line: String?,
    reduced: Boolean,
    modifier: Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    val theme = scope.theme
    val title = when (shown) {
        SeatLayerConnectionShown.Offline -> scope.strings.offline
        SeatLayerConnectionShown.Back -> scope.strings.backOnline
        else -> scope.strings.updating
    }
    val shape = RoundedCornerShape(
        if (line == null) {
            SeatLayerRadiusTokens.PILL.dp
        } else {
            SeatLayerRadiusTokens.CONNECTION_STATUS_TWO_LINES.dp
        },
    )
    // The sign grows with the words, to where the sheet's words stop.
    val signSize = (
        SeatLayerSizeTokens.CONNECTION_STATUS_SIGN *
            LocalDensity.current.fontScale.coerceAtMost(SeatLayerTypeTokens.SCALE_CLAMP_SHEET)
        ).dp
    Row(
        modifier = modifier
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(title, line).joinToString(" ")
                // An outage and its end are news; "Updating…" is not.
                if (shown != SeatLayerConnectionShown.Updating) {
                    liveRegion = LiveRegionMode.Polite
                }
            }
            .shadow(CONNECTION_SHADOW, shape)
            .background(if (theme.isDark()) theme.surface else theme.background, shape)
            .border(1.dp, theme.divider, shape)
            .heightIn(
                min = if (line == null) {
                    SeatLayerSizeTokens.CONNECTION_STATUS_HEIGHT.dp
                } else {
                    SeatLayerSizeTokens.CONNECTION_STATUS_TWO_LINE_HEIGHT.dp
                },
            )
            .padding(
                start = SeatLayerSizeTokens.CONNECTION_STATUS_PAD_START.dp,
                end = SeatLayerSizeTokens.CONNECTION_STATUS_PAD_END.dp,
                top = CONNECTION_PAD_Y,
                bottom = CONNECTION_PAD_Y,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PickerConnectionSign(
            shown = shown,
            color = pickerConnectionSignColor(shown, theme),
            turns = !reduced,
            modifier = Modifier.size(signSize),
        )
        Spacer(Modifier.width(SeatLayerSizeTokens.CONNECTION_STATUS_SIGN_GAP.dp))
        Crossfade(
            targetState = title to line,
            animationSpec = tween(
                if (reduced) {
                    SeatLayerMotionTokens.CROSSFADE
                } else {
                    SeatLayerMotionTokens.CONNECTION_WORDS
                },
            ),
            label = "connectionWords",
        ) { (words, second) ->
            Column {
                Text(
                    words,
                    color = theme.text,
                    fontSize = SeatLayerSizeTokens.CONNECTION_STATUS_TITLE_FONT.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 1.3.em,
                    fontFamily = theme.fontFamily,
                )
                if (second != null) {
                    Text(
                        second,
                        color = theme.mutedText,
                        fontSize = SeatLayerSizeTokens.CONNECTION_STATUS_LINE_FONT.sp,
                        lineHeight = 1.35.em,
                        fontFamily = theme.fontFamily,
                    )
                }
            }
        }
    }
}

/** What else stands on the map's top line, as measured, in pixels. */
@Stable
internal class PickerMapTopLine {
    /** Taken at the start: the test chip and the map's margin before it. */
    var start: Int by mutableIntStateOf(0)

    /** Taken at the end: the Map/3D control and the map's margin after it. */
    var end: Int by mutableIntStateOf(0)

    /** Where the row under the line starts. */
    var below: Int by mutableIntStateOf(0)
}

/**
 * Keeps the test chip clear of the Map/3D control. On a map too narrow for the two
 * side by side the chip goes under the control. Stands outside the chip's own margin.
 */
internal fun Modifier.pickerClearOfSwitch(line: PickerMapTopLine): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val gap = SeatLayerSizeTokens.MAP_ANCHOR_GAP.dp.roundToPx()
    val beside = line.end == 0 || placeable.width + gap + line.end <= constraints.maxWidth
    // The chip's margin from the map's top is the air under the control here.
    val down = if (beside) 0 else SeatLayerSizeTokens.MAP_CONTROL_SIZE.dp.roundToPx() + gap
    layout(placeable.width, placeable.height + down) { placeable.placeRelative(0, down) }
}

/**
 * The status on the map's top line: as wide as its words, between what stands at
 * the line's two ends. Where the words do not fit there on one line each, it goes
 * under the line, no higher than [under], and takes the map's whole width.
 */
@Composable
internal fun PickerConnectionStatusOnMap(
    line: PickerMapTopLine,
    modifier: Modifier = Modifier,
    startTaken: Boolean = false,
    under: androidx.compose.ui.unit.Dp = 0.dp,
    maxWidth: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Unspecified,
) {
    Layout(
        content = { SeatLayerPickerConnectionStatus() },
        modifier = modifier.fillMaxSize(),
    ) { measurables, constraints ->
        val inset = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp.roundToPx()
        val gap = SeatLayerSizeTokens.MAP_ANCHOR_GAP.dp.roundToPx()
        val end = if (line.end > 0) {
            line.end + SeatLayerSizeTokens.CONNECTION_STATUS_SWITCH_GAP.dp.roundToPx()
        } else {
            inset
        }
        val start = if (line.start > 0) line.start + gap else inset
        val widest = if (maxWidth.value.isNaN()) constraints.maxWidth else maxWidth.roundToPx()
        val room = minOf(constraints.maxWidth - start - end, widest)
        val measurable = measurables.firstOrNull()
        val beside = !startTaken && measurable != null &&
            measurable.maxIntrinsicWidth(Constraints.Infinity) <= room
        val across = (constraints.maxWidth - 2 * inset).coerceAtLeast(0)
        val placeable = measurable?.measure(
            if (beside) Constraints(maxWidth = room) else Constraints(across, across),
        )
        // On the middle of the line, which the Map/3D control gives its height.
        val control = if (line.end > 0) SeatLayerSizeTokens.MAP_CONTROL_SIZE.dp.roundToPx() else 0
        val down = maxOf(0, control - (placeable?.height ?: 0)) / 2
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable?.placeRelative(
                x = if (beside) start else inset,
                y = if (beside) {
                    inset + down
                } else {
                    maxOf(maxOf(line.below, under.roundToPx()) + gap, inset)
                },
            )
        }
    }
}

/**
 * The sign's colour: amber when lost, green when back, the quiet text colour
 * while trying. Never the event's accent.
 */
internal fun pickerConnectionSignColor(
    shown: SeatLayerConnectionShown,
    theme: SeatLayerPickerTheme,
): Color {
    val dark = theme.isDark()
    return when (shown) {
        SeatLayerConnectionShown.Offline -> Color(
            if (dark) SeatLayerDarkTokens.CONNECTION_LOST else SeatLayerLightTokens.CONNECTION_LOST,
        )
        SeatLayerConnectionShown.Back -> Color(
            if (dark) SeatLayerDarkTokens.CONNECTION_BACK else SeatLayerLightTokens.CONNECTION_BACK,
        )
        else -> theme.mutedText
    }
}

private fun SeatLayerPickerTheme.isDark(): Boolean =
    background.luminance() < CONNECTION_DARK_LUMINANCE

/**
 * The three signs differ in shape as well as colour: a crossed-out wifi sign, a
 * turning ring, a tick.
 */
@Composable
internal fun PickerConnectionSign(
    shown: SeatLayerConnectionShown,
    color: Color,
    modifier: Modifier = Modifier,
    turns: Boolean = true,
) {
    val angle = if (shown == SeatLayerConnectionShown.Updating && turns) {
        rememberInfiniteTransition(label = "connectionRing").animateFloat(
            initialValue = 0f,
            targetValue = FULL_TURN,
            animationSpec = infiniteRepeatable(
                tween(SeatLayerMotionTokens.CONNECTION_RING, easing = LinearEasing),
            ),
            label = "connectionRingAngle",
        )
    } else {
        null
    }
    Canvas(modifier.graphicsLayer { rotationZ = angle?.value ?: 0f }) {
        // Drawn on a grid of 24.
        scale(size.minDimension / SIGN_GRID, pivot = Offset.Zero) {
            when (shown) {
                SeatLayerConnectionShown.Updating -> drawRing(color)
                SeatLayerConnectionShown.Back -> drawPath(TICK, color, style = signStroke(2.6f))
                else -> drawLostLine(color)
            }
        }
    }
}

private fun signStroke(width: Float) =
    Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.drawRing(color: Color) {
    val corner = Offset(3.5f, 3.5f)
    val box = Size(17f, 17f)
    drawArc(
        color.copy(alpha = color.alpha * 0.22f), 0f, FULL_TURN, false, corner, box,
        style = Stroke(2.6f),
    )
    drawArc(color, -90f, 109f, false, corner, box, style = signStroke(2.6f))
}

private fun DrawScope.drawLostLine(color: Color) {
    drawCircle(color, radius = 1.25f, center = Offset(12f, 19.6f))
    drawPath(LOST_WAVES, color, style = signStroke(2.1f))
    drawLine(color, Offset(3f, 3f), Offset(21f, 21f), strokeWidth = 2.1f, cap = StrokeCap.Round)
}

private val TICK = Path().apply {
    moveTo(5f, 12.6f)
    lineTo(9.8f, 17.2f)
    lineTo(19f, 7.4f)
}

/** Three waves around the dot at 12, 19.6, the outer two broken by the line. */
private val LOST_WAVES = Path().apply {
    wave(radius = 5f, centreY = 20f, from = 225.6f, sweep = 88.8f)
    wave(radius = 10f, centreY = 20f, from = 225.6f, sweep = 33.9f)
    wave(radius = 10f, centreY = 20f, from = 314.4f, sweep = -14.4f)
    wave(radius = 15f, centreY = 20f, from = 228.2f, sweep = 18.7f)
    wave(radius = 15f, centreY = 20f, from = 311.8f, sweep = -46.8f)
}

private fun Path.wave(radius: Float, centreY: Float, from: Float, sweep: Float) =
    arcTo(Rect(Offset(12f, centreY), radius), from, sweep, forceMoveTo = true)

private val CONNECTION_EASING = CubicBezierEasing(
    SeatLayerCurveTokens.EASE_ENTER_X1,
    SeatLayerCurveTokens.EASE_ENTER_Y1,
    SeatLayerCurveTokens.EASE_ENTER_X2,
    SeatLayerCurveTokens.EASE_ENTER_Y2,
)
private val CONNECTION_PAD_Y = 6.dp

/** The map discs' own shadow, so the status stands at their height. */
private val CONNECTION_SHADOW = 3.dp
private const val CONNECTION_DARK_LUMINANCE = 0.35f
private const val HELD_CHECK_MILLIS = 500L
private const val FULL_TURN = 360f
private const val SIGN_GRID = 24f

/** The widest the status is drawn on a wide map. */
internal const val CONNECTION_STATUS_WIDE_MAX: Float = 360f
