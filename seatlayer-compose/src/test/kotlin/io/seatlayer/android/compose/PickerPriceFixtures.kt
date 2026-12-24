package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerCategorySuites
import io.seatlayer.android.SeatLayerPickerCategory
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPickerThemeMode
import java.util.Locale

/*
 * A hall with every kind of price: a spread, one at 0, single seats with whole
 * suites beside them, and suites that buyers ask for.
 */

/** A category that the page counted from [from] to [to], or one without a price. */
internal fun pricedCategory(
    key: String,
    label: String,
    color: String = "#3A8C83",
    from: Double? = null,
    to: Double? = from,
    suites: SeatLayerCategorySuites? = null,
): SeatLayerPickerCategory = SeatLayerPickerCategory(
    key = key,
    label = label,
    color = color,
    priceMin = from ?: 0.0,
    priceMax = to ?: 0.0,
    available = 40,
    notForSale = false,
    tiers = emptyList(),
    hasPrice = from != null,
    wholeSuites = suites,
)

internal fun evidenceHall(): List<SeatLayerPickerCategory> = listOf(
    pricedCategory("stalls", "Stalls", "#3A8C83", from = 30.0, to = 40.0),
    pricedCategory("balcony", "Balcony", "#5B6FD6", from = 0.0),
    pricedCategory(
        "suites",
        "Suites",
        "#B18443",
        from = 600.0,
        suites = SeatLayerCategorySuites("Whole suite", beside = true, priceMin = 9000.0, priceMax = 12000.0),
    ),
    pricedCategory(
        "loge",
        "Loges",
        "#A0527C",
        from = 600.0,
        suites = SeatLayerCategorySuites("Whole suite", priceText = "On request"),
    ),
)

/** The picker of a hall with [categories], in euros as the SDK writes them. */
internal fun pickerPriceScope(
    categories: List<SeatLayerPickerCategory> = evidenceHall(),
    formatter: SeatLayerMoneyFormatter = SeatLayerMoneyFormatter.localized(Locale.US),
    scenario: PickerEvidenceScenario = PickerEvidenceScenario.SectionFocus,
    capabilities: List<String> = emptyList(),
    presentation: SeatLayerPickerPresentationState = SeatLayerPickerPresentationState(),
    answer: PickerEvidenceAnswer = { _, _ -> null },
    edit: (SeatLayerPickerSnapshot) -> SeatLayerPickerSnapshot = { it },
): SeatLayerPickerScope {
    val base = pickerEvidenceScope(
        scenario = scenario,
        themeMode = SeatLayerPickerThemeMode.Light,
        extraCapabilities = capabilities,
        presentationOverride = presentation,
        extraCommands = listOf("picker.setCategoryFilter"),
        answer = answer,
        snapshotEdit = { edit(it.copy(categories = categories, currency = "EUR")) },
    )
    return object : SeatLayerPickerScope by base {
        override val moneyFormatter: SeatLayerMoneyFormatter = formatter
    }
}
