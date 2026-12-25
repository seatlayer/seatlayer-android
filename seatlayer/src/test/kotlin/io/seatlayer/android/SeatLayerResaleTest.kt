package io.seatlayer.android

import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** `resale-together-v1`: seats that their holders sell on, one by one or together. */
class SeatLayerResaleTest {
    @Test
    fun aSeatSaysWhatItIsSoldWith() {
        val seats = requireNotNull(
            decodeSeatLayerPickerSnapshot(snapshot(2, "A-3", "A-4", "B-1", pair = PAIR)),
        ).selection

        assertEquals(PAIR, seats[0].resale?.seatIds)
        assertEquals(PAIR, seats[1].resale?.seatIds)
        assertNull(seats[2].resale)
        assertEquals(emptyList<String>(), decodeSeatResale(json("{}"))?.seatIds)
        assertNull(decodeSeatResale(json("true")))
    }

    @Test
    fun seatsThatGoTogetherAreInNoOtherNumber() {
        val whole = """{"seatId":"A-3","seatIds":["A-3","A-4"],"most":2,"whole":true}"""
        assertTrue(requireNotNull(decodeSeatsTogether(json(whole))).whole)

        val beside = """{"seatId":"A-3","seatIds":["A-3","A-4"],"most":2}"""
        assertFalse(requireNotNull(decodeSeatsTogether(json(beside))).whole)
    }

    @Test
    fun theSeatsSoldWithOneAreThoseInTheSelection() {
        val snapshot = requireNotNull(
            decodeSeatLayerPickerSnapshot(snapshot(2, "B-1", "A-3", "A-4", pair = PAIR)),
        )
        val (alone, first, second) = snapshot.selection

        assertEquals(listOf("A-4", "A-3"), snapshot.seatsSoldWith(second).map { it.label })
        assertEquals(listOf("A-3", "A-4"), snapshot.seatsSoldWith(first).map { it.label })
        assertEquals(listOf(alone), snapshot.seatsSoldWith(alone))
    }

    @Test
    fun oneAnswerIsForAllOfThem() {
        val page = RecordedPage(emptySet()).ready(snapshot(1))
        page.snapshot(snapshot(2, "A-4", "A-3", pair = PAIR))

        // None of them is in the cart while the card asks.
        assertEquals("A-3", page.presentation.candidateSeat?.label)
        assertTrue(page.presentation.confirmedCart(page.controller.snapshot).items.isEmpty())

        page.controller.confirmPending()

        assertNull(page.presentation.candidateSeat)
        val cart = page.presentation.confirmedCart(page.controller.snapshot)
        assertEquals(listOf("A-4", "A-3"), cart.items.map { it.label })
    }

    @Test
    fun aSeatThatJoinsAfterTheAnswerIsNotAskedAbout() {
        val page = RecordedPage(emptySet()).ready(snapshot(1))
        page.snapshot(snapshot(2, "A-3", pair = listOf("A-3")))
        page.controller.confirmPending()

        page.snapshot(snapshot(3, "A-3", "A-4", pair = PAIR))
        assertNull(page.presentation.candidateSeat)

        // Any other seat is a question of its own.
        page.snapshot(snapshot(4, "A-3", "A-4", "B-1", pair = PAIR))
        assertEquals("B-1", page.presentation.candidateSeat?.label)
    }

    private companion object {
        val PAIR = listOf("A-3", "A-4")

        /** A page with [labels] selected, of which those in [pair] are sold together. */
        fun snapshot(
            revision: Int,
            vararg labels: String,
            pair: List<String> = emptyList(),
        ): JsonObject {
            val ids = pair.joinToString(",") { "\"$it\"" }
            val seats = labels.joinToString(",") {
                val resale = if (it in pair) ""","resale":{"seatIds":[$ids]}""" else ""
                """{"id":"$it","label":"$it","categoryKey":"a","price":75,"currency":"EUR"$resale}"""
            }
            val lines = labels.joinToString(",") {
                """{"label":"$it","seatId":"$it","unitPrice":75,"currency":"EUR","quantity":1}"""
            }
            return json(
                """{"schema":"$SEATLAYER_PICKER_SNAPSHOT_SCHEMA","sessionId":"s",
                    "revision":$revision,"event":{"key":"ev_demo"},
                    "selection":{"seats":[$seats],"maxSelection":10},
                    "cart":{"currency":"EUR","quantity":${labels.size},"items":[$lines]}}""",
            ) as JsonObject
        }
    }
}
