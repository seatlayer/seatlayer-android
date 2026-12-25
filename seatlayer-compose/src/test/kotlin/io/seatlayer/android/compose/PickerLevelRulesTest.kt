package io.seatlayer.android.compose

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.seatlayer.android.SeatLayerPickerFloorInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where the levels are chosen, and where the list of them opens. */
class PickerLevelRulesTest {
    @Test
    fun aPhoneHasTheButtonAndAWideLayoutItsStrip() {
        val chrome = SeatLayerPickerChromeOptions()

        assertTrue(wanted(chrome, phone = true))
        assertFalse(chrome.floorStripFor(phone = true))
        assertFalse(wanted(chrome, phone = false))
        assertTrue(chrome.floorStripFor(phone = false))
    }

    @Test
    fun aPhoneKeepsItsStripWhereTheAppAsksForIt() {
        val asked = SeatLayerPickerChromeOptions(showFloorStripOnPhone = true)

        assertTrue(asked.floorStripFor(phone = true))
        assertFalse(wanted(asked, phone = true))
        // An app that turned the button off keeps a way to change the level.
        val noButton = SeatLayerPickerChromeOptions(showFloorSelector = false)
        assertTrue(noButton.floorStripFor(phone = true))
        assertFalse(wanted(noButton, phone = true))
    }

    @Test
    fun aWideLayoutWithoutItsStripHasTheButton() {
        val chrome = SeatLayerPickerChromeOptions(showFloorStrip = false)

        assertTrue(wanted(chrome, phone = false))
        assertTrue(wanted(chrome, phone = true))
        assertFalse(chrome.floorStripFor(phone = false))
    }

    @Test
    fun anAppsOwnStripLeavesTheButtonInItsPlace() {
        val asked = SeatLayerPickerChromeOptions(showFloorStripOnPhone = true)

        assertTrue(wanted(asked, phone = true, ownStrip = true))
    }

    @Test
    fun aMessageOnAPhoneKnowsHowHighTheButtonStands() {
        val chrome = SeatLayerPickerChromeOptions()
        val levels = listOf(
            SeatLayerPickerFloorInfo("lower", "Lower", 1),
            SeatLayerPickerFloorInfo("upper", "Upper", 2),
        )

        // On the middle of the round button opposite.
        assertEquals(14.dp, foot(levels, chrome))
        // Over the colour-blind toggle in the same corner.
        assertEquals(66.dp, foot(levels, SeatLayerPickerChromeOptions(showColorblindControl = true)))
        assertNull(foot(levels.take(1), chrome))
        assertNull(foot(levels, SeatLayerPickerChromeOptions(showFloorSelector = false)))
    }

    @Test
    fun theListOpensOverTheButtonInLineWithItsStart() {
        assertEquals(IntOffset(14, 600 - 8 - 150), open(BUTTON, LayoutDirection.Ltr))
        val end = IntRect(266, 600, 376, 636)
        assertEquals(IntOffset(376 - 168, 600 - 8 - 150), open(end, LayoutDirection.Rtl))
    }

    @Test
    fun theListOpensUnderAButtonWithNoRoomOverIt() {
        assertEquals(IntOffset(14, 136 + 8), open(IntRect(14, 100, 124, 136), LayoutDirection.Ltr))
    }

    @Test
    fun theListStaysInsideTheWindow() {
        val farEnd = open(IntRect(340, 600, 450, 636), LayoutDirection.Ltr)
        assertEquals(390 - 14 - 168, farEnd.x)
        val tall = PickerLevelListPosition(14, 8).calculatePosition(
            BUTTON,
            IntSize(390, 844),
            LayoutDirection.Ltr,
            IntSize(168, 700),
        )
        assertEquals(0, tall.y)
    }

    private fun foot(levels: List<SeatLayerPickerFloorInfo>, chrome: SeatLayerPickerChromeOptions): Dp? {
        val map = requireNotNull(pickerAccessScope().state.snapshot?.map)
        return pickerLevelButtonFoot(map.copy(floors = levels), chrome, ownStrip = false, phone = true)
    }

    private fun wanted(
        chrome: SeatLayerPickerChromeOptions,
        phone: Boolean,
        ownStrip: Boolean = false,
    ) = pickerLevelButtonWanted(chrome, ownStrip, phone)

    private fun open(anchor: IntRect, direction: LayoutDirection) =
        PickerLevelListPosition(inset = 14, gap = 8)
            .calculatePosition(anchor, IntSize(390, 844), direction, IntSize(168, 150))

    private companion object {
        val BUTTON = IntRect(14, 600, 124, 636)
    }
}
