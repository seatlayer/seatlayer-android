package io.seatlayer.android

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** The capability under which a page says where a buyer can go in its 3D view. */
internal const val VENUE_PLACES_CAPABILITY: String = "venue-3d-places-v1"

/** A zone, or a section of a venue without zones, that a buyer can go to in the 3D view. */
public data class SeatLayerPickerVenueArea(
    val id: String,
    val kind: String,
    val label: String,
    /** The level it is on; null for a zone, which can be on several. */
    val floorId: String? = null,
    /** What it starts at, in the page's words: "From €140". */
    val note: String? = null,
)

/**
 * Where a buyer can go in the 3D view. A list that offers no choice is empty.
 *
 * [SeatLayerPickerController.setFloor] goes to a level or to [SEATLAYER_ALL_FLOORS],
 * [SeatLayerPickerController.focusSection] to an area by its id, and
 * [SeatLayerPickerController.overview] back to the whole venue.
 */
public data class SeatLayerPickerVenuePlaces(
    /** Lowest first. */
    val floors: List<SeatLayerPickerFloorInfo> = emptyList(),
    /** The level shown alone; null while all of them are. */
    val floorId: String? = null,
    val areas: List<SeatLayerPickerVenueArea> = emptyList(),
    /** The area last gone to; null once the camera went elsewhere. */
    val areaId: String? = null,
)

internal fun decodePickerVenuePlaces(value: JsonElement?): SeatLayerPickerVenuePlaces? {
    val root = value as? JsonObject ?: return null
    return SeatLayerPickerVenuePlaces(
        floors = (root["floors"] as? JsonArray).orEmpty().mapNotNull(::decodePickerFloor),
        floorId = root.string("floorId"),
        areas = (root["areas"] as? JsonArray).orEmpty().mapNotNull(::decodePickerVenueArea),
        areaId = root.string("areaId"),
    )
}

private fun decodePickerVenueArea(value: JsonElement): SeatLayerPickerVenueArea? {
    val root = value as? JsonObject ?: return null
    val id = root.string("id")?.takeIf(String::isNotEmpty) ?: return null
    val label = root.string("label")?.takeIf(String::isNotEmpty) ?: return null
    return SeatLayerPickerVenueArea(
        id = id,
        kind = root.string("kind") ?: "zone",
        label = label,
        floorId = root.string("floorId"),
        note = root.string("note")?.takeIf(String::isNotEmpty),
    )
}
