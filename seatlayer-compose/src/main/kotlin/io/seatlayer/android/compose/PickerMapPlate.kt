package io.seatlayer.android.compose

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * The plate that every control standing on the map wears: the round buttons, the
 * switch between the map and 3D, the level button and the accessibility stepper.
 *
 * White on a light picker, a raised dark on a dark one, a soft shadow that lifts
 * it off the map and almost no edge. The picker's own look decides which, and the
 * 3D venue behind a control changes nothing.
 */

/** A plate's ground and its edge. */
@Immutable
internal data class PickerMapPlate(val ground: Color, val line: Color)

/** Whether [theme] paints on a dark ground, the host's own colours included. */
internal fun pickerDarkGround(theme: SeatLayerPickerTheme): Boolean =
    theme.background.luminance() < DARK_GROUND_LUMINANCE

/**
 * The plate in [theme]. [active] tints it with the accent, for a control that
 * turned something on. [moreContrast] draws the edge in the ink of the text.
 */
internal fun pickerMapPlate(
    theme: SeatLayerPickerTheme,
    active: Boolean = false,
    moreContrast: Boolean = false,
): PickerMapPlate {
    val dark = pickerDarkGround(theme)
    val ground = Color(if (dark) SeatLayerDarkTokens.CHROME else SeatLayerLightTokens.CHROME)
    val line = Color(if (dark) SeatLayerDarkTokens.CHROME_LINE else SeatLayerLightTokens.CHROME_LINE)
    return PickerMapPlate(
        ground = if (active) {
            theme.accent.copy(alpha = ACTIVE_GROUND).compositeOver(ground)
        } else {
            ground
        },
        line = when {
            moreContrast -> theme.text
            active -> theme.accent.copy(alpha = ACTIVE_LINE)
            else -> line
        },
    )
}

/** The plate for the buyer's own settings. */
@Composable
internal fun rememberPickerMapPlate(active: Boolean = false): PickerMapPlate =
    pickerMapPlate(LocalSeatLayerPickerScope.current.theme, active, pickerMoreContrast())

/** How high a plate stands over the map. */
internal val PICKER_PLATE_ELEVATION: Dp = SeatLayerSizeTokens.MAP_CONTROL_SHADOW_DROP.dp

/** A plate that is not pressed itself but holds what is. */
@Composable
internal fun PickerMapPlateSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(SeatLayerRadiusTokens.PILL.dp),
    content: @Composable () -> Unit,
) {
    val plate = rememberPickerMapPlate()
    Surface(
        modifier = modifier,
        shape = shape,
        color = plate.ground,
        contentColor = LocalSeatLayerPickerScope.current.theme.text,
        border = BorderStroke(1.dp, plate.line),
        shadowElevation = PICKER_PLATE_ELEVATION,
        content = content,
    )
}

/**
 * One round button on the map.
 *
 * With nothing to do it fades as a whole, loses its shadow and keeps its place:
 * a button that comes and goes moves the others under the thumb. [checked] makes
 * it a switch for a screen reader.
 */
@Composable
internal fun PickerMapControlDisc(
    label: String,
    glyph: SeatLayerPickerGlyph,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    checked: Boolean? = null,
    onClick: () -> Unit,
) {
    val theme = LocalSeatLayerPickerScope.current.theme
    val still = pickerReducedMotion()
    val plate = rememberPickerMapPlate(active)
    val ground by animateColorAsState(
        targetValue = plate.ground,
        animationSpec = if (still) snap() else tween(SeatLayerMotionTokens.POP),
        label = "seatlayer-map-plate-ground",
    )
    val strength by animateFloatAsState(
        targetValue = if (enabled) 1f else SeatLayerOpacityTokens.MAP_CONTROL_DISABLED,
        animationSpec = if (still) snap() else tween(SeatLayerMotionTokens.POP),
        label = "seatlayer-map-plate-strength",
    )
    // The accent, or the shade of it that can be seen on its own tint.
    val ink = if (active) {
        pickerReadableAccent(theme.accent, theme.text, plate.ground, floor = PICKER_MARK_CONTRAST)
    } else {
        theme.text
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .size(SeatLayerSizeTokens.MAP_CONTROL_SIZE.dp)
            .alpha(strength)
            .semantics {
                role = if (checked == null) Role.Button else Role.Switch
                contentDescription = label
                checked?.let { toggleableState = ToggleableState(it) }
            },
        shape = CircleShape,
        color = ground,
        contentColor = ink,
        border = BorderStroke(1.dp, plate.line),
        shadowElevation = if (enabled) PICKER_PLATE_ELEVATION else 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            SeatLayerPickerIcon(
                glyph = glyph,
                color = ink,
                modifier = Modifier
                    .size(SeatLayerSizeTokens.MAP_CONTROL_ICON_SIZE.dp)
                    .clearAndSetSemantics { },
            )
        }
    }
}

/**
 * Whether the buyer asked the system for more contrast: the contrast setting of
 * Android 14 and later at medium or more, or high contrast text on any version.
 */
@Composable
internal fun pickerMoreContrast(): Boolean {
    val context = LocalContext.current
    return remember(context) { seatLayerHighContrastText(context) || seatLayerRaisedContrast(context) }
}

/** Whether high contrast text is on. */
internal fun seatLayerHighContrastText(context: Context): Boolean = runCatching {
    Settings.Secure.getInt(context.contentResolver, "high_text_contrast_enabled", 0) == 1
}.getOrDefault(false)

private fun seatLayerRaisedContrast(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
    return runCatching {
        (context.getSystemService(UiModeManager::class.java)?.contrast ?: 0f) >= RAISED_CONTRAST
    }.getOrDefault(false)
}

private const val DARK_GROUND_LUMINANCE = 0.35f
private const val ACTIVE_GROUND = 0.13f
private const val ACTIVE_LINE = 0.52f

/** The system's own step from standard to medium contrast. */
private const val RAISED_CONTRAST = 0.5f
