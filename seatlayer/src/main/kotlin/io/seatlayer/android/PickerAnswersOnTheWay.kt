package io.seatlayer.android

/**
 * The places whose answer the page has not given yet: an area by its id, a table by its
 * label. What the buyer has answered stands, so their question is not taken away
 * meanwhile, and nothing gives them back.
 */
internal class SeatLayerAnswersOnTheWay {
    private val places = mutableListOf<String>()

    operator fun contains(place: String): Boolean = synchronized(places) { place in places }

    suspend fun <T> sending(place: String, send: suspend () -> T): T {
        synchronized(places) { places += place }
        try {
            return send()
        } finally {
            synchronized(places) { places -= place }
        }
    }
}
