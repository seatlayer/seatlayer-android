package io.seatlayer.android.compose

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The plate under every control on the map. */
class PickerMapPlateTest {
    @Test
    fun thePlateIsWhiteOnALightPickerAndARaisedDarkOnADarkOne() {
        val light = pickerMapPlate(SeatLayerPickerTheme.light())
        val dark = SeatLayerPickerTheme.dark()

        assertEquals(Color.White, light.ground)
        assertEquals(Color(SeatLayerDarkTokens.CHROME), pickerMapPlate(dark).ground)
        assertNotEquals(dark.background, pickerMapPlate(dark).ground)
    }

    @Test
    fun theGlyphIsReadableOnThePlateInBothLooks() {
        listOf(SeatLayerPickerTheme.light(), SeatLayerPickerTheme.dark()).forEach { theme ->
            val ratio = pickerContrastRatio(theme.text, pickerMapPlate(theme).ground)
            assertTrue("the glyph measured $ratio", ratio >= 7f)
        }
    }

    @Test
    fun moreContrastDrawsTheEdgeInTheInkOfTheText() {
        val theme = SeatLayerPickerTheme.light()

        assertNotEquals(theme.text, pickerMapPlate(theme).line)
        assertEquals(theme.text, pickerMapPlate(theme, moreContrast = true).line)
        assertEquals(theme.text, pickerMapPlate(theme, active = true, moreContrast = true).line)
    }

    @Test
    fun aControlThatTurnedSomethingOnWearsTheAccent() {
        val theme = SeatLayerPickerTheme.light()

        assertNotEquals(pickerMapPlate(theme).ground, pickerMapPlate(theme, active = true).ground)
        assertNotEquals(pickerMapPlate(theme).line, pickerMapPlate(theme, active = true).line)
    }

    @Test
    fun aPaleOrANavyBrandStillShowsWhatIsOn() {
        val brands = listOf(Color(0xFFFFEB3B), Color(0xFFF2F2F2), Color(0xFF0B1B4D), Color(0xFF66509B))
        listOf(SeatLayerPickerTheme.light(), SeatLayerPickerTheme.dark()).forEach { theme ->
            brands.forEach { brand ->
                val ground = pickerMapPlate(theme.copy(accent = brand), active = true).ground
                val glyph = pickerReadableAccent(brand, theme.text, ground, floor = PICKER_MARK_CONTRAST)
                val word = pickerReadableAccent(brand, theme.text, ground)
                assertTrue("a glyph in $brand", pickerContrastRatio(glyph, ground) >= 3f)
                assertTrue("a word in $brand", pickerContrastRatio(word, ground) >= 4.5f)
            }
        }
    }

    @Test
    fun anAccentThatCanBeSeenIsLeftAsItIs() {
        val theme = SeatLayerPickerTheme.light()
        val amber = Color(0xFFB07A00)

        assertEquals(
            amber,
            pickerReadableAccent(amber, theme.text, theme.surface, floor = PICKER_MARK_CONTRAST),
        )
        assertNotEquals(amber, pickerReadableAccent(amber, theme.text, theme.surface))
    }

    @Test
    fun theWordOnTheRemoveButtonIsReadableInBothLooks() {
        listOf(SeatLayerPickerTheme.light(), SeatLayerPickerTheme.dark()).forEach { theme ->
            // It is a quiet button: the text's own ink, on the ground of the quiet boxes.
            val ratio = pickerContrastRatio(theme.text, pickerQuietGround(theme))
            assertTrue("the word measured $ratio", ratio >= 4.5f)
        }
    }
}
