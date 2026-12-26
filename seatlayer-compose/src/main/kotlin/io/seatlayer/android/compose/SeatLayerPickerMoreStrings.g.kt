// GENERATED — do not edit.
//
// Source: Design/tokens.json, Design/locale_strings.json,
//         Design/components.md, Design/picker-spec.md
// Regenerate: node tool/generate-picker-locales.mjs
//
// tokens.json         SHA-256: 8d667c4379b9ebf917c86bd3219867a317a734929518a48ceebe391bd77099a0
// locale_strings.json SHA-256: c2c663de794329e0e0e687d8f750fd4c46ff88375359c6358bc00ba71050dca4
// components.md       SHA-256: c566aad9f0bac6cafd558e8e5d139519492919ed94ce5d678070b0cde6e5f9b1
// picker-spec.md      SHA-256: 5efca2b543593612e3a1559b9d9f0fac5934ded49ac308a6895ba24523213b60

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
    val addSeatsOne: String = SeatLayerStringTokens.ADD_SEATS_ONE,
    val addSeatsOther: String = SeatLayerStringTokens.ADD_SEATS_OTHER,
    val addTable: String = SeatLayerStringTokens.ADD_TABLE,
    val addTableFor: String = SeatLayerStringTokens.ADD_TABLE_FOR,
    val addTicketsForOne: String = SeatLayerStringTokens.ADD_TICKETS_FOR_ONE,
    val addTicketsForOther: String = SeatLayerStringTokens.ADD_TICKETS_FOR_OTHER,
    val aisleSeat: String = SeatLayerStringTokens.AISLE_SEAT,
    val atThisTable: String = SeatLayerStringTokens.AT_THIS_TABLE,
    val back: String = SeatLayerStringTokens.BACK,
    val backOnline: String = SeatLayerStringTokens.BACK_ONLINE,
    val backToSeatMap: String = SeatLayerStringTokens.BACK_TO_SEAT_MAP,
    val bookWholeArea: String = SeatLayerStringTokens.BOOK_WHOLE_AREA,
    val bookWord: String = SeatLayerStringTokens.BOOK_WORD,
    val boothTypeCorner: String = SeatLayerStringTokens.BOOTH_TYPE_CORNER,
    val boothTypeInline: String = SeatLayerStringTokens.BOOTH_TYPE_INLINE,
    val boothTypeIsland: String = SeatLayerStringTokens.BOOTH_TYPE_ISLAND,
    val boothTypePeninsula: String = SeatLayerStringTokens.BOOTH_TYPE_PENINSULA,
    val changeGuests: String = SeatLayerStringTokens.CHANGE_GUESTS,
    val changeWord: String = SeatLayerStringTokens.CHANGE_WORD,
    val chooseFromList: String = SeatLayerStringTokens.CHOOSE_FROM_LIST,
    val couldNotReachCheckout: String = SeatLayerStringTokens.COULD_NOT_REACH_CHECKOUT,
    val dismissError: String = SeatLayerStringTokens.DISMISS_ERROR,
    val entrance: String = SeatLayerStringTokens.ENTRANCE,
    val fewerSeats: String = SeatLayerStringTokens.FEWER_SEATS,
    val floorWord: String = SeatLayerStringTokens.FLOOR_WORD,
    val free: String = SeatLayerStringTokens.FREE,
    val guestCountOne: String = SeatLayerStringTokens.GUEST_COUNT_ONE,
    val guestCountOther: String = SeatLayerStringTokens.GUEST_COUNT_OTHER,
    val holdLapsedBodyOne: String = SeatLayerStringTokens.HOLD_LAPSED_BODY_ONE,
    val holdLapsedBodyOther: String = SeatLayerStringTokens.HOLD_LAPSED_BODY_OTHER,
    val howManyTickets: String = SeatLayerStringTokens.HOW_MANY_TICKETS,
    val keepGuests: String = SeatLayerStringTokens.KEEP_GUESTS,
    val listLast: String = SeatLayerStringTokens.LIST_LAST,
    val listMiddle: String = SeatLayerStringTokens.LIST_MIDDLE,
    val listPair: String = SeatLayerStringTokens.LIST_PAIR,
    val listView: String = SeatLayerStringTokens.LIST_VIEW,
    val loadingTakingLonger: String = SeatLayerStringTokens.LOADING_TAKING_LONGER,
    val lookAround: String = SeatLayerStringTokens.LOOK_AROUND,
    val moreSeats: String = SeatLayerStringTokens.MORE_SEATS,
    val offline: String = SeatLayerStringTokens.OFFLINE,
    val onlyLeftOne: String = SeatLayerStringTokens.ONLY_LEFT_ONE,
    val onlyLeftOther: String = SeatLayerStringTokens.ONLY_LEFT_OTHER,
    val openInteractive3dVenue: String = SeatLayerStringTokens.OPEN_INTERACTIVE3D_VENUE,
    val perGuestPrice: String = SeatLayerStringTokens.PER_GUEST_PRICE,
    val placeSeat: String = SeatLayerStringTokens.PLACE_SEAT,
    val placeSeats: String = SeatLayerStringTokens.PLACE_SEATS,
    val placesAvailableOne: String = SeatLayerStringTokens.PLACES_AVAILABLE_ONE,
    val placesAvailableOther: String = SeatLayerStringTokens.PLACES_AVAILABLE_OTHER,
    val priceEach: String = SeatLayerStringTokens.PRICE_EACH,
    val removeSeatsOne: String = SeatLayerStringTokens.REMOVE_SEATS_ONE,
    val removeSeatsOther: String = SeatLayerStringTokens.REMOVE_SEATS_OTHER,
    val removeTable: String = SeatLayerStringTokens.REMOVE_TABLE,
    val resale: String = SeatLayerStringTokens.RESALE,
    val resaleHolder: String = SeatLayerStringTokens.RESALE_HOLDER,
    val rowSeat: String = SeatLayerStringTokens.ROW_SEAT,
    val rowSeats: String = SeatLayerStringTokens.ROW_SEATS,
    val seatAlone: String = SeatLayerStringTokens.SEAT_ALONE,
    val seatCategories: String = SeatLayerStringTokens.SEAT_CATEGORIES,
    val seatRange: String = SeatLayerStringTokens.SEAT_RANGE,
    val seatsAlone: String = SeatLayerStringTokens.SEATS_ALONE,
    val seatsNotRecoveredOne: String = SeatLayerStringTokens.SEATS_NOT_RECOVERED_ONE,
    val seatsNotRecoveredOther: String = SeatLayerStringTokens.SEATS_NOT_RECOVERED_OTHER,
    val seatsTogether: String = SeatLayerStringTokens.SEATS_TOGETHER,
    val showSeatsFor: String = SeatLayerStringTokens.SHOW_SEATS_FOR,
    val soldTogetherOne: String = SeatLayerStringTokens.SOLD_TOGETHER_ONE,
    val soldTogetherOther: String = SeatLayerStringTokens.SOLD_TOGETHER_OTHER,
    val stillHeld: String = SeatLayerStringTokens.STILL_HELD,
    val ticketPrices: String = SeatLayerStringTokens.TICKET_PRICES,
    val ticketWord: String = SeatLayerStringTokens.TICKET_WORD,
    val totalWord: String = SeatLayerStringTokens.TOTAL_WORD,
    val updating: String = SeatLayerStringTokens.UPDATING,
    val wholeTable: String = SeatLayerStringTokens.WHOLE_TABLE,
    val wholeTableNote: String = SeatLayerStringTokens.WHOLE_TABLE_NOTE,
    val yourSeats: String = SeatLayerStringTokens.YOUR_SEATS,
)
