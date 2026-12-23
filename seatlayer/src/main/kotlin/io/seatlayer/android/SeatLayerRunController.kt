package io.seatlayer.android

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Headless API of one run page.
 *
 * Observe the state flows, or the shared flows for one-off events. The page
 * draws the run; `SeatLayerRunPicker` wears the app's bar over it.
 */
public class SeatLayerRunController {
    private val mutablePhase = MutableStateFlow<SeatLayerPickerPhase>(SeatLayerPickerPhase.Idle)
    private val mutableDescriptor = MutableStateFlow<SeatLayerRunDescriptor?>(null)
    private val mutableSelectionMode = MutableStateFlow<SeatLayerRunSelectionMode?>(null)
    private val mutableStatus = MutableStateFlow<SeatLayerRunStatus?>(null)
    private val mutableHold = MutableStateFlow<SeatLayerRunHandoff?>(null)
    private val mutableConnection = MutableStateFlow<SeatLayerConnectionState?>(null)

    public val phase: StateFlow<SeatLayerPickerPhase> = mutablePhase.asStateFlow()

    /** The run the page opened. Null until the page names it. */
    public val descriptor: StateFlow<SeatLayerRunDescriptor?> = mutableDescriptor.asStateFlow()
    public val selectionMode: StateFlow<SeatLayerRunSelectionMode?> = mutableSelectionMode.asStateFlow()

    /** What the page shows in place of seats, when it does. */
    public val status: StateFlow<SeatLayerRunStatus?> = mutableStatus.asStateFlow()

    /** The buyer's hold, while there is one. */
    public val hold: StateFlow<SeatLayerRunHandoff?> = mutableHold.asStateFlow()

    /**
     * The page's line to the server. Null until a page that reports it says so.
     * The page says it to the buyer itself, on its map.
     */
    public val connection: StateFlow<SeatLayerConnectionState?> = mutableConnection.asStateFlow()

    private val continueFlow = eventFlow<SeatLayerRunHandoff>()
    private val bookingFlow = eventFlow<SeatLayerRunHandoff>()
    private val holdExpirationFlow = eventFlow<Unit>()
    private val accessExpirationFlow = eventFlow<BuyerAccessExpiredEvent>()
    private val accessUnavailableFlow = eventFlow<BuyerAccessUnavailableEvent>()
    private val errorFlow = eventFlow<SeatLayerException>()

    /** The buyer pressed the page's continue: take the hold to checkout. Once per operation. */
    public val continues: SharedFlow<SeatLayerRunHandoff> = continueFlow.asSharedFlow()

    /** A hold the page reports booked, after [markBooked]. Once per operation. */
    public val bookings: SharedFlow<SeatLayerRunHandoff> = bookingFlow.asSharedFlow()

    /** The hold ran out or the server let it go. */
    public val holdExpirations: SharedFlow<Unit> = holdExpirationFlow.asSharedFlow()
    public val accessExpirations: SharedFlow<BuyerAccessExpiredEvent> =
        accessExpirationFlow.asSharedFlow()
    public val accessUnavailability: SharedFlow<BuyerAccessUnavailableEvent> =
        accessUnavailableFlow.asSharedFlow()

    /** Errors the page reports after it is ready. */
    public val errors: SharedFlow<SeatLayerException> = errorFlow.asSharedFlow()

    @Volatile
    public var bundleInfo: BundleInfo? = null
        private set

    public val isReady: Boolean
        get() = mutablePhase.value is SeatLayerPickerPhase.Ready

    @Volatile
    private var transport: SeatLayerPickerCommandTransport? = null

    /** The buyer's hold as last reported, for a page that takes this one's place. */
    @Volatile
    internal var lastHold: SeatLayerRunHandoff? = null
        private set

    /** A page that opens on a hold reads it once ready: it may not announce it. */
    @Volatile
    internal var readsHeldOrderOnReady: Boolean = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()
    private val continued = mutableSetOf<String>()
    private val booked = mutableSetOf<String>()

    public fun supportsCapability(capability: String): Boolean =
        bundleInfo?.supportsCapability(capability) == true

    public fun supportsCommand(command: String): Boolean =
        bundleInfo?.supportsCommand(command) == true

    // Commands

    /** Holds the buyer's seats and returns the hold for checkout. */
    public suspend fun continueToCheckout(): SeatLayerRunHandoff =
        decodeRunHandoff((send("group.continue") as? JsonObject)?.get("handoff"))
            ?: throw SeatLayerException.Transport("the run page answered without a hold")

    /** The hold the page has for this buyer, if any. */
    public suspend fun getHeldOrder(): SeatLayerRunHandoff? =
        decodeRunHandoff((send("group.getHeldOrder") as? JsonObject)?.get("heldOrder"))

    /** Lets the hold go. */
    public suspend fun release(): Boolean =
        (send("group.release") as? JsonObject)?.boolean("released") == true

    public suspend fun setSelectionMode(mode: SeatLayerRunSelectionMode): Boolean =
        (
            send("group.setSelectionMode", jsonObject("mode" to JsonPrimitive(mode.raw)))
                as? JsonObject
            )?.boolean("changed") == true

    /**
     * Tells the page your server booked the hold. Take the sale from your own
     * server, never from here.
     */
    public suspend fun markBooked(operationId: String? = null): SeatLayerRunBookedStatus {
        val result = send(
            "group.markBooked",
            jsonObject("operationId" to jsonString(operationId)),
        ) as? JsonObject
        return SeatLayerRunBookedStatus(result?.string("status") ?: SeatLayerRunBookedStatus.Pending.raw)
    }

