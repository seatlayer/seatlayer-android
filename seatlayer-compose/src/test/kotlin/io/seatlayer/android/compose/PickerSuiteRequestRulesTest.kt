package io.seatlayer.android.compose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules behind the card and the form of a suite without a price, with no screen in the way. */
public class PickerSuiteRequestRulesTest {
    @Test
    public fun theReadyMadePickerAsksByItselfAndALayoutOfYourOwnOnRequest() {
        val usual = SeatLayerPickerOptions()
        assertTrue(usual.suiteRequestsFor(readyMadeLayout = true))
        assertFalse(usual.suiteRequestsFor(readyMadeLayout = false))

        val noCards = usual.copy(chrome = SeatLayerPickerChromeOptions(showConfirmCard = false))
        assertFalse(noCards.suiteRequestsFor(readyMadeLayout = true))
        listOf(true, false).forEach { readyMade ->
            assertTrue(noCards.copy(suiteRequests = true).suiteRequestsFor(readyMade))
            assertFalse(usual.copy(suiteRequests = false).suiteRequestsFor(readyMade))
            assertFalse(
                usual.copy(readOnly = true, suiteRequests = true).suiteRequestsFor(readyMade),
            )
        }
        assertEquals(true, usual.copy(suiteRequests = true).behavior().suiteRequests)
        assertEquals(null, usual.behavior().suiteRequests)
    }

    @Test
    public fun aFieldTakesNoMoreThanItsLimit() {
        assertEquals("Dana", pickerWithinLimit("Dan", "Dana", limit = 4))
        assertEquals("Dana", pickerWithinLimit("", "Dana Cole", limit = 4))
        // A letter typed in the middle of a full field pushes no other out.
        assertEquals("Dana", pickerWithinLimit("Dana", "Dxana", limit = 4))
        // No character is cut in half.
        assertEquals("Dan", pickerWithinLimit("", "Dan\uD83C\uDF9F", limit = 4))
    }

    @Test
    public fun theCardFollowsAPushAndLeavesWhereItWasMeant() {
        assertEquals(40f, pickerCardPushed(40f))
        assertEquals(72f, pickerCardPushed(72f))
        assertEquals(82f, pickerCardPushed(102f), 0.01f)
        assertEquals(-5f, pickerCardPushed(-30f))

        assertFalse(pickerCardPushedAway(drag = 40f, velocity = 100f))
        assertTrue(pickerCardPushedAway(drag = 72f, velocity = 0f))
        assertTrue(pickerCardPushedAway(drag = 20f, velocity = 700f))
        assertFalse(pickerCardPushedAway(drag = 20f, velocity = -900f))
    }

    @Test
    public fun thePickerKeepsItsHeightWhileTheKeyboardIsUp() {
        val size = PickerStillHeight()
        assertEquals(800, size.of(390, 800, still = false))
        assertEquals(800, size.of(390, 800, still = true))
        assertEquals(800, size.of(390, 500, still = true))
        // Turned on its side it has another size, which it keeps in turn.
        assertEquals(390, size.of(800, 390, still = true))
        assertEquals(390, size.of(800, 200, still = true))
        // With no form up the keyboard of another field moves it as before.
        assertEquals(200, size.of(800, 200, still = false))
    }
}
