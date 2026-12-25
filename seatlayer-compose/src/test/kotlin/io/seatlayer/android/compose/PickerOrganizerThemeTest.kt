package io.seatlayer.android.compose

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.seatlayer.android.SeatLayerPickerBranding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What an organizer's branding changes of the picker, and what it leaves alone. */
public class PickerOrganizerThemeTest {
    @Test
    public fun theSideOwnsTheGroundWhateverTheChartWasDrawnOn() {
        for (dark in listOf(false, true)) {
            val side = if (dark) SeatLayerPickerTheme.dark() else SeatLayerPickerTheme.light()
            for (chart in listOf("#0E1420", "#F7F3ED")) {
                val theme = pickerOrganizerTheme(
                    dark,
                    branding(background = chart, text = "#EDEDED"),
                )
                assertEquals("$dark $chart", side, theme)
            }
        }
    }

    @Test
    public fun everyWordOfTheGroundCanBeReadOnIt() {
        for (dark in listOf(false, true)) {
            val theme = pickerOrganizerTheme(dark, branding(background = "#0E1420"))
            for (ground in listOf(theme.background, theme.surface)) {
                assertTrue(pickerContrastRatio(theme.text, ground) >= 4.5f)
                assertTrue(pickerContrastRatio(theme.mutedText, ground) >= 4.5f)
            }
        }
    }

    @Test
    public fun theBrandOwnsTheAccentAndTheRadiusOnBothSides() {
        for (dark in listOf(false, true)) {
            val theme = pickerOrganizerTheme(
                dark,
                branding(accent = "#C4122F", accentInk = "#FFFFFF", radius = 4.0),
            )
            assertEquals(Color(0xFFC4122F), theme.accent)
            assertEquals(Color.White, theme.onAccent)
            assertEquals("#C4122F", theme.mapTheme.selection)
            assertEquals(4.dp, theme.radius)
        }
    }

    @Test
    public fun theInkOnAnAccentCanBeRead() {
        fun ink(accent: String?, accentInk: String? = null) =
            pickerOrganizerTheme(false, branding(accent = accent, accentInk = accentInk)).onAccent

        val nearBlack = Color(0xFF1A1200)
        assertEquals("white is too pale here", nearBlack, ink("#FFD54A"))
        assertEquals(nearBlack, ink("#FFD54A", accentInk = "#FFFFFF"))
        assertEquals("one that reads stays", Color(0xFF402000), ink("#FFD54A", "#402000"))
        assertEquals(Color.White, ink("#C4122F"))
        assertEquals(SeatLayerPickerTheme.light().onAccent, ink(null))
    }

    @Test
    public fun colorsThatAreNoneAreLeftOut() {
        assertEquals(
            SeatLayerPickerTheme.light(),
            pickerOrganizerTheme(false, branding(accent = "crimson", radius = Double.NaN)),
        )
        assertEquals(SeatLayerPickerTheme.dark(), pickerOrganizerTheme(true, null))
    }

    private fun branding(
        accent: String? = null,
        accentInk: String? = null,
        background: String? = null,
        text: String? = null,
        radius: Double? = null,
    ) = SeatLayerPickerBranding(
        brandName = "SeatLayer",
        logoUrl = null,
        attributionRequired = false,
        accent = accent,
        accentInk = accentInk,
        background = background,
        surface = null,
        text = text,
        muted = null,
        line = null,
        fontFamily = null,
        radius = radius,
    )
}
