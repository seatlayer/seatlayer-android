package io.seatlayer.android.compose

import io.seatlayer.android.SEATLAYER_ALL_FLOORS
import io.seatlayer.android.SeatLayerPickerFloorInfo
import io.seatlayer.android.SeatLayerPickerMapState
import io.seatlayer.android.SeatLayerPickerVenueArea
import io.seatlayer.android.SeatLayerPickerVenuePlaces

/**
 * The levels and areas of the 3D view while the buyer looks at the venue.
 *
 * Null on the map, with a seat as the target, and with a page that does not name
 * them. While they are there, the map's own column of buttons stands over the
 * scene and the level button lists them.
 */
internal val SeatLayerPickerMapState.scenePlaces: SeatLayerPickerVenuePlaces?
    get() = view3DPlaces.takeIf { isVenue3D && view3DTargetSeatId == null }

/** What the level button says and lists in the 3D view. */
internal class PickerSceneChoice(
    /** The level shown alone; null while all of them are. */
    val floor: SeatLayerPickerFloorInfo?,
    /** The area last gone to. */
    val area: SeatLayerPickerVenueArea?,
    val floors: List<SeatLayerPickerFloorInfo>,
    /** Without the sections of a level that is not on show. */
    val areas: List<SeatLayerPickerVenueArea>,
    /** Whether the venue has areas at all, also where the level on show has none. */
    val hasAreas: Boolean,
) {
    /** The name of all there is to choose. */
    fun word(strings: SeatLayerPickerStrings): String = when {
        !hasAreas -> strings.levels
        floors.isEmpty() -> strings.areas
        else -> strings.levelsAndAreas
    }
}

/** Null where there is nothing to choose. */
internal fun pickerSceneChoice(places: SeatLayerPickerVenuePlaces?): PickerSceneChoice? {
    if (places == null) return null
    val floors = places.floors.filterNot { it.id == SEATLAYER_ALL_FLOORS }
    if (floors.isEmpty() && places.areas.isEmpty()) return null
    val floor = floors.firstOrNull { it.id == places.floorId }
    return PickerSceneChoice(
        floor = floor,
        area = places.areas.firstOrNull { it.id == places.areaId },
        floors = floors,
        areas = places.areas.filter { it.floorId == null || floor == null || it.floorId == floor.id },
        hasAreas = places.areas.isNotEmpty(),
    )
}
