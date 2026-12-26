package io.seatlayer.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When a page that the system ended is loaded again. */
class SeatLayerPageRecoveryTest {
    private var now = 0L
    private val recovery = SeatLayerPageRecovery { now }

    private fun replaced(): Boolean {
        if (!recovery.lost() || !recovery.replaceNow(shown = true)) return false
        recovery.loading()
        return true
    }

    @Test
    fun aPageOfAnAppInTheBackgroundWaitsUntilItIsSeen() {
        assertTrue(recovery.lost())
        assertFalse(recovery.replaceNow(shown = false))
        assertTrue(recovery.replaceNow(shown = true))
        assertFalse("one page for one loss", recovery.replaceNow(shown = true))
    }

    @Test
    fun aMapThatLostNoPageLoadsNothingWhenItIsSeen() {
        assertFalse(recovery.replaceNow(shown = true))
        recovery.lost()
        recovery.loading()
        assertFalse("the app loaded it meanwhile", recovery.replaceNow(shown = true))
    }

    @Test
    fun theThirdPageWithinAMinuteIsNotReplaced() {
        assertTrue(replaced())
        now = 20_000
        assertTrue(replaced())
        now = 59_999
        assertFalse(replaced())
    }

    @Test
    fun aLossOfLongAgoDoesNotCount() {
        assertTrue(replaced())
        now = 20_000
        assertTrue(replaced())
        now = 60_000
        assertTrue(replaced())
    }

    @Test
    fun aLoadTheBuyerAsksForStartsTheCountAgain() {
        repeat(2) { assertTrue(replaced()) }
        assertFalse(replaced())
        recovery.loading()
        repeat(2) { assertTrue(replaced()) }
        assertFalse(replaced())
    }
}
