package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerCategorySuites
import io.seatlayer.android.SeatLayerPickerCategory
import io.seatlayer.android.SeatLayerPriceOffer

/*
 * What the prices say, line by line. The chips over the phone's map and the list
 * beside the wide one are drawn from the same lines, so they cannot disagree.
 */

/** One line of the prices: a category, or the whole suites of one. */
internal data class PickerPriceLine(
    /** Tells the two lines of one category apart. */
    val key: String,
    /** The category it filters the map to. */
    val category: SeatLayerPickerCategory,
    val label: String,
    /** The lowest price, written out; null where there is none to print. */
    val lowest: String? = null,
    /** The highest price, where it is another one. */
    val highest: String? = null,
    /** What stands in the place of a price: "On request". */
    val words: String? = null,
    /** The ticket offer that sets the price. */
    val offer: SeatLayerPriceOffer? = null,
    /** The price before that offer. What nobody can buy any more has none. */
    val before: String? = null,
    val soldOut: Boolean = false,
    /** The seats left, where the page has counted them. */
    val left: Int? = null,
) {
    /** The whole price, for a line with room: "€30–€40". */
    val range: String? get() = words ?: if (highest == null) lowest else "$lowest–$highest"

    /** The price on a chip. A spread does not fit one, so it is its floor: "€30+". */
    val floor: String? get() = words ?: if (highest == null) lowest else "$lowest+"

    /**
     * What a screen reader says: the name, the price as it is drawn, the offer
     * that sets it and how many are left.
     */
    fun spoken(amount: String?, soldOutTitle: String): String {
        val head = listOfNotNull(
            listOfNotNull(label, amount).joinToString(" — "),
            offer?.name,
            soldOutTitle.takeIf { soldOut },
        ).joinToString(", ")
        return if (left == null || soldOut) head else "$head · $left"
    }
}

/**
 * Whether nothing on sale costs anything: the prices then name the categories
 * only, never "Free" five times over.
 */
internal fun pickerAllFree(forSale: List<SeatLayerPickerCategory>): Boolean =
    forSale.all { it.wholeSuites == null && (!it.hasPrice || it.priceMax == 0.0) }

/** The lines for every category on sale, as this picker writes money. */
internal fun SeatLayerPickerScope.pickerPriceLines(): List<PickerPriceLine> {
    val snapshot = state.snapshot ?: return emptyList()
    return pickerPriceLines(
        categories = snapshot.categories,
        counted = controller.supportsCapability("category-availability-v1"),
        money = { pickerMoney(it, snapshot.currency) },
    )
}

/**
 * The lines for every one of [categories] that is on sale. One that sells single
 * seats and whole suites has a line for each.
 *
 * [counted] says that the page counts the seats left. Absent is not zero: without
 * the count nothing is known to be sold out.
 */
internal fun pickerPriceLines(
    categories: List<SeatLayerPickerCategory>,
    counted: Boolean,
    money: (Double) -> String,
): List<PickerPriceLine> {
    val forSale = categories.filterNot(SeatLayerPickerCategory::notForSale)
    val allFree = pickerAllFree(forSale)
    return forSale.flatMap { category ->
        val left = category.free.takeIf { counted }
        val suites = category.wholeSuites
        listOfNotNull(
            pickerCategoryLine(category, left, allFree, money)
                .takeIf { suites == null || suites.beside },
            suites?.let { pickerSuitesLine(category, it, soldOut = left == 0, money = money) },
        )
    }
}

private fun pickerCategoryLine(
    category: SeatLayerPickerCategory,
    left: Int?,
    allFree: Boolean,
    money: (Double) -> String,
): PickerPriceLine {
    val priced = category.hasPrice && !allFree
    val offer = category.onOffer.takeUnless { allFree }
    val soldOut = left == 0
    return PickerPriceLine(
        key = "category:${category.key}",
        category = category,
        label = category.label,
        lowest = if (priced) money(category.priceMin) else null,
        highest = if (priced && category.priceMax != category.priceMin) money(category.priceMax) else null,
        offer = offer,
        before = offer?.previousPrice?.takeIf { priced && !soldOut }?.let(money),
        soldOut = soldOut,
        left = left,
    )
}

private fun pickerSuitesLine(
    category: SeatLayerPickerCategory,
    suites: SeatLayerCategorySuites,
    soldOut: Boolean,
    money: (Double) -> String,
): PickerPriceLine {
    val lowest = suites.priceMin
    val highest = suites.priceMax.takeIf { lowest != null && it != lowest }
    return PickerPriceLine(
        key = "suites:${category.key}",
        category = category,
        label = if (suites.beside) suites.label else category.label,
        lowest = lowest?.let(money),
        highest = highest?.let(money),
        words = suites.priceText.takeIf { lowest == null },
        soldOut = soldOut,
    )
}
