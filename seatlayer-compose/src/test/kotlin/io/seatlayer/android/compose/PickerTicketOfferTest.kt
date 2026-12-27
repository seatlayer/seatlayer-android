package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPickerState
import io.seatlayer.android.SeatLayerPickerThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** What a ticket offer adds to the picker, and what an event without one keeps. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerTicketOfferTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")

    // On a phone.

    @Test
    public fun aPriceChipStrikesThePriceBefore() {
        picker()

        val before = text(BEFORE).onFirst()
        assertEquals(TextDecoration.LineThrough, layoutOf(before).layoutInput.style.textDecoration)
        val now = text(NOW).onFirst()
        assertTrue(before.getUnclippedBoundsInRoot().right <= now.getUnclippedBoundsInRoot().left)
        composeRule.onNodeWithContentDescription("Standard — $NOW, Early bird").assertExists()
        // The chip has no room for the mark.
        marks().assertCountEquals(1)
    }

    @Test
    public fun theBannerStandsInTheOpenCartOnly() {
        picker(
            scope {
                val ticket = evidenceTicketLine("A-12", "Section 102", "A", "12")
                it.copy(cartLines = listOf(ticket), ticketCount = 1).withOffer()
            },
        )
        composeRule.onNodeWithContentDescription(SPOKEN).assertIsNotDisplayed()

        composeRule.onNodeWithContentDescription(strings.expandCart).performClick()
        composeRule.settle()

        val banner = composeRule.onNodeWithContentDescription(SPOKEN)
        banner.assertIsDisplayed()
        val ticket = text("Section 102", substring = true).onFirst()
        assertTrue(
            banner.getUnclippedBoundsInRoot().bottom < ticket.getUnclippedBoundsInRoot().top,
        )
    }

    @Test
    public fun theBannerIsReadAsOneAndNotAnnounced() {
        show(scope()) { SeatLayerPickerOfferBanner() }

        val banner = composeRule.onNodeWithContentDescription(SPOKEN)
        banner.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.LiveRegion))
        listOf("Current ticket offer", "Early bird", OFFER_LINE).forEach { words ->
            text(words).assertCountEquals(1)
        }
    }

    @Test
    public fun theInfoButtonSaysHowTheOfferWorks() {
        val base = scope()
        var current by mutableStateOf(base.state)
        show(following(base) { current }) { SeatLayerPickerOfferBanner() }
        val info = composeRule.onNodeWithContentDescription(OFFER_INFO)
        val reach = info.getUnclippedBoundsInRoot()
        assertEquals(44f, (reach.right - reach.left).value, ROUNDING)
        assertEquals(44f, (reach.bottom - reach.top).value, ROUNDING)
        text(OFFER_DETAIL).assertCountEquals(0)
        info.assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Expand))

        info.performClick()
        composeRule.settle()

        composeRule.onNodeWithText(OFFER_DETAIL).assertIsDisplayed()
        info.assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Collapse))
        info.assert(SemanticsMatcher.keyNotDefined(SemanticsActions.Expand))

        // The next minute keeps it open.
        current = current.with { it.copy(offer = evidenceOffer("USD 60.00 · 1m left")) }
        composeRule.settle()
        text("USD 60.00 · 1m left").assertCountEquals(1)
        text(OFFER_DETAIL).assertCountEquals(1)

        // The offer's end takes all of it away.
        current = current.with { it.copy(offer = null) }
        composeRule.settle()
        text("Early bird").assertCountEquals(0)
        text(OFFER_DETAIL).assertCountEquals(0)
        marks().assertCountEquals(0)
    }

    @Test
    public fun anOfferOnTicketTypesSaysItsNameAndItsEndOnly() {
        val scope = scope { it.withOffer(evidenceOfferOnTypes()) }
        show(scope) {
            Column {
                Box(Modifier.width(360.dp)) { SeatLayerPickerOfferBanner() }
                SeatLayerPriceLegend()
            }
        }

        composeRule.onNodeWithContentDescription("Members week, 2d 5h left").assertIsDisplayed()
        val name = bounds("Members week")
        val end = bounds("2d 5h left")
        assertTrue("$end is not beside $name", end.left > name.right && end.top < name.bottom)
        composeRule.onAllNodesWithContentDescription(OFFER_INFO).assertCountEquals(0)
        // The category alone names no price before; its type does.
        text(BEFORE).assertCountEquals(0)
    }

    @Test
    public fun theEndGoesUnderANameThatNeedsTheRoom() {
        val offer = evidenceOfferOnTypes().copy(name = "Members and friends of the house")
        show(scope { it.withOffer(offer) }) {
            Box(Modifier.width(240.dp)) { SeatLayerPickerOfferBanner() }
        }

        val name = bounds(offer.name)
        val end = bounds(offer.line)
        assertTrue("$end is not under $name", end.top >= name.bottom)
        assertTrue("$end leaves the banner", end.right <= 240.dp)
    }

    @Test
    public fun aTicketOnOfferHasTheMarkAndSaysTheOffer() {
        show(scope(PickerEvidenceScenario.Cart)) { SeatLayerPickerCartList() }

        // The three seats of one row share their price, and its mark.
        marks().assertCountEquals(1)
        composeRule.onAllNodesWithContentDescription("Early bird, $NOW", substring = true)
            .assertCountEquals(3)
    }

    @Test
    public fun aWholeSuiteHasItsOwnPriceAndNoMark() {
        val scope = scope(capabilities = listOf("whole-suites-v1")) { snapshot ->
            val suite = snapshot.withOffer().withSuite()
            suite.copy(
                categories = suite.categories.map {
                    it.copy(onOffer = suite.categories.first().onOffer)
                },
            )
        }
        show(scope) { SeatLayerPickerCartList() }

        text("Suite 4", substring = true).assertCountEquals(1)
        // The one mark is on the ticket sold on its own.
        marks().assertCountEquals(1)
        composeRule.onAllNodesWithContentDescription("Suite 4", substring = true)
            .fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
            .forEach { spoken -> assertFalse(spoken, "Early bird" in spoken) }
    }

    @Test
    public fun theSeatCardNamesTheOfferOnItsTicketType() {
        show(scope { it.withOffer(evidenceOfferOnTypes()) }) {
            SeatLayerPickerTierChoices(
                seat = evidenceCardSeat(),
                selectedTierId = "adult",
                onTierSelected = {},
            )
        }

        text("Members week").assertCountEquals(1)
        marks().assertCountEquals(1)
        val type = bounds("Adult")
        val offer = bounds("Members week")
        assertTrue("$offer is not after $type", offer.left >= type.right)
        assertTrue("$offer is on the line of $type", offer.top < type.bottom)
        assertTrue("$offer is not on the first type", offer.bottom <= bounds("Child").top)
    }

    @Test
    public fun largeTextKeepsEveryWordOfTheBanner() {
        show(scope(), fontScale = 2f) {
            Box(Modifier.width(320.dp)) { SeatLayerPickerOfferBanner() }
        }

        listOf("Current ticket offer", "Early bird", OFFER_LINE).forEach { words ->
            val bounds = bounds(words)
            assertTrue("$words at $bounds", bounds.left >= 0.dp && bounds.right <= 320.dp)
            val layout = layoutOf(text(words).onFirst())
            assertFalse("$words is cut", layout.didOverflowHeight)
        }
    }

    // Beside the map.

    @Test
    public fun theBannerStandsOverThePricesAndARowHasTheMark() {
        tablet()
        picker()

        val banner = composeRule.onNodeWithContentDescription(SPOKEN)
        banner.assertIsDisplayed()
        val heading = bounds(strings.ticketPrices)
        assertTrue(banner.getUnclippedBoundsInRoot().bottom < heading.top)
        // One in the banner, one in the row of the price on offer.
        marks().assertCountEquals(2)
        val mark = marks()[1].getUnclippedBoundsInRoot()
        assertTrue("$mark is not after the name", mark.left >= bounds("Standard").right)
        val before = bounds(BEFORE)
        val now = bounds(NOW)
        assertTrue("$before is not before $now", before.right <= now.left)
        assertEquals(before.middle(), now.middle(), 2f)
        composeRule.onNodeWithContentDescription("Standard — $NOW, Early bird").assertExists()
    }

    @Test
    public fun aSoldOutPriceShowsNeitherTheMarkNorThePriceBefore() {
        tablet()
        picker(scope(capabilities = listOf("category-availability-v1")) { it.withOffer(free = 0) })

        marks().assertCountEquals(1)
        text(BEFORE).assertCountEquals(0)
        // Its own price is struck now, for nobody can pay it.
        assertEquals(
            TextDecoration.LineThrough,
            layoutOf(text(NOW).onFirst()).layoutInput.style.textDecoration,
        )
    }

    @Test
    public fun anEventWithoutAnOfferLooksAsBefore() {
        tablet()
        picker(scope { it })

        marks().assertCountEquals(0)
        text("Early bird").assertCountEquals(0)
    }

    private fun tablet() = RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")

    private fun marks() =
        composeRule.onAllNodesWithTag(PICKER_OFFER_MARK_TAG, useUnmergedTree = true)

    private fun text(words: String, substring: Boolean = false) =
        composeRule.onAllNodesWithText(words, substring = substring, useUnmergedTree = true)

    private fun bounds(words: String): DpRect = text(words).onFirst().getUnclippedBoundsInRoot()

    private fun DpRect.middle(): Float = (top.value + bottom.value) / 2

    private fun picker(scope: SeatLayerPickerScope = scope()) =
        composeRule.showWholePicker(scope, PickerEvidenceScenario.SectionFocus)

    private fun scope(
        scenario: PickerEvidenceScenario = PickerEvidenceScenario.SectionFocus,
        capabilities: List<String> = emptyList(),
        edit: (SeatLayerPickerSnapshot) -> SeatLayerPickerSnapshot = { it.withOffer() },
    ): SeatLayerPickerScope = pickerEvidenceScope(
        scenario = scenario,
        themeMode = SeatLayerPickerThemeMode.Light,
        extraCapabilities = listOf("ticket-offer-v1") + capabilities,
        presentationOverride = SeatLayerPickerPresentationState(),
        snapshotEdit = edit,
    )

    /** [base] with a state that the test changes, as a new snapshot of the page does. */
    private fun following(base: SeatLayerPickerScope, now: () -> SeatLayerPickerState) =
        object : SeatLayerPickerScope by base {
            override val state: SeatLayerPickerState get() = now()
        }

    private fun SeatLayerPickerState.with(
        edit: (SeatLayerPickerSnapshot) -> SeatLayerPickerSnapshot,
    ): SeatLayerPickerState = copy(snapshot = snapshot?.let(edit))

    private fun show(
        scope: SeatLayerPickerScope,
        fontScale: Float = 1f,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            val density = LocalDensity.current.density
            SeatLayerPickerThemeProvider(
                mode = SeatLayerPickerThemeMode.Light,
                explicitTheme = scope.theme,
                branding = null,
            ) {
                CompositionLocalProvider(
                    LocalDensity provides Density(density, fontScale),
                    LocalSeatLayerPickerScope provides scope,
                    LocalSeatLayerPickerCapture provides true,
                    content = content,
                )
            }
        }
        composeRule.settle()
    }

    private fun layoutOf(node: SemanticsNodeInteraction): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single()
    }

    private companion object {
        const val NOW = "USD 60.00"
        const val BEFORE = "USD 75.00"
        const val SPOKEN = "Current ticket offer, Early bird, $OFFER_LINE"

        /** Bounds are whole pixels, which are not whole points. */
        const val ROUNDING = 0.5f
    }
}
