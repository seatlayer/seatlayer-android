package io.seatlayer.android

import kotlin.io.encoding.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/*
 * The view from a seat as a still picture, drawn by the page without going there.
 */

/** The capability of a page that draws the view from a seat as a picture. */
internal const val SEAT_STILL_CAPABILITY: String = "seat-still-3d-v1"
internal const val SEAT_STILL_COMMAND: String = "picker.seatStill"

/** The capability of a page that draws one while the flat map is up too. */
internal const val SEAT_STILL_ON_MAP_CAPABILITY: String = "seat-still-map-v1"

/** The feature that says a card over the map can wait for one. */
private const val SEAT_STILL_ON_MAP_FEATURE = "seatStillOnMap"

/** Whether the page draws the view from a seat as a picture; see [seatStill]. */
public val SeatLayerPickerController.supportsSeatStill: Boolean
    get() = supportsCapabilityAndCommand(SEAT_STILL_CAPABILITY, SEAT_STILL_COMMAND)

/**
 * Whether a card over the flat map can wait for one too; see [seatStill].
 *
 * Not where 3D or the views from seats are off, where the buyer saves data, and
 * on a phone in a very large hall.
 */
public val SeatLayerPickerController.supportsSeatStillOnMap: Boolean
    get() = supportsSeatStill &&
        supportsCapability(SEAT_STILL_ON_MAP_CAPABILITY) &&
        snapshot?.capabilities?.contains(SEAT_STILL_ON_MAP_FEATURE) == true

/**
 * The view from the seat [seatId] as a 16:9 JPEG, up to [width] pixels wide.
 *
 * For a card of your own. Null on the map without [supportsSeatStillOnMap], where
 * the event shows no views from its seats, and where nothing can be drawn; it
 * never reports an error. It can take up to three seconds: for the first picture
 * of a hall, and while the camera flies back from another seat. The camera does
 * not move, and neither the selection nor the hold changes.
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
