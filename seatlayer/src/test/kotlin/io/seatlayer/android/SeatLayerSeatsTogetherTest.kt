package io.seatlayer.android

import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** `seats-together-v1`: one card asks about several seats, and none is in the cart yet. */
class SeatLayerSeatsTogetherTest {
    private val empty = snapshot(1)

    @Test
    fun theSnapshotNamesTheSeatsInTheOrderOfTheirRow() {
        val snapshot = requireNotNull(
            decodeSeatLayerPickerSnapshot(snapshot(2, "A-4", "A-3", "A-5", together = "A-4")),
        )

        assertEquals(
            SeatLayerSeatsTogether("A-4", listOf("A-3", "A-4", "A-5"), most = 6),
            snapshot.together,
        )
        assertEquals(listOf("A-3", "A-4", "A-5"), snapshot.seatsTogetherWith("A-4").map { it.label })
        // Asked of the seat the buyer pressed, and of no other.
        assertTrue(snapshot.seatsTogetherWith("A-3").isEmpty())
    }

    @Test
    fun whatThePageCannotMeanIsNoQuestionAboutSeveral() {
        assertNull(decodeSeatsTogether(null))
        assertNull(decodeSeatsTogether(json("null")))
        assertNull(decodeSeatsTogether(json(""""A-1"""")))
        assertNull(decodeSeatsTogether(json("""{"seatIds":["A-1"],"most":3}""")))
        assertNull(decodeSeatsTogether(json("""{"seatId":"A-1","seatIds":[],"most":3}""")))
        assertNull(decodeSeatsTogether(json("""{"seatId":"A-1","seatIds":["A-2"],"most":3}""")))
        // Without a number there is no more to have than there is now.
        assertEquals(
            2,
            decodeSeatsTogether(json("""{"seatId":"A-1","seatIds":["A-1","A-2"]}"""))?.most,
        )
    }

    @Test
    fun aPageThatDoesNotAnnounceItChoosesNoneBesideTheSeat() = runTest {
        val page = page(capabilities = emptySet())
        page.snapshot(snapshot(2, "A-3", "A-4", together = "A-3"))

        assertFalse(page.controller.supportsSeatsTogether)
        assertNull(page.controller.snapshot?.together)

        page.controller.setSelectionFocus("A-3", count = 2)
        assertEquals(
            listOf<Pair<String, JsonElement?>>(
                SELECTION_FOCUS_COMMAND to json("""{"seatId":"A-3"}"""),
            ),
            page.commands,
        )
    }

    @Test
    fun thePageIsToldTheSeatAndHowMany() = runTest {
        val page = page { command, _ ->
            if (command == SELECTION_FOCUS_COMMAND) {
                res(snapshot(3, "A-3", "A-4", together = "A-3"))
            } else {
                RecordedPage.Answer.Res()
            }
        }
        page.snapshot(snapshot(2, "A-3"))
        assertTrue(page.controller.supportsSeatsTogether)

        page.controller.setSelectionFocus("A-3", count = 2)

        assertEquals(
            listOf<Pair<String, JsonElement?>>(
                SELECTION_FOCUS_COMMAND to json("""{"seatId":"A-3","count":2}"""),
            ),
            page.commands,
        )
        // The answer names them, so they are known as soon as the call returns.
        assertEquals(listOf("A-3", "A-4"), page.controller.snapshot?.together?.seatIds)

        page.controller.setSelectionFocus("A-3")
        page.controller.forgetSelectionFocus()
        assertEquals(json("""{"seatId":"A-3"}"""), page.commands[1].second)
        assertEquals(json("""{"seatId":null}"""), page.commands[2].second)
    }

    @Test
    fun aCountOfNoneIsRefusedBeforeThePageHearsOfIt() = runTest {
        val page = page()

        val refused = async { runCatching { page.controller.setSelectionFocus("A-3", count = 0) } }
        runCurrent()

        assertTrue(refused.await().isFailure)
        assertTrue(page.commands.isEmpty())
    }

    @Test
    fun noneOfTheSeatsIsInTheCartUntilTheAnswer() {
        val page = page()
        page.snapshot(snapshot(2, "B-1"))
        page.controller.confirmPending()
        page.snapshot(snapshot(3, "B-1", "A-4", "A-3", "A-5", together = "A-4"))
        val snapshot = page.controller.snapshot

        // The card stands on the seat the buyer pressed, not on the last one selected.
        assertEquals("A-4", page.presentation.candidateSeat?.label)
        assertEquals(SeatLayerPickerCardIntent.Add, page.presentation.cardIntent)
        assertEquals(4, snapshot?.cartLines?.size)
        val before = page.presentation.confirmedCart(snapshot)
        assertEquals(listOf("B-1"), before.items.map { it.label })
        assertEquals(75.0, before.totals.total, 0.0)

        page.controller.confirmPending()

        val after = page.presentation.confirmedCart(snapshot)
        assertEquals(4, after.items.size)
        assertEquals(300.0, after.totals.total, 0.0)
    }

    @Test
    fun oneAnswerIsForAllOfThem() {
        val page = page()
        page.snapshot(snapshot(2, "A-4", "A-3", "A-5", together = "A-4"))
        page.controller.confirmPending()

        // Not asked again, neither with the question in the snapshot nor after it.
        page.snapshot(snapshot(3, "A-4", "A-3", "A-5", together = "A-4"))
        assertNull(page.presentation.candidateSeat)
        page.snapshot(snapshot(4, "A-4", "A-3", "A-5"))
        assertNull(page.presentation.candidateSeat)

        // The next seat is a question of its own.
        page.snapshot(snapshot(5, "A-4", "A-3", "A-5", "C-1", together = "C-1"))
        assertEquals("C-1", page.presentation.candidateSeat?.label)
    }

    @Test
    fun aSeatAnotherBuyerTakesLeavesTheQuestionAndTheCardStays() {
        val page = page()
        page.snapshot(snapshot(2, "A-4", "A-3", "A-5", together = "A-4"))
        page.snapshot(snapshot(3, "A-4", "A-5", together = "A-4"))

        assertEquals("A-4", page.presentation.candidateSeat?.label)
        assertEquals(listOf("A-4", "A-5"), page.controller.snapshot?.together?.seatIds)
    }

    @Test
    fun closingGivesThePressedSeatBackAndThePageTheOthers() = runTest {
        val page = page { command, _ ->
            if (command == "picker.deselectObjects") res(empty.at(3)) else RecordedPage.Answer.Res()
        }
        page.snapshot(snapshot(2, "A-4", "A-3", "A-5", together = "A-4"))

        page.controller.cancelPending()

        val given = page.commands.single { it.first == "picker.deselectObjects" }.second
        assertTrue("$given", given.toString().contains("A-4"))
        assertFalse("$given", given.toString().contains("A-3"))
        assertNull(page.presentation.candidateSeat)
        assertEquals(0, page.presentation.confirmedCart(page.controller.snapshot).items.size)
    }

    private fun page(
        capabilities: Set<String> = setOf(SEATS_TOGETHER_CAPABILITY),
        answer: (String, JsonElement?) -> RecordedPage.Answer? = { _, _ -> RecordedPage.Answer.Res() },
    ) = RecordedPage(capabilities, answer = answer).ready(empty)

    private fun res(snapshot: JsonElement) =
        RecordedPage.Answer.Res(JsonObject(mapOf("snapshot" to snapshot)))

    private fun JsonObject.at(revision: Int) = revised(revision)

    private companion object {
        /** A page with [labels] selected, each at 75 euros, in the order of the taps. */
        fun snapshot(
            revision: Int,
            vararg labels: String,
            together: String? = null,
        ): JsonObject {
            val seats = labels.joinToString(",") {
                """{"id":"$it","label":"$it","categoryKey":"a","price":75,"currency":"EUR"}"""
            }
            val lines = labels.joinToString(",") {
                """{"label":"$it","seatId":"$it","unitPrice":75,"currency":"EUR","quantity":1}"""
            }
            val row = labels.filter { it[0] == together?.get(0) }.sorted()
                .joinToString(",") { "\"$it\"" }
            val asked = together?.let { """{"seatId":"$it","seatIds":[$row],"most":6}""" } ?: "null"
            return json(
                """{"schema":"$SEATLAYER_PICKER_SNAPSHOT_SCHEMA","sessionId":"s",
                    "revision":$revision,"event":{"key":"ev_demo"},
                    "selection":{"seats":[$seats],"maxSelection":10,"together":$asked},
                    "cart":{"currency":"EUR","quantity":${labels.size},"items":[$lines]}}""",
            ) as JsonObject
        }
    }
}
