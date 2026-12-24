package io.seatlayer.android.compose

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeatLayerPickerStringsTest {
    @Test
    fun `ships the locked forty three locale catalogue`() {
        assertEquals(43, SeatLayerPickerStrings.supportedLanguageTags.size)
        assertTrue("ar" in SeatLayerPickerStrings.supportedLanguageTags)
        assertTrue("zh-Hans" in SeatLayerPickerStrings.supportedLanguageTags)
        assertTrue("zh-Hant" in SeatLayerPickerStrings.supportedLanguageTags)
    }

    @Test
    fun `resolves exact script region base language and english fallback`() {
        assertEquals("zh-Hant", SeatLayerPickerStrings.localized("zh-TW").languageTag)
        assertEquals("zh-Hans", SeatLayerPickerStrings.localized("zh-CN").languageTag)
        assertEquals("pt", SeatLayerPickerStrings.localized("pt-BR").languageTag)
        assertEquals("en", SeatLayerPickerStrings.localized("xx-ZZ").languageTag)
    }

    @Test
    fun `the six newest languages are reachable by their tag`() {
        listOf("hi", "id", "ko", "ms", "th", "vi").forEach { tag ->
            val strings = SeatLayerPickerStrings.localized(tag)
            assertEquals(tag, strings.languageTag)
            assertTrue(tag, strings.checkConnection != SeatLayerPickerStrings().checkConnection)
        }
    }

    @Test
    fun `no translation leaves a placeholder on screen`() {
        SeatLayerPickerStrings.supportedLanguageTags.forEach { tag ->
            val strings = SeatLayerPickerStrings.localized(tag)
            listOf(
                strings.maxTicketsForOrder(4),
                strings.couldNotFindSeatsTogether(4),
                strings.couldNotRemoveLabel("A-1"),
                strings.labelNoLongerAvailable("A-1"),
                strings.labelsNoLongerAvailable("A-1, A-2"),
                strings.maintenancePaused(1),
                strings.maintenancePaused(5),
                strings.accessNeedWithCount("Wheelchair", 4),
            ).forEach { words ->
                assertTrue("$tag: $words", "{" !in words && "}" !in words)
            }
        }
    }

    @Test
    fun `every word added beside the constructor is there in every language`() {
        val english = SeatLayerPickerStrings()
        SeatLayerPickerStrings.supportedLanguageTags.forEach { tag ->
            val strings = SeatLayerPickerStrings.localized(tag)
            val words = listOf(
                strings.offline,
                strings.backOnline,
                strings.stillHeld,
                strings.updating,
                strings.loadingTakingLonger,
                strings.couldNotReachCheckout,
                strings.ticketPrices,
                strings.seatCategories,
                strings.free,
                strings.yourSeats,
                strings.showSeatsFor,
                strings.dismissError,
                strings.floorWord,
                strings.ticketWord,
                strings.activeFilters(2),
                strings.accessibilityFiltersActive(1),
                strings.placesAvailable(3),
                strings.accessibleSections(2),
            )
            words.forEach { assertTrue("$tag: $it", it.isNotBlank() && "{" !in it) }
            if (tag != "en") {
                assertTrue(tag, strings.offline != english.offline)
                assertTrue(tag, strings.stillHeld != english.stillHeld)
            }
        }
    }

    @Test
    fun `one place and three places are said differently`() {
        val strings = SeatLayerPickerStrings()

        assertEquals("1 place currently available", strings.placesAvailable(1))
        assertEquals("3 places currently available", strings.placesAvailable(3))
        assertEquals("1 filter", strings.activeFilters(1))
        assertEquals("2 filters", strings.activeFilters(2))
    }

    @Test
    fun `a host changes a word added beside the constructor by its key`() {
        val strings = SeatLayerPickerStrings.localized(
            "de",
            overrides = mapOf("offline" to "Kein Netz"),
        )

        assertEquals("Kein Netz", strings.offline)
        assertEquals("Lost", SeatLayerPickerStrings().run { copy(more = more.copy(offline = "Lost")) }.offline)
    }

    @Test
    fun `a sentence a host wrote for every count is kept for every count`() {
        val strings = SeatLayerPickerStrings(placesAvailable = "Room for {count}")

        assertEquals("Room for 1", strings.placesAvailable(1))
        assertEquals("Room for 4", strings.placesAvailable(4))
    }

    @Test
    fun `a language with one plural form uses it for one as well`() {
        val strings = SeatLayerPickerStrings.localized("ko")

        assertEquals(strings.ticketCount(2).replace("2", "1"), strings.ticketCount(1))
    }

    @Test
    fun `plural placeholders and host overrides stay typed`() {
        val strings = SeatLayerPickerStrings.localized(
            "de",
            overrides = mapOf("ticketCount.other" to "Tickets: {count}"),
        )

        assertEquals("1 Ticket", strings.ticketCount(1))
        assertEquals("Tickets: 3", strings.ticketCount(3))
        assertTrue("3" in strings.findBestSeats(3))
    }

    @Test
    fun `the token table wins where no host named a locale`() {
        // Seven `en` rows of the locale table disagree with the token table
        // the chrome is designed against. Nothing the buyer sees may come
        // from them unless a host asked for that locale by name.
        val tokens = SeatLayerPickerStrings()
        val fromDevice = pickerDefaultStrings("en-GB")

        assertEquals(tokens.fitVenue, fromDevice.fitVenue)
        assertEquals(tokens.close, fromDevice.close)
        assertEquals(tokens.recentre, fromDevice.recentre)
        assertEquals(tokens.testMode, fromDevice.testMode)
        assertEquals(tokens.accessibility, fromDevice.accessibility)
        assertEquals(tokens.accessibilityTitle, fromDevice.accessibilityTitle)
        assertEquals(tokens.errorMessage, fromDevice.errorMessage)
        // A device in a language the token table has no words for still gets
        // its own: the rule is about English, not about ignoring the catalogue.
        assertEquals("de", pickerDefaultStrings("de-AT").languageTag)
        assertEquals(
            SeatLayerPickerStrings.localized("de-AT").fitVenue,
            pickerDefaultStrings("de-AT").fitVenue,
        )
    }

    @Test
    fun `a host that names en gets the locale files own wording`() {
        val named = SeatLayerPickerStrings.localized("en")

        assertEquals("Show whole venue", named.fitVenue)
        assertTrue(named.fitVenue != SeatLayerPickerStrings().fitVenue)
    }

    @Test
    fun `unknown currency never masquerades as the locale currency`() {
        val formatted = SeatLayerMoneyFormatter.localized(Locale.US)
            .format(12.0, "ZZZ")

        assertEquals("12 ZZZ", formatted)
    }
}
