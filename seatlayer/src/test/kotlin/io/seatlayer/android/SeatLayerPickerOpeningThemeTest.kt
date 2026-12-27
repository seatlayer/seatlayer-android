package io.seatlayer.android

import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A page opens in the app's mode and colours, so it draws its map and its 3D view once. */
class SeatLayerPickerOpeningThemeTest {
    private val colours = SeatLayerPickerMapTheme(
        background = "#0d0e12",
        rowLabel = "#c7cbd6",
        text = "#eef0f6",
        selection = "#A7DEC8",
    )
    private val page = RecordedPage()

    private fun told(name: String): JsonElement? {
        page.open()
        return page.opened?.objectValue("config")?.get(name)
    }

    @Test
    fun thePageOpensInTheModeAndTheColours() {
        page.holder.opensWithTheme(SeatLayerPickerThemeMode.Dark, colours)

        assertEquals(json("""{"mode":"dark"}"""), told("theme"))
        assertEquals(
            json(
                """{"background":"#0d0e12","rowLabelColor":"#c7cbd6",
                    "textColor":"#eef0f6","selectionColor":"#A7DEC8"}""",
            ),
            told("mapTheme"),
        )
        assertTrue(page.commands.isEmpty())
    }

    @Test
    fun withoutAThemeThePageKeepsItsOwn() {
        assertNull(told("theme"))
        assertNull(told("mapTheme"))
    }

    @Test
    fun whatThePageCannotReadStaysHere() {
        for (colour in listOf("", "0d0e12", "#0d0e1", "#0d0e12ff", "transparent")) {
            page.holder.opensWithTheme(
                SeatLayerPickerThemeMode.Light,
                colours.copy(background = colour),
            )
            assertEquals(colour, json("""{"mode":"light"}"""), told("theme"))
            assertNull(colour, told("mapTheme"))
        }
        page.holder.opensWithTheme(SeatLayerPickerThemeMode("sepia"), colours)
        assertNull(told("theme"))
    }
}
