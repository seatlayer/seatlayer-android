package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerPickerFloorInfo
import io.seatlayer.android.SeatLayerPickerVenueArea
import io.seatlayer.android.SeatLayerPickerVenuePlaces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What the level button says and lists over the 3D view. */
class PickerVenuePlacesTest {
    private val strings = SeatLayerPickerStrings()

    @Test
    fun theButtonSaysWhatThereIsToChoose() {
        assertEquals("Levels & zones", word(LEVELS, AREAS))
        assertEquals("Levels", word(LEVELS, emptyList()))
        assertEquals("Zones", word(emptyList(), AREAS))
    }

    @Test
    fun nothingToChooseIsNoButton() {
        assertNull(pickerSceneChoice(null))
        assertNull(pickerSceneChoice(SeatLayerPickerVenuePlaces()))
    }

    @Test
    fun anAreaOfAnotherLevelIsListedOnlyWhileAllLevelsAreOnShow() {
        assertEquals(listOf("North stand", "Box A"), areas(null))
        assertEquals(listOf("North stand", "Box A"), areas("upper"))
        assertEquals(listOf("North stand"), areas("ground"))
    }

    @Test
    fun aLevelWithNoAreaOfItsOwnKeepsTheNameOfTheChoice() {
        val boxes = SeatLayerPickerVenuePlaces(LEVELS, "ground", listOf(AREAS.last()))
        val choice = requireNotNull(pickerSceneChoice(boxes))

        assertEquals("ground", choice.floor?.id)
        assertEquals(emptyList<SeatLayerPickerVenueArea>(), choice.areas)
        assertEquals("Levels & zones", choice.word(strings))
    }

    @Test
    fun thePlaceTheBuyerIsAtIsNamed() {
        val there = SeatLayerPickerVenuePlaces(LEVELS, "upper", AREAS, "box-a")
        val choice = requireNotNull(pickerSceneChoice(there))

        assertEquals("Upper", choice.floor?.name)
        assertEquals("Box A", choice.area?.label)
        assertNull(pickerSceneChoice(there.copy(floorId = null, areaId = "gone"))?.area)
    }

    private fun word(floors: List<SeatLayerPickerFloorInfo>, areas: List<SeatLayerPickerVenueArea>) =
        pickerSceneChoice(SeatLayerPickerVenuePlaces(floors = floors, areas = areas))?.word(strings)

    private fun areas(floorId: String?) =
        pickerSceneChoice(SeatLayerPickerVenuePlaces(LEVELS, floorId, AREAS))?.areas?.map { it.label }

    private companion object {
        val LEVELS = listOf(
            SeatLayerPickerFloorInfo("ground", "Ground", 0),
            SeatLayerPickerFloorInfo("upper", "Upper", 1),
        )
        val AREAS = listOf(
            SeatLayerPickerVenueArea("north", "zone", "North stand"),
            SeatLayerPickerVenueArea("box-a", "section", "Box A", floorId = "upper"),
        )
    }
}
