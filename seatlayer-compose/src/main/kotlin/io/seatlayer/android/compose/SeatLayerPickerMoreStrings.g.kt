// GENERATED — do not edit.
//
// Source: Design/tokens.json, Design/locale_strings.json,
//         Design/components.md, Design/picker-spec.md
// Regenerate: node tool/generate-picker-locales.mjs
//
// tokens.json         SHA-256: 971e860a4214bf7a30f16c99a9d382b22521123479912c205dd1346c43ede857
// locale_strings.json SHA-256: f88c0f63308b62ff448119157d801e60499eb9539b546c8d06db2cd68ffb7fe3
// components.md       SHA-256: 7d7c3d388429aa4b2aaa3413357ac35aba78cb87b5ef1310356d7fbb374e87fe
// picker-spec.md      SHA-256: 7b8c4dc916e98e960d81ec96e95f99719016ee7ceea85cda051904c6ec4d1a0c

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
