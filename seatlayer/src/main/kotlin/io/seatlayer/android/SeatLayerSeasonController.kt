package io.seatlayer.android

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Headless API of one Season page.
 *
 * Observe the state flows, or the shared flows for one-off events. The page
 * draws the Season; `SeatLayerSeasonPicker` wears the app's bar over it.
 */
public class SeatLayerSeasonController {
    private val mutablePhase = MutableStateFlow<SeatLayerPickerPhase>(SeatLayerPickerPhase.Idle)
    private val mutableStatus = MutableStateFlow<SeatLayerSeasonStatus?>(null)
    private val mutableHold = MutableStateFlow<SeatLayerSeasonHandoff?>(null)
    private val mutableConnection = MutableStateFlow<SeatLayerConnectionState?>(null)

    public val phase: StateFlow<SeatLayerPickerPhase> = mutablePhase.asStateFlow()

    /** The page's last status line: loading, ready (with the dates), held, … */
    public val status: StateFlow<SeatLayerSeasonStatus?> = mutableStatus.asStateFlow()

    /** The buyer's hold, while there is one. */
    public val hold: StateFlow<SeatLayerSeasonHandoff?> = mutableHold.asStateFlow()

    /**
     * The page's line to the server. Null until a page that reports it says so.
     * The page says it to the buyer itself, on its map.
     */
    public val connection: StateFlow<SeatLayerConnectionState?> = mutableConnection.asStateFlow()

    private val continueFlow = eventFlow<SeatLayerSeasonHandoff>()
    private val bookingFlow = eventFlow<SeatLayerSeasonHandoff>()
    private val holdExpirationFlow = eventFlow<Unit>()
    private val accessExpirationFlow = eventFlow<BuyerAccessExpiredEvent>()
    private val accessUnavailableFlow = eventFlow<BuyerAccessUnavailableEvent>()
    private val errorFlow = eventFlow<SeatLayerException>()

    /**
     * The buyer pressed continue: book this hold on your server, charge at your
     * prices, then call [markBooked]. Once per operation.
     */
    public val continues: SharedFlow<SeatLayerSeasonHandoff> = continueFlow.asSharedFlow()

    /** A hold this page made or restored is booked. Once per operation. */
    public val bookings: SharedFlow<SeatLayerSeasonHandoff> = bookingFlow.asSharedFlow()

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

    /**
     * The buyer's hold as last reported, kept while one page takes another's
     * place: with no page to ask, a close keeps it.
     */
    @Volatile
    internal var lastHold: SeatLayerSeasonHandoff? = null
        private set
    private val lock = Any()
    private val continued = mutableSetOf<String>()
    private val booked = mutableSetOf<String>()
    private val handoffs = mutableMapOf<String, SeatLayerSeasonHandoff>()

    public fun supportsCapability(capability: String): Boolean =
        bundleInfo?.supportsCapability(capability) == true

    public fun supportsCommand(command: String): Boolean =
        bundleInfo?.supportsCommand(command) == true

    // Commands

    /** Holds the seats named by [labels] for every date of the package. */
    public suspend fun holdSameSeat(
        labels: List<String>,
        operationId: String? = null,
        /** A seat label's price type (`child`, …) on a package priced by type. */
        priceTypes: Map<String, String>? = null,
    ): SeatLayerSeasonHandoff = handoff(
        send(
            "season.holdSameSeat",
            jsonObject(
                "labels" to jsonStrings(labels),
                "operationId" to JsonPrimitive(operationId ?: newOperationId()),
                "priceTypes" to priceTypes?.asJsonObject(),
            ),
        ),
    )

    /** Holds the best [quantity] seats the page finds. */
    public suspend fun holdBestAvailable(
        quantity: Int,
        operationId: String? = null,
        categoryKey: String? = null,
        zoneId: String? = null,
        accessibility: List<String>? = null,
        requireContiguous: Boolean? = null,
    ): SeatLayerSeasonHandoff = handoff(
        send(
            "season.holdBestAvailable",
            jsonObject(
                "qty" to JsonPrimitive(quantity),
                "operationId" to JsonPrimitive(operationId ?: newOperationId()),
                "categoryKey" to jsonString(categoryKey),
                "zoneId" to jsonString(zoneId),
                "accessibility" to accessibility?.let(::jsonStrings),
                "requireContiguous" to jsonBoolean(requireContiguous),
            ),
        ),
    )

    /** Opens on a hold your app already has. Null when it is no longer held. */
    public suspend fun restoreOperation(operationId: String): SeatLayerSeasonHandoff? {
        val result = send(
            "season.restoreOperation",
            jsonObject("operationId" to JsonPrimitive(operationId)),
        )
        val restored = decodeSeasonHandoff((result as? JsonObject)?.get("handoff")) ?: return null
        remember(restored)
        return restored
    }

