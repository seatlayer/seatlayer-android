package io.seatlayer.android.compose

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import io.seatlayer.android.SeatLayerPickerCategory
import io.seatlayer.android.SeatLayerPriceOffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a ticket offer adds to the words, the colours and the heights of the picker. */
class PickerOfferRulesTest {
    private val strings = SeatLayerPickerStrings.localized("en-US")
    private val themes = listOf(SeatLayerPickerTheme.light(), SeatLayerPickerTheme.dark())

    @Test
    fun theBannerIsReadAsOneAndSkipsWhatThePageDoesNotSay() {
        assertEquals("Current ticket offer, Early bird, $OFFER_LINE", pickerOfferSpoken(evidenceOffer()))
        assertEquals("Members week, 2d 5h left", pickerOfferSpoken(evidenceOfferOnTypes()))
        assertEquals("Members week", pickerOfferSpoken(evidenceOfferOnTypes().copy(line = "")))
    }

    @Test
    fun aPriceNamesItsOfferAfterItsAmount() {
        val standard = category(SeatLayerPriceOffer("Early bird", earlyBird = true, previousPrice = 75.0))

        assertEquals("Standard — €60, Early bird", spoken(standard, counted = false))
        assertEquals("Standard — €60, Early bird · 12", spoken(standard.copy(free = 12)))
        assertEquals("Standard — €60, Early bird, Sold out", spoken(standard.copy(free = 0)))
        // An offer the organizer gave no name says nothing.
        val unnamed = category(SeatLayerPriceOffer(previousPrice = 75.0))
        assertEquals("Standard — €60", spoken(unnamed, counted = false))
    }

    @Test
    fun aTicketNamesItsOfferBeforeItsPrice() {
        val words = PickerCartWords("Section 102", listOf(PickerCartFact("Row", "A"), PickerCartFact("Seat", "12")))

        val spoken = pickerCartSpokenLabel(words, "Standard", "€60", emptyList(), strings, offer = "Early bird")

        assertTrue(spoken, spoken.endsWith("Seat 12, Early bird, €60"))
        assertEquals(
            spoken.replace(", Early bird", ""),
            pickerCartSpokenLabel(words, "Standard", "€60", emptyList(), strings),
        )
    }

    @Test
    fun thePriceBeforeIsWrittenLikeEveryOther() {
        assertEquals("€75", line(category(SeatLayerPriceOffer(previousPrice = 75.0))).before)
        assertNull(line(category(SeatLayerPriceOffer("Early bird"))).before)
        assertNull(line(category(null)).before)
    }

    @Test
    fun theOpenSheetHasRoomForTheBannerAndStaysUnderItsCeiling() {
        val plain = pickerSheetDetents(844f, 120f, 60f, 0f, hasTickets = true)
        val offered = pickerSheetDetents(844f, 120f, 60f, 0f, hasTickets = true, offerNatural = 86f)

        assertEquals(plain.content + 86f, offered.content, 0.01f)
        val tall = pickerSheetDetents(844f, 120f, 400f, 300f, hasTickets = true)
        val tallOffered = pickerSheetDetents(844f, 120f, 400f, 300f, hasTickets = true, offerNatural = 86f)
        assertEquals(tall.content, tallOffered.content, 0.01f)
    }

    @Test
    fun theBannersWordsAreReadableOnItsGroundInBothLooks() {
        val brands = listOf(null, Color(0xFFFFEB3B), Color(0xFFF2F2F2), Color(0xFF0B1B4D))
        themes.forEach { theme ->
            brands.forEach { brand ->
                val worn = if (brand == null) theme else theme.copy(accent = brand)
                listOf(true, false).forEach { earlyBird ->
                    val colors = pickerOfferColors(worn, earlyBird)
                    listOf(colors.ink, worn.text).forEach { ink ->
                        val ratio = pickerContrastRatio(ink, colors.ground)
                        assertTrue("$ratio on ${colors.ground}", ratio >= 4.5f)
                    }
                }
            }
        }
    }

    @Test
    fun onlyAnEarlyBirdHasTheGold() {
        themes.forEach { theme ->
            val early = pickerOfferColors(theme, earlyBird = true)
            val other = pickerOfferColors(theme, earlyBird = false)

            assertNotEquals(early.ground, early.fade)
            assertEquals(other.ground, other.fade)
            assertNotEquals(early.border, other.border)
        }
    }

    @Test
    fun theMarksAreWholeDrawingsInTheirOwnBoxes() {
        fun closed(data: String): Int =
            PathParser().parsePathString(data).toNodes().count { it is PathNode.Close }

        assertEquals(1, closed(TAG_DATA))
        // Two holes with their dots, the tag, the line between them and its corner.
        assertEquals(7, closed(EARLY_BIRD_DATA))
    }

    private fun spoken(category: SeatLayerPickerCategory, counted: Boolean = true): String =
        line(category, counted).let { it.spoken(it.range, "Sold out") }

    private fun line(category: SeatLayerPickerCategory, counted: Boolean = false): PickerPriceLine =
        pickerPriceLines(listOf(category), counted) { "€${it.toInt()}" }.single()

    private fun category(offer: SeatLayerPriceOffer?) = SeatLayerPickerCategory(
        key = "standard",
        label = "Standard",
        color = "#3A8C83",
        priceMin = 60.0,
        priceMax = 60.0,
        available = 40,
        notForSale = false,
        tiers = emptyList(),
        onOffer = offer,
    )
}
