package io.seatlayer.android

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlin.math.roundToLong

/** Owns the protocol-2 handshake while state and commands remain public. */
internal class SeatLayerPickerSession(
    private val stateHolder: SeatLayerPickerStateHolder,
    private val monotonicNanos: () -> Long = System::nanoTime,
) {
    private var client: BridgeClient? = null
    private var readyDeferred: CompletableDeferred<ReadyInfo>? = null
    private var generationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var startedAtNanos: Long? = null
    private var helloAtNanos: Long? = null
    private var tapToReadyMs: Long? = null
    private var readyInfo: ReadyInfo? = null
    private var readyTiming: SeatLayerPickerReadyTiming? = null
    private val chartLoadsBeforeReady = ArrayDeque<SeatLayerChartLoadTrace>()

    fun beginHandshake(channel: BridgeChannel) {
        closeForReload()
        generationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        startedAtNanos = monotonicNanos()
        helloAtNanos = null
        tapToReadyMs = null
        readyInfo = null
        readyTiming = null
        stateHolder.beginLoading()
        readyDeferred = CompletableDeferred()
        client = BridgeClient(
            channel = channel,
            timeoutMillis = stateHolder.configuration.commandTimeoutMillis,
            failableCommands = PICKER_FAILABLE_COMMANDS,
        ).also { it.signalHandler = ::handleSignal }
    }

    suspend fun awaitReady(): ReadyInfo {
        val deferred = readyDeferred
            ?: throw SeatLayerException.Transport("SeatLayer picker handshake was not started.")
        val timeout = stateHolder.configuration.handshakeTimeoutMillis
        return try {
            withTimeout(timeout) { deferred.await() }
        } catch (error: kotlinx.coroutines.TimeoutCancellationException) {
            val failure = SeatLayerException.Transport(
                "SeatLayer picker did not become ready within ${timeout}ms.",
                error,
            )
            finishFailure(failure)
            throw failure
        }
    }

    fun ingest(message: String) {
        Envelope.decode(message)?.let { client?.ingest(it) }
    }

    fun failTransport(message: String, cause: Throwable? = null) {
        finishFailure(SeatLayerException.Transport(message, cause))
    }

    private fun handleSignal(signal: BridgeSignal) {
        when (signal) {
            is BridgeSignal.Hello -> handleHello(signal.payload)
            is BridgeSignal.Event -> handleEvent(signal.name, signal.payload)
            is BridgeSignal.Unhandled -> Unit
        }
    }

    private fun handleHello(payload: JsonElement?) {
        if (helloAtNanos == null) helloAtNanos = monotonicNanos()
        val bundle = decodeBundle(payload)
        try {
            stateHolder.bridgeProfile.validate(bundle)
            if (
                stateHolder.configuration.usesPrivateAccess &&
                !bundle.supportsCapability("native-access-provider")
            ) {
                throw SeatLayerException.Incompatible(
                    native = stateHolder.bridgeProfile.protocolRange,
                    web = bundle.protocolRange,
                    reason = "The picker bundle does not support private buyer access.",
                )
            }
            val activeClient = client ?: return
            stateHolder.connect(BridgePickerCommandTransport(activeClient), bundle)
            activeClient.sendInit(
                stateHolder.reloadHold.starting(
                    stateHolder.bridgeProfile.initPayload(
                        configuration = stateHolder.configuration,
                        bundle = bundle,
                        pricing = stateHolder.hostPricing,
                        askForSuites = stateHolder.asksForSuites,
                        venueSketch = stateHolder.venueSketch,
                        theme = stateHolder.openingTheme,
                    ),
                ),
            )
        } catch (error: SeatLayerException) {
            finishFailure(error)
        }
    }

    private fun handleEvent(name: String, payload: JsonElement?) {
        when (name) {
            // Its scripts are still coming. The chart can come beside them.
            "page.opening" -> stateHolder.configuration.pagePreparePayload()?.let { client?.sendPrepare(it) }
            "sys.ready" -> handleReady(payload)
            "sys.incompatible" -> {
                val root = payload as? JsonObject
                val web = ProtocolRange.decode(root?.objectValue("web"))
                    ?: stateHolder.bridgeProfile.protocolRange
                finishFailure(
                    SeatLayerException.Incompatible(
                        native = stateHolder.bridgeProfile.protocolRange,
                        web = web,
                        reason = root?.string("message")
                            ?: "The web bundle rejected the picker protocol.",
                    ),
                )
            }
            "sys.error" -> finishFailure(
                SeatLayerException.Bridge(BridgeErrorDetails.decode(payload)),
            )
            "picker.snapshot" -> stateHolder.acceptSnapshot(
                (payload as? JsonObject)?.get("snapshot") ?: payload,
            )
            "seat.retap" -> stateHolder.acceptSeatRetap(payload)
            FOCUS_POINT_EVENT -> stateHolder.acceptFocusPoint(payload)
            WAITING_LINE_EVENT -> stateHolder.acceptWaitingLine(payload)
            NOTICE_EVENT -> stateHolder.acceptNotice(payload)
            CONNECTION_EVENT -> stateHolder.acceptConnection(payload)
            SELECTION_LIMIT_EVENT -> stateHolder.acceptSelectionLimit(payload)
            ACCESS_EXPIRED_EVENT, ACCESS_UNAVAILABLE_EVENT, SEATS_LOST_EVENT ->
                stateHolder.buyerNews.accept(name, payload)
            "hold.expired" -> stateHolder.acceptHoldExpired()
            "seatView.changed" -> stateHolder.acceptSeatView(
                (payload as? JsonObject)?.get("seatView") ?: payload,
            )
            "telemetry.chartLoad" -> handleChartLoad(payload)
            "ga.click" -> stateHolder.acceptGeneralAdmissionCandidate(payload)
            SUITE_ASK_EVENT -> stateHolder.acceptSuiteAsk(payload)
            VENUE_SHOWN_EVENT -> stateHolder.acceptVenueShown()
            "access.token.request" -> provideBuyerAccessToken(payload)
            "error" -> stateHolder.acceptError(
                SeatLayerException.Bridge(BridgeErrorDetails.decode(payload)),
            )
            else -> Unit
        }
    }

    private fun handleReady(payload: JsonElement?) {
        // A ready that lands after the wait for it failed is ignored: the
        // picker already shows that failure, and Try again starts a new page.
        val waiting = readyDeferred
        if (waiting == null || (waiting.isCompleted && readyInfo == null)) return
        val root = payload as? JsonObject
        val readyAtNanos = monotonicNanos()
        val started = startedAtNanos
        val info = decodeReady(payload)
        val timing = SeatLayerPickerReadyTiming(
            timeToHelloMs = elapsedMillis(started, helloAtNanos),
            timeToReadyMs = elapsedMillis(started, readyAtNanos),
            raw = payload,
        )
        if (info.eventKey != stateHolder.configuration.event) {
            finishFailure(
                readyFailure(
                    code = "event_mismatch",
                    message = "SeatLayer picker ready event does not match configuration.",
                ),
            )
            return
        }
        val snapshot = decodeSeatLayerPickerSnapshot(root?.get("snapshot"))
        if (snapshot == null || !stateHolder.acceptSnapshot(snapshot)) {
            finishFailure(
                readyFailure(
                    code = "invalid_snapshot",
                    message = "SeatLayer picker ready event has no valid initial snapshot.",
                ),
            )
            return
        }
        tapToReadyMs = elapsedMillis(started, readyAtNanos)
        readyInfo = info
        readyTiming = timing
        stateHolder.markReady(info, timing)
        readyDeferred?.complete(info)
        generationScope.launch { stateHolder.controller.takeUpHold(stateHolder.reloadHold) }
        while (chartLoadsBeforeReady.isNotEmpty()) {
            emitChartLoad(chartLoadsBeforeReady.removeFirst())
        }
    }

    private fun handleChartLoad(payload: JsonElement?) {
        val controller = stateHolder.controller
        if (
            !controller.supportsCapability("chart-load-trace-v1") ||
            !controller.supportsEvent("telemetry.chartLoad")
        ) return
        val trace = decodeSeatLayerChartLoadEvent(payload) ?: return
        // The page reports the load it drew just before it says it is ready.
        // The wait is known only then, so a successful load waits for it.
        if (trace.succeeded && readyInfo == null) {
            if (chartLoadsBeforeReady.size == 4) chartLoadsBeforeReady.removeFirst()
            chartLoadsBeforeReady.addLast(trace)
            return
        }
        emitChartLoad(trace)
    }

    private fun emitChartLoad(trace: SeatLayerChartLoadTrace) {
        stateHolder.emitChartLoad(
            SeatLayerChartLoad(
                trace = trace,
                tapToReadyMs = tapToReadyMs,
                ready = readyInfo,
                readyTiming = readyTiming,
            ),
        )
    }

    private fun provideBuyerAccessToken(payload: JsonElement?) {
        val activeClient = client ?: return
        val provider = stateHolder.configuration.buyerAccessTokenProvider
        generationScope.launch {
            answerBuyerAccessTokenRequest(activeClient, provider, payload)
        }
    }

    private fun finishFailure(error: SeatLayerException) {
        val waiting = readyDeferred
        if (waiting != null && !waiting.isCompleted) waiting.completeExceptionally(error)
        stateHolder.fail(error)
    }

    private fun readyFailure(code: String, message: String): SeatLayerException.Bridge =
        SeatLayerException.Bridge(
            BridgeErrorDetails(
                code = code,
                message = message,
                retryable = false,
                conflicts = emptyList(),
                metadata = null,
            ),
        )

    fun closeForReload() {
        generationScope.cancel()
        client?.close()
        client = null
        readyDeferred?.cancel()
        readyDeferred = null
        startedAtNanos = null
        helloAtNanos = null
        tapToReadyMs = null
        readyInfo = null
        chartLoadsBeforeReady.clear()
    }

    private fun elapsedMillis(start: Long?, end: Long?): Long? {
        if (start == null || end == null) return null
        return (((end - start).coerceAtLeast(0)) / 1_000_000.0).roundToLong()
    }

    private companion object {
        val PICKER_FAILABLE_COMMANDS = setOf(
            "picker.holdGA",
            "picker.holdSelection",
            "picker.bestAvailable",
            "picker.resumeHold",
            "picker.extendHold",
            "picker.continue",
            "picker.rejectHandoff",
            "picker.abort",
        )
    }
}
