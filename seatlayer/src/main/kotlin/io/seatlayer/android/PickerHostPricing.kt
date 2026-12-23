package io.seatlayer.android

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The capability of a page that shows the app's own prices. */
internal const val HOST_PRICING_CAPABILITY: String = "host-pricing-v1"
internal const val SET_PRICING_COMMAND: String = "picker.setPricing"

/**
 * Your own price for a category, a seat or a table.
 *
 * [price] is the price without ticket types, and of a ticket type that is not in
 * [tiers]. A seat has one price, or one for each ticket type: with [tiers] its
 * [price] is not read.
 */
public data class SeatLayerHostPrice(
    val price: Double? = null,
    /** Price of each ticket type, by its id. */
    val tiers: Map<String, Double> = emptyMap(),
)

/**
 * Your own prices, shown in place of the chart's on the price rail, the seat
 * card, the cart and the checkout handoff.
 *
 * What is not named keeps the chart's price. They are for display only: the hold
 * is still priced by SeatLayer, and you charge from your server.
 */
public data class SeatLayerHostPricing(
    /** By category key. */
    val categories: Map<String, SeatLayerHostPrice> = emptyMap(),
    /**
     * By the label of a seat or a table: `SeatLayerPickerSelectedSeat.label`,
     * not the display label. A seat's own price wins over its category's.
     */
    val objects: Map<String, SeatLayerHostPrice> = emptyMap(),
) {
    /** The page's `pricing`, or null when nothing here sets a price. */
    internal fun toBridge(): JsonObject? {
        val prices = categories.bridged { it.categoryPrice() }
        val seats = objects.bridged { it.seatPrice() }
        if (prices.isEmpty() && seats.isEmpty()) return null
        return jsonObject(
            "prices" to prices.takeIf { it.isNotEmpty() }?.let(::JsonObject),
            "objects" to seats.takeIf { it.isNotEmpty() }?.let(::JsonObject),
        )
    }
}

private fun Map<String, SeatLayerHostPrice>.bridged(
    price: (SeatLayerHostPrice) -> JsonElement?,
): Map<String, JsonElement> =
    mapNotNull { (key, value) -> price(value)?.let { key to it } }.toMap()

/** A bare number for one price, else `{ base, tiers }`. */
private fun SeatLayerHostPrice.categoryPrice(): JsonElement? {
    val base = price.amount()
    val byTier = tiers.amounts() ?: return base
    return jsonObject("base" to base, "tiers" to byTier)
}

/** A bare number for one price, else `{ tiers }`. */
private fun SeatLayerHostPrice.seatPrice(): JsonElement? =
    tiers.amounts()?.let { jsonObject("tiers" to it) } ?: price.amount()

private fun Double?.amount(): JsonPrimitive? = this?.takeIf(Double::isFinite)?.let(::JsonPrimitive)

private fun Map<String, Double>.amounts(): JsonObject? =
    mapNotNull { (tier, price) -> price.amount()?.let { tier to it } }
        .takeIf { it.isNotEmpty() }
        ?.let { JsonObject(it.toMap()) }

internal suspend fun SeatLayerPickerController.performSetPricing(pricing: SeatLayerHostPricing?) {
    // Kept for a page that opens later, or again.
    stateHolder.hostPricing = pricing
    if (!isReady || !supportsHostPricing) return
    mutation(
        SET_PRICING_COMMAND,
        JsonObject(mapOf("pricing" to (pricing?.toBridge() ?: JsonNull))),
    )
}
