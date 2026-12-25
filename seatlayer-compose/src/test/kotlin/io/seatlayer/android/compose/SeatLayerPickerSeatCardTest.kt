package io.seatlayer.android.compose

import androidx.compose.ui.graphics.Color
import io.seatlayer.android.SeatLayerPickerSeatNoteTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The inks a card prints in, and the row it names. */
class SeatLayerPickerSeatCardTest {
    @Test
    fun theBandChoosesItsInkAgainstTheColourTheOrganizerAuthored() {
        // White survives on a deep teal; a pale yellow keeps its name only in
        // the dark ink. The two candidates are fixed.
        assertEquals(SEATLAYER_BAND_INK_LIGHT, seatLayerPickerConfirmBandInk(Color(0xFF3A8C83)))
        assertEquals(SEATLAYER_BAND_INK_DARK, seatLayerPickerConfirmBandInk(Color(0xFFF6E27A)))
        assertTrue(
            pickerContrastRatio(
                seatLayerPickerConfirmBandInk(Color(0xFFF6E27A)),
                Color(0xFFF6E27A),
            ) >= 3f,
        )
    }

    @Test
    fun everyNoteIsReadableOnItsBoxInBothThemes() {
        listOf(SeatLayerPickerTheme.light(), SeatLayerPickerTheme.dark()).forEach { theme ->
            val box = pickerQuietGround(theme)
            val soft = pickerInkOnQuiet(theme, theme.mutedText)
            assertTrue("its words", pickerContrastRatio(theme.text, box) >= 4.5f)
            assertTrue("its soft words", pickerContrastRatio(soft, box) >= 4.5f)
            SeatLayerPickerSeatNoteTone.entries.forEach { tone ->
                val ratio = pickerContrastRatio(seatLayerSeatNoteInk(tone, theme), box)
                assertTrue("the drawing of $tone measured $ratio", ratio >= PICKER_MARK_CONTRAST)
            }
        }
    }

    @Test
    fun softWordsKeepTheThemesOwnInkWhereItCanBeReadOnTheBox() {
        val theme = SeatLayerPickerTheme.dark()
        val pale = Color(0xFFD8DAE0)

        assertEquals(pale, pickerInkOnQuiet(theme, pale))
        // An ink chosen for the surface alone is walked toward the text until it is read.
        val faint = Color(0xFF5A5F6E)
        assertTrue(!pickerColorsAgree(faint, pickerInkOnQuiet(theme, faint)))
    }

    @Test
    fun onlyAWarningAndAPremiumSeatHaveAColourOfTheirOwn() {
        val theme = SeatLayerPickerTheme.light()
        val plain = SeatLayerPickerSeatNoteTone.entries.filterNot {
            it == SeatLayerPickerSeatNoteTone.Warn || it == SeatLayerPickerSeatNoteTone.Premium
        }

        assertEquals(theme.warnText, seatLayerSeatNoteInk(SeatLayerPickerSeatNoteTone.Warn, theme))
        assertEquals(
            theme.premiumText,
            seatLayerSeatNoteInk(SeatLayerPickerSeatNoteTone.Premium, theme),
        )
        assertEquals(setOf(theme.mutedText), plain.map { seatLayerSeatNoteInk(it, theme) }.toSet())
    }

    @Test
    fun theRowIsPrintedWithItsSectionPrefixStripped() {
        assertEquals("C", pickerRowLabel("Stalls D C", "Stalls D"))
        assertEquals("H", pickerRowLabel("GALL-H", "Gallery"))
        assertEquals("H", pickerRowLabel("GALL-H", "Grand Hall", sectionCode = "GALL"))
        // A row sharing no prefix keeps its whole name, and a bare letter is
        // never mistaken for a code.
        assertEquals("A", pickerRowLabel("A", "Stalls"))
        assertEquals("Balcony B", pickerRowLabel("Balcony B", "Stalls"))
        assertEquals("Stalls", pickerRowLabel("Stalls", "Stalls"))
    }

    @Test
    fun theAccentIsWalkedTowardTheInkUntilItIsReadable() {
        val theme = SeatLayerPickerTheme.light()
        val ground = pickerWash(theme.accent, 0.07f, theme.surface)
        val readable = pickerReadableAccent(theme.accent, theme.text, theme.surface, ground)
        assertTrue(pickerContrastRatio(readable, theme.surface) >= 4.5f)
        assertTrue(pickerContrastRatio(readable, ground) >= 4.5f)
    }
}
