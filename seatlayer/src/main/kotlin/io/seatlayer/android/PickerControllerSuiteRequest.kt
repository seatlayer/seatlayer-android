package io.seatlayer.android

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive

/**
 * The suite without a price that the buyer has pressed: asking for it, and
 * giving it back.
 *
 * It is no selection. The page keeps it lit, counts it nowhere, and takes the
 * light off when one of its seats is deselected.
 */
internal class SeatLayerSuiteAsking(
    private val controller: SeatLayerPickerController,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val asks = AtomicInteger()

    /** The page has sent a suite, which may be the one whose card is up. */
    fun heard() {
        asks.incrementAndGet()
    }

    /**
     * Out of the turn of the other commands: the page asks the organizer's
     * server, and the map must not wait for that.
     */
    suspend fun send(
        name: String,
        email: String,
        phone: String,
        message: String,
    ): SeatLayerSuiteRequestAnswer {
        val suite = controller.suiteRequest
            ?: throw badPickerPayload("picker has no suite to ask for")
        return decodeSuiteRequestAnswer(
            controller.command(
                REQUEST_SUITE_COMMAND,
                jsonObject(
                    "suiteId" to JsonPrimitive(suite.id),
                    "name" to JsonPrimitive(name),
                    "email" to JsonPrimitive(email),
                    "phone" to JsonPrimitive(phone),
                    "message" to JsonPrimitive(message),
                ),
            ),
        )
    }

    /** The card that asks for this goes at once, and must not take the word to the page along. */
    suspend fun dismiss() {
        val suite = controller.stateHolder.clearSuiteRequest() ?: return
        withContext(NonCancellable) { giveBack(suite) }
    }

    suspend fun leave() {
        if (controller.suiteRequest == null) return
        val before = asks.get()
        delay(PRESS_ANSWER_MILLIS)
        if (asks.get() == before) dismiss()
    }

    /** Gives [suite] back for a press on another place, which waits for nothing. */
    fun giveBackLater(suite: SeatLayerPickerSuiteRequest) {
        scope.launch { runCatching { giveBack(suite) } }
    }

    fun reset() = scope.coroutineContext.cancelChildren()

    private suspend fun giveBack(suite: SeatLayerPickerSuiteRequest) {
        if (!controller.isReady) return
        controller.answeredMutation(
            "picker.deselectObjects",
            jsonObject("objects" to jsonStrings(listOf(suite.seatId))),
        )
    }

    internal companion object {
        /** How long the page may take to answer a press on the map. */
        const val PRESS_ANSWER_MILLIS: Long = 250
    }
}
