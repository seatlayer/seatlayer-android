package io.seatlayer.android

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The seats as a list: when it is offered, and the ways back out of it. */
class SeatLayerPickerListViewTest {
    private val start = RecordedPayloads["snapshot-line-before"]

    private fun page(map: String, vararg capabilities: String) =
        RecordedPage(capabilities.toSet()) { _, _ -> RecordedPage.Answer.Res() }
            .ready(start.revised(9, "map" to json(map)))

    @Test
    fun theListIsOfferedAndAskedForOnlyWhereThePageHasIt() = runTest {
        val older = page("""{"buyerView":"map"}""", "venue-3d-v1")
        assertFalse(older.controller.supportsSeatList)
        older.controller.setBuyerView("list")
        assertTrue("${older.commands}", older.commands.isEmpty())

        // A venue without 3D has it too.
        val page = page("""{"buyerView":"map"}""", "seat-list-v1")
        assertTrue(page.controller.supportsSeatList)
        page.controller.setBuyerView("list")
        assertEquals(
            listOf("picker.setBuyerView" to json("""{"view":"list","resetView":false}""")),
            page.commands,
        )
    }

    @Test
    fun theSnapshotSaysWhatIsOpen() {
        val rows = page("""{"buyerView":"list","listSectionId":"stalls"}""", "seat-list-v1")
            .controller.snapshot?.map
        assertEquals(true, rows?.isList)
        assertEquals("stalls", rows?.listSectionId)

        val look = page("""{"buyerView":"venue3d","view3dReturnsTo":"list"}""", "seat-list-v1")
            .controller.snapshot?.map
        assertEquals(false, look?.isList)
        assertEquals("list", look?.view3DReturnsTo)
        assertNull(look?.listSectionId)
    }

    @Test
    fun backGoesFromTheRowsToTheSectionsAndOnToTheMap() = runTest {
        val rows = page("""{"rung":"sections","buyerView":"list","listSectionId":"stalls"}""", "seat-list-v1")
        assertEquals(SeatLayerPickerBackStep.Section, rows.controller.back())
        assertEquals(listOf("picker.overview"), rows.commands.map { it.first })

        val sections = page("""{"rung":"sections","buyerView":"list"}""", "seat-list-v1")
        assertEquals(SeatLayerPickerBackStep.Venue, sections.controller.back())
        assertEquals(
            listOf("picker.setBuyerView" to json("""{"view":"map","resetView":false}""")),
            sections.commands,
        )
    }

    @Test
    fun aLookFromASeatOfTheListGoesBackToTheList() = runTest {
        val look = page(
            """{"buyerView":"venue3d","view3dTargetSeatId":"s-1","view3dReturnsTo":"list"}""",
            "seat-list-v1",
            "venue-3d-v1",
        )
        assertEquals(SeatLayerPickerBackStep.Venue3D, look.controller.back())
        assertEquals(
            listOf("picker.setBuyerView" to json("""{"view":"list","resetView":false}""")),
            look.commands,
        )
    }
}
