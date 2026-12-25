package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** The light that crosses "Add seat" once, and the ring that breathes after it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerConfirmInviteTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private lateinit var invite: SeatLayerInvite
    private var inviting by mutableStateOf(true)
    private var composed = 0

    @Test
    public fun theLightCrossesOnceAndTheBreathFollowsIt() {
        show()

        composeRule.mainClock.advanceTimeBy(200)
        assertEquals(0f, invite.light.value)
        assertEquals(0f, invite.breath.value)

        composeRule.mainClock.advanceTimeBy(300)
        assertTrue(invite.light.value > 0f && invite.light.value < 1f)

        composeRule.mainClock.advanceTimeBy(1_600)
        assertEquals(1f, invite.light.value)
        assertTrue(invite.breath.value > 0.5f)

        composeRule.mainClock.advanceTimeBy(2_400)
        assertEquals("the light does not come back", 1f, invite.light.value)
    }

    @Test
    public fun aFrameOfItComposesNothing() {
        show()
        composeRule.mainClock.advanceTimeBy(100)
        val before = composed

        composeRule.mainClock.advanceTimeBy(5_000)

        assertNotEquals(0f, invite.light.value)
        assertEquals(before, composed)
    }

    @Test
    public fun itIsAtRestOnceItIsAnswered() {
        show()
        composeRule.mainClock.advanceTimeBy(1_900)
        assertNotEquals(0f, invite.breath.value)

        inviting = false
        composeRule.mainClock.advanceTimeBy(100)

        assertEquals(0f, invite.light.value)
        assertEquals(0f, invite.breath.value)
    }

    @Test
    public fun theLightIsDrawnOnlyOnItsWay() {
        for (rest in listOf(0f, 1f)) {
            val button = draw { drawInviteLight(rest, Color.Black) }
            for (x in 0 until WIDTH) assertEquals(0, button.alphaAt(x, HEIGHT / 2))
        }

        val early = draw { drawInviteLight(0.25f, Color.Black) }
        assertTrue(early.alphaAt(WIDTH / 8, HEIGHT / 2) > 40)
        assertEquals(0, early.alphaAt(WIDTH - 4, HEIGHT / 2))

        val late = draw { drawInviteLight(0.75f, Color.Black) }
        assertEquals(0, late.alphaAt(3, HEIGHT / 2))
        assertTrue(late.alphaAt(WIDTH - WIDTH / 8, HEIGHT / 2) > 40)
    }

    @Test
    public fun theRingKeepsItsSizeAndFades() {
        val middle = MARGIN + HEIGHT / 2
        val rest = draw(MARGIN) { drawInviteRing(0f, Color.Red) }
        assertEquals(0, rest.alphaAt(MARGIN - 2, middle))

        val half = draw(MARGIN) { drawInviteRing(0.5f, Color.Red) }
        val full = draw(MARGIN) { drawInviteRing(1f, Color.Red) }
        for (outside in listOf(2, 5)) {
            val deep = full.alphaAt(MARGIN - outside, middle)
            assertTrue(deep > 80)
            assertEquals(deep / 2f, half.alphaAt(MARGIN - outside, middle).toFloat(), 2f)
        }
        assertEquals("nothing past the ring", 0, full.alphaAt(MARGIN - 8, middle))
        assertEquals("nothing over the button", 0, full.alphaAt(MARGIN + WIDTH / 2, middle))
    }

    private fun show() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            invite = rememberSeatLayerInvite(inviting)
            SideEffect { composed += 1 }
            Box(
                Modifier
                    .size(200.dp, 44.dp)
                    .seatLayerInviteRing(invite, Color.Red)
                    .seatLayerInviteLight(invite, Color.Black),
            )
        }
    }

    private fun draw(margin: Int = 0, block: DrawScope.() -> Unit): ImageBitmap {
        val image = ImageBitmap(WIDTH + 2 * margin, HEIGHT + 2 * margin)
        val canvas = Canvas(image)
        canvas.translate(margin.toFloat(), margin.toFloat())
        CanvasDrawScope().draw(
            Density(1f),
            LayoutDirection.Ltr,
            canvas,
            Size(WIDTH.toFloat(), HEIGHT.toFloat()),
            block,
        )
        return image
    }

    private fun ImageBitmap.alphaAt(x: Int, y: Int): Int = asAndroidBitmap().getPixel(x, y) ushr 24

    private companion object {
        const val WIDTH = 200
        const val HEIGHT = 44
        const val MARGIN = 10
    }
}
