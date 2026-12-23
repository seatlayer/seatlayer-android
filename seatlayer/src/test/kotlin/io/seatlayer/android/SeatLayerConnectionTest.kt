package io.seatlayer.android

import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SeatLayerConnectionTest {
    private val snapshot = RecordedPayloads["snapshot-line-before"]

    private fun TestScope.watch() = SeatLayerConnectionWatch(backgroundScope)

    private fun TestScope.pass(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }

    @Test
    fun aBlinkOfTheNetworkSaysNothing() = runTest {
        val watch = watch()

        watch.hear(SeatLayerConnectionState.Offline)
        pass(2_900)
        watch.hear(SeatLayerConnectionState.Live)
        pass(20_000)

        assertEquals(SeatLayerConnectionShown.None, watch.shown.value)
        assertEquals(SeatLayerConnectionState.Live, watch.state.value)
    }

    @Test
    fun anOutageIsSaidAndSoIsItsEndOnceTheSeatsWereRead() = runTest {
        val watch = watch()

        watch.hear(SeatLayerConnectionState.Offline)
        pass(3_000)
        assertEquals(SeatLayerConnectionShown.Offline, watch.shown.value)

        watch.hear(SeatLayerConnectionState.Reconnecting)
        assertEquals(SeatLayerConnectionShown.Updating, watch.shown.value)
        // Out again while still coming back: said at once.
        watch.hear(SeatLayerConnectionState.Offline)
        assertEquals(SeatLayerConnectionShown.Offline, watch.shown.value)

        watch.hear(SeatLayerConnectionState.Polling)
        pass(60_000)
        assertEquals(SeatLayerConnectionShown.Updating, watch.shown.value)

        watch.seatsRead()
        assertEquals(SeatLayerConnectionShown.Back, watch.shown.value)
        pass(2_400)
        watch.seatsRead()
        assertEquals(SeatLayerConnectionShown.Back, watch.shown.value)
        pass(100)
        assertEquals(SeatLayerConnectionShown.None, watch.shown.value)
    }

    @Test
    fun aLineThatIsOnlyRetryingSaysSoAfterAWhileAndEndsWithoutBackOnline() = runTest {
        val watch = watch()

        watch.hear(SeatLayerConnectionState.Reconnecting)
        pass(9_900)
        assertEquals(SeatLayerConnectionShown.None, watch.shown.value)
        // A repeat does not start the wait again.
        watch.hear(SeatLayerConnectionState.Reconnecting)
        pass(100)
        assertEquals(SeatLayerConnectionShown.Updating, watch.shown.value)

        watch.hear(SeatLayerConnectionState.Live)
        watch.seatsRead()
        assertEquals(SeatLayerConnectionShown.None, watch.shown.value)
    }

    @Test
    fun aNewPageForgetsTheOutageOfTheOldOne() = runTest {
        val watch = watch()
        watch.hear(SeatLayerConnectionState.Offline)
        pass(3_000)

        watch.reset()
        assertNull(watch.state.value)
        assertEquals(SeatLayerConnectionShown.None, watch.shown.value)
        watch.hear(SeatLayerConnectionState.Live)
        watch.seatsRead()

        assertEquals(SeatLayerConnectionShown.None, watch.shown.value)
    }

    @Test
    fun thePickerHearsThePageAndItsSnapshots() {
        val page = RecordedPage(capabilities = setOf(CONNECTION_STATE_CAPABILITY)).ready(snapshot)
        assertTrue(page.controller.supportsConnectionState)
        assertNull(page.controller.connection.value)

        page.event("connection.changed", json("""{"state":"offline"}"""))
        assertEquals(SeatLayerConnectionState.Offline, page.controller.connection.value)
        assertTrue(page.controller.connection.value!!.isDown)
        // A state this build does not know, and a body without one, change nothing.
        page.event("connection.changed", json("""{"state":"by_pigeon"}"""))
        page.event("connection.changed", json("{}"))
        assertEquals(SeatLayerConnectionState.Offline, page.controller.connection.value)

        page.snapshot(snapshot.revised(9, "map" to json("""{"connection":"live"}""")))
        assertEquals(SeatLayerConnectionState.Live, page.controller.connection.value)
        assertEquals(
            SeatLayerConnectionState.Live,
            page.controller.snapshot?.map?.connection,
        )
        assertFalse(page.controller.connection.value!!.isDown)
    }

    @Test
    fun aPageThatDoesNotNameTheCapabilityIsNotListenedTo() {
        val page = RecordedPage(capabilities = emptySet()).ready(snapshot)

        page.event("connection.changed", json("""{"state":"offline"}"""))

        assertFalse(page.controller.supportsConnectionState)
        assertNull(page.controller.connection.value)
    }

    @Test
    fun aRunAndASeasonReportTheLineOfTheirPage() {
        val bundle = decodeBundle(json("""{"capabilities":["$CONNECTION_STATE_CAPABILITY"]}"""))
        val transport = SeatLayerPickerCommandTransport { _, _ -> json("{}") }
        val run = SeatLayerRunController()
        run.accept("connection.changed", json("""{"state":"offline"}"""))
        assertNull(run.connection.value)
        run.shellTarget.shellConnect(transport, bundle)
        run.accept("connection.changed", json("""{"state":"offline"}"""))
        assertEquals(SeatLayerConnectionState.Offline, run.connection.value)
        run.dropPage()
        assertNull(run.connection.value)

        val season = SeatLayerSeasonController()
        season.shellTarget.shellConnect(transport, bundle)
        season.accept("connection.changed", json("""{"state":"reconnecting"}"""))
        assertEquals(SeatLayerConnectionState.Reconnecting, season.connection.value)
    }

    @Test
    fun aPageThatReachedNoServerIsToldApartFromOneThatFailed() {
        assertTrue(pageLoadCause(-2, "net::ERR_NAME_NOT_RESOLVED") is IOException)
        assertTrue(pageLoadCause(-1, "net::ERR_INTERNET_DISCONNECTED") is IOException)
        assertNull(pageLoadCause(-1, "net::ERR_BLOCKED_BY_RESPONSE"))
        assertNull(pageLoadCause(-11, null))
    }
}
