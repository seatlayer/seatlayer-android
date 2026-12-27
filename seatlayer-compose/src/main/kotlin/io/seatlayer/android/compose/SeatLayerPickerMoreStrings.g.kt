// GENERATED — do not edit.
//
// Source: Design/tokens.json, Design/locale_strings.json,
//         Design/components.md, Design/picker-spec.md
// Regenerate: node tool/generate-picker-locales.mjs
//
// tokens.json         SHA-256: 7c528553a6e167077360813960d3e35e84b364dbbfb5d2506c9b2c25b6347aaf
// locale_strings.json SHA-256: b41c27bb05ca381063e5cbd2675bd920de59b8ba6891cac5fd403bb06d567e37
// components.md       SHA-256: ab517f8b0c816144949d2553e709c4a462d78638fcc6860d6f50140520374c14
// picker-spec.md      SHA-256: 08a04a037bf0426e6dd6bbf222192d108e3dfedaeff4016ff9e126f9bc75ccee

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
    val eventEndedTitle: String = SeatLayerStringTokens.EVENT_ENDED_TITLE,
    val eventEndedToast: String = SeatLayerStringTokens.EVENT_ENDED_TOAST,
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
    val salesCloseHeldOne: String = SeatLayerStringTokens.SALES_CLOSE_HELD_ONE,
    val salesCloseHeldOther: String = SeatLayerStringTokens.SALES_CLOSE_HELD_OTHER,
    val salesCloseSwitch: String = SeatLayerStringTokens.SALES_CLOSE_SWITCH,
    val salesCloseTap: String = SeatLayerStringTokens.SALES_CLOSE_TAP,
    val salesCloseTitle: String = SeatLayerStringTokens.SALES_CLOSE_TITLE,
    val salesCloseVenue: String = SeatLayerStringTokens.SALES_CLOSE_VENUE,
    val salesNotOpenCopy: String = SeatLayerStringTokens.SALES_NOT_OPEN_COPY,
    val salesNotOpenPill: String = SeatLayerStringTokens.SALES_NOT_OPEN_PILL,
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
