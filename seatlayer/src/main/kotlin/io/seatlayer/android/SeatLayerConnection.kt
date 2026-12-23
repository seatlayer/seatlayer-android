package io.seatlayer.android

import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** The capability under which a page tells the app its line to the server. */
internal const val CONNECTION_STATE_CAPABILITY: String = "connection-state-v1"
internal const val CONNECTION_EVENT: String = "connection.changed"

/** The page's line to the server, as the page names it. */
public enum class SeatLayerConnectionState(internal val raw: String) {
    /** The live line is open. */
    Live("live"),

    /** The live line closed and a retry is set. */
    Reconnecting("reconnecting"),

    /** Seats come by the page's regular poll. */
    Polling("polling"),

    /** The device says it has no network. */
    Offline("offline"),
    ;

    /**
     * Whether the page hears nothing from the server now. A hold clock at 0:00
     * is no answer then: the hold's end is the server's to say.
     */
    public val isDown: Boolean
        get() = this == Offline || this == Reconnecting

    internal companion object {
        /** The state [raw] names, or null for a value this SDK does not know. */
        fun of(raw: String?): SeatLayerConnectionState? = entries.firstOrNull { it.raw == raw }
    }
}

/** What the picker tells the buyer about the connection. */
public enum class SeatLayerConnectionShown {
    /** Nothing: the line is fine, or nothing has been wrong long enough. */
    None,

    /** "You’re offline". */
    Offline,

    /** "Updating…": coming back, or no seat news for a while. */
    Updating,

    /** "Back online", for a moment after an outage the buyer was told about. */
    Back,
}

/**
 * Turns the page's line into what the buyer is told, and when.
 *
 * "You’re offline" waits [offlineAfterMillis], so a blink of the network says
 * nothing. A line that is merely retrying says "Updating…" after
 * [updatingAfterMillis]. "Back online" follows only an outage the buyer was told
 * about, and only once the seats have been read again; it stays [backForMillis].
 */
internal class SeatLayerConnectionWatch(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val offlineAfterMillis: Long = 3_000,
    private val updatingAfterMillis: Long = 10_000,
    private val backForMillis: Long = 2_500,
) {
    private val lock = Any()
    private val mutableState = MutableStateFlow<SeatLayerConnectionState?>(null)
    private val mutableShown = MutableStateFlow(SeatLayerConnectionShown.None)
    private var saidOffline = false
    private var waitingForSeats = false
    private var timer: Job? = null

    /** Which wait is the current one: a timer that lost its turn changes nothing. */
    private var turn = 0

    val state: StateFlow<SeatLayerConnectionState?> = mutableState.asStateFlow()
    val shown: StateFlow<SeatLayerConnectionShown> = mutableShown.asStateFlow()

    /** The page reported [next]. Null and a repeat change nothing. */
    fun hear(next: SeatLayerConnectionState?): Unit = synchronized(lock) {
        if (next == null || next == mutableState.value) return
        mutableState.value = next
        stopTimer()
        waitingForSeats = false
        when (next) {
            SeatLayerConnectionState.Offline -> if (saidOffline) {
                mutableShown.value = SeatLayerConnectionShown.Offline
            } else {
                after(offlineAfterMillis) {
                    saidOffline = true
                    mutableShown.value = SeatLayerConnectionShown.Offline
                }
            }
            SeatLayerConnectionState.Reconnecting -> if (saidOffline) {
                mutableShown.value = SeatLayerConnectionShown.Updating
            } else if (mutableShown.value != SeatLayerConnectionShown.Updating) {
                after(updatingAfterMillis) {
                    mutableShown.value = SeatLayerConnectionShown.Updating
                }
            }
            SeatLayerConnectionState.Live,
            SeatLayerConnectionState.Polling,
            -> if (saidOffline) {
                // Back: said once the seats have been read again.
                waitingForSeats = true
                mutableShown.value = SeatLayerConnectionShown.Updating
            } else {
                mutableShown.value = SeatLayerConnectionShown.None
            }
        }
    }

    /** The page read its seats: a snapshot arrived. */
    fun seatsRead(): Unit = synchronized(lock) {
        if (!waitingForSeats) return
        waitingForSeats = false
        saidOffline = false
        mutableShown.value = SeatLayerConnectionShown.Back
        after(backForMillis) { mutableShown.value = SeatLayerConnectionShown.None }
    }

    /** A new page, or none: what the old one said is forgotten. */
    fun reset(): Unit = synchronized(lock) {
        stopTimer()
        saidOffline = false
        waitingForSeats = false
        mutableState.value = null
        mutableShown.value = SeatLayerConnectionShown.None
    }

    private fun after(millis: Long, then: () -> Unit) {
        stopTimer()
        val mine = turn
        timer = scope.launch {
            delay(millis)
            synchronized(lock) { if (turn == mine) then() }
        }
    }

    private fun stopTimer() {
        turn += 1
        timer?.cancel()
        timer = null
    }
}

/** What a `connection.changed` says, or null where it says nothing known. */
internal fun decodeConnectionState(payload: JsonElement?): SeatLayerConnectionState? =
    SeatLayerConnectionState.of((payload as? JsonObject)?.string("state"))

/**
 * Why a page did not open: no server answered.
 *
 * It is the cause of the [SeatLayerException.Transport] the app gets, so an app
 * can tell a missing connection from a page that failed.
 */
internal class SeatLayerPageUnreachable(message: String) : IOException(message)

/**
 * The cause of a main page that failed to load with [errorCode], one of
 * `WebViewClient`'s, or null where a server was reached.
 */
internal fun pageLoadCause(errorCode: Int, description: String?): Throwable? {
    val words = description.orEmpty()
    val unreached = errorCode in UNREACHED_ERRORS || UNREACHED_WORDS.any { it in words }
    return if (unreached) SeatLayerPageUnreachable(words) else null
}

/** `ERROR_HOST_LOOKUP`, `ERROR_CONNECT`, `ERROR_IO` and `ERROR_TIMEOUT`. */
private val UNREACHED_ERRORS = setOf(-2, -6, -7, -8)

/** Chromium's names of the ones that Android reports as unknown. */
private val UNREACHED_WORDS = listOf(
    "ERR_INTERNET_DISCONNECTED",
    "ERR_NETWORK_CHANGED",
    "ERR_ADDRESS_UNREACHABLE",
)
