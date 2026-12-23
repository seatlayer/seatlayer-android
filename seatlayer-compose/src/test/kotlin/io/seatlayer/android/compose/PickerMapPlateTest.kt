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
}
