// GENERATED — do not edit.
//
// Source: Design/tokens.json, Design/locale_strings.json,
//         Design/components.md, Design/picker-spec.md
// Regenerate: node tool/generate-picker-locales.mjs
//
// tokens.json         SHA-256: ec4d65904d18cf6dff897060a42c49425e2466c92cf4fbc73fe7c77750f15f91
// locale_strings.json SHA-256: c59dde08a63e32b6097a3350205c9c7f315623db558f1e703ff3d7f7e5d36c0b
// components.md       SHA-256: 229f6f412c87ad88036a78dc5fffdd937fa52c29cb78025b35eb734a1f9298c3
// picker-spec.md      SHA-256: d9a85d6c88c23e297a4ffb8022b87bd92d9dc8f8f69ce43aa2662462cff6362a

package io.seatlayer.android.compose

import androidx.compose.runtime.Immutable

/**
 * The rest of [SeatLayerPickerStrings]: a constructor cannot take them all.
 *
 * Read them on the strings themselves (`strings.offline`). To word one of them,
 * copy both: `strings.copy(more = strings.more.copy(offline = "No network"))`.
 */
@Immutable
public data class SeatLayerPickerMoreStrings(
    val accessibilityFiltersActiveOne: String = SeatLayerStringTokens.ACCESSIBILITY_FILTERS_ACTIVE_ONE,
    val accessibilityFiltersActiveOther: String = SeatLayerStringTokens.ACCESSIBILITY_FILTERS_ACTIVE_OTHER,
    val accessibleSectionsOne: String = SeatLayerStringTokens.ACCESSIBLE_SECTIONS_ONE,
    val accessibleSectionsOther: String = SeatLayerStringTokens.ACCESSIBLE_SECTIONS_OTHER,
    val activeFiltersOne: String = SeatLayerStringTokens.ACTIVE_FILTERS_ONE,
    val activeFiltersOther: String = SeatLayerStringTokens.ACTIVE_FILTERS_OTHER,
    val backOnline: String = SeatLayerStringTokens.BACK_ONLINE,
    val backToSeatMap: String = SeatLayerStringTokens.BACK_TO_SEAT_MAP,
    val couldNotReachCheckout: String = SeatLayerStringTokens.COULD_NOT_REACH_CHECKOUT,
    val dismissError: String = SeatLayerStringTokens.DISMISS_ERROR,
    val floorWord: String = SeatLayerStringTokens.FLOOR_WORD,
    val holdLapsedBodyOne: String = SeatLayerStringTokens.HOLD_LAPSED_BODY_ONE,
    val holdLapsedBodyOther: String = SeatLayerStringTokens.HOLD_LAPSED_BODY_OTHER,
    val loadingTakingLonger: String = SeatLayerStringTokens.LOADING_TAKING_LONGER,
    val offline: String = SeatLayerStringTokens.OFFLINE,
    val onlyLeftOne: String = SeatLayerStringTokens.ONLY_LEFT_ONE,
    val onlyLeftOther: String = SeatLayerStringTokens.ONLY_LEFT_OTHER,
    val openInteractive3dVenue: String = SeatLayerStringTokens.OPEN_INTERACTIVE3D_VENUE,
    val placesAvailableOne: String = SeatLayerStringTokens.PLACES_AVAILABLE_ONE,
    val placesAvailableOther: String = SeatLayerStringTokens.PLACES_AVAILABLE_OTHER,
    val seatsNotRecoveredOne: String = SeatLayerStringTokens.SEATS_NOT_RECOVERED_ONE,
    val seatsNotRecoveredOther: String = SeatLayerStringTokens.SEATS_NOT_RECOVERED_OTHER,
    val showSeatsFor: String = SeatLayerStringTokens.SHOW_SEATS_FOR,
    val stillHeld: String = SeatLayerStringTokens.STILL_HELD,
    val ticketPrices: String = SeatLayerStringTokens.TICKET_PRICES,
    val ticketWord: String = SeatLayerStringTokens.TICKET_WORD,
    val totalWord: String = SeatLayerStringTokens.TOTAL_WORD,
    val updating: String = SeatLayerStringTokens.UPDATING,
    val yourSeats: String = SeatLayerStringTokens.YOUR_SEATS,
)
