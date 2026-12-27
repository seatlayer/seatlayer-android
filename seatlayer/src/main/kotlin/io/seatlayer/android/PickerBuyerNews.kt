package io.seatlayer.android

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.json.JsonElement

internal const val ACCESS_EXPIRED_EVENT = "access.expired"
internal const val ACCESS_UNAVAILABLE_EVENT = "access.unavailable"
internal const val SEATS_LOST_EVENT = "selection.unavailable"

/** What the server took from a buyer, or renewed, as the page tells it: each once. */
internal class PickerBuyerNews {
    private val expired = news<BuyerAccessExpiredEvent>()
    private val refused = news<BuyerAccessUnavailableEvent>()
    private val lost = news<SelectedObjectUnavailableEvent>()

    val accessExpirations: SharedFlow<BuyerAccessExpiredEvent> = expired.asSharedFlow()
    val accessUnavailability: SharedFlow<BuyerAccessUnavailableEvent> = refused.asSharedFlow()
    val lostSeats: SharedFlow<SelectedObjectUnavailableEvent> = lost.asSharedFlow()

    fun accept(name: String, payload: JsonElement?) {
        when (name) {
            ACCESS_EXPIRED_EVENT -> decodeBuyerAccessExpired(payload)?.let(expired::tryEmit)
            ACCESS_UNAVAILABLE_EVENT ->
                decodeBuyerAccessUnavailable(payload)?.let(refused::tryEmit)
            SEATS_LOST_EVENT -> decodeSelectedObjectsUnavailable(payload)
                ?.takeIf { it.labels.isNotEmpty() }
                ?.let(lost::tryEmit)
        }
    }

    // Room for a listener that is still busy with the one before.
    private fun <T> news() = MutableSharedFlow<T>(extraBufferCapacity = 4)
}
