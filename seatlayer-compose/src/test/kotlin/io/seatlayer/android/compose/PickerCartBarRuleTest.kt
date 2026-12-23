package io.seatlayer.android.compose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where the button of the phone's cart row stands, from the widths of its words. */
public class PickerCartBarRuleTest {
    /** Words of these widths with a space of four between them. */
    private fun words(vararg parts: Float) =
        PickerCartBarWidths(parts.sum() + SPACE * (parts.size - 1), parts.toList())

    @Test
    public fun aShortLabelKeepsItsOwnWidthBesideTheWords() {
        val label = words(60f, 50f)
        val plan = pickerCartBarPlan(INNER, listOf(label), listOf(label), labelIsOwn = true)

        assertFalse(plan.under)
        assertEquals(114f + 28f + 1f, plan.buttonWidth, 0.001f)
        assertEquals(0, plan.letters)
    }

    @Test
    public fun aButtonIsNeverNarrowerThanItsLeastWidth() {
        val label = words(30f)
        val plan = pickerCartBarPlan(INNER, listOf(label), listOf(label), labelIsOwn = true)

        assertEquals(SeatLayerSizeTokens.CART_BAR_BUTTON_MIN_WIDTH, plan.buttonWidth, 0.001f)
    }

    @Test
    public fun aLongLabelTakesTwoBalancedLinesAndUnderHalfOfTheRow() {
        // "Hold seats & checkout" is wider than the button's own share.
        val label = words(36f, 36f, 12f, 66f)
        val plan = pickerCartBarPlan(INNER, listOf(label), listOf(label), labelIsOwn = true)

        assertFalse(plan.under)
        assertEquals(INNER * SeatLayerSizeTokens.CART_BAR_BUTTON_MAX_SHARE, plan.buttonWidth, 0.001f)
        assertEquals(2, label.linesIn(plan.textWidth))
        // Balanced: the first line does not run on and leave one word under it.
        assertTrue("${plan.textWidth}", plan.textWidth < 90f)
    }

    @Test
    public fun wordsThatNeedMoreGoUnderInEveryState() {
        val short = words(40f)
        val long = words(170f, 60f)
        val plan = pickerCartBarPlan(INNER, listOf(short, long), listOf(short), labelIsOwn = true)

        assertTrue(plan.under)
        assertEquals(INNER, plan.buttonWidth, 0.001f)
    }

    @Test
    public fun aLabelOfThePagesOwnGetsSmallerBeforeItTakesAThirdLine() {
        val own = listOf(words(60f, 50f))
        val large = words(90f, 90f, 90f)
        val small = words(64f, 64f, 64f)
        val plan = pickerCartBarPlan(INNER, own, listOf(large, small, small), labelIsOwn = false)

        assertFalse(plan.under)
        assertEquals(1, plan.letters)
        // Nothing fits: the smallest letters, and as many lines as they need.
        val never = pickerCartBarPlan(INNER, own, listOf(large, large, large), labelIsOwn = false)
        assertEquals(2, never.letters)
        assertFalse(never.under)
    }

    @Test
    public fun aScriptWithoutSpacesBreaksBetweenItsLetters() {
        assertEquals(listOf("Hold", "seats", "&", "checkout"), pickerCartBarParts("Hold seats & checkout"))
        assertEquals(listOf("保", "留", "座", "位"), pickerCartBarParts("保留座位"))
        assertEquals(listOf("좌석", "선택"), pickerCartBarParts("좌석 선택"))
    }

    private companion object {
        const val SPACE = 4f

        /** A phone of 390 inside the row's padding. */
        const val INNER = 366f
    }
}