    /** Back to choosing seats. */
    public suspend fun chooseSeats() {
        send("season.chooseSeats")
    }

    /** Switches to the package [planActivationId]. */
    public suspend fun choosePackage(planActivationId: String) {
        send(
            "season.choosePackage",
            jsonObject("planActivationId" to JsonPrimitive(planActivationId)),
        )
    }

    /**
     * Tells the page your server booked the hold: it shows it booked and never
     * releases it. Call it only after your server has booked.
     */
    public suspend fun markBooked(operationId: String? = null): SeatLayerSeasonBookedStatus {
        val result = send(
            "season.markBooked",
            jsonObject("operationId" to jsonString(operationId)),
        ) as? JsonObject
        return SeatLayerSeasonBookedStatus(
            result?.string("status") ?: SeatLayerSeasonBookedStatus.Pending.raw,
        )
    }

    /** Lets the held seats go. True only when the hold was released; a booked hold never is. */
    public suspend fun release(releaseActionId: String? = null): Boolean =
        (
            send(
                "season.release",
                jsonObject("releaseActionId" to JsonPrimitive(releaseActionId ?: newReleaseActionId())),
            ) as? JsonObject
            )?.boolean("released") == true

    /** The held order as the page prices it, or null with nothing held. */
    public suspend fun getHeldOrder(): SeatLayerSeasonHeldOrder? =
        decodeSeasonHeldOrder((send("season.getHeldOrder") as? JsonObject)?.get("heldOrder"))

    /**
     * The buyer pressed close or Back. With seats held the page asks whether to
     * release or keep them, and waits for the buyer; the outcome says what to do
     * with the screen. With no page up, the seats held stay held.
     */
    public suspend fun requestClose(): SeatLayerSeasonClose {
        if (!isReady) return closeWithoutPage()
        val result = send("season.requestClose") as? JsonObject
        return SeatLayerSeasonClose(
            outcome = SeatLayerSeasonCloseOutcome(
                result?.string("outcome") ?: SeatLayerSeasonCloseOutcome.Stayed.raw,
            ),
            operationId = result?.string("operationId"),
        )
    }

    /**
     * Tells the page the app went to the background or came back. Coming back,
     * the page reads the hold again; the answer says whether it is still held.
     */
    public suspend fun setForeground(foreground: Boolean): Boolean? =
        (
            send(
                "season.lifecycle",
                jsonObject("state" to JsonPrimitive(if (foreground) "foreground" else "background")),
            ) as? JsonObject
            )?.boolean("held")

    /** Paints the page light or dark in place, without a reload. Null: the page's own. */
    public suspend fun setThemeMode(mode: SeatLayerPickerThemeMode?) {
        send(
            "season.setThemeMode",
            JsonObject(mapOf("mode" to (mode?.raw?.let(::JsonPrimitive) ?: JsonNull))),
        )
        paintedSide = mode
    }

    /** The side [setThemeMode] painted last: a page that takes the place of a lost one opens on it. */
    internal var paintedSide: SeatLayerPickerThemeMode? = null
        private set

    /** Space the page keeps clear at its edges, in dp. */
    public suspend fun setViewportInsets(
        top: Double = 0.0,
        right: Double = 0.0,
        bottom: Double = 0.0,
        left: Double = 0.0,
    ) {
        send(
            "season.setViewportInsets",
            jsonObject(
                "top" to JsonPrimitive(top),
                "right" to JsonPrimitive(right),
                "bottom" to JsonPrimitive(bottom),
                "left" to JsonPrimitive(left),
            ),
        )
    }

    /**
     * Tears the page down. A plain, unfinished hold is released first; a hold
     * that was continued, restored, booked or kept never is.
     */
    public suspend fun destroy() {
        if (isReady) runCatching { send("season.destroy") }
        dropPage()
        mutablePhase.value = SeatLayerPickerPhase.Destroyed
    }

    /** With no page to ask, the seats the buyer holds stay held. */
    internal fun closeWithoutPage(): SeatLayerSeasonClose {
        val held = lastHold
        val isBooked = held != null && synchronized(lock) { held.operationId in booked }
        if (held == null || isBooked) return SeatLayerSeasonClose(SeatLayerSeasonCloseOutcome.Closed)
        return SeatLayerSeasonClose(SeatLayerSeasonCloseOutcome.Kept, held.operationId)
    }

