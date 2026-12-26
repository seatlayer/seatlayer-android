package io.seatlayer.android

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * What the page can ask for before `init`: the event of a public key. One
 * opened with a buyer's own access has to wait for that.
 */
internal fun SeatLayerConfiguration.pagePreparePayload(): JsonObject? {
    if (publicKey.isNullOrBlank() || usesPrivateAccess) return null
    return jsonObject(
        "event" to JsonPrimitive(event),
        "publicKey" to JsonPrimitive(publicKey),
        "apiBase" to jsonString(apiBase),
    )
}
