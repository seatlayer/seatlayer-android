package io.seatlayer.android

import android.os.Build
import android.os.Trace
import android.view.View
import android.view.ViewGroup
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The hosted Season page at the pinned map. Kept out of the configuration file,
 * whose JVM class is part of the frozen raw 0.2.x surface: a const compiles to a
 * public static field there.
 */
internal const val SEATLAYER_SEASON_PAGE_URL: String =
    "$SEATLAYER_MOBILE_ORIGIN/seatlayer-js@$SEATLAYER_HOSTED_WEB_VERSION/season.html"

/** The hosted run page at the pinned map. */
internal const val SEATLAYER_RUN_PAGE_URL: String =
    "$SEATLAYER_MOBILE_ORIGIN/seatlayer-js@$SEATLAYER_HOSTED_WEB_VERSION/group.html"

/**
 * A hosted page that draws all but the app's bar: the Season page and the run
 * page. The app draws its bar (brand, name, hold clock, close) and the failure
 * view; every other event of the page goes to its controller as it is.
 */
internal enum class SeatLayerAppShellSurface(
    val kind: String,
    val pageUrl: String,
    val pageName: String,
) {
    Season("season", SEATLAYER_SEASON_PAGE_URL, "Season page"),
    Run("group", SEATLAYER_RUN_PAGE_URL, "run page"),
    ;

    /** Protocol 2 only, as the picker. */
    val protocolRange: ProtocolRange
        get() = ProtocolRange(2, 2)

    /** What the page cannot be driven without; anything else is read where used. */
    val requiredCapabilities: Set<String>
        get() = setOf("$kind-surface-v1", "$kind-app-shell-v1")
}

/** What one app-shell page needs to load, read from its public configuration. */
internal class SeatLayerAppShellSpec(
    val surface: SeatLayerAppShellSurface,
    val commandTimeoutMillis: Long,
    val handshakeTimeoutMillis: Long,
    val hostInfo: Map<String, String>,
    val buyerAccessTokenProvider: BuyerAccessTokenProvider?,
    /** The page's `config`, without the values the host adds per page. */
    val config: JsonObject,
) {
    /**
     * The `init` reply: `{ protocol, host, config, surface }`. [pageConfig]
     * overrides the configuration's keys; a JSON null there leaves a key out.
     */
    fun initPayload(pageConfig: Map<String, JsonElement> = emptyMap()): JsonObject {
        val host = linkedMapOf<String, JsonElement>(
            "platform" to JsonPrimitive("android"),
            "sdk" to JsonPrimitive(SEATLAYER_ANDROID_VERSION),
        )
        hostInfo.forEach { (key, value) -> host[key] = JsonPrimitive(value) }
        val merged = (config + pageConfig).filterValues { it != JsonNull }
        return jsonObject(
            "protocol" to surface.protocolRange.toJson(),
            "host" to JsonObject(host),
            "config" to JsonObject(merged),
            "surface" to jsonObject("kind" to JsonPrimitive(surface.kind)),
        )
    }

    /** Fails closed on a page that cannot serve this surface. */
    fun validate(bundle: BundleInfo) {
        if (negotiate(host = surface.protocolRange, web = bundle.protocolRange) == null) {
            throw SeatLayerException.Incompatible(
                native = surface.protocolRange,
                web = bundle.protocolRange,
                reason = "No shared SeatLayer bridge protocol revision with the ${surface.pageName}.",
            )
        }
        val missing = surface.requiredCapabilities - bundle.capabilities.toSet()
        if (missing.isNotEmpty()) {
            throw SeatLayerException.Incompatible(
                native = surface.protocolRange,
                web = bundle.protocolRange,
                reason = "The ${surface.pageName} is missing required capabilities: " +
                    "${missing.sorted().joinToString()}.",
            )
        }
    }
}

