package io.seatlayer.android.compose

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which layout a screen gets. */
class PickerLayoutModeTest {
    @Test
    fun aPhoneIsAPhoneHoweverItIsHeld() {
        assertFalse(wide(width = 390f, shortestSide = 390))
        assertFalse(wide(width = 915f, shortestSide = 412))
    }

    @Test
    fun aTabletHasThePanelWhereThereIsRoomForIt() {
        assertTrue(wide(width = 1280f, shortestSide = 800))
        assertFalse(wide(width = 800f, shortestSide = 800))
        // Beside another app.
        assertFalse(wide(width = 640f, shortestSide = 640))
    }

    @Test
    fun anAppCanAskForEither() {
        assertTrue(wide(SeatLayerPickerLayoutMode.Wide, width = 915f, shortestSide = 412))
        assertFalse(wide(SeatLayerPickerLayoutMode.Compact, width = 1280f, shortestSide = 800))
    }

    private fun wide(
        mode: SeatLayerPickerLayoutMode = SeatLayerPickerLayoutMode.Adaptive,
        width: Float,
        shortestSide: Int,
    ) = pickerLayoutIsWide(mode, width, SeatLayerSizeTokens.WIDE_BREAKPOINT, shortestSide)
}
