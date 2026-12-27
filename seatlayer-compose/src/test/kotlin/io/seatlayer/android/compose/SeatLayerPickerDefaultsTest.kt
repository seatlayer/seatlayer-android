package io.seatlayer.android.compose

import androidx.compose.ui.graphics.Color
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the options, the themes and the money words are when an app sets nothing. */
class SeatLayerPickerDefaultsTest {
    @Test
    fun theDockBarAndTheExtendHoldPromptAreOffUntilAHostAsks() {
        val options = SeatLayerPickerOptions()
        assertEquals(null, options.showDockBar)
        assertEquals(null, options.showExtendHoldPrompt)
        assertTrue(options.showBookedOverlay)
        assertTrue(options.seatCardGlass)
        assertTrue(options.persistColorblindPreference)
        assertTrue(options.manageSystemOverlays)
    }

    @Test
    fun aHoldLengthReachesTheCoreAsTheMillisecondsTheBridgeSpeaks() {
        val behavior = SeatLayerPickerOptions(enable3D = false, holdTtl = 2.minutes).behavior()

        assertFalse(behavior.enable3D)
        assertEquals(120_000, behavior.holdTtlMillis)
        assertEquals(null, SeatLayerPickerOptions().behavior().holdTtlMillis)
    }

    @Test
    fun theDarkThemeCarriesItsOwnCautionAndPremiumInks() {
        val dark = SeatLayerPickerTheme.dark()
        val light = SeatLayerPickerTheme.light()

        assertEquals(Color(SeatLayerDarkTokens.WARN_TEXT), dark.warnText)
        assertEquals(Color(SeatLayerDarkTokens.PREMIUM), dark.premium)
        assertEquals(Color(SeatLayerDarkTokens.PREMIUM_TEXT), dark.premiumText)
        assertEquals(Color(SeatLayerLightTokens.WARN_TEXT), light.warnText)
        assertEquals(null, light.fontFamily)
        assertEquals(null, light.logo)
    }

    @Test
    fun aCurrencyThisDeviceDoesNotKnowKeepsItsCodeBesideTheNumber() {
        val formatted = SeatLayerMoneyFormatter.localized(java.util.Locale.US)
            .format(12.5, "XZZ")

        assertTrue(formatted, "XZZ" in formatted)
        assertTrue(formatted, "12.5" in formatted)
    }
}
