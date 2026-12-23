package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerFloorInfo
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** What the picker's parts do where their words or their rows do not fit. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerLittleRoomTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")

    @Test
    public fun ticketTypesThatAllShowLeaveThePriceToTheirRows() {
        card(600.dp)

        composeRule.onAllNodesWithText(ADULT, useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    public fun theFirstLineHasThePriceOfTheChosenTypeWhereTheTypesScroll() {
        card(250.dp)

        composeRule.onAllNodesWithText(ADULT, useUnmergedTree = true).assertCountEquals(2)
        composeRule.onNodeWithText(strings.addSeat).assertIsDisplayed()

        composeRule.onNodeWithText("Child").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText(ADULT, useUnmergedTree = true).assertCountEquals(1)
        composeRule.onAllNodesWithText(CHILD, useUnmergedTree = true).assertCountEquals(2)
    }

    @Test
    public fun theCardIsReadSeatThenPriceThenCategory() {
        card(250.dp)

        val price = composeRule.onAllNodesWithText(ADULT, useUnmergedTree = true)[0]
        val category = composeRule.onNodeWithText("Standard", useUnmergedTree = true)
        val name = composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription) and
                SemanticsMatcher.expectValue(SemanticsProperties.TraversalIndex, 0f),
            useUnmergedTree = true,
        )

        name.assertExists()
        assertEquals(1f, price.order())
        assertEquals(2f, category.order())
    }

    @Test
    public fun theAnswerIsAButton() {
        card(600.dp)

        composeRule.onNodeWithText(strings.addSeat)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
    }

    @Test
    public fun theAnswersOfAQuantityQuestionStackWhereAWordHasNoRoom() {
        show {
            Box(Modifier.width(300.dp)) { PromptActions(LONG_WORD, onCancel = {}, onConfirm = {}) }
        }

        val confirm = composeRule.onNodeWithText(LONG_WORD).getUnclippedBoundsInRoot()
        val cancel = composeRule.onNodeWithText(strings.cancel).getUnclippedBoundsInRoot()
        assertTrue("$confirm is over $cancel", confirm.bottom <= cancel.top)
        val word = composeRule.onNodeWithText(LONG_WORD, useUnmergedTree = true).layout()
        assertEquals("the word is whole", 1, word.lineCount)
    }

    @Test
    public fun theAnswersStandSideBySideWhereTheirWordsFit() {
        show {
            Box(Modifier.width(300.dp)) {
                PromptActions(strings.selectTable, onCancel = {}, onConfirm = {})
            }
        }

        val confirm = composeRule.onNodeWithText(strings.selectTable).getUnclippedBoundsInRoot()
        val cancel = composeRule.onNodeWithText(strings.cancel).getUnclippedBoundsInRoot()
        assertTrue("$cancel is before $confirm", cancel.right <= confirm.left)
    }

    @Test
    public fun theSceneSaysTheWholeSeatAndDropsTheWordsAfterItFirst() {
        show {
            Column {
                listOf(WIDE, MIDDLE, NARROW).forEach { width ->
                    Box(Modifier.width(width).testTag("$width")) {
                        PickerImmersiveCaption(SEAT, after = strings.viewFromYourSeat)
                    }
                }
            }
        }

        fun height(width: Dp) = composeRule.onNodeWithTag("$width").getUnclippedBoundsInRoot().height
        assertEquals("one line without the last words", height(WIDE).value, height(MIDDLE).value, 0.5f)
        assertTrue("another line before the seat is cut", height(NARROW) > height(WIDE))
        // A screen reader hears all of it at any width.
        composeRule.onAllNodesWithText("$SEAT · ${strings.viewFromYourSeat}").assertCountEquals(3)
    }

    @Test
    public fun aLevelIsNamedWholeInTheList() {
        val scenario = PickerEvidenceScenario.SectionFocus
        composeRule.showWholePicker(
            pickerEvidenceScope(
                scenario,
                SeatLayerPickerThemeMode.Light,
                presentationOverride = SeatLayerPickerPresentationState(),
                snapshotEdit = {
                    it.copy(
                        map = it.map.copy(
                            floors = listOf(
                                SeatLayerPickerFloorInfo("floor-1", "Lower", 1),
                                SeatLayerPickerFloorInfo("floor-2", LONG_LEVEL, 2),
                            ),
                        ),
                    )
                },
            ),
            scenario,
        )
        composeRule.onNodeWithContentDescription("Floor, Lower").performClick()
        composeRule.waitForIdle()

        val name = composeRule.onNodeWithText(LONG_LEVEL, useUnmergedTree = true).layout()
        assertTrue("on ${name.lineCount} lines", name.lineCount > 1)
        assertFalse(name.hasVisualOverflow)
    }

    private fun card(height: Dp) = show {
        Box(Modifier.width(360.dp).height(height)) {
            SeatLayerConfirmCardBody(
                seat = evidenceCardSeat().copy(accessibility = emptyList()),
                intent = SeatLayerPickerCardIntent.Add,
                answered = false,
                onAnswered = {},
            )
        }
    }

    private fun show(content: @Composable () -> Unit) {
        val scope = pickerEvidenceScope(
            PickerEvidenceScenario.Confirmation,
            SeatLayerPickerThemeMode.Light,
        )
        composeRule.setContent {
            SeatLayerPickerThemeProvider(
                mode = SeatLayerPickerThemeMode.Light,
                explicitTheme = scope.theme,
                branding = null,
            ) {
                CompositionLocalProvider(LocalSeatLayerPickerScope provides scope, content = content)
            }
        }
        composeRule.waitForIdle()
    }

    private fun SemanticsNodeInteraction.order(): Float? =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.TraversalIndex)

    private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.single()
    }

    private companion object {
        const val ADULT = "USD 78.00"
        const val CHILD = "USD 46.00"
        const val LONG_WORD = "Reservierungsbestätigung"
        const val LONG_LEVEL = "Upper Grand Circle and the Royal Gallery Boxes of the North Wing"
        const val SEAT = "Golden Circle · Row B · Seat 4"
        val WIDE = 380.dp
        val MIDDLE = 250.dp
        val NARROW = 130.dp
    }
}
