package io.seatlayer.android

import kotlin.io.encoding.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/*
 * The view from a seat as a still picture, drawn by the open 3D venue without
 * going there.
 */

/** The capability of a page that draws the view from a seat as a picture. */
internal const val SEAT_STILL_CAPABILITY: String = "seat-still-3d-v1"
internal const val SEAT_STILL_COMMAND: String = "picker.seatStill"

/** Whether the page draws the view from a seat as a picture; see [seatStill]. */
public val SeatLayerPickerController.supportsSeatStill: Boolean
    get() = supportsCapabilityAndCommand(SEAT_STILL_CAPABILITY, SEAT_STILL_COMMAND)

/**
 * The view from the seat [seatId] as a 16:9 JPEG, up to [width] pixels wide.
 *
 * For a card of your own over the 3D venue. Null on the map, where the event
 * shows no views from its seats, and where nothing can be drawn; it never
 * reports an error. It can take up to three seconds, while the camera flies back
 * from another seat. The camera does not move, and neither the selection nor the
 * hold changes.
 *
 * [width] is between 160 and 960; 720 without it.
 */
public suspend fun SeatLayerPickerController.seatStill(
    seatId: String,
    width: Int? = null,
): ByteArray? {
    if (!supportsSeatStill) return null
    return try {
        // Out of the turn of the other commands: no tap waits for a picture.
        val answer = command(
            SEAT_STILL_COMMAND,
            jsonObject("seatId" to JsonPrimitive(seatId), "width" to jsonNumber(width)),
        )
        withContext(Dispatchers.Default) { decodeSeatStill(answer) }
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        // A card without its picture is still a card.
        null
    }
}

/** The bytes of `{ image: "data:image/jpeg;base64,…" }`, or null for no picture. */
private fun decodeSeatStill(answer: JsonElement?): ByteArray? {
    val image = (answer as? JsonObject)?.string("image") ?: return null
    if (!image.startsWith("data:image/")) return null
    return Base64.decode(image.substringAfter(";base64,", missingDelimiterValue = ""))
        .takeIf(ByteArray::isNotEmpty)
}
