package io.seatlayer.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** `category-prices-v1`: what the places on sale cost, and the whole suites among them. */
class SeatLayerCategoryPricesTest {
    @Test
    fun aCategoryHasThePricesThePageCountedBeforeItsOwn() {
        val counted = category(""""price":30,"priceMin":12,"priceMax":90""")

        assertEquals(12.0, counted.priceMin, 0.0)
        assertEquals(90.0, counted.priceMax, 0.0)
        assertTrue(counted.hasPrice)
        assertNull(counted.wholeSuites)
    }

    @Test
    fun onAnOlderPageItHasItsOwnPriceOrThoseOfItsTicketTypes() {
        val own = category(""""price":30""")
        assertEquals(listOf(30.0, 30.0), listOf(own.priceMin, own.priceMax))
        assertTrue(own.hasPrice)

        val types = category(
            """"price":30,"tiers":[{"id":"x","name":"X","price":30},{"id":"y","name":"Y","price":20}]""",
        )
        assertEquals(listOf(20.0, 30.0), listOf(types.priceMin, types.priceMax))
    }

    @Test
    fun aCategoryAtZeroIsFreeOnlyWhereThePageCountedIt() {
        assertTrue(category(""""price":0,"priceMin":0,"priceMax":0""").hasPrice)
        assertFalse(category(""""price":0""").hasPrice)
        assertFalse(category(""""price":0,"priceMin":null,"priceMax":null""").hasPrice)
    }

    @Test
    fun wholeSuitesSayWhatTheyCostOrThatBuyersAsk() {
        assertEquals(
            SeatLayerCategorySuites("Whole suite", beside = true, priceMin = 9000.0, priceMax = 12000.0),
            suites(""""label":"Whole suite","beside":true,"priceMin":9000,"priceMax":12000,"priceText":null"""),
        )
        assertEquals(
            SeatLayerCategorySuites("Whole suite", priceText = "On request"),
            suites(""""label":"Whole suite","beside":false,"priceMin":null,"priceMax":null,"priceText":"On request""""),
        )
        // One price for all of them.
        assertEquals(9000.0, suites(""""label":"Suite","priceMin":9000""")?.priceMax)
    }

    @Test
    fun suitesWithoutANameOrWithoutAPriceAndWordsAreNotThere() {
        assertNull(suites(""""beside":true,"priceMin":9000"""))
        assertNull(suites(""""label":"Whole suite","priceMax":9000"""))
        assertNull(category(""""price":30,"wholeSuites":"yes"""").wholeSuites)
        assertNull(category(""""price":30,"wholeSuites":null""").wholeSuites)
    }

    @Test
    fun aCategoryMadeWithoutTheNewFieldsHasAPriceWhereItIsAboveZero() {
        fun made(min: Double, max: Double) =
            SeatLayerPickerCategory("a", "A", "#3A8C83", min, max, 4, false, emptyList())

        assertTrue(made(30.0, 30.0).hasPrice)
        assertTrue(made(0.0, 30.0).hasPrice)
        assertFalse(made(0.0, 0.0).hasPrice)
        assertNull(made(30.0, 30.0).wholeSuites)
    }

    private fun suites(fields: String): SeatLayerCategorySuites? =
        category(""""price":30,"wholeSuites":{$fields}""").wholeSuites

    private fun category(fields: String): SeatLayerPickerCategory {
        val page = RecordedPayloads["snapshot-suite-held"].revised(
            1,
            "catalog" to json("""{"categories":[{"key":"a","label":"A",$fields}]}"""),
        )
        return requireNotNull(decodeSeatLayerPickerSnapshot(page)).categories.single()
    }
}