    /** Space the page keeps clear at its edges, in dp. */
    public suspend fun setViewportInsets(
        top: Double = 0.0,
        right: Double = 0.0,
        bottom: Double = 0.0,
        left: Double = 0.0,
    ) {
        send(
            "group.setViewportInsets",
            jsonObject(
                "top" to JsonPrimitive(top),
                "right" to JsonPrimitive(right),
                "bottom" to JsonPrimitive(bottom),
                "left" to JsonPrimitive(left),
            ),
        )
    }

    /**
     * Tells the page the app went to the background or came back. Returns
     * whether the hold is still held, when the page says.
     */
    public suspend fun setForeground(foreground: Boolean): Boolean? =
        (
            send(
                "group.lifecycle",
                jsonObject("state" to JsonPrimitive(if (foreground) "foreground" else "background")),
            ) as? JsonObject
            )?.boolean("held")

    /** Tears the page's run down. Best effort: the page may already be gone. */
    public suspend fun destroy() {
        if (isReady) runCatching { send("group.destroy") }
        dropPage()
        mutablePhase.value = SeatLayerPickerPhase.Destroyed
    }

    private suspend fun send(command: String, payload: JsonObject? = null): JsonElement? {
        val active = transport
        if (active == null || !isReady) {
            throw SeatLayerException.Bridge(
                BridgeErrorDetails(
                    code = SeatLayerPickerErrorCodes.NOT_READY,
                    message = "the run page is not ready",
                    retryable = true,
                    conflicts = emptyList(),
                    metadata = null,
                ),
            )
        }
        return active.command(command, payload ?: JsonObject(emptyMap()))
    }

    /** Asks the page for a hold it took up but has not announced. */
    private suspend fun readHeldOrder() {
        if (mutableHold.value != null) return
        val held = runCatching { getHeldOrder() }.getOrNull() ?: return
        if (mutableHold.value == null && isReady) setHold(held)
    }

    // Page events

    internal fun accept(name: String, payload: JsonElement?) {
        val root = payload as? JsonObject
        when (name) {
            "group.ready" -> {
                mutableDescriptor.value = decodeRunDescriptor(root?.get("performanceGroup")) ?: return
                root?.string("selectionMode")?.let {
                    mutableSelectionMode.value = SeatLayerRunSelectionMode(it)
                }
            }
            "group.status" -> decodeRunStatus(payload)?.let { mutableStatus.value = it }
            "group.hold", "group.holdChanged" -> {
                val handoff = decodeRunHandoff(root?.get("handoff"))
                if (handoff == null && name == "group.hold") return
                setHold(handoff)
            }
            "group.holdExpired" -> {
                setHold(null)
                holdExpirationFlow.tryEmit(Unit)
            }
            "group.checkout" -> {
                val handoff = decodeRunHandoff(root?.get("handoff")) ?: return
                if (synchronized(lock) { continued.add(handoff.operationId) }) {
                    continueFlow.tryEmit(handoff)
                }
            }
            "group.booked" -> {
                val handoff = decodeRunHandoff(root?.get("handoff")) ?: return
                if (synchronized(lock) { booked.add(handoff.operationId) }) {
                    bookingFlow.tryEmit(handoff)
                }
            }
            "group.selectionMode.changed" -> root?.string("selectionMode")?.let {
                mutableSelectionMode.value = SeatLayerRunSelectionMode(it)
            }
            "group.access.expired" ->
                decodeBuyerAccessExpired(payload)?.let(accessExpirationFlow::tryEmit)
            "group.access.unavailable" ->
                decodeBuyerAccessUnavailable(payload)?.let(accessUnavailableFlow::tryEmit)
            "group.error" ->
                errorFlow.tryEmit(SeatLayerException.Bridge(BridgeErrorDetails.decode(payload)))
            CONNECTION_EVENT -> if (supportsCapability(CONNECTION_STATE_CAPABILITY)) {
                decodeConnectionState(payload)?.let { mutableConnection.value = it }
            }
            // An event this build predates. Never a crash.
            else -> Unit
        }
    }

    private fun setHold(next: SeatLayerRunHandoff?) {
        mutableHold.value = next
        lastHold = next
    }

    /** The page is gone; what it reported goes with it. The last hold stays. */
    internal fun dropPage() {
        transport = null
        bundleInfo = null
        mutableDescriptor.value = null
        mutableSelectionMode.value = null
        mutableStatus.value = null
        mutableHold.value = null
        mutableConnection.value = null
    }

    internal fun markLoading() {
        mutablePhase.value = SeatLayerPickerPhase.Loading
    }

    internal val shellTarget: SeatLayerAppShellTarget = object : SeatLayerAppShellTarget {
        override fun shellBeginLoading() {
            dropPage()
            mutablePhase.value = SeatLayerPickerPhase.Loading
        }

        override fun shellConnect(transport: SeatLayerPickerCommandTransport, bundle: BundleInfo) {
            this@SeatLayerRunController.transport = transport
            bundleInfo = bundle
        }

        override fun shellReady(info: ReadyInfo) {
            mutablePhase.value = SeatLayerPickerPhase.Ready(info)
            if (readsHeldOrderOnReady) scope.launch { readHeldOrder() }
        }

        override fun shellFailed(error: SeatLayerException) {
            // The page is gone or never came up: the picker shows the failure
            // with a retry, which opens on the buyer's last hold.
            dropPage()
            mutablePhase.value = SeatLayerPickerPhase.Failed(error)
        }

        override fun shellEvent(name: String, payload: JsonElement?) = accept(name, payload)
    }
}
