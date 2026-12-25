package io.seatlayer.android

import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The view from a seat as a picture: what is asked, and what is no picture. */
class SeatLayerPickerSeatStillTest {
    private val start = RecordedPayloads["snapshot-line-before"]

    private fun page(
        capabilities: Set<String> = setOf(SEAT_STILL_CAPABILITY),
        answer: () -> RecordedPage.Answer? = { still("data:image/jpeg;base64,/9j/4A==") },
    ) = RecordedPage(capabilities) { command, _ ->
        if (command == SEAT_STILL_COMMAND) answer() else RecordedPage.Answer.Res()
    }.ready(start)

    private fun still(image: String) = RecordedPage.Answer.Res(json("""{"image":"$image"}"""))

    @Test
    fun answersThePictureAndSendsAWidthOnlyWhenGiven() = runTest {
        val page = page()
        assertTrue(page.controller.supportsSeatStill)

        val picture = page.controller.seatStill("s-1")
        page.controller.seatStill("s-2", width = 320)

        assertArrayEquals(bytes(0xFF, 0xD8, 0xFF, 0xE0), picture)
        assertEquals(
            listOf(
                SEAT_STILL_COMMAND to json("""{"seatId":"s-1"}"""),
                SEAT_STILL_COMMAND to json("""{"seatId":"s-2","width":320}"""),
            ),
            page.commands,
        )
    }

    @Test
    fun aPageThatDrawsNoneIsAskedForNone() = runTest {
        val page = page(capabilities = emptySet())

        assertFalse(page.controller.supportsSeatStill)
        assertNull(page.controller.seatStill("s-1"))
        assertTrue(page.commands.isEmpty())
    }

    @Test
    fun whatIsNoPictureIsNull() = runTest {
        val answers = listOf(
            RecordedPage.Answer.Res(json("""{"image":null}""")),
            RecordedPage.Answer.Res(json("{}")),
            RecordedPage.Answer.Res(json("null")),
            still("https://example.com/view.jpg"),
            still("data:image/jpeg,plain"),
            still("data:image/jpeg;base64,"),
            still("data:image/jpeg;base64,?"),
            RecordedPage.Answer.Err(json("""{"code":"bad_payload","message":"No."}""")),
        )
        for (answer in answers) {
            val page = page { answer }

            assertNull("$answer", page.controller.seatStill("s-1"))
            assertNull("$answer", page.presentation.lastActionError)
            assertNull("$answer", page.holder.state.value.lastError)
        }
    }

    @Test
    fun aPictureOnItsWayKeepsNoTapWaiting() = runTest {
        val page = page(answer = { null })

        val picture = async { page.controller.seatStill("s-1") }
        runCurrent()
        page.controller.zoomIn()

        assertFalse(picture.isCompleted)
        assertFalse(page.presentation.actionInFlight)
        assertEquals("picker.zoomIn", page.commands.last().first)
        picture.cancel()
    }

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }
}
