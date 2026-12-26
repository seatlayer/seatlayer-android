package io.seatlayer.android

import android.content.Context
import android.content.MutableContextWrapper
import android.os.SystemClock
import android.view.ViewGroup
import kotlinx.coroutines.CompletableDeferred
import kotlinx.serialization.json.JsonObject

/** A page that is loaded before its picker opens, and has no place on the screen yet. */
internal class SeatLayerPreparedPage(context: Context, event: JsonObject?) {
    /** The screen's own context takes over with the picker. */
    private val place = MutableContextWrapper(context.applicationContext)
    private val talk = SeatLayerPreparedPageTalk(event)
    private val loadedAt = SystemClock.elapsedRealtime()
    private val greeting = CompletableDeferred<Boolean>()
    private var hears: (String) -> Unit = ::hearBeforehand
    private var fails: (String, Throwable?) -> Unit = { _, _ -> failed() }
    private var loses: () -> Unit = ::failed
    private var usable = true

    val host = SeatLayerRendererHost(
        context = place,
        parent = null,
        requireHostedAdapter = true,
        onMessage = { hears(it) },
        onTransportFailure = { message, cause -> fails(message, cause) },
        onPageLost = { loses() },
    )

    /** Whether a picker can take the page as it stands. */
    val canAnswer: Boolean
        get() = usable && !host.isDestroyed &&
            talk.canAnswer(ageMillis = SystemClock.elapsedRealtime() - loadedAt)

    fun load() {
        if (host.isSupported) host.load() else failed()
    }

    /** Asks the page for this event too, or instead of the one before. */
    fun name(event: JsonObject?) {
        talk.name(event)?.let(host::send)
    }

    /** Whether the page came up. */
    suspend fun awaitGreeting(): Boolean = greeting.await()

    /** Hands the page over: what it said so far comes first. */
    fun moveInto(
        parent: ViewGroup,
        onMessage: (String) -> Unit,
        onTransportFailure: (String, Throwable?) -> Unit,
        onPageLost: () -> Unit,
    ) {
        hears = onMessage
        fails = onTransportFailure
        loses = onPageLost
        place.baseContext = parent.context
        host.moveInto(parent)
        talk.said().forEach(onMessage)
        greeting.complete(true)
    }

    fun destroy() {
        failed()
        host.destroy()
    }

    private fun hearBeforehand(message: String) {
        talk.hear(message)?.let(host::send)
        if (talk.greeted) greeting.complete(true)
    }

    private fun failed() {
        usable = false
        greeting.complete(false)
    }
}

/**
 * What a prepared page is told while no picker has taken it.
 *
 * It is told twice. The first time its scripts are still coming, and the event
 * can come beside them. The second time it has said hello, and from then on it
 * waits for a picker until it is let go.
 */
internal class SeatLayerPreparedPageTalk(private var event: JsonObject?) {
    private val said = ArrayDeque<String>()
    private var waits = false

    var greeted = false
        private set

    /** Answers what to tell the page. */
    fun hear(message: String): Envelope? {
        val envelope = Envelope.decode(message) ?: return null
        // The picker that takes the page has nothing to answer to this any more.
        if (envelope.kind == "evt" && envelope.type == "page.opening") {
            return event?.let(::prepare)
        }
        // A page says little beforehand. The bound is for one that does not stop.
        if (said.size == MESSAGES) said.removeFirst()
        said.addLast(message)
        if (envelope.kind != "hello") return null
        greeted = true
        if (!decodeBundle(envelope.payload).supportsCapability(PAGE_PREPARE_CAPABILITY)) return null
        waits = true
        return prepare(event)
    }

    /** Names another event. Answers what to tell the page, if anything. */
    fun name(other: JsonObject?): Envelope? {
        if (other == null || other == event) return null
        event = other
        return if (waits) prepare(other) else null
    }

    /**
     * The page gives up when nobody answers it within ten seconds of its start,
     * unless it was told to wait. Six and not ten, so that the answer to a page
     * taken at the last moment still arrives in time.
     */
    fun canAnswer(ageMillis: Long): Boolean = waits || ageMillis < ANSWER_WINDOW_MILLIS

    fun said(): List<String> = said.toList()

    private fun prepare(event: JsonObject?): Envelope =
        Envelope(kind = "cmd", type = "page.prepare", payload = event ?: JsonObject(emptyMap()))

    private companion object {
        const val ANSWER_WINDOW_MILLIS = 6_000L
        const val MESSAGES = 32
    }
}

/** The capability of a page that takes `page.prepare`. */
private const val PAGE_PREPARE_CAPABILITY = "page-prepare-v1"