/** The native side of one app-shell page: its controller. */
internal interface SeatLayerAppShellTarget {
    fun shellBeginLoading()
    fun shellConnect(transport: SeatLayerPickerCommandTransport, bundle: BundleInfo)
    fun shellReady(info: ReadyInfo)
    fun shellFailed(error: SeatLayerException)
    fun shellEvent(name: String, payload: JsonElement?)
}

/** Drives one app-shell page's handshake and hands its events to the target. */
internal class SeatLayerAppShellSession(
    private val spec: SeatLayerAppShellSpec,
    private val target: SeatLayerAppShellTarget,
    private val pageConfig: Map<String, JsonElement> = emptyMap(),
) {
    private var client: BridgeClient? = null
    private var readyDeferred: CompletableDeferred<ReadyInfo>? = null
    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** The page reported ready and has not failed since. */
    @Volatile
    var isUp = false
        private set

    fun beginHandshake(channel: BridgeChannel) {
        close()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        target.shellBeginLoading()
        readyDeferred = CompletableDeferred()
        client = BridgeClient(
            channel = channel,
            timeoutMillis = spec.commandTimeoutMillis,
            failableCommands = emptySet(),
        ).also { it.signalHandler = ::handleSignal }
    }

    suspend fun awaitReady(): ReadyInfo {
        val deferred = readyDeferred
            ?: throw SeatLayerException.Transport("The ${spec.surface.pageName} was not started.")
        val timeout = spec.handshakeTimeoutMillis
        return try {
            withTimeout(timeout) { deferred.await() }
        } catch (error: kotlinx.coroutines.TimeoutCancellationException) {
            val failure = SeatLayerException.Transport(
                "The ${spec.surface.pageName} did not become ready within ${timeout}ms.",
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

    fun close() {
        isUp = false
        scope.cancel()
        client?.close()
        client = null
        readyDeferred?.cancel()
        readyDeferred = null
    }

    private fun handleSignal(signal: BridgeSignal) {
        when (signal) {
            is BridgeSignal.Hello -> handleHello(signal.payload)
            is BridgeSignal.Event -> handleEvent(signal.name, signal.payload)
            is BridgeSignal.Unhandled -> Unit
        }
    }

    private fun handleHello(payload: JsonElement?) {
        val bundle = decodeBundle(payload)
        try {
            spec.validate(bundle)
            val activeClient = client ?: return
            target.shellConnect(BridgePickerCommandTransport(activeClient), bundle)
            activeClient.sendInit(spec.initPayload(pageConfig))
        } catch (error: SeatLayerException) {
            finishFailure(error)
        }
    }

    private fun handleEvent(name: String, payload: JsonElement?) {
        when (name) {
            "sys.ready" -> handleReady(payload)
            "sys.incompatible" -> {
                val root = payload as? JsonObject
                finishFailure(
                    SeatLayerException.Incompatible(
                        native = spec.surface.protocolRange,
                        web = ProtocolRange.decode(root?.objectValue("web"))
                            ?: spec.surface.protocolRange,
                        reason = root?.string("message")
                            ?: "The ${spec.surface.pageName} rejected this app's protocol.",
                    ),
                )
            }
            "sys.error" -> finishFailure(
                SeatLayerException.Bridge(BridgeErrorDetails.decode(payload)),
            )
            "access.token.request" -> {
                val activeClient = client ?: return
                scope.launch {
                    answerBuyerAccessTokenRequest(
                        activeClient,
                        spec.buyerAccessTokenProvider,
                        payload,
                    )
                }
            }
            else -> target.shellEvent(name, payload)
        }
    }

    private fun handleReady(payload: JsonElement?) {
        val waiting = readyDeferred ?: return
        if (waiting.isCompleted) return
        val info = decodeReady(payload)
        if (info.protocolRevision != 2) {
            finishFailure(
                SeatLayerException.Incompatible(
                    native = spec.surface.protocolRange,
                    web = ProtocolRange(info.protocolRevision, info.protocolRevision),
                    reason = "The ${spec.surface.pageName} did not confirm protocol revision 2.",
                ),
            )
            return
        }
        isUp = true
        target.shellReady(info)
        waiting.complete(info)
    }

    private fun finishFailure(error: SeatLayerException) {
        isUp = false
        val waiting = readyDeferred
        if (waiting != null && !waiting.isCompleted) waiting.completeExceptionally(error)
        target.shellFailed(error)
    }
}

/**
 * The renderer and session of one app-shell map view. A renderer that exited
 * is replaced on the next load. One that the system ended while its page was up
 * is replaced at once, or as soon as the buyer can see it.
 */
internal class SeatLayerAppShellHost(
    private val parent: ViewGroup,
    private val surface: SeatLayerAppShellSurface,
    /** Loads the page again on the buyer's last hold. */
    private val loadAgain: suspend () -> Unit,
) {
    private var renderer: SeatLayerRendererHost? = null
    private var session: SeatLayerAppShellSession? = null
    private var target: SeatLayerAppShellTarget? = null
    private var destroyed = false
    private val recovery = SeatLayerPageRecovery()
    private val replacing = MainScope()

    suspend fun load(
        spec: SeatLayerAppShellSpec,
        target: SeatLayerAppShellTarget,
        pageConfig: Map<String, JsonElement>,
    ): ReadyInfo = withContext(Dispatchers.Main.immediate) {
        check(!destroyed) { "The SeatLayer ${surface.pageName} view was destroyed" }
        recovery.loading()
        this@SeatLayerAppShellHost.target = target
        SeatLayerPickerPrewarmer.awaitPendingStartup()
        val traceCookie = System.identityHashCode(this@SeatLayerAppShellHost)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Trace.beginAsyncSection("SeatLayer.${surface.name}.Load", traceCookie)
        }
        try {
            val active = renderer?.takeUnless { it.isDestroyed } ?: SeatLayerRendererHost(
                context = parent.context,
                parent = parent,
                requireHostedAdapter = true,
                onMessage = { session?.ingest(it) },
                onTransportFailure = { message, cause -> session?.failTransport(message, cause) },
                pageUrl = surface.pageUrl,
                onPageLost = ::pageLost,
            ).also { renderer = it }
            if (!active.isSupported) {
                val error = SeatLayerException.Transport(
                    "This Android System WebView does not support the secure " +
                        "SeatLayer hosted page bridge. Update Android System WebView.",
                )
                target.shellFailed(error)
                throw error
            }
            session?.close()
            val next = SeatLayerAppShellSession(spec, target, pageConfig)
            session = next
            next.beginHandshake(active)
            active.load()
            next.awaitReady()
        } finally {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Trace.endAsyncSection("SeatLayer.${surface.name}.Load", traceCookie)
            }
        }
    }

    /** The system ended the page: another one takes its place, or the load has failed. */
    private fun pageLost() {
        val active = session ?: return
        if (!active.isUp) {
            active.failTransport("The Android WebView renderer exited.")
        } else if (!recovery.lost()) {
            active.failTransport("The system keeps closing the SeatLayer ${surface.pageName}.")
        } else {
            active.close()
            target?.shellBeginLoading()
            replaceLostPage(shown = parent.windowVisibility == View.VISIBLE)
        }
    }

    /**
     * Loads the page that takes the place of a lost one, once the buyer can see
     * it: the system mostly ends a page of an app in the background, and would
     * only end the next one too.
     */
    fun replaceLostPage(shown: Boolean) {
        if (destroyed || !recovery.replaceNow(shown)) return
        // A failure is in the controller's phase.
        replacing.launch { runCatching { loadAgain() } }
    }

    /**
     * Releases the renderer. The controller tears the page's surface down
     * first, while the bridge is up.
     */
    fun release() {
        if (destroyed) return
        destroyed = true
        replacing.cancel()
        session?.close()
        session = null
        renderer?.destroy()
        renderer = null
    }
}
