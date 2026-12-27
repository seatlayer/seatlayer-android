package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/*
 * The quiet parts of a card: the way out of it, the way to look first, and the boxes
 * that say something about the seat.
 *
 * A finger reaches 48 dp of everything that can be pressed here, however large it is
 * drawn: `clickable` takes a press beside a smaller drawing too.
 */

/**
 * The plate under what stands on a picture, dark in both themes: a photograph can
 * be any colour, and white on near black is read on all of them.
 */
internal val PICKER_PICTURE_PLATE: Color =
    Color(0xFF0F1117).copy(alpha = SeatLayerOpacityTokens.CONFIRM_PLATE)

/** What stands on [PICKER_PICTURE_PLATE]. */
internal val PICKER_PLATE_INK: Color = Color.White

/**
 * The quiet button beside a card's own: the way to look at the seat before answering, or
 * a second answer. A null [onClick] is a busy picker.
 */
internal data class PickerCardLook(
    val label: String,
    val onClick: (() -> Unit)?,
    val glyph: SeatLayerPickerGlyph? = null,
    /** What a screen reader hears, where that is more than [label]. */
    val spoken: String = label,
)

/** How a button on a card writes its words. */
@Composable
internal fun pickerCardButtonStyle(
    size: Float,
    weight: FontWeight = FontWeight.W600,
): TextStyle = LocalTextStyle.current.copy(
    fontSize = size.sp,
    fontWeight = weight,
    fontFamily = LocalSeatLayerPickerScope.current.theme.fontFamily,
    lineHeight = 1.2.em,
    lineHeightStyle = PICKER_WHOLE_LINES,
)

/**
 * The way out of a card: a round button in its top corner.
 *
 * On a picture it has a dark plate. Without one it is quiet, and a little smaller to
 * the eye than to the finger. A null [onClick] is a busy picker.
 */
@Composable
internal fun PickerCardClose(
    name: String,
    onPicture: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val theme = LocalSeatLayerPickerScope.current.theme
    val resting = if (onPicture) PICKER_PLATE_INK else theme.text
    val ink = if (onClick == null) resting.copy(alpha = DISABLED_INK) else resting
    val drawn = SeatLayerSizeTokens.CONFIRM_CLOSE_SIZE.dp - if (onPicture) 0.dp else QUIET_CLOSE_LESS
    Box(
        modifier = modifier
            .size(SeatLayerSizeTokens.CONFIRM_CLOSE_SIZE.dp)
            .clip(CircleShape)
            .clickable(enabled = onClick != null, role = Role.Button) { onClick?.invoke() }
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(drawn)
                .background(if (onPicture) PICKER_PICTURE_PLATE else pickerQuietGround(theme), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            SeatLayerPickerIcon(
                SeatLayerPickerGlyph.Close,
                ink,
                Modifier.size(SeatLayerSizeTokens.CONFIRM_CLOSE_ICON_SIZE.dp),
            )
        }
    }
}

/**
 * The button for [look]: a plate on the view, or a quiet button as tall as the
 * card's answer beside it.
 */
@Composable
internal fun PickerCardLookButton(
    look: PickerCardLook,
    onPicture: Boolean,
    modifier: Modifier = Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    val resting = if (onPicture) PICKER_PLATE_INK else scope.theme.text
    val ink = if (look.onClick == null) resting.copy(alpha = DISABLED_INK) else resting
    val shape = RoundedCornerShape(
        if (onPicture) {
            SeatLayerRadiusTokens.PILL.dp
        } else {
            scope.styles.radiusOr(SeatLayerRadiusTokens.CONFIRM_PRIMARY.dp)
        },
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (onPicture) PICKER_PICTURE_PLATE else pickerQuietGround(scope.theme))
            .clickable(enabled = look.onClick != null, role = Role.Button) { look.onClick?.invoke() }
            .semantics { contentDescription = look.spoken }
            .heightIn(
                min = if (onPicture) {
                    SeatLayerSizeTokens.CONFIRM_PILL_HEIGHT.dp
                } else {
                    SeatLayerSizeTokens.CONFIRM_ACTION_HEIGHT.dp
                },
            )
            .padding(
                horizontal = if (onPicture) {
                    SeatLayerSizeTokens.CONFIRM_LOOK_PAD_X.dp
                } else {
                    PICKER_CARD_BUTTON_PAD.dp
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically) {
            if (look.glyph != null) {
                SeatLayerPickerIcon(
                    look.glyph,
                    ink,
                    Modifier.size(SeatLayerSizeTokens.CONFIRM_LOOK_ICON_SIZE.dp),
                )
                Spacer(Modifier.width(SeatLayerSizeTokens.CONFIRM_LOOK_GAP.dp))
            }
            SeatLayerPickerText(
                look.label,
                color = ink,
                maxLines = 1,
                style = pickerCardButtonStyle(
                    if (onPicture) {
                        SeatLayerSizeTokens.CONFIRM_LOOK_FONT_SIZE
                    } else {
                        SeatLayerSizeTokens.CONFIRM_QUIET_FONT_SIZE
                    },
                ),
            )
        }
    }
}

