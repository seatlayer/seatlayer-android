package io.seatlayer.android.compose

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerHold
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/**
 * What moves without end is drawn anew and never composed anew. A phone that loads
 * a map, or counts a buyer's last minute, has other work to do.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerMovementTest {
    @get:Rule
    public val composeRule = createComposeRule()

    @Test
    public fun theWaitForTheMapComposesNothing() {
        assertEquals(0L, compositionsOf { SeatLayerPickerLoadingView() })
    }

    @Test
    public fun theLastMinuteOfAHoldComposesNothingBetweenItsSeconds() {
        val now = 1_800_000_000_000L
        val hold = SeatLayerPickerHold(
            active = true,
            expiresAt = (now + 30_000L).toDouble(),
            owner = "picker",
        )
        assertEquals(
            0L,
            compositionsOf(pickerAccessScope(hold = hold)) {
                CompositionLocalProvider(LocalSeatLayerPickerClock provides { now }) {
                    SeatLayerPickerHoldCountdown()
                }
            },
        )
    }

    /** The measure itself: it sees a movement that composes on every frame. */
    @Test
    public fun aMovementThatComposesIsCounted() {
        val counted = compositionsOf {
            val pale by rememberInfiniteTransition(label = "composed").animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(durationMillis = 1_000)),
                label = "composed",
            )
            Box(Modifier.size(20.dp).alpha(pale))
        }
        assertTrue("counted $counted", counted > 100)
    }

    /** How often [content] is composed in four seconds, once it stands. */
    private fun compositionsOf(
        scope: SeatLayerPickerScope = pickerAccessScope(),
        content: @Composable () -> Unit,
    ): Long {
        // Without this a test holds every endless movement still.
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            SeatLayerPickerThemeProvider(
                mode = SeatLayerPickerThemeMode.Light,
                explicitTheme = scope.theme,
                branding = null,
            ) {
                CompositionLocalProvider(LocalSeatLayerPickerScope provides scope, content = content)
            }
        }
        composeRule.mainClock.advanceTimeBy(1_000)
        val before = changes()
        composeRule.mainClock.advanceTimeBy(4_000)
        return changes() - before
    }

    private fun changes(): Long =
        Recomposer.runningRecomposers.value.sumOf { recomposer -> recomposer.changeCount }
}
