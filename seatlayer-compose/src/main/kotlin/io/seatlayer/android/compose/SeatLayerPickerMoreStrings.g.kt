// GENERATED — do not edit.
//
// Source: Design/tokens.json, Design/locale_strings.json,
//         Design/components.md, Design/picker-spec.md
// Regenerate: node tool/generate-picker-locales.mjs
//
// tokens.json         SHA-256: 6c0bcce5a76155c492a6c271a04c00370870e26d669d34f72680d2e41b6fac2f
// locale_strings.json SHA-256: adc39aca959c0309b7a10ec28d87f501d4986e6097f1e3d27755e1f4a5c25a94
// components.md       SHA-256: c47bc1f397e55a520008cb3649a8653ccfe31d950dc70498ed92ef573a7afbb0
// picker-spec.md      SHA-256: 15911b61b8c0d5acde54c49ca0d7117e30d65b467b11c413a8c79300954bfe9e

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