/**
 * The least a button of the card keeps free at each side of its words, in dp:
 * closer round them before two buttons give up their row.
 */
internal const val PICKER_CARD_BUTTON_PAD = 8f

/** What [PickerCardLookButton] adds to its words, beside the card's answer. */
internal val PickerCardLook.chrome: Float
    get() = 2 * PICKER_CARD_BUTTON_PAD + if (glyph == null) {
        0f
    } else {
        SeatLayerSizeTokens.CONFIRM_LOOK_ICON_SIZE + SeatLayerSizeTokens.CONFIRM_LOOK_GAP
    }

/** The app's own button corner, or [own] where the app set none. */
internal fun SeatLayerPickerStyles.radiusOr(own: Dp): Dp =
    if (buttonRadius == SeatLayerRadiusTokens.BUTTON.dp) own else buttonRadius

/**
 * A quiet box on a card: [title] in the text's own weight, and [detail] softer under
 * it. [leading] is a drawing before the words, and [trailing] says what a press opens.
 */
@Composable
internal fun PickerQuietBox(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    trailing: String? = null,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    val theme = LocalSeatLayerPickerScope.current.theme
    val style = pickerNoteStyle()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(SeatLayerRadiusTokens.CONFIRM_NOTE.dp))
            .background(pickerQuietGround(theme))
            .then(
                if (onClick == null) {
                    Modifier
                } else {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                },
            )
            .semantics(mergeDescendants = true) { }
            .padding(
                horizontal = SeatLayerSizeTokens.CONFIRM_NOTE_PAD_X.dp,
                vertical = SeatLayerSizeTokens.CONFIRM_NOTE_PAD_Y.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(SeatLayerSizeTokens.CONFIRM_NOTE_GAP.dp),
    ) {
        if (leading != null) PickerFirstLine(style, leading)
        Column(Modifier.weight(1f)) {
            SeatLayerPickerText(title, style = style)
            if (!detail.isNullOrBlank()) {
                SeatLayerPickerText(
                    detail,
                    modifier = Modifier.padding(top = 2.dp),
                    style = pickerSoftNoteStyle(),
                )
            }
        }
        if (trailing != null) {
            SeatLayerPickerText(
                trailing,
                color = pickerInkOnQuiet(theme, theme.accent),
                maxLines = 1,
                softWrap = false,
                style = style,
            )
        }
    }
}

/** How a card writes a line about the seat. */
@Composable
internal fun pickerNoteStyle(weight: FontWeight = FontWeight.W600): TextStyle {
    val theme = LocalSeatLayerPickerScope.current.theme
    return LocalTextStyle.current.copy(
        color = theme.text,
        fontSize = SeatLayerSizeTokens.CONFIRM_NOTE_FONT_SIZE.sp,
        fontWeight = weight,
        fontFamily = theme.fontFamily,
        lineHeight = 1.4.em,
        lineHeightStyle = PICKER_WHOLE_LINES,
    )
}

/** The same for what there is to add, in the softest ink that is read on a quiet box. */
@Composable
internal fun pickerSoftNoteStyle(): TextStyle {
    val theme = LocalSeatLayerPickerScope.current.theme
    return pickerNoteStyle(FontWeight.W400).copy(color = pickerInkOnQuiet(theme, theme.mutedText))
}

/** How much smaller the way out is drawn where it has no picture under it. */
private val QUIET_CLOSE_LESS: Dp = 8.dp

/** The ink of a button that waits for the picker. */
private const val DISABLED_INK = 0.5f
