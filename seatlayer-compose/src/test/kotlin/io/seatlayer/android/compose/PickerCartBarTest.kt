package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** The phone's cart in one row: the circle, the words and the checkout button. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerCartBarTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings()
    private var presses = 0

    /** What one press counts for. A new number gives the row a new press to call. */
    private var step by mutableIntStateOf(1)

    @Test
    public fun theCountTheTotalAndTheButtonStandInOneRow() {
        show(cart())

        val count = text(strings.ticketCount(3))
        val total = text("USD 234.00")
        val button = text(strings.continueToCheckout)
        assertTrue("$count is beside $total", count.right <= total.left)
        assertTrue("$total is beside $button", total.right <= button.left)
        val middle = (button.top + button.bottom) / 2
        val words = text("Section 102 · Row A · 12, 13, 14")
        assertTrue("$count and $words stand around $middle", count.top < middle && words.bottom > middle)
        assertTrue("the row is one row", bar().height < 70.dp)
    }

    @Test
    public fun theCircleAndTheWordsBothTurnTheList() {
        show(cart())

        composeRule.onNodeWithContentDescription(strings.expandCart)
            .assertWidthIsAtLeast(SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp)
            .assertHeightIsAtLeast(SeatLayerSizeTokens.MINIMUM_HIT_TARGET.dp)
            .performClick()
        assertEquals(1, presses)
        composeRule.onNodeWithText(strings.ticketCount(3)).performClick()
        assertEquals(2, presses)
    }

    @Test
    public fun aRowDrawnAgainUnderAFingerKeepsThePress() {
        show(cart())

        val words = composeRule.onNodeWithText(strings.ticketCount(3))
        words.performTouchInput { down(center) }
        composeRule.runOnIdle { step = 10 }
        composeRule.waitForIdle()
        words.performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(10, presses)
    }

    @Test
    public fun nothingInTheRowIsPressedWhileASeatCardAsks() {
        show(cart(asking = true), asking = true)

        composeRule.onAllNodesWithContentDescription(strings.expandCart).assertCountEquals(0)
        composeRule.onNodeWithText(strings.continueToCheckout).assertIsNotEnabled()
        composeRule.onNodeWithText("ticket", substring = true).performClick()
        assertEquals(0, presses)
    }

    @Test
    public fun largeTextOnANarrowPhoneSetsTheButtonUnderTheWordsAndCutsNothing() {
        show(cart(), width = 280.dp, fontScale = 2f)

        val count = text(strings.ticketCount(3))
        val button = text(strings.continueToCheckout)
        assertTrue("$button is under $count", button.top >= count.bottom)
        assertTrue("$button leaves the row", button.left >= 0.dp && button.right <= 280.dp)
        val total = text("USD 234.00")
        assertTrue("$total leaves the row", total.right <= 280.dp)
    }

    @Test
    public fun anAppsOwnWideButtonKeepsItsWidthUnderTheWords() {
        show(cart()) {
            Box(Modifier.fillMaxWidth().height(52.dp)) { Text("Pay now") }
        }

        val count = text(strings.ticketCount(3))
        val button = text("Pay now")
        assertTrue("$button is under $count", button.top >= count.bottom)
    }

    @Test
    public fun aClosedSaleIsSaidWithoutAButtonThatCanDoNothing() {
        val closed = pickerEvidenceScope(
            scenario = PickerEvidenceScenario.SectionFocus,
            themeMode = SeatLayerPickerThemeMode.Light,
            snapshotEdit = { it.copy(event = it.event.copy(salesClosed = true)) },
        )
        show(closed)

        text(strings.salesClosed)
        composeRule.onAllNodesWithText(strings.salesClosedCta).assertCountEquals(0)
    }

    @Test
    public fun heldSeatsCanStillBePaidForWhenSalesClose() {
        val held = pickerEvidenceScope(
            PickerEvidenceScenario.Cart,
            SeatLayerPickerThemeMode.Light,
            snapshotEdit = {
                it.copy(
                    event = it.event.copy(salesClosed = true),
                    hold = it.hold.copy(active = true, owner = "picker"),
                )
            },
        )
        show(held)

        text(strings.ticketCount(3))
        composeRule.onAllNodesWithText(strings.salesClosedCta).assertCountEquals(0)
    }

    private fun text(words: String, substring: Boolean = false): DpRect =
        node(words, substring).getUnclippedBoundsInRoot()

    /** The words of the row are one node to a screen reader, so they are found unmerged. */
    private fun node(words: String, substring: Boolean): SemanticsNodeInteraction =
        composeRule.onNodeWithText(words, substring = substring, useUnmergedTree = true)

    private fun bar(): DpRect =
        composeRule.onNodeWithTag(BAR).getUnclippedBoundsInRoot()

    private val DpRect.height: Dp get() = bottom - top

    private fun cart(asking: Boolean = false): SeatLayerPickerScope = pickerEvidenceScope(
        PickerEvidenceScenario.Cart,
        SeatLayerPickerThemeMode.Light,
        presentationOverride = SeatLayerPickerPresentationState(
            candidateSeat = if (asking) evidenceSuiteSeat() else null,
        ),
    )

    private fun show(
        scope: SeatLayerPickerScope,
        width: Dp = 390.dp,
        fontScale: Float = 1f,
        asking: Boolean = false,
        button: @Composable () -> Unit = { SeatLayerBookButton() },
    ) {
        composeRule.setContent {
            val density = LocalDensity.current.density
            SeatLayerPickerThemeProvider(
                mode = SeatLayerPickerThemeMode.Light,
                explicitTheme = scope.theme,
                branding = scope.state.snapshot?.branding,
            ) {
                CompositionLocalProvider(
                    LocalDensity provides Density(density, fontScale),
                    LocalSeatLayerPickerScope provides scope,
                ) {
                    val each = step
                    Box(Modifier.width(width)) {
                        PickerCartBar(
                            open = false,
                            asking = asking,
                            onToggle = { presses += each },
                            modifier = Modifier.testTag(BAR),
                            button = button,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private companion object {
        const val BAR = "the row"
    }
}
