package io.seatlayer.android

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeatLayerAppShellTest {
    private val base = "https://cdn.seatlayer.io/seatlayer-js@$SEATLAYER_HOSTED_WEB_VERSION"

    @Test
    fun theThreePinnedPagesAreTheOnlyOnesAllowed() {
        assertEquals(
            setOf("$base/mobile.html", "$base/season.html", "$base/group.html"),
            SEATLAYER_HOSTED_PAGE_URLS,
        )
        SEATLAYER_HOSTED_PAGE_URLS.forEach { assertTrue(it, isAllowedSeatLayerPage(it)) }
    }

    @Test
    fun anyOtherPageIsRefused() {
        listOf(
            // A fourth page on the same pinned path.
            "$base/checkout.html",
            "$base/index.html",
            // The same pages on another map version.
            "https://cdn.seatlayer.io/seatlayer-js@1.2.0/season.html",
            "https://cdn.seatlayer.io/seatlayer-js@1.2.0/group.html",
            "https://cdn.seatlayer.io/seatlayer-js@latest/season.html",
            // Near misses of an allowed page.
            "$base/season.html?x=1",
            "$base/season.html#top",
            "$base/season.html/",
            "$base/season.htm",
            "http://cdn.seatlayer.io/seatlayer-js@$SEATLAYER_HOSTED_WEB_VERSION/season.html",
            "https://cdn.seatlayer.io:8443/seatlayer-js@$SEATLAYER_HOSTED_WEB_VERSION/season.html",
            "https://evil.example/seatlayer-js@$SEATLAYER_HOSTED_WEB_VERSION/season.html",
            "https://cdn.seatlayer.io.evil.example/seatlayer-js@$SEATLAYER_HOSTED_WEB_VERSION/season.html",
            "about:blank",
            "",
        ).forEach { assertFalse(it, isAllowedSeatLayerPage(it)) }
        assertFalse(isAllowedSeatLayerPage(null))
    }

    @Test
    fun eachSurfaceLoadsItsOwnPinnedPage() {
        assertEquals("$base/season.html", SeatLayerAppShellSurface.Season.pageUrl)
        assertEquals("$base/group.html", SeatLayerAppShellSurface.Run.pageUrl)
        assertEquals(
            setOf("season-surface-v1", "season-app-shell-v1"),
            SeatLayerAppShellSurface.Season.requiredCapabilities,
        )
        assertEquals(
            setOf("group-surface-v1", "group-app-shell-v1"),
            SeatLayerAppShellSurface.Run.requiredCapabilities,
        )
    }

    @Test
    fun theHandshakeSendsTheSurfaceAndBecomesReady() = runTest {
        val target = RecordingTarget()
        val outbound = mutableListOf<Envelope>()
        val spec = SeatLayerSeasonConfiguration(season = "sea_1", publicKey = "pk_test").appShellSpec()
        val session = SeatLayerAppShellSession(spec, target, mapOf("theme" to JsonPrimitive("dark")))
        session.beginHandshake(BridgeChannel(outbound::add))
        session.ingest(helloFor(SeatLayerAppShellSurface.Season))

        val init = outbound.single()
        assertEquals("init", init.kind)
        val payload = init.payload as JsonObject
        assertEquals("season", payload.objectValue("surface")?.string("kind"))
        assertEquals(2, payload.objectValue("protocol")?.int("min"))
        assertEquals("android", payload.objectValue("host")?.string("platform"))
        assertEquals("sea_1", payload.objectValue("config")?.string("season"))
        assertEquals("dark", payload.objectValue("config")?.string("theme"))
        assertTrue(target.connected)

        session.ingest(event("sys.ready", """{"protocol":2,"mode":"test","transport":"android"}"""))
        assertEquals(2, session.awaitReady().protocolRevision)
        assertEquals(2, target.ready?.protocolRevision)

        session.ingest(event("season.status", """{"kind":"loading","message":"Loading"}"""))
        assertEquals(listOf("season.status"), target.events)
    }

    @Test
    fun aPageIsUpFromReadyUntilItFailsOrIsClosed() = runTest {
        val spec = SeatLayerSeasonConfiguration(season = "sea_1").appShellSpec()
        val session = SeatLayerAppShellSession(spec, RecordingTarget())
        fun boot() {
            session.beginHandshake(BridgeChannel { })
            assertFalse(session.isUp)
            session.ingest(helloFor(SeatLayerAppShellSurface.Season))
            assertFalse(session.isUp)
            session.ingest(event("sys.ready", """{"protocol":2}"""))
            assertTrue(session.isUp)
        }

        boot()
        session.failTransport("gone")
        assertFalse(session.isUp)
        boot()
        session.close()
        assertFalse(session.isUp)
    }

    @Test
    fun aPageWithoutTheSurfaceFailsClosed() = runTest {
        val target = RecordingTarget()
        val outbound = mutableListOf<Envelope>()
        val session = SeatLayerAppShellSession(
            SeatLayerRunConfiguration(run = "pg_1").appShellSpec(),
            target,
        )
        session.beginHandshake(BridgeChannel(outbound::add))
        session.ingest(helloFor(SeatLayerAppShellSurface.Season))

        assertTrue(outbound.isEmpty())
        val failure = target.failure
        assertTrue(failure is SeatLayerException.Incompatible)
        assertTrue(failure!!.message!!.contains("group-app-shell-v1"))
    }

    @Test
    fun aReadyOnAnotherProtocolFails() = runTest {
        val target = RecordingTarget()
        val session = SeatLayerAppShellSession(
            SeatLayerRunConfiguration(run = "pg_1").appShellSpec(),
            target,
        )
        session.beginHandshake(BridgeChannel { })
        session.ingest(helloFor(SeatLayerAppShellSurface.Run))
        session.ingest(event("sys.ready", """{"protocol":1}"""))

        assertTrue(target.failure is SeatLayerException.Incompatible)
        assertNull(target.ready)
    }

    @Test
    fun aNullInThePageConfigLeavesTheKeyOut() {
        val spec = SeatLayerSeasonConfiguration(
            season = "sea_1",
            initialOperationId = "sop_configured",
        ).appShellSpec()
        val config = spec.initPayload(mapOf("initialOperationId" to kotlinx.serialization.json.JsonNull))
            .objectValue("config")!!
        assertFalse(config.containsKey("initialOperationId"))
        assertEquals(
            "sop_configured",
            spec.initPayload().objectValue("config")?.string("initialOperationId"),
        )
    }

    @Test
    fun theCloseQuestionWaitsForTheBuyerAndHoldsGetTheHoldDeadline() {
        assertTrue("season.requestClose" in BridgeClient.AWAITING_BUYER_COMMANDS)
        listOf(
            "season.holdSameSeat",
            "season.holdBestAvailable",
            "season.restoreOperation",
            "group.continue",
        ).forEach {
            assertEquals(it, BridgeClient.HOLD_COMMAND_TIMEOUT_MILLIS, BridgeClient.timeoutFor(it, 15_000))
        }
        assertEquals(15_000L, BridgeClient.timeoutFor("season.getHeldOrder", 15_000))
    }

    private class RecordingTarget : SeatLayerAppShellTarget {
        var connected = false
        var ready: ReadyInfo? = null
        var failure: SeatLayerException? = null
        val events = mutableListOf<String>()

        override fun shellBeginLoading() = Unit
        override fun shellConnect(transport: SeatLayerPickerCommandTransport, bundle: BundleInfo) {
            connected = true
        }
        override fun shellReady(info: ReadyInfo) {
            ready = info
        }
        override fun shellFailed(error: SeatLayerException) {
            failure = error
        }
        override fun shellEvent(name: String, payload: JsonElement?) {
            events += name
        }
    }
}

internal fun helloFor(surface: SeatLayerAppShellSurface): String = Envelope(
    kind = "hello",
    type = "hello",
    payload = JsonObject(
        mapOf(
            "bundle" to JsonPrimitive(SEATLAYER_HOSTED_WEB_VERSION),
            "protocol" to surface.protocolRange.toJson(),
            "capabilities" to JsonArray(surface.requiredCapabilities.map(::JsonPrimitive)),
            "events" to JsonArray(emptyList()),
            "commands" to JsonArray(emptyList()),
        ),
    ),
).encode()

internal fun event(name: String, json: String): String =
    Envelope(kind = "evt", type = name, payload = bridgeJson.parseToJsonElement(json)).encode()
