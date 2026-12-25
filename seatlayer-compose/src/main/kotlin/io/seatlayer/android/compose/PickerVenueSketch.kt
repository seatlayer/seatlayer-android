package io.seatlayer.android.compose

import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import io.seatlayer.android.SeatLayerPickerMapCorner
import io.seatlayer.android.SeatLayerPickerViewportInsets
import io.seatlayer.android.SeatLayerVenueSketch

/**
 * The colours of [theme] for the blocks the page draws before its map, or null
 * where the map's ground lets the app's own picture through: the blocks need a
 * ground to stand on until the map takes their place.
 */
internal fun pickerVenueSketch(
    theme: SeatLayerPickerTheme,
    insets: PickerVenueInsets? = null,
): SeatLayerVenueSketch? {
    val ground = pickerOpaqueHex(theme.mapTheme.background) ?: return null
    return SeatLayerVenueSketch(
        ground = ground,
        ink = "#%06x".format(theme.text.toArgb() and 0xFFFFFF),
        insets3D = insets?.with3D,
        insets = insets?.flat,
    )
}

/**
 * [colour] as `#rrggbb`, or null where it is see-through or no hex colour.
 *
 * The page paints the map with this text as it is, so it is read as CSS reads
 * it: the alpha of eight digits is the last two.
 */
internal fun pickerOpaqueHex(colour: String): String? {
    val digits = colour.trim().removePrefix("#").lowercase()
    if (digits.any { it !in "0123456789abcdef" }) return null
    val long = when (digits.length) {
        3, 4 -> digits.map { "$it$it" }.joinToString("")
        6, 8 -> digits
        else -> return null
    }
    return "#${long.take(6)}".takeIf { long.length == 6 || long.endsWith("ff") }
}

/** What the picker's own buttons cover of a map without a 3D view, and of one with it. */
internal data class PickerVenueInsets(
    val flat: SeatLayerPickerViewportInsets?,
    val with3D: SeatLayerPickerViewportInsets?,
)

/**
 * What covers the phone's map as soon as it is there: the column in its
 * [corner], and the Map/3D control at the top with its own line and the gap
 * [CompactChrome] keeps under it. The viewport insets say the same once the map
 * is there.
 */
internal fun pickerVenueInsets(
    options: SeatLayerPickerOptions,
    corner: SeatLayerPickerMapCorner?,
): PickerVenueInsets {
    val line = SeatLayerSizeTokens.MAP_ANCHOR_INSET + SeatLayerSizeTokens.MAP_CONTROL_SIZE
    return PickerVenueInsets(
        flat = corner?.let { SeatLayerPickerViewportInsets(corner = it) },
        with3D = if (options.enable3D && options.chrome.showViewModeControl) {
            SeatLayerPickerViewportInsets(
                top = (line + SeatLayerSizeTokens.MAP_ANCHOR_GAP).toDouble(),
                corner = corner,
            )
        } else {
            null
        },
    )
}

/** The loading picture, found by it where its meaning is one sentence of the whole view. */
internal const val PICKER_LOADING_PICTURE_TAG: String = "seatlayer-loading-picture"

/** How the loading picture gives way to the venue. */
@Composable
internal fun pickerVenueFade(): ExitTransition =
    if (pickerReducedMotion()) {
        ExitTransition.None
    } else {
        fadeOut(tween(SeatLayerMotionTokens.EXIT))
    }
