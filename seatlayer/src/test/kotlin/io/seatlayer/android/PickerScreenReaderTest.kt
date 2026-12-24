package io.seatlayer.android

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** `screen-reader-map-v1`: the page's buttons over the map, for TalkBack. */
class PickerScreenReaderTest {
    private val start = RecordedPayloads["snapshot-line-before"]

    @Test
    fun thePageIsToldThatAScreenReaderIsOnAndOffAgain() = runTest {
        val page = RecordedPage(setOf(SCREEN_READER_CAPABILITY)).ready(start)
        assertTrue(page.controller.supportsScreenReader)

        page.controller.setScreenReaderEnabled(true)
        page.controller.setScreenReaderEnabled(false)

        assertEquals(
            listOf(json("""{"on":true}"""), json("""{"on":false}""")),
            page.commands.filter { it.first == SCREEN_READER_COMMAND }.map { it.second },
        )
    }

    @Test
    fun anOlderPageIsSentNothing() = runTest {
        val page = RecordedPage(emptySet()).ready(start)
        assertFalse(page.controller.supportsScreenReader)

        page.controller.setScreenReaderEnabled(true)

        assertTrue(page.commands.none { it.first == SCREEN_READER_COMMAND })
    }
}
