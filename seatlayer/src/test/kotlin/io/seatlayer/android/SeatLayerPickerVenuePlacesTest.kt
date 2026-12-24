package io.seatlayer.android

import kotlinx.serialization.json.JsonNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** `venue-3d-places-v1`: where a buyer can go in the 3D view. */
class SeatLayerPickerVenuePlacesTest {
    @Test
    fun theLevelsAndTheAreasAreReadAndWhereTheBuyerIs() {
        val places = decodePickerVenuePlaces(
            json(
                """{"floors":[{"id":"ground","name":"Ground","level":0},{"id":"upper","name":"Upper"}],
                    "floorId":"upper",
                    "areas":[{"id":"north","kind":"zone","label":"North stand","note":"From €60"},
                             {"id":"box-a","kind":"section","label":"Box A","floorId":"upper"}],
                    "areaId":"north","later":1}""",
            ),
        )

        assertEquals(
            SeatLayerPickerVenuePlaces(
                floors = listOf(
                    SeatLayerPickerFloorInfo("ground", "Ground", 0),
                    SeatLayerPickerFloorInfo("upper", "Upper", null),
                ),
                floorId = "upper",
                areas = listOf(
                    SeatLayerPickerVenueArea("north", "zone", "North stand", note = "From €60"),
                    SeatLayerPickerVenueArea("box-a", "section", "Box A", floorId = "upper"),
                ),
                areaId = "north",
            ),
            places,
        )
    }

    @Test
    fun whatHasNoIdOrNoNameIsLeftOut() {
        assertEquals(
            SeatLayerPickerVenuePlaces(
                areas = listOf(SeatLayerPickerVenueArea("south", "zone", "South")),
            ),
            decodePickerVenuePlaces(
                json(
                    """{"floors":[null,{"id":"x"},"upper"],"floorId":null,
                        "areas":[{"label":"No id"},{"id":"south","label":"South","note":""}]}""",
                ),
            ),
        )
        assertEquals(SeatLayerPickerVenuePlaces(), decodePickerVenuePlaces(json("{}")))
    }

    @Test
    fun theMapAndAnOlderPageHaveNone() {
        assertNull(decodePickerVenuePlaces(null))
        assertNull(decodePickerVenuePlaces(JsonNull))
        assertNull(decodePickerVenuePlaces(json(""""none"""")))

        val page = RecordedPayloads["snapshot-suite-held"]
        assertNull(requireNotNull(decodeSeatLayerPickerSnapshot(page)).map.view3DPlaces)
        val inScene = page.revised(
            1,
            "map" to json(
                """{"buyerView":"venue3d",
                    "view3dPlaces":{"areas":[{"id":"south","label":"South"}]}}""",
            ),
        )
        val map = requireNotNull(decodeSeatLayerPickerSnapshot(inScene)).map
        assertEquals(listOf("south"), map.view3DPlaces?.areas?.map { it.id })
    }
}