    private suspend fun send(command: String, payload: JsonObject? = null): JsonElement? {
        val active = transport
        if (active == null || !isReady) {
            throw SeatLayerException.Bridge(
                BridgeErrorDetails(
                    code = SeatLayerPickerErrorCodes.NOT_READY,
                    message = "the Season page is not ready",
                    retryable = true,
                    conflicts = emptyList(),
                    metadata = null,
                ),
            )
        }
        return active.command(command, payload ?: JsonObject(emptyMap()))
    }

    private fun handoff(result: JsonElement?): SeatLayerSeasonHandoff {
        val handoff = decodeSeasonHandoff((result as? JsonObject)?.get("handoff"))
            ?: throw SeatLayerException.Transport("the Season page answered without a hold")
        remember(handoff)
        return handoff
    }

    private fun remember(handoff: SeatLayerSeasonHandoff) {
        synchronized(lock) { handoffs[handoff.operationId] = handoff }
    }

    // Page events

    internal fun accept(name: String, payload: JsonElement?) {
        val root = payload as? JsonObject
        when (name) {
            "season.status" -> {
                val next = decodeSeasonStatus(payload) ?: return
                mutableStatus.value = next
                val operationId = next.operationId
                if (next.kind == SeatLayerSeasonStatusKind.Booked && operationId != null) {
                    val handoff = synchronized(lock) {
                        handoffs[operationId]?.takeIf { booked.add(operationId) }
                    }
                    if (handoff != null) bookingFlow.tryEmit(handoff)
                }
            }
            "season.hold", "season.holdChanged" -> {
                val handoff = decodeSeasonHandoff(root?.get("handoff"))
                if (handoff == null && name == "season.hold") return
                handoff?.let(::remember)
                setHold(handoff)
            }
            "season.holdExpired" -> {
                setHold(null)
                holdExpirationFlow.tryEmit(Unit)
            }
            "season.continue" -> {
                val handoff = decodeSeasonHandoff(root?.get("handoff")) ?: return
                val fresh = synchronized(lock) {
                    handoffs[handoff.operationId] = handoff
                    continued.add(handoff.operationId)
                }
                if (fresh) continueFlow.tryEmit(handoff)
            }
            "season.accessExpired" ->
                decodeBuyerAccessExpired(payload)?.let(accessExpirationFlow::tryEmit)
            "season.accessUnavailable" ->
                decodeBuyerAccessUnavailable(payload)?.let(accessUnavailableFlow::tryEmit)
            "season.error" ->
                errorFlow.tryEmit(SeatLayerException.Bridge(BridgeErrorDetails.decode(payload)))
            CONNECTION_EVENT -> if (supportsCapability(CONNECTION_STATE_CAPABILITY)) {
                decodeConnectionState(payload)?.let { mutableConnection.value = it }
            }
            // An event this build predates. Never a crash.
            else -> Unit
        }
    }

    private fun setHold(next: SeatLayerSeasonHandoff?) {
        mutableHold.value = next
        lastHold = next
    }

    /** The page is gone; what it reported goes with it. The last hold stays. */
    internal fun dropPage() {
        transport = null
        bundleInfo = null
        mutableStatus.value = null
        mutableHold.value = null
        mutableConnection.value = null
    }

    internal fun markFailed(error: SeatLayerException) {
        mutablePhase.value = SeatLayerPickerPhase.Failed(error)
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
            this@SeatLayerSeasonController.transport = transport
            bundleInfo = bundle
        }

        override fun shellReady(info: ReadyInfo) {
            mutablePhase.value = SeatLayerPickerPhase.Ready(info)
        }

        override fun shellFailed(error: SeatLayerException) {
            // The page is gone or never came up: the picker shows the failure
            // with a retry, which opens on the buyer's last hold.
            dropPage()
            mutablePhase.value = SeatLayerPickerPhase.Failed(error)
        }

        override fun shellEvent(name: String, payload: JsonElement?) = accept(name, payload)
    }

    public companion object {
        /** A fresh caller-stable id for a hold. Keep it to retry the same hold. */
        @JvmStatic
        public fun newOperationId(): String = "sop_${randomSeatLayerId()}"

        /** A fresh caller-stable id for a release. */
        @JvmStatic
        public fun newReleaseActionId(): String = "sra_${randomSeatLayerId()}"
    }
}

internal fun <T> eventFlow(): MutableSharedFlow<T> = MutableSharedFlow(extraBufferCapacity = 64)

internal fun randomSeatLayerId(): String {
    val alphabet = "0123456789abcdefghijklmnopqrstuvwxyz"
    val random = java.security.SecureRandom()
    return String(CharArray(20) { alphabet[random.nextInt(alphabet.length)] })
}
