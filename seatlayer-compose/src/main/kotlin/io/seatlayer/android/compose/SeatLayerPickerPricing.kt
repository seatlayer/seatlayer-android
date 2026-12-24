package io.seatlayer.android.compose

import androidx.compose.runtime.Immutable
import io.seatlayer.android.SeatLayerHostPrice
import io.seatlayer.android.SeatLayerHostPricing
import io.seatlayer.android.SeatLayerPickerController

/** A price override for one category. */
@Immutable
public data class SeatLayerCategoryPricing(
    /** Price when the category has no tiers, and of a tier that is not in [tiers]. */
    val base: Double? = null,
    /** Price per tier id. */
    val tiers: Map<String, Double> = emptyMap(),
)

/**
 * A price override for one seat or table.
 *
 * A seat has no base price: it is one price, or one for each ticket type.
 */
@Immutable
public class SeatLayerSeatPricing private constructor(
    /** The seat's price, when it has one for every ticket type. */
    public val price: Double?,
    /** Price per tier id; empty when [price] is set. */
    public val tiers: Map<String, Double>,
) {
    /** One price for this seat, whatever the ticket type. */
    public constructor(price: Double) : this(price, emptyMap())

    override fun equals(other: Any?): Boolean =
        other is SeatLayerSeatPricing && other.price == price && other.tiers == tiers

    override fun hashCode(): Int = 31 * (price?.hashCode() ?: 0) + tiers.hashCode()

    override fun toString(): String = "SeatLayerSeatPricing(price=$price, tiers=$tiers)"

    public companion object {
        /** One price for each ticket type of this seat, by tier id. */
        @JvmStatic
        public fun tiers(tiers: Map<String, Double>): SeatLayerSeatPricing =
            SeatLayerSeatPricing(null, tiers)
    }
}

/**
 * Host-supplied pricing and money formatting.
 *
 * The prices stand in place of the chart's on the price rail, the seat card, the
 * cart and the checkout handoff. What is not named keeps the chart's price. They
 * are for display only: the hold is still priced by SeatLayer, and you charge
 * from your server.
 */
@Immutable
public data class SeatLayerPickerPricing(
    val categories: Map<String, SeatLayerCategoryPricing> = emptyMap(),
    /** How every amount in the native chrome is rendered, 0 too. Without one 0 reads "Free". */
    val formatter: SeatLayerMoneyFormatter? = null,
    /**
     * Prices of single seats and tables, by `SeatLayerPickerSelectedSeat.label`,
     * not the display label. A seat's own price wins over its category's.
     */
    val objects: Map<String, SeatLayerSeatPricing> = emptyMap(),
) {
    /** The prices as the page takes them, or null when nothing here sets one. */
    internal fun forPage(): SeatLayerHostPricing? {
        if (categories.isEmpty() && objects.isEmpty()) return null
        return SeatLayerHostPricing(
            categories = categories.mapValues { SeatLayerHostPrice(it.value.base, it.value.tiers) },
            objects = objects.mapValues { SeatLayerHostPrice(it.value.price, it.value.tiers) },
        )
    }
}

/**
 * Shows [pricing]'s prices in place of the chart's without a reload; null gives
 * the chart's own back. Boot prices come from `SeatLayerPickerOptions.pricing`,
 * and so does the formatter: this changes the prices only.
 */
public suspend fun SeatLayerPickerController.setPricing(pricing: SeatLayerPickerPricing?): Unit =
    setPricing(pricing?.forPage())
