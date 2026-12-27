package io.seatlayer.android

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SeatLayerPickerSessionTest {
    @Test
    fun aReadyAfterTheHandshakeTimedOutIsIgnored() = runTest {
        val holder = SeatLayerPickerStateHolder(
            SeatLayerConfiguration(event = "ev", handshakeTimeoutMillis = 10),
        )
        val session = SeatLayerPickerSession(holder)
        session.beginHandshake(BridgeChannel { })
        session.ingest(
            Envelope(kind = "hello", type = "hello", payload = hello(holder)).encode(),
        )
        val failure = runCatching { session.awaitReady() }.exceptionOrNull()
        assertTrue(failure is SeatLayerException.Transport)

        session.ingest(
            Envelope(
                kind = "evt",
                type = "sys.ready",
                payload = bridgeJson.parseToJsonElement(
                    """
                    {
                      "protocol":2,
                      "mode":"test",
                      "transport":"android",
                      "chart":{"event":"ev"},
                      "snapshot":${minimalSnapshot(1)}
                    }
                    """.trimIndent(),
                ),
            ).encode(),
        )

        assertFalse(holder.state.value.isReady)
    }

    @Test
    fun pickerInitSaysHowFingersMoveTheVenue() = runTest {
        val classic = SeatLayerPickerBehavior(touchNavigation3D = SeatLayer3DTouchNavigation.Classic)

        assertEquals("map", initConfig(SeatLayerPickerBehavior()).string("touchNavigation3D"))
        assertEquals("classic", initConfig(classic).string("touchNavigation3D"))
    }

    @Test
    fun pickerInitSaysWhetherTheStandingAreasHavePeople() = runTest {
        val none = initConfig(SeatLayerPickerBehavior(enable3DCrowd = false))

        assertEquals("true", initConfig(SeatLayerPickerBehavior())["enable3DCrowd"].toString())
        assertEquals("false", none["enable3DCrowd"].toString())
    }

    @Test
    fun pickerInitAsksFor3DMadeReadyUnlessTheAppSaysNo() = runTest {
        fun sent(behavior: SeatLayerPickerBehavior) = initConfig(behavior)["prepare3D"].toString()

        assertEquals("true", sent(SeatLayerPickerBehavior()))
        assertEquals("false", sent(SeatLayerPickerBehavior(prepare3D = false)))
        assertEquals("false", sent(SeatLayerPickerBehavior(enable3D = false)))
    }

    @Test
    fun pickerInitNamesTheSizeAHallOpensIn3DFrom() = runTest {
        fun sent(behavior: SeatLayerPickerBehavior) = initConfig(behavior)["open3DFromSeats"].toString()

        assertEquals("null", sent(SeatLayerPickerBehavior()))
        assertEquals("500", sent(SeatLayerPickerBehavior(open3DFromSeats = 500)))
        assertEquals("null", sent(SeatLayerPickerBehavior(enable3D = false, open3DFromSeats = 500)))
    }

    @Test
    fun pickerInitLeavesSlow3DOnlyWhereTheAppAsksForIt() = runTest {
        fun sent(behavior: SeatLayerPickerBehavior) = initConfig(behavior)["leaveSlow3D"].toString()

        assertEquals("false", sent(SeatLayerPickerBehavior()))
        assertEquals("true", sent(SeatLayerPickerBehavior(leaveSlow3D = true)))
        assertEquals("false", sent(SeatLayerPickerBehavior(enable3D = false, leaveSlow3D = true)))
    }

    @Test
    fun pickerInitShowsTheSeatsLeftOutAsUnavailableOnlyWhereTheAppAsksForIt() = runTest {
        fun sent(behavior: SeatLayerPickerBehavior) = initConfig(behavior)["unselectableAsUnavailable"].toString()

        assertEquals("false", sent(SeatLayerPickerBehavior()))
        assertEquals("true", sent(SeatLayerPickerBehavior(unselectableAsUnavailable = true)))
    }

    @Test
    fun pickerInitSaysWhatThePickerOpensOn() = runTest {
        fun sent(view: SeatLayerInitialBuyerView) =
            initConfig(SeatLayerPickerBehavior(initialBuyerView = view)).string("initialBuyerView")

        assertEquals("chart", initConfig(SeatLayerPickerBehavior()).string("initialBuyerView"))
        assertEquals("chart", sent(SeatLayerInitialBuyerView.Chart))
        assertEquals("map", sent(SeatLayerInitialBuyerView.Map))
        assertEquals("venue3d", sent(SeatLayerInitialBuyerView.Venue3D))
    }

    @Test
    fun pickerInitAsksForTheListOnlyWhereThePageOpensInIt() = runTest {
        val list = SeatLayerPickerBehavior(
            enable3D = false,
            initialBuyerView = SeatLayerInitialBuyerView.List,
        )

        val current = initConfig(list, capabilities = listOf("first-view-list-v1"))
        assertEquals("list", current.string("initialBuyerView"))
        assertFalse("venueSketch" in current)

        // An older page would refuse to start. It has the list all the same, as its third view.
        val older = initConfig(list, capabilities = listOf("first-view-v1", "seat-list-v1"))
        assertEquals("map", older.string("initialBuyerView"))
        assertTrue("venueSketch" in older)
    }

    @Test
    fun pickerInitSaysThatTheListIsOutOnlyWhereTheAppTakesItOut() = runTest {
        assertFalse("enableList" in initConfig(SeatLayerPickerBehavior()))
        assertEquals("false", initConfig(SeatLayerPickerBehavior(enableList = false))["enableList"].toString())
        // There is no list to open in then.
        for (enable3D in listOf(true, false)) {
            val config = initConfig(
                SeatLayerPickerBehavior(
                    enable3D = enable3D,
                    initialBuyerView = SeatLayerInitialBuyerView.List,
                    enableList = false,
                ),
                capabilities = listOf("first-view-list-v1"),
            )
            assertEquals("map", config.string("initialBuyerView"))
        }
    }

    @Test
    fun anAppWithout3DDoesNotSayWhatThePickerOpensOn() = runTest {
        val config = initConfig(
            SeatLayerPickerBehavior(
                enable3D = false,
                initialBuyerView = SeatLayerInitialBuyerView.Venue3D,
            ),
        )

        assertFalse("initialBuyerView" in config)
    }

    @Test
    fun aPageThatIsStillLoadingLearnsWhichPublicEventToAskFor() = runTest {
        val opening = Envelope(kind = "evt", type = "page.opening").encode()
        fun answerTo(configuration: SeatLayerConfiguration): List<Envelope> {
            val outbound = mutableListOf<Envelope>()
            val session = SeatLayerPickerSession(SeatLayerPickerStateHolder(configuration))
            session.beginHandshake(BridgeChannel(outbound::add))
            session.ingest(opening)
            return outbound
        }

        val prepare = answerTo(
            SeatLayerConfiguration(event = "ev", apiBase = "https://api.test", publicKey = "pk_live_1"),
        ).single()
        assertEquals("cmd", prepare.kind)
        assertEquals("page.prepare", prepare.type)
        // Nothing waits for an answer to it.
        assertEquals(null, prepare.id)
        val payload = prepare.payload as JsonObject
        assertEquals("ev", payload.string("event"))
        assertEquals("pk_live_1", payload.string("publicKey"))
        assertEquals("https://api.test", payload.string("apiBase"))

        // Without a public key, or with a buyer's own access, only `init` can say it.
        assertEquals(emptyList<Envelope>(), answerTo(SeatLayerConfiguration(event = "ev")))
        assertEquals(
            emptyList<Envelope>(),
            answerTo(
                SeatLayerConfiguration(
                    event = "ev",
                    publicKey = "pk_live_1",
                    buyerAccessTokenProvider = { BuyerAccessToken("private") },
                ),
            ),
        )
    }

    @Test
    fun handshakeSendsPickerInitAndPublishesReadySnapshot() = runTest {
        val holder = SeatLayerPickerStateHolder(SeatLayerConfiguration(event = "ev"))
        val outbound = mutableListOf<Envelope>()
        val session = SeatLayerPickerSession(holder)
        session.beginHandshake(BridgeChannel(outbound::add))

        session.ingest(
            Envelope(kind = "hello", type = "hello", payload = hello(holder)).encode(),
        )
        val init = outbound.single()
        assertEquals("init", init.kind)
        assertEquals(2, (init.payload as JsonObject).objectValue("protocol")?.int("min"))
        assertEquals(
            "picker",
            (init.payload as JsonObject).objectValue("surface")?.string("kind"),
        )

        session.ingest(
            Envelope(
                kind = "evt",
                type = "sys.ready",
                payload = bridgeJson.parseToJsonElement(
                    """
                    {
                      "protocol":2,
                      "mode":"test",
                      "transport":"android",
                      "chart":{"event":"ev"},
                      "snapshot":${minimalSnapshot(1)}
                    }
                    """.trimIndent(),
                ),
            ).encode(),
        )

        val ready = session.awaitReady()
        assertEquals(2, ready.protocolRevision)
        assertEquals("test", ready.mode.raw)
        assertEquals(1, holder.state.value.snapshot?.revision)
        assertTrue(holder.state.value.isReady)
    }

    @Test
    fun handshakePreservesMonotonicTimingAndPublishesAdvertisedChartLoad() = runTest {
        var now = 1_000_000_000L
        val holder = SeatLayerPickerStateHolder(SeatLayerConfiguration(event = "ev"))
        val outbound = mutableListOf<Envelope>()
        val session = SeatLayerPickerSession(holder) { now }
        session.beginHandshake(BridgeChannel(outbound::add))

        now += 60_000_000L
        session.ingest(Envelope("hello", "hello", payload = tracingHello(holder)).encode())

        now += 90_000_000L
        session.ingest(
            Envelope(
                kind = "evt",
                type = "sys.ready",
                payload = bridgeJson.parseToJsonElement(
                    """{"protocol":2,"mode":"test","transport":"android","chart":{"event":"ev"},"snapshot":${minimalSnapshot(1)}}""",
                ),
            ).encode(),
        )
        val ready = session.awaitReady()
        val timing = (holder.state.value.phase as SeatLayerPickerPhase.Ready).timing
        assertEquals(60L, timing.timeToHelloMs)
        assertEquals(150L, timing.timeToReadyMs)
        assertTrue(timing.raw is JsonObject)

        val nextLoad = async(start = CoroutineStart.UNDISPATCHED) {
            holder.chartLoads.first()
        }
        session.ingest(
            Envelope(
                kind = "evt",
                type = "telemetry.chartLoad",
                payload = bridgeJson.parseToJsonElement(
                    """{"trace":{"outcome":"success","bootMs":119.6,"ms":40,"future":"kept"}}""",
                ),
            ).encode(),
        )

        val load = nextLoad.await()
        assertEquals(150L, load.tapToReadyMs)
        assertEquals(30L, load.hostMs)
        assertEquals(ready, load.ready)
        assertEquals(timing, load.readyTiming)
        assertEquals("kept", load.trace.raw.string("future"))
    }

    @Test
    fun aLoadReportedJustBeforeReadyWaitsForItsTimes() = runTest {
        var now = 1_000_000_000L
        val holder = SeatLayerPickerStateHolder(SeatLayerConfiguration(event = "ev"))
        val session = SeatLayerPickerSession(holder) { now }
        val loads = mutableListOf<SeatLayerChartLoad>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            holder.chartLoads.collect(loads::add)
        }
        fun event(type: String, payload: String) = session.ingest(
            Envelope("evt", type, payload = bridgeJson.parseToJsonElement(payload)).encode(),
        )

        // A page that is replaced before it is ready takes its load with it.
        session.beginHandshake(BridgeChannel {})
        session.ingest(Envelope("hello", "hello", payload = tracingHello(holder)).encode())
        event("telemetry.chartLoad", """{"trace":{"outcome":"success","bootMs":1}}""")
        session.beginHandshake(BridgeChannel {})
        session.ingest(Envelope("hello", "hello", payload = tracingHello(holder)).encode())

        event("telemetry.chartLoad", """{"trace":{"outcome":"failed","stage":"api"}}""")
        assertEquals(listOf("failed"), loads.map { it.trace.outcome })
        assertNull(loads.single().tapToReadyMs)

        event("telemetry.chartLoad", """{"trace":{"outcome":"success","bootMs":804.9}}""")
        assertEquals(1, loads.size)

        now += 1_200_000_000L
        event(
            "sys.ready",
            """{"protocol":2,"mode":"test","transport":"android","chart":{"event":"ev"},"snapshot":${minimalSnapshot(1)}}""",
        )

        assertEquals(2, loads.size)
        assertEquals(805, loads[1].trace.bootMs)
        assertEquals(1_200L, loads[1].tapToReadyMs)
        assertEquals(395L, loads[1].hostMs)
        assertEquals(1_200L, loads[1].readyTiming?.timeToReadyMs)
        assertEquals("ev", loads[1].ready?.eventKey)
    }

    @Test
    fun missingRequiredSupportFailsBeforeInit() {
        val holder = SeatLayerPickerStateHolder(SeatLayerConfiguration(event = "ev"))
        val outbound = mutableListOf<Envelope>()
        val session = SeatLayerPickerSession(holder)
        session.beginHandshake(BridgeChannel(outbound::add))
        val incomplete = hello(holder).toMutableMap().apply {
            this["commands"] = JsonArray(
                holder.bridgeProfile.requiredCommands
                    .filterNot { it == "picker.continue" }
                    .map(::JsonPrimitive),
            )
        }

        session.ingest(
            Envelope(
                kind = "hello",
                type = "hello",
                payload = JsonObject(incomplete),
            ).encode(),
        )

        assertTrue(outbound.isEmpty())
        assertTrue(holder.state.value.phase is SeatLayerPickerPhase.Failed)
        val error = (holder.state.value.phase as SeatLayerPickerPhase.Failed).error
        assertTrue(error.message.orEmpty().contains("picker.continue"))
    }

    @Test
    fun privateAccessFailsBeforeInitWithoutNativeProviderCapability() {
        val holder = SeatLayerPickerStateHolder(
            SeatLayerConfiguration(
                event = "ev",
                buyerAccessTokenProvider = { BuyerAccessToken("private") },
            ),
        )
        val outbound = mutableListOf<Envelope>()
        val session = SeatLayerPickerSession(holder)
        session.beginHandshake(BridgeChannel(outbound::add))

        session.ingest(
            Envelope(kind = "hello", type = "hello", payload = hello(holder)).encode(),
        )

        assertTrue(outbound.isEmpty())
        val phase = holder.state.value.phase as SeatLayerPickerPhase.Failed
        assertTrue(phase.error.message.orEmpty().contains("private buyer access"))
    }

    @Test
    fun readyRequiresTheConfiguredEventAndAValidInitialSnapshot() {
        val holder = SeatLayerPickerStateHolder(SeatLayerConfiguration(event = "ev"))
        val outbound = mutableListOf<Envelope>()
        val session = SeatLayerPickerSession(holder)
        session.beginHandshake(BridgeChannel(outbound::add))
        session.ingest(
            Envelope(kind = "hello", type = "hello", payload = hello(holder)).encode(),
        )

        session.ingest(
            Envelope(
                kind = "evt",
                type = "sys.ready",
                payload = bridgeJson.parseToJsonElement(
                    """{"protocol":2,"chart":{"event":"other"},"snapshot":${minimalSnapshot(1)}}""",
                ),
            ).encode(),
        )

        val phase = holder.state.value.phase as SeatLayerPickerPhase.Failed
        assertEquals("event_mismatch", phase.error.code)
    }

    @Test
    fun readyRejectsMissingInitialSnapshot() {
        val holder = SeatLayerPickerStateHolder(SeatLayerConfiguration(event = "ev"))
        val outbound = mutableListOf<Envelope>()
        val session = SeatLayerPickerSession(holder)
        session.beginHandshake(BridgeChannel(outbound::add))
        session.ingest(
            Envelope(kind = "hello", type = "hello", payload = hello(holder)).encode(),
        )

        session.ingest(
            Envelope(
                kind = "evt",
                type = "sys.ready",
                payload = bridgeJson.parseToJsonElement(
                    """{"protocol":2,"chart":{"event":"ev"}}""",
                ),
            ).encode(),
        )

        val phase = holder.state.value.phase as SeatLayerPickerPhase.Failed
        assertEquals("invalid_snapshot", phase.error.code)
    }

    @Test
    fun originComparisonNormalizesOnlyDefaultHttpsPort() {
        assertTrue(isAllowedSeatLayerOrigin("https://cdn.seatlayer.io"))
        assertTrue(isAllowedSeatLayerOrigin("https://cdn.seatlayer.io:443"))
        assertEquals(false, isAllowedSeatLayerOrigin("http://cdn.seatlayer.io"))
        assertEquals(false, isAllowedSeatLayerOrigin("https://cdn.seatlayer.io:444"))
        assertEquals(false, isAllowedSeatLayerOrigin("https://cdn.seatlayer.io.evil.test"))
        assertEquals(false, isAllowedSeatLayerOrigin("https://cdn.seatlayer.io/path"))
        assertEquals(false, isAllowedSeatLayerOrigin("https://user@cdn.seatlayer.io"))
    }

    @Test
    fun pageNavigationAllowsOnlyThePinnedVersionedDocument() {
        assertTrue(isAllowedSeatLayerPage(SEATLAYER_MOBILE_PAGE_URL))
        assertEquals(false, isAllowedSeatLayerPage("$SEATLAYER_MOBILE_PAGE_URL#other"))
        assertEquals(false, isAllowedSeatLayerPage("https://cdn.seatlayer.io/mobile.html"))
        assertEquals(false, isAllowedSeatLayerPage("https://example.com"))
        assertEquals(false, isAllowedSeatLayerPage(null))
    }

    /** The config the page is started with. */
    private fun initConfig(
        behavior: SeatLayerPickerBehavior,
        capabilities: List<String>? = null,
    ): JsonObject {
        val holder = SeatLayerPickerStateHolder(SeatLayerConfiguration(event = "ev"), behavior)
        if (capabilities != null) holder.venueSketch = SeatLayerVenueSketch(ground = "#ffffff", ink = "#111111")
        val outbound = mutableListOf<Envelope>()
        val session = SeatLayerPickerSession(holder)
        session.beginHandshake(BridgeChannel(outbound::add))
        session.ingest(
            Envelope(kind = "hello", type = "hello", payload = hello(holder, capabilities.orEmpty())).encode(),
        )
        return requireNotNull((outbound.single().payload as JsonObject).objectValue("config"))
    }

    private fun hello(
        holder: SeatLayerPickerStateHolder,
        capabilities: List<String> = emptyList(),
    ): JsonObject = JsonObject(
        mapOf(
            "bundle" to JsonPrimitive("1.7.19"),
            "protocol" to holder.bridgeProfile.protocolRange.toJson(),
            "capabilities" to JsonArray(
                (holder.bridgeProfile.requiredCapabilities + capabilities).map(::JsonPrimitive),
            ),
            "events" to JsonArray(
                holder.bridgeProfile.requiredEvents.map(::JsonPrimitive),
            ),
            "commands" to JsonArray(
                holder.bridgeProfile.requiredCommands.map(::JsonPrimitive),
            ),
        ),
    )

    private fun tracingHello(holder: SeatLayerPickerStateHolder): JsonObject = JsonObject(
        hello(holder) + mapOf(
            "capabilities" to JsonArray(
                (holder.bridgeProfile.requiredCapabilities + "chart-load-trace-v1")
                    .map(::JsonPrimitive),
            ),
            "events" to JsonArray(
                (holder.bridgeProfile.requiredEvents + "telemetry.chartLoad")
                    .map(::JsonPrimitive),
            ),
        ),
    )

    private fun minimalSnapshot(revision: Int): String =
        """{"schema":"$SEATLAYER_PICKER_SNAPSHOT_SCHEMA","sessionId":"session-a","revision":$revision,"event":{"key":"ev"}}"""
}
