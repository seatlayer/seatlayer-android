package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.seatlayer.android.SeatLayerPickerCategory
import io.seatlayer.android.SeatLayerPickerCategoryTier
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPriceOffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/**
 * What the prices say on the phone's chips and in the wide list: the prices of the
 * places on sale, whole suites as one, and "Free".
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PickerPriceLinesTest {
    @get:Rule
    public val composeRule = createComposeRule()

    private val strings = SeatLayerPickerStrings.localized("en-US")

    // The lines.

    @Test
    public fun aLineHasBothEndsForTheListAndTheFloorForAChip() {
        val lines = lines(evidenceHall() + pricedCategory("press", "Terrace"))

        assertEquals(
            listOf("Stalls", "Balcony", "Suites", "Whole suite", "Loges", "Terrace"),
            lines.map(PickerPriceLine::label),
        )
        assertEquals(
            listOf("€30–€40", "€0", "€600", "€9000–€12000", "On request", null),
            lines.map(PickerPriceLine::range),
        )
        assertEquals(
            listOf("€30+", "€0", "€600", "€9000+", "On request", null),
            lines.map(PickerPriceLine::floor),
        )
    }

    @Test
    public fun bothLinesOfACategoryFilterByItAndAreToldApart() {
        val both = lines(evidenceHall()).filter { it.category.key == "suites" }

        assertEquals(2, both.size)
        assertEquals(2, both.map(PickerPriceLine::key).toSet().size)
    }

    @Test
    public fun anOfferBelongsToTheCategorysOwnLine() {
        val offer = SeatLayerPriceOffer("Early bird", earlyBird = true, previousPrice = 750.0)
        val (own, whole) = lines(listOf(evidenceHall()[2].copy(onOffer = offer)))

        assertEquals(offer, own.offer)
        assertEquals("€750", own.before)
        assertNull(whole.offer)
        assertNull(whole.before)
    }

    @Test
    public fun theCountOfSeatsIsSaidOfTheSeatsAndSoldOutOfBothLines() {
        val suites = evidenceHall()[2]

        val left = lines(listOf(suites.copy(free = 12)), counted = true)
        assertEquals(
            listOf("Suites — €600 · 12", "Whole suite — €9000–€12000"),
            left.map { it.spoken(it.range, "Sold out") },
        )
        val gone = lines(listOf(suites.copy(free = 0)), counted = true)
        assertEquals(
            listOf("Suites — €600, Sold out", "Whole suite — €9000–€12000, Sold out"),
            gone.map { it.spoken(it.range, "Sold out") },
        )
        // A page that does not count has not said that nothing is left.
        assertTrue(lines(listOf(suites.copy(free = 0))).none(PickerPriceLine::soldOut))
    }

    @Test
    public fun whereNothingCostsAnythingTheLinesAreNamesOnly() {
        val offer = SeatLayerPriceOffer("Early bird", previousPrice = 20.0)
        val free = listOf(
            pricedCategory("a", "Stalls", from = 0.0).copy(onOffer = offer),
            pricedCategory("b", "Terrace"),
        )

        assertTrue(pickerAllFree(free))
        lines(free).forEach { line ->
            assertNull(line.range)
            assertNull(line.floor)
            assertNull(line.offer)
            assertNull(line.before)
        }
        // A category that is not on sale does not count.
        val paid = pricedCategory("c", "Boxes", from = 60.0)
        assertNull(lines(free + paid.copy(notForSale = true)).first().range)
        assertEquals("€0", lines(free + paid).first().range)
        assertTrue(!pickerAllFree(listOf(evidenceHall()[3].copy(priceMin = 0.0, priceMax = 0.0))))
    }

    // Beside the map.

    @Test
    public fun theWideListPrintsBothEndsAndALineForWholeSuites() {
        tablet()
        val filters = mutableListOf<String>()
        picker(
            pickerPriceScope(
                evidenceHall() + pricedCategory("press", "Terrace"),
                answer = { name, payload ->
                    if (name == "picker.setCategoryFilter") filters += payload.toString()
                    null
                },
            ),
        )

        texts(strings.ticketPrices).assertCountEquals(1)
        listOf(
            "Stalls — €30–€40",
            "Balcony — Free",
            "Suites — €600",
            "Whole suite — €9,000–€12,000",
            "Loges — On request",
            "Terrace",
        ).forEach { composeRule.onNodeWithContentDescription(it).assertExists() }
        val own = composeRule.onNodeWithContentDescription("Suites — €600").getUnclippedBoundsInRoot()
        val whole = composeRule.onNodeWithText("Whole suite")
        assertTrue(whole.getUnclippedBoundsInRoot().top > own.top)

        // Either line of a category filters the map by it.
        whole.performClick()
        composeRule.settle()
        assertTrue("$filters", "\"suites\"" in filters.single())
    }

    @Test
    public fun whereEverythingIsFreeTheWideListNamesCategoriesOnly() {
        tablet()
        picker(
            pickerPriceScope(
                listOf(
                    pricedCategory("a", "Stalls", from = 0.0),
                    pricedCategory("b", "Balcony", from = 0.0),
                ),
            ),
        )

        texts(strings.seatCategories).assertCountEquals(1)
        texts(strings.ticketPrices).assertCountEquals(0)
        texts(strings.free).assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Stalls").assertExists()
    }

    @Test
    public fun anAppThatFormatsAmountsWritesZeroItselfInTheWideList() {
        tablet()
        picker(pickerPriceScope(formatter = { amount, _ -> "${amount.toInt()} pts" }))

        composeRule.onNodeWithContentDescription("Balcony — 0 pts").assertExists()
        composeRule.onNodeWithContentDescription("Stalls — 30 pts–40 pts").assertExists()
    }

    @Test
    public fun atALargeTextSizeALongPriceOfTheWideListGoesUnderItsName() {
        tablet()
        val hall = listOf(
            pricedCategory("stalls", "Stalls", from = 30.0, to = 40.0),
            pricedCategory("boxes", "Season boxes", from = 1_900_000.0, to = 2_400_000.0),
        )
        composeRule.showWholePicker(pickerPriceScope(hall), PickerEvidenceScenario.SectionFocus, fontScale = 2f)

        val name = texts("Season boxes").onFirst().getUnclippedBoundsInRoot()
        val price = texts("€1,900,000–€2,400,000").onFirst().getUnclippedBoundsInRoot()
        assertTrue("$price is not under $name", price.top >= name.bottom)
        // A short one stays beside its name.
        val short = texts("Stalls").onFirst().getUnclippedBoundsInRoot()
        val spread = texts("€30–€40").onFirst().getUnclippedBoundsInRoot()
        assertTrue("$spread is not beside $short", spread.left > short.right && spread.top < short.bottom)
        assertEquals(price.right.value, spread.right.value, 1f)
    }

    // On a phone.

    @Test
    public fun aChipPrintsTheFloor() {
        picker(pickerPriceScope(evidenceHall() + pricedCategory("press", "Terrace")))

        listOf("€30+", "Free", "€600").forEach { texts(it).assertCountEquals(1) }
        composeRule.onNodeWithContentDescription("Stalls — €30+").assertIsDisplayed()

        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(5)
        composeRule.settle()
        listOf("€9,000+", "On request", "Terrace").forEach { texts(it).assertCountEquals(1) }
        composeRule.onNodeWithContentDescription("Whole suite — €9,000+").assertExists()
        composeRule.onNodeWithContentDescription("Loges — On request").assertExists()
    }

    @Test
    public fun aTicketTypeAtZeroIsFree() {
        fun type(id: String, name: String, price: Double) =
            SeatLayerPickerCategoryTier(id, name, price, "EUR", restriction = null, buyerMessage = null)
        val scope = pickerPriceScope()
        composeRule.setContent {
            CompositionLocalProvider(LocalSeatLayerPickerScope provides scope) {
                Column {
                    TierChoices(
                        tiers = listOf(type("adult", "Adult", 30.0), type("child", "Child", 0.0)),
                        selectedTierId = "adult",
                        currency = "EUR",
                        enabled = true,
                        onTierSelected = {},
                    )
                }
            }
        }

        texts("€30").assertCountEquals(1)
        texts("Free").assertCountEquals(1)
    }

    @Test
    public fun theCartsLinesAndItsTotalAreFree() {
        picker(
            pickerPriceScope(
                scenario = PickerEvidenceScenario.Cart,
                presentation = SeatLayerPickerPresentationState(cartExpanded = true),
                edit = { snapshot ->
                    snapshot.copy(
                        cartLines = snapshot.cartLines.take(1).map { it.copy(unitPrice = 0.0, currency = "EUR") },
                        cartTotal = 0.0,
                        ticketCount = 1,
                        // The chips then say no "Free" of their own.
                        categories = listOf(pricedCategory("stalls", "Stalls", from = 30.0)),
                    )
                },
            ),
            PickerEvidenceScenario.Cart,
        )

        // The ticket and the total.
        texts("Free").assertCountEquals(2)
    }

    private fun tablet() = RuntimeEnvironment.setQualifiers("+sw768dp-w1024dp-h768dp-land")

    private fun texts(words: String): SemanticsNodeInteractionCollection =
        composeRule.onAllNodesWithText(words, useUnmergedTree = true)

    private fun picker(
        scope: SeatLayerPickerScope,
        scenario: PickerEvidenceScenario = PickerEvidenceScenario.SectionFocus,
    ) = composeRule.showWholePicker(scope, scenario)

    private fun lines(
        categories: List<SeatLayerPickerCategory>,
        counted: Boolean = false,
    ): List<PickerPriceLine> = pickerPriceLines(categories, counted) { "€${it.toInt()}" }
}
