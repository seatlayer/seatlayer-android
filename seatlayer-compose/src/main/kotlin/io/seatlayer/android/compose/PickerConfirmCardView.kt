package io.seatlayer.android.compose

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.seatlayer.android.SeatLayerPickerSeatViewThumbnail
import io.seatlayer.android.seatStill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * What the seat sees, at the top of its card in 3D.
 *
 * Over the map the card carries the photograph as a strip under the seat's name.
 * In 3D the question is "how is it from there", so the view comes first and takes
 * the card's whole width.
 */

/** What a card knows of the view from its seat, for as long as it asks about that seat. */
@Stable
internal class SeatLayerCardView {
    /** The picture, from the moment it is there. */
    var picture: ImageBitmap? by mutableStateOf(null)

    /** Whether the page had no picture of its own to give. */
    var missed: Boolean by mutableStateOf(false)

    /** Whether the card has room for a view at all. */
    var fits: Boolean by mutableStateOf(true)
}

/**
 * The view from the seat [seatId], and the nothing it leaves behind, as one
 * animated slot.
 *
 * It is the venue's own [photograph], or without one the picture the open 3D view
 * draws. What comes of it stands in [view], which is the card's: a buyer back from
 * the seat finds the picture there at once, and [shown] turns false where there is
 * none. [short] is a card with ticket types to show, and a null [onPress] is a busy
 * picker.
 */
@Composable
internal fun SeatLayerSeatViewSlot(
    seatId: String,
    view: SeatLayerCardView,
    shown: Boolean,
    photograph: SeatLayerPickerSeatViewThumbnail?,
    onPhotographMissed: () -> Unit,
    short: Boolean,
    onPress: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val controller = LocalSeatLayerPickerScope.current.controller
    val loader = rememberSeatLayerBuyerAssetLoader()
    val reference = photograph?.reference

    LaunchedEffect(view, shown, reference) {
        if (!shown || view.picture != null) return@LaunchedEffect
        // Once the card is on the screen: drawing the picture must not hold up the
        // answer to the buyer's tap.
        withFrameNanos { }
        val bytes = if (reference != null) loader.load(reference) else controller.seatStill(seatId)
        val picture = withContext(Dispatchers.Default) { bytes?.let(::seatLayerDecodeImage) }
        when {
            picture != null -> view.picture = picture
            reference == null -> view.missed = true
            else -> {
                // As in the photo strip: the next card of this seat tries again.
                loader.evict(reference)
                onPhotographMissed()
            }
        }
    }

    val collapse = if (pickerReducedMotion()) 0 else SeatLayerMotionTokens.THUMB_OUT
    Box(modifier.onlyWithRoom(short) { view.fits = it }) {
        AnimatedVisibility(
            visible = shown,
            enter = expandVertically(tween(collapse)) + fadeIn(tween(collapse)),
            exit = shrinkVertically(tween(collapse)) + fadeOut(tween(collapse)),
        ) {
            SeatLayerSeatView(view.picture, short, onPress)
        }
    }
}

/**
 * The view, edge to edge inside the card's own corners. The whole of it is one
 * button, and the pill on it says what a press does.
 *
 * The frame has its height from the start, so nothing under the buyer's thumb moves
 * when the [picture] lands.
 */
@Composable
private fun SeatLayerSeatView(picture: ImageBitmap?, short: Boolean, onPress: (() -> Unit)?) {
    val strings = LocalSeatLayerPickerScope.current.strings
    val screen = LocalConfiguration.current.screenHeightDp.dp
    val drawn by animateFloatAsState(
        targetValue = if (picture == null) 0f else 1f,
        animationSpec = tween(if (pickerReducedMotion()) 0 else SeatLayerMotionTokens.CROSSFADE),
        label = "seatlayer-seat-view",
    )
    Box(
        Modifier
            .testTag(PICKER_SEAT_VIEW_TAG)
            .seatViewFrame(tallest = screen * VIEW_SHARE, short = short)
            .background(seatLayerViewGround())
            .semantics { contentDescription = strings.viewFromThisSeat }
            .clickable(enabled = onPress != null, role = Role.Button) { onPress?.invoke() },
    ) {
        if (picture != null) {
            Image(
                bitmap = picture,
                contentDescription = null,
                modifier = Modifier
                    .testTag(PICKER_SEAT_PICTURE_TAG)
                    .fillMaxSize()
                    .graphicsLayer { alpha = drawn },
                contentScale = ContentScale.Crop,
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = VIEW_PILL_INSET, bottom = VIEW_PILL_INSET)
                .clearAndSetSemantics { }
                .background(
                    ConfirmPhotoLiterals.plate(),
                    RoundedCornerShape(SeatLayerRadiusTokens.PILL.dp),
                )
                .heightIn(min = SeatLayerSizeTokens.CONFIRM_PILL_HEIGHT.dp),
            propagateMinConstraints = true,
        ) {
            SeatLayerPhotoPillFace(SeatLayerPickerGlyph.Eye, strings.viewFromHere)
        }
    }
}

/**
 * Gives the view no height where the seat's name and the answers need all the room
 * the card has, and tells the card with [onFits], whose own way to look then stays.
 *
 * The view is the first of the card's parts, so the height it may take is the room
 * of the whole card.
 */
private fun Modifier.onlyWithRoom(short: Boolean, onFits: (Boolean) -> Unit): Modifier =
    layout { measurable, constraints ->
        val rest = if (short) VIEW_REST + VIEW_REST_TYPES else VIEW_REST
        val fits = constraints.maxHeight >= (VIEW_SHORT + rest * fontScale).roundToPx()
        onFits(fits)
        val placeable = measurable.measure(constraints)
        layout(placeable.width, if (fits) placeable.height else 0) {
            if (fits) placeable.place(0, 0)
        }
    }

/**
 * The card's whole width at 16:9, never over [tallest]. Lower where the card has
 * ticket types to show ([short]) or little room.
 */
private fun Modifier.seatViewFrame(tallest: Dp, short: Boolean): Modifier =
    layout { measurable, constraints ->
        val low = short || constraints.maxHeight < VIEW_FULL_ROOM.roundToPx()
        val height = minOf(
            constraints.maxWidth * 9 / 16,
            (if (low) VIEW_SHORT else tallest).roundToPx(),
            constraints.maxHeight,
        )
        val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, height))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

/** Finds the view's frame, and the picture in it, in a test. */
internal const val PICKER_SEAT_VIEW_TAG: String = "seatlayer-seat-view"
internal const val PICKER_SEAT_PICTURE_TAG: String = "seatlayer-seat-picture"

/** The most of the screen's height the view takes. */
private const val VIEW_SHARE = 0.22f

/** The view's height where the card needs the room for something else. */
private val VIEW_SHORT: Dp = 84.dp

/** Under this much room for the card, the view takes [VIEW_SHORT] of it. */
private val VIEW_FULL_ROOM: Dp = 300.dp

/** What the seat's name and the answers take under the view, and one ticket type more. */
private val VIEW_REST: Dp = 140.dp
private val VIEW_REST_TYPES: Dp = 56.dp

/** How far the pill stands off the view's corner. */
private val VIEW_PILL_INSET: Dp = 8.dp
