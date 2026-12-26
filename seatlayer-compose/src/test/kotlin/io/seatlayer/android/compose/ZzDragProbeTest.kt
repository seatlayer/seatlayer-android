package io.seatlayer.android.compose

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.roundToInt

@RunWith(AndroidJUnit4::class)
public class ZzDragProbeTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private fun probe(moves: Boolean): String {
        var x by mutableFloatStateOf(0f)
        var sum = 0f
        var v = 0f
        val deltas = mutableListOf<Float>()
        composeRule.setContent {
            Box(Modifier.width(300.dp).height(60.dp).testTag("p")) {
                Box(
                    Modifier.offset { IntOffset(if (moves) x.roundToInt() else 0, 0) }.fillMaxSize().draggable(
                        rememberDraggableState { d -> x += d; sum += d; deltas += d },
                        Orientation.Horizontal,
                        onDragStopped = { v = it },
                    ),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
        val p = composeRule.onNodeWithTag("p")
        p.performTouchInput { down(center) }
        repeat(9) {
            p.performTouchInput { moveBy(Offset(-24f, 0f), 16) }
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
        p.performTouchInput { up() }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        return "sum $sum v $v deltas $deltas"
    }

    @Test
    public fun moving(): Unit = assertEquals("x", probe(true))

    @Test
    public fun still(): Unit = assertEquals("x", probe(false))
}
