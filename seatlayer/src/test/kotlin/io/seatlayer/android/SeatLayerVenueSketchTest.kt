package io.seatlayer.android

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The venue's own blocks before the map: what the page is asked, and that it has drawn them. */
class SeatLayerVenueSketchTest {
    private val start = RecordedPayloads["snapshot-line-before"]
    private val light = SeatLayerVenueSketch(ground = "#e9edf4", ink = "#172033")

    private fun page(venueSketch: SeatLayerVenueSketch? = light) =
        RecordedPage(setOf(VENUE_SKETCH_CAPABILITY), venueSketch = venueSketch)

    private val RecordedPage.asked: JsonElement?
        get() = opened?.objectValue("config")?.get("venueSketch")

    private fun RecordedPage.draws() = event(VENUE_SHOWN_EVENT, JsonObject(emptyMap()))

    @Test
    fun thePageIsAskedInTheColoursOfThePicker() {
        assertEquals(json("""{"ground":"#e9edf4","ink":"#172033"}"""), page().asked)
        assertEquals(
            json(
                """{"ground":"#e9edf4","ink":"#172033",
                    "insets3D":{"top":64.0,"right":0.0,"bottom":0.0,"left":0.0}}""",
            ),
            page(light.copy(insets3D = SeatLayerPickerViewportInsets(top = 64.0))).asked,
        )
        assertNull(page(venueSketch = null).asked)
    }

    @Test
    fun thePageHearsWhatTheButtonsInTheCornerCover() {
        val corner = SeatLayerPickerMapCorner(width = 60.0, height = 152.0)

        assertEquals(
            json(
                """{"ground":"#e9edf4","ink":"#172033",
                    "insets":{"top":0.0,"right":0.0,"bottom":0.0,"left":0.0,
                        "corner":{"width":60.0,"height":152.0}}}""",
            ),
            page(light.copy(insets = SeatLayerPickerViewportInsets(corner = corner))).asked,
        )
        for (side in listOf(-1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertThrows("$side", IllegalArgumentException::class.java) { corner.copy(width = side) }
            assertThrows("$side", IllegalArgumentException::class.java) { corner.copy(height = side) }
        }
    }

    @Test
    fun aColourThePageCannotReadNeverReachesIt() {
        for (colour in listOf("", "e9edf4", "#e9edf", "#e9edf4ff", "transparent", "#e9edg4")) {
            assertThrows(colour, IllegalArgumentException::class.java) { light.copy(ground = colour) }
            assertThrows(colour, IllegalArgumentException::class.java) { light.copy(ink = colour) }
        }
    }

    @Test
    fun thePageIsAskedOnceForAsLongAsItLives() {
        val page = page()
        val first = page.opened

        page.holder.venueSketch = light.copy(ground = "#0d0e12")

        assertEquals(first, page.opened)
        assertTrue(page.commands.isEmpty())
        page.open()
        assertEquals(json("""{"ground":"#0d0e12","ink":"#172033"}"""), page.asked)
    }

    @Test
    fun thePageSaysThatTheBlocksAreUp() {
        val page = page()
        assertFalse(page.holder.venueShown.value)

        page.draws()
        assertTrue(page.holder.venueShown.value)

        // The map takes their place, and the cover has no reason to come back.
        page.ready(start)
        assertTrue(page.holder.venueShown.value)
    }

    @Test
    fun aNewPageStartsWithoutThem() {
        val page = page()
        page.draws()
        page.ready(start)

        page.open()
        assertFalse(page.holder.venueShown.value)
        page.draws()
        assertTrue(page.holder.venueShown.value)
    }

    @Test
    fun aPageThatFailedHasNoVenueToShow() {
        val page = page()
        page.event("sys.error", json("""{"code":"load_failed","message":"no chart"}"""))

        page.draws()

        assertFalse(page.holder.venueShown.value)
    }
}
