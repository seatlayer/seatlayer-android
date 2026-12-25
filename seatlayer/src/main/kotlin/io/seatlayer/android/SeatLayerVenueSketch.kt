package io.seatlayer.android

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The capability under which a page draws the venue's blocks before its map. */
internal const val VENUE_SKETCH_CAPABILITY: String = "venue-sketch-v1"
internal const val VENUE_SHOWN_EVENT: String = "picker.venueShown"

/**
 * What the venue's own blocks stand on while the page builds the map.
 *
 * The chart reaches the page a good second before a phone can show its map:
 * every seat is worked out in between. A cover over the page cannot know the
 * venue, so the page draws it and says so; see
 * [SeatLayerPickerStateHolder.venueShown]. An older page ignores this.
 *
 * Both colours are written `#rrggbb`: a page does not open with a colour it
 * cannot read.
 */
public data class SeatLayerVenueSketch(
    /** The colour under the map. */
    val ground: String,
    /** The colour of the text around the map. The blocks are a light tone of it. */
    val ink: String,
    /** What a Map/3D control covers of the map, where it stands on it. For a venue with a 3D view. */
    val insets3D: SeatLayerPickerViewportInsets? = null,
    /** What your controls cover of the map. For every venue without [insets3D]. */
    val insets: SeatLayerPickerViewportInsets? = null,
) {
    init {
        require(listOf(ground, ink).all(SKETCH_COLOUR::matches)) {
            "venue sketch colours must be written #rrggbb"
        }
    }

    internal fun toBridge(): JsonObject = jsonObject(
        "ground" to JsonPrimitive(ground),
        "ink" to JsonPrimitive(ink),
        "insets" to insets?.toBridge(),
        "insets3D" to insets3D?.toBridge(),
    )
}

private val SKETCH_COLOUR = Regex("#[0-9a-fA-F]{6}")
