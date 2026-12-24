package io.seatlayer.android

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** How a request to load the map again reaches those who load it. */
@OptIn(ExperimentalCoroutinesApi::class)
class SeatLayerPickerReloadRequestsTest {
    private val holder = SeatLayerPickerStateHolder(SeatLayerConfiguration(event = "event"))

    @Test
    fun eachCallIsOneRequest() = runTest {
        var heard = 0
        backgroundScope.launch { holder.reloadRequests.collect { heard += 1 } }
        runCurrent()

        repeat(3) { call ->
            holder.controller.retry()
            runCurrent()
            assertEquals(call + 1, heard)
        }
    }

    @Test
    fun aBusyListenerKeepsNoRequestFromTheOthers() = runTest {
        var heard = 0
        backgroundScope.launch { holder.reloadRequests.collect { awaitCancellation() } }
        backgroundScope.launch { holder.reloadRequests.collect { heard += 1 } }
        runCurrent()

        repeat(4) { call ->
            holder.controller.retry()
            runCurrent()
            assertEquals(call + 1, heard)
        }
    }
}
