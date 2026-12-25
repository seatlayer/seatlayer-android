package io.seatlayer.android.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** What the seat sees, for the top of its card. */
internal class PickerSeatSight(
    /** Where the picture comes from: another source is another picture. */
    val source: String,
    /** Fetches the picture, or has it drawn. Null is a seat without one. */
    val load: suspend () -> ImageBitmap?,
    /** Opens what the picture shows. Null is a busy picker. */
    val onOpen: (() -> Unit)?,
    /** How far the seat is from the stage, in metres, where the page says it. */
    val sightline: Double? = null,
)

/**
 * The view from the seat: the venue's own photograph, or the picture the page draws.
 *
 * The frame has its height from the start, so nothing under the buyer's thumb moves
 * when the picture lands. The whole of it is one button, with [look] on it.
 */
@Composable
internal fun PickerSeatCardView(
    sight: PickerSeatSight,
    question: PickerSeatQuestion,
    look: PickerCardLook?,
    modifier: Modifier = Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    val picture = question.pictures[sight.source]
    LaunchedEffect(question, sight.source) {
        if (sight.source in question.pictures) return@LaunchedEffect
        // Once the card is on the screen: a picture must not hold up the answer to
        // the buyer's tap.
        withFrameNanos { }
        when (val loaded = sight.load()) {
            null -> question.missed += sight.source
            else -> question.pictures[sight.source] = loaded
        }
    }
    val up by animateFloatAsState(
        targetValue = if (picture == null) 0f else 1f,
        animationSpec = if (pickerReducedMotion()) snap() else tween(SeatLayerMotionTokens.CROSSFADE),
        label = "seatlayer-seat-picture",
    )
    Box(
        modifier
            .testTag(PICKER_SEAT_VIEW_TAG)
            .fillMaxSize()
            .background(pickerQuietGround(scope.theme)),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .clickable(enabled = sight.onOpen != null, role = Role.Button) { sight.onOpen?.invoke() }
                .semantics { contentDescription = scope.strings.viewFromThisSeat },
        ) {
            if (picture != null) {
                Image(
                    bitmap = picture,
                    // The button around it says what it shows.
                    contentDescription = null,
                    modifier = Modifier
                        .testTag(PICKER_SEAT_PICTURE_TAG)
                        .fillMaxSize()
                        .graphicsLayer { alpha = up },
                    contentScale = ContentScale.Crop,
                )
            }
        }
        val inset = Modifier.padding(SeatLayerSizeTokens.CONFIRM_VIEW_INSET.dp)
        sight.sightline?.let { Sightline(it, inset.align(Alignment.TopStart)) }
        if (look != null) {
            PickerCardLookButton(look, onPicture = true, inset.align(Alignment.BottomEnd))
        }
    }
}

/** How far the seat is from the stage, on the venue's own photograph. */
@Composable
private fun Sightline(metres: Double, modifier: Modifier) {
    SeatLayerPickerText(
        LocalSeatLayerPickerScope.current.strings.sightline(seatLayerSightlineFigure(metres)),
        modifier = modifier
            .background(PICKER_PICTURE_PLATE, RoundedCornerShape(SeatLayerRadiusTokens.PILL.dp))
            .padding(
                horizontal = SeatLayerSizeTokens.CONFIRM_SIGHT_PAD_X.dp,
                vertical = SeatLayerSizeTokens.CONFIRM_SIGHT_PAD_Y.dp,
            ),
        maxLines = 1,
        softWrap = false,
        style = pickerCardButtonStyle(SeatLayerSizeTokens.CONFIRM_SIGHT_FONT, FontWeight.W700)
            .copy(color = PICKER_PLATE_INK),
    )
}

/**
 * The metre figure as the page rounded it: `7` rather than `7.0`, `7.4` unchanged.
 */
internal fun seatLayerSightlineFigure(metres: Double): String =
    if (metres == Math.rint(metres)) metres.toLong().toString() else metres.toString()

internal const val PICKER_SEAT_VIEW_TAG = "seatlayer-seat-view"
internal const val PICKER_SEAT_PICTURE_TAG = "seatlayer-seat-picture"
