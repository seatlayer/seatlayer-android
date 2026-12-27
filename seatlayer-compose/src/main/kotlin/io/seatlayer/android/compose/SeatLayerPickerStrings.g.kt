// GENERATED — do not edit.
//
// Source: Design/tokens.json, Design/locale_strings.json,
//         Design/components.md, Design/picker-spec.md
// Regenerate: node tool/generate-picker-locales.mjs
//
// tokens.json         SHA-256: 7c528553a6e167077360813960d3e35e84b364dbbfb5d2506c9b2c25b6347aaf
// locale_strings.json SHA-256: b41c27bb05ca381063e5cbd2675bd920de59b8ba6891cac5fd403bb06d567e37
// components.md       SHA-256: ab517f8b0c816144949d2553e709c4a462d78638fcc6860d6f50140520374c14
// picker-spec.md      SHA-256: cd446517ffde2e7d6d39277b0c7e18931457f696c079a5e0360b020c70e2ce45

package io.seatlayer.android.compose

import androidx.compose.runtime.Immutable
import java.util.Locale

/**
 * Every buyer-facing string the native picker chrome draws.
 *
 * The map itself is localized by the runtime; this covers the native chrome
 * around it. Every entry has an English default, so a host that overrides
 * nothing still gets a complete interface, and [localized] starts from the
 * runtime's own wording so the drawn map and the chrome agree.
 */
@Immutable
@Suppress("LargeClass")
public data class SeatLayerPickerStrings(
    val languageTag: String = "en",
    val aboutBestSeats: String = SeatLayerStringTokens.ABOUT_BEST_SEATS,
    val accessExpiredCopy: String = SeatLayerStringTokens.ACCESS_EXPIRED_COPY,
    val accessExpiredTitle: String = SeatLayerStringTokens.ACCESS_EXPIRED_TITLE,
    val accessFreeCount: String = SeatLayerStringTokens.ACCESS_FREE_COUNT,
    val accessJumpFirstSection: String = SeatLayerStringTokens.ACCESS_JUMP_FIRST_SECTION,
    val accessJumpNextSection: String = SeatLayerStringTokens.ACCESS_JUMP_NEXT_SECTION,
    val accessNeedWithCount: String = SeatLayerStringTokens.ACCESS_NEED_WITH_COUNT,
    val accessPausedCopy: String = SeatLayerStringTokens.ACCESS_PAUSED_COPY,
    val accessPausedTitle: String = SeatLayerStringTokens.ACCESS_PAUSED_TITLE,
    val accessRefresh: String = SeatLayerStringTokens.ACCESS_REFRESH,
    val accessRevokedCopy: String = SeatLayerStringTokens.ACCESS_REVOKED_COPY,
    val accessRevokedTitle: String = SeatLayerStringTokens.ACCESS_REVOKED_TITLE,
    val accessUnverifiedCopy: String = SeatLayerStringTokens.ACCESS_UNVERIFIED_COPY,
    val accessUnverifiedTitle: String = SeatLayerStringTokens.ACCESS_UNVERIFIED_TITLE,
    val accessibility: String = SeatLayerStringTokens.ACCESSIBILITY,
    val accessibilityTitle: String = SeatLayerStringTokens.ACCESSIBILITY_TITLE,
    val accessiblePhysicalSeat: String = SeatLayerStringTokens.ACCESSIBLE_PHYSICAL_SEAT,
    val accessibleSections: String = SeatLayerStringTokens.ACCESSIBLE_SECTIONS,
    val accessibleStep: String = SeatLayerStringTokens.ACCESSIBLE_STEP,
    val actionFailed: String = "That action could not be completed.",
    val addMinutes: String = SeatLayerStringTokens.ADD_MINUTES,
    val addSeat: String = SeatLayerStringTokens.ADD_SEAT,
    val addTickets: String = SeatLayerStringTokens.ADD_TICKETS,
    val addTime: String = SeatLayerStringTokens.ADD_TIME,
    val added: String = SeatLayerStringTokens.ADDED,
    val addingEllipsis: String = SeatLayerStringTokens.ADDING_ELLIPSIS,
    val adjustSelection: String = SeatLayerStringTokens.ADJUST_SELECTION,
    val allFloors: String = SeatLayerStringTokens.ALL_FLOORS,
    val allPrices: String = SeatLayerStringTokens.ALL_PRICES,
    val allSetTitle: String = SeatLayerStringTokens.ALL_SET_TITLE,
    val anyTicketType: String = SeatLayerStringTokens.ANY_TICKET_TYPE,
    val anyVenueZone: String = SeatLayerStringTokens.ANY_VENUE_ZONE,
    val areas: String = SeatLayerStringTokens.AREAS,
    val backToMap: String = SeatLayerStringTokens.BACK_TO_MAP,
    val backToVenue: String = SeatLayerStringTokens.BACK_TO_VENUE,
    val bestSeats: String = SeatLayerStringTokens.BEST_SEATS,
    val cancel: String = SeatLayerStringTokens.CANCEL,
    val checkConnection: String = SeatLayerStringTokens.CHECK_CONNECTION,
    val chooseGuestsCopy: String = SeatLayerStringTokens.CHOOSE_GUESTS_COPY,
    val chooseMinMaxGuests: String = SeatLayerStringTokens.CHOOSE_MIN_MAX_GUESTS,
    val chooseMore: String = SeatLayerStringTokens.CHOOSE_MORE,
    val chooseSeats: String = SeatLayerStringTokens.CHOOSE_SEATS,
    val chooseTableGuests: String = SeatLayerStringTokens.CHOOSE_TABLE_GUESTS,
    val chooseTickets: String = SeatLayerStringTokens.CHOOSE_TICKETS,
    val close: String = SeatLayerStringTokens.CLOSE,
    val closestGroupChosenInstantly: String = SeatLayerStringTokens.CLOSEST_GROUP_CHOSEN_INSTANTLY,
    val collapseCart: String = SeatLayerStringTokens.COLLAPSE_CART,
    val colorblindSafe: String = SeatLayerStringTokens.COLORBLIND_SAFE,
    val companionPairRequired: String = SeatLayerStringTokens.COMPANION_PAIR_REQUIRED,
    val companionSeatsNote: String = SeatLayerStringTokens.COMPANION_SEATS_NOTE,
    val confirm: String = "Confirm",
    val confirmOrCancelSeat: String = SeatLayerStringTokens.CONFIRM_OR_CANCEL_SEAT,
    val confirmTable: String = SeatLayerStringTokens.CONFIRM_TABLE,
    val confirmYourTickets: String = SeatLayerStringTokens.CONFIRM_YOUR_TICKETS,
    val confirmedAndOnWay: String = SeatLayerStringTokens.CONFIRMED_AND_ON_WAY,
    val continueToCheckout: String = SeatLayerStringTokens.CONTINUE_TO_CHECKOUT,
    val continueWithTotal: String = SeatLayerStringTokens.CONTINUE_WITH_TOTAL,
    val continueWord: String = SeatLayerStringTokens.CONTINUE_WORD,
    val couldNotAddMoreTime: String = SeatLayerStringTokens.COULD_NOT_ADD_MORE_TIME,
    val couldNotFindSeatsTogether: String = SeatLayerStringTokens.COULD_NOT_FIND_SEATS_TOGETHER,
    val couldNotRemoveLabel: String = SeatLayerStringTokens.COULD_NOT_REMOVE_LABEL,
    val dismiss: String = "Dismiss",
    val displayOptions: String = SeatLayerStringTokens.DISPLAY_OPTIONS,
    val emptyTrayHint: String = SeatLayerStringTokens.EMPTY_TRAY_HINT,
    val emptyWheelchairSpace: String = SeatLayerStringTokens.EMPTY_WHEELCHAIR_SPACE,
    val errorMessage: String = SeatLayerStringTokens.ERROR_MESSAGE,
    val eventUnavailable: String = SeatLayerStringTokens.EVENT_UNAVAILABLE,
    val expandCart: String = SeatLayerStringTokens.EXPAND_CART,
    val fewerGuests: String = SeatLayerStringTokens.FEWER_GUESTS,
    val fewerTickets: String = SeatLayerStringTokens.FEWER_TICKETS,
    val findBestSeatsCta: String = SeatLayerStringTokens.FIND_BEST_SEATS_CTA,
    val findBestSeatsOne: String = SeatLayerStringTokens.FIND_BEST_SEATS_ONE,
    val findBestSeatsOther: String = SeatLayerStringTokens.FIND_BEST_SEATS_OTHER,
    val findSeats: String = SeatLayerStringTokens.FIND_SEATS,
    val findSeatsTogether: String = SeatLayerStringTokens.FIND_SEATS_TOGETHER,
    val findingBestSeats: String = SeatLayerStringTokens.FINDING_BEST_SEATS,
    val fitVenue: String = SeatLayerStringTokens.FIT_VENUE,
    val fitWholeVenue: String = SeatLayerStringTokens.FIT_WHOLE_VENUE,
    val flat2dMap: String = SeatLayerStringTokens.FLAT2D_MAP,
    val floors: String = "Floors",
    val from: String = "From",
    val fromPrice: String = SeatLayerStringTokens.FROM_PRICE,
    val generalAdmission: String = SeatLayerStringTokens.GENERAL_ADMISSION,
    val generatedSeatView: String = "Generated preview",
    val guestChoiceClosed: String = SeatLayerStringTokens.GUEST_CHOICE_CLOSED,
    val guestsOnly: String = SeatLayerStringTokens.GUESTS_ONLY,
    val guestsWord: String = SeatLayerStringTokens.GUESTS_WORD,
    val heldFor: String = SeatLayerStringTokens.HELD_FOR,
    val hideLimitedView: String = SeatLayerStringTokens.HIDE_LIMITED_VIEW,
    val holdAlreadyHeldBody: String = SeatLayerStringTokens.HOLD_ALREADY_HELD_BODY,
    val holdAlreadyHeldTitle: String = SeatLayerStringTokens.HOLD_ALREADY_HELD_TITLE,
    val holdAndCheckout: String = SeatLayerStringTokens.HOLD_AND_CHECKOUT,
    val holdExpired: String = SeatLayerStringTokens.HOLD_EXPIRED,
    val holdInCheckoutBody: String = SeatLayerStringTokens.HOLD_IN_CHECKOUT_BODY,
    val holdInCheckoutTitle: String = SeatLayerStringTokens.HOLD_IN_CHECKOUT_TITLE,
    val holdLapsedAllTakenOne: String = SeatLayerStringTokens.HOLD_LAPSED_ALL_TAKEN_ONE,
    val holdLapsedAllTakenOther: String = SeatLayerStringTokens.HOLD_LAPSED_ALL_TAKEN_OTHER,
    val holdLapsedBody: String = SeatLayerStringTokens.HOLD_LAPSED_BODY,
    val holdLapsedSomeTakenOne: String = SeatLayerStringTokens.HOLD_LAPSED_SOME_TAKEN_ONE,
    val holdLapsedSomeTakenOther: String = SeatLayerStringTokens.HOLD_LAPSED_SOME_TAKEN_OTHER,
    val holdLapsedStillFreeOne: String = SeatLayerStringTokens.HOLD_LAPSED_STILL_FREE_ONE,
    val holdLapsedStillFreeOther: String = SeatLayerStringTokens.HOLD_LAPSED_STILL_FREE_OTHER,
    val holdLapsedTitle: String = SeatLayerStringTokens.HOLD_LAPSED_TITLE,
    val holdMinutesLeftOne: String = SeatLayerStringTokens.HOLD_MINUTES_LEFT_ONE,
    val holdMinutesLeftOther: String = SeatLayerStringTokens.HOLD_MINUTES_LEFT_OTHER,
    val holdSecondsLeftOne: String = SeatLayerStringTokens.HOLD_SECONDS_LEFT_ONE,
    val holdSecondsLeftOther: String = SeatLayerStringTokens.HOLD_SECONDS_LEFT_OTHER,
    val interactive3dVenueView: String = SeatLayerStringTokens.INTERACTIVE3D_VENUE_VIEW,
    val labelNoLongerAvailable: String = SeatLayerStringTokens.LABEL_NO_LONGER_AVAILABLE,
    val labelsNoLongerAvailable: String = SeatLayerStringTokens.LABELS_NO_LONGER_AVAILABLE,
    val levels: String = SeatLayerStringTokens.LEVELS,
    val levelsAndAreas: String = SeatLayerStringTokens.LEVELS_AND_AREAS,
    val loading: String = SeatLayerStringTokens.LOADING,
    val maintenancePausedOne: String = SeatLayerStringTokens.MAINTENANCE_PAUSED_ONE,
    val maintenancePausedOther: String = SeatLayerStringTokens.MAINTENANCE_PAUSED_OTHER,
    val maintenancePausedShortly: String = SeatLayerStringTokens.MAINTENANCE_PAUSED_SHORTLY,
    val mapDidNotLoad: String = SeatLayerStringTokens.MAP_DID_NOT_LOAD,
    val mapView: String = SeatLayerStringTokens.MAP_VIEW,
    val maxOneTicketForOrder: String = SeatLayerStringTokens.MAX_ONE_TICKET_FOR_ORDER,
    val maxTicketsForOrder: String = SeatLayerStringTokens.MAX_TICKETS_FOR_ORDER,
    val moreCount: String = SeatLayerStringTokens.MORE_COUNT,
    val moreGuests: String = SeatLayerStringTokens.MORE_GUESTS,
    val moreTickets: String = SeatLayerStringTokens.MORE_TICKETS,
    val moreTimeAdded: String = SeatLayerStringTokens.MORE_TIME_ADDED,
    val moveVenue: String = SeatLayerStringTokens.MOVE_VENUE,
    val nextSeat: String = SeatLayerStringTokens.NEXT_SEAT,
    val nextSection: String = SeatLayerStringTokens.NEXT_SECTION,
    val noSeatsSelected: String = SeatLayerStringTokens.NO_SEATS_SELECTED,
    val noSelectableSeats: String = SeatLayerStringTokens.NO_SELECTABLE_SEATS,
    val notAvailable: String = SeatLayerStringTokens.NOT_AVAILABLE,
    val numberOfGuests: String = SeatLayerStringTokens.NUMBER_OF_GUESTS,
    val obstructedView: String = SeatLayerStringTokens.OBSTRUCTED_VIEW,
    val onlyLeft: String = SeatLayerStringTokens.ONLY_LEFT,
    val openVenue360: String = SeatLayerStringTokens.OPEN_VENUE360,
    val openingCheckout: String = SeatLayerStringTokens.OPENING_CHECKOUT,
    val orbitMode: String = SeatLayerStringTokens.ORBIT_MODE,
    val organizerNote: String = SeatLayerStringTokens.ORGANIZER_NOTE,
    val overview: String = SeatLayerStringTokens.OVERVIEW,
    val panMode: String = SeatLayerStringTokens.PAN_MODE,
    val passport: String = SeatLayerStringTokens.PASSPORT,
    val peekSecured: String = SeatLayerStringTokens.PEEK_SECURED,
    val pickYourSeats: String = SeatLayerStringTokens.PICK_YOUR_SEATS,
    val placeNumberIdentity: String = SeatLayerStringTokens.PLACE_NUMBER_IDENTITY,
    val placeWord: String = SeatLayerStringTokens.PLACE_WORD,
    val placesAvailable: String = SeatLayerStringTokens.PLACES_AVAILABLE,
    val poweredBy: String = SeatLayerStringTokens.POWERED_BY,
    val premiumSeat: String = SeatLayerStringTokens.PREMIUM_SEAT,
    val preview: String = "Preview",
    val previousSeat: String = SeatLayerStringTokens.PREVIOUS_SEAT,
    val previousSection: String = SeatLayerStringTokens.PREVIOUS_SECTION,
    val prices: String = "Prices",
    val quantity: String = "Quantity",
    val realSeatView: String = "Real view",
    val recentre: String = SeatLayerStringTokens.RECENTRE,
    val releaseAndChangeSeats: String = SeatLayerStringTokens.RELEASE_AND_CHANGE_SEATS,
    val reloadSeatMap: String = SeatLayerStringTokens.RELOAD_SEAT_MAP,
    val removeSeat: String = SeatLayerStringTokens.REMOVE_SEAT,
    val removeTicketsOne: String = SeatLayerStringTokens.REMOVE_TICKETS_ONE,
    val removeTicketsOther: String = SeatLayerStringTokens.REMOVE_TICKETS_OTHER,
    val removeWord: String = SeatLayerStringTokens.REMOVE_WORD,
    val reselectSeatsOne: String = SeatLayerStringTokens.RESELECT_SEATS_ONE,
    val reselectSeatsOther: String = SeatLayerStringTokens.RESELECT_SEATS_OTHER,
    val restrictedView: String = SeatLayerStringTokens.RESTRICTED_VIEW,
    val retry: String = SeatLayerStringTokens.RETRY,
    val rotateVenue: String = SeatLayerStringTokens.ROTATE_VENUE,
    val rowIdentity: String = SeatLayerStringTokens.ROW_IDENTITY,
    val rowWord: String = SeatLayerStringTokens.ROW_WORD,
    val salesClosed: String = SeatLayerStringTokens.SALES_CLOSED,
    val salesClosedCopy: String = SeatLayerStringTokens.SALES_CLOSED_COPY,
    val salesClosedCta: String = SeatLayerStringTokens.SALES_CLOSED_CTA,
    val salesClosedPill: String = SeatLayerStringTokens.SALES_CLOSED_PILL,
    val salesClosedToast: String = SeatLayerStringTokens.SALES_CLOSED_TOAST,
    val savedSeatsNotRestored: String = SeatLayerStringTokens.SAVED_SEATS_NOT_RESTORED,
    val seatHeldForRenewal: String = SeatLayerStringTokens.SEAT_HELD_FOR_RENEWAL,
    val seatIdentity: String = SeatLayerStringTokens.SEAT_IDENTITY,
    val seatJustTakenByAnother: String = SeatLayerStringTokens.SEAT_JUST_TAKEN_BY_ANOTHER,
    val seatNumberIdentity: String = SeatLayerStringTokens.SEAT_NUMBER_IDENTITY,
    val seatRemoved: String = SeatLayerStringTokens.SEAT_REMOVED,
    val seatUnavailable: String = SeatLayerStringTokens.SEAT_UNAVAILABLE,
    val seatView: String = "Seat view",
    val seatWord: String = SeatLayerStringTokens.SEAT_WORD,
    val seatsFreeOne: String = SeatLayerStringTokens.SEATS_FREE_ONE,
    val seatsFreeOther: String = SeatLayerStringTokens.SEATS_FREE_OTHER,
    val seatsHeldForNeedMoreTime: String = SeatLayerStringTokens.SEATS_HELD_FOR_NEED_MORE_TIME,
    val seatsJustTaken: String = SeatLayerStringTokens.SEATS_JUST_TAKEN,
    val seatsLeft: String = SeatLayerStringTokens.SEATS_LEFT,
    val seatsLeftInSectionOne: String = SeatLayerStringTokens.SEATS_LEFT_IN_SECTION_ONE,
    val seatsLeftInSectionOther: String = SeatLayerStringTokens.SEATS_LEFT_IN_SECTION_OTHER,
    val seatsNoLongerAvailableTryAnother: String = SeatLayerStringTokens.SEATS_NO_LONGER_AVAILABLE_TRY_ANOTHER,
    val seatsNotRecovered: String = SeatLayerStringTokens.SEATS_NOT_RECOVERED,
    val seatsSecuredOpeningCheckout: String = SeatLayerStringTokens.SEATS_SECURED_OPENING_CHECKOUT,
    val sectionWord: String = SeatLayerStringTokens.SECTION_WORD,
    val sections: String = "Sections",
    val secureMore: String = SeatLayerStringTokens.SECURE_MORE,
    val secureMoreAndCheckout: String = SeatLayerStringTokens.SECURE_MORE_AND_CHECKOUT,
    val securingSeats: String = SeatLayerStringTokens.SECURING_SEATS,
    val seeItIn3D: String = SeatLayerStringTokens.SEE_IT_IN3D,
    val select: String = SeatLayerStringTokens.SELECT,
    val selectSeats: String = SeatLayerStringTokens.SELECT_SEATS,
    val selectTable: String = SeatLayerStringTokens.SELECT_TABLE,
    val selectTicketTier: String = SeatLayerStringTokens.SELECT_TICKET_TIER,
    val showLess: String = SeatLayerStringTokens.SHOW_LESS,
    val sightline: String = SeatLayerStringTokens.SIGHTLINE,
    val soldOutCopy: String = SeatLayerStringTokens.SOLD_OUT_COPY,
    val soldOutEyebrow: String = SeatLayerStringTokens.SOLD_OUT_EYEBROW,
    val soldOutTitle: String = SeatLayerStringTokens.SOLD_OUT_TITLE,
    val tableWord: String = SeatLayerStringTokens.TABLE_WORD,
    val takingLonger: String = SeatLayerStringTokens.TAKING_LONGER,
    val testMode: String = SeatLayerStringTokens.TEST_MODE,
    val testModeExplained: String = SeatLayerStringTokens.TEST_MODE_EXPLAINED,
    val testModeLong: String = SeatLayerStringTokens.TEST_MODE_LONG,
    val ticketCountOne: String = SeatLayerStringTokens.TICKET_COUNT_ONE,
    val ticketCountOther: String = SeatLayerStringTokens.TICKET_COUNT_OTHER,
    val ticketOptionNotApplicable: String = SeatLayerStringTokens.TICKET_OPTION_NOT_APPLICABLE,
    val ticketType: String = SeatLayerStringTokens.TICKET_TYPE,
    val ticketTypeSoldOut: String = SeatLayerStringTokens.TICKET_TYPE_SOLD_OUT,
    val tickets: String = "tickets",
    val tierCompanionGuidance: String = SeatLayerStringTokens.TIER_COMPANION_GUIDANCE,
    val timeRemaining: String = "Time remaining",
    val tooManyAttempts: String = SeatLayerStringTokens.TOO_MANY_ATTEMPTS,
    val total: String = "Total",
    val undo: String = SeatLayerStringTokens.UNDO,
    val updateTable: String = SeatLayerStringTokens.UPDATE_TABLE,
    val venue3D: String = SeatLayerStringTokens.VENUE3D,
    val venueMap: String = SeatLayerStringTokens.VENUE_MAP,
    val venueMapHint: String = SeatLayerStringTokens.VENUE_MAP_HINT,
    val venueView: String = SeatLayerStringTokens.VENUE_VIEW,
    val venueZone: String = SeatLayerStringTokens.VENUE_ZONE,
    val viewFromHere: String = SeatLayerStringTokens.VIEW_FROM_HERE,
    val viewFromThisSeat: String = SeatLayerStringTokens.VIEW_FROM_THIS_SEAT,
    val viewFromYourSeat: String = SeatLayerStringTokens.VIEW_FROM_YOUR_SEAT,
    val viewGroupTitle: String = SeatLayerStringTokens.VIEW_GROUP_TITLE,
    val zoomIn: String = SeatLayerStringTokens.ZOOM_IN,
    val zoomOut: String = SeatLayerStringTokens.ZOOM_OUT,
    val accessNeeds: Map<String, String> = defaultAccessNeeds,
    val more: SeatLayerPickerMoreStrings = SeatLayerPickerMoreStrings(),
) {
    public val accessibilityFiltersActiveOne: String get() = more.accessibilityFiltersActiveOne
    public val accessibilityFiltersActiveOther: String get() = more.accessibilityFiltersActiveOther
    public val accessibleSectionsOne: String get() = more.accessibleSectionsOne
    public val accessibleSectionsOther: String get() = more.accessibleSectionsOther
    public val activeFiltersOne: String get() = more.activeFiltersOne
    public val activeFiltersOther: String get() = more.activeFiltersOther
    public val addSeatsOne: String get() = more.addSeatsOne
    public val addSeatsOther: String get() = more.addSeatsOther
    public val addTable: String get() = more.addTable
    public val addTableFor: String get() = more.addTableFor
    public val addTicketsForOne: String get() = more.addTicketsForOne
    public val addTicketsForOther: String get() = more.addTicketsForOther
    public val aisleSeat: String get() = more.aisleSeat
    public val atThisTable: String get() = more.atThisTable
    public val back: String get() = more.back
    public val backOnline: String get() = more.backOnline
    public val backToSeatMap: String get() = more.backToSeatMap
    public val bookWholeArea: String get() = more.bookWholeArea
    public val bookWord: String get() = more.bookWord
    public val boothTypeCorner: String get() = more.boothTypeCorner
    public val boothTypeInline: String get() = more.boothTypeInline
    public val boothTypeIsland: String get() = more.boothTypeIsland
    public val boothTypePeninsula: String get() = more.boothTypePeninsula
    public val changeGuests: String get() = more.changeGuests
    public val changeWord: String get() = more.changeWord
    public val chooseFromList: String get() = more.chooseFromList
    public val couldNotReachCheckout: String get() = more.couldNotReachCheckout
    public val dismissError: String get() = more.dismissError
    public val entrance: String get() = more.entrance
    public val eventEndedTitle: String get() = more.eventEndedTitle
    public val eventEndedToast: String get() = more.eventEndedToast
    public val fewerSeats: String get() = more.fewerSeats
    public val floorWord: String get() = more.floorWord
    public val free: String get() = more.free
    public val guestCountOne: String get() = more.guestCountOne
    public val guestCountOther: String get() = more.guestCountOther
    public val holdLapsedBodyOne: String get() = more.holdLapsedBodyOne
    public val holdLapsedBodyOther: String get() = more.holdLapsedBodyOther
    public val howManyTickets: String get() = more.howManyTickets
    public val keepGuests: String get() = more.keepGuests
    public val listLast: String get() = more.listLast
    public val listMiddle: String get() = more.listMiddle
    public val listPair: String get() = more.listPair
    public val listView: String get() = more.listView
    public val loadingTakingLonger: String get() = more.loadingTakingLonger
    public val lookAround: String get() = more.lookAround
    public val moreSeats: String get() = more.moreSeats
    public val offline: String get() = more.offline
    public val onlyLeftOne: String get() = more.onlyLeftOne
    public val onlyLeftOther: String get() = more.onlyLeftOther
    public val openInteractive3dVenue: String get() = more.openInteractive3dVenue
    public val perGuestPrice: String get() = more.perGuestPrice
    public val placeSeat: String get() = more.placeSeat
    public val placeSeats: String get() = more.placeSeats
    public val placesAvailableOne: String get() = more.placesAvailableOne
    public val placesAvailableOther: String get() = more.placesAvailableOther
    public val priceEach: String get() = more.priceEach
    public val removeSeatsOne: String get() = more.removeSeatsOne
    public val removeSeatsOther: String get() = more.removeSeatsOther
    public val removeTable: String get() = more.removeTable
    public val resale: String get() = more.resale
    public val resaleHolder: String get() = more.resaleHolder
    public val rowSeat: String get() = more.rowSeat
    public val rowSeats: String get() = more.rowSeats
    public val salesCloseHeldOne: String get() = more.salesCloseHeldOne
    public val salesCloseHeldOther: String get() = more.salesCloseHeldOther
    public val salesCloseSwitch: String get() = more.salesCloseSwitch
    public val salesCloseTap: String get() = more.salesCloseTap
    public val salesCloseTitle: String get() = more.salesCloseTitle
    public val salesCloseVenue: String get() = more.salesCloseVenue
    public val salesNotOpenCopy: String get() = more.salesNotOpenCopy
    public val salesNotOpenPill: String get() = more.salesNotOpenPill
    public val seatAlone: String get() = more.seatAlone
    public val seatCategories: String get() = more.seatCategories
    public val seatRange: String get() = more.seatRange
    public val seatsAlone: String get() = more.seatsAlone
    public val seatsNotRecoveredOne: String get() = more.seatsNotRecoveredOne
    public val seatsNotRecoveredOther: String get() = more.seatsNotRecoveredOther
    public val seatsTogether: String get() = more.seatsTogether
    public val showSeatsFor: String get() = more.showSeatsFor
    public val soldTogetherOne: String get() = more.soldTogetherOne
    public val soldTogetherOther: String get() = more.soldTogetherOther
    public val stillHeld: String get() = more.stillHeld
    public val ticketPrices: String get() = more.ticketPrices
    public val ticketWord: String get() = more.ticketWord
    public val totalWord: String get() = more.totalWord
    public val updating: String get() = more.updating
    public val wholeTable: String get() = more.wholeTable
    public val wholeTableNote: String get() = more.wholeTableNote
    public val yourSeats: String get() = more.yourSeats

    public fun accessFreeCount(count: Int): String = accessFreeCount
        .replace("{count}", count.toString())

    public fun accessNeedWithCount(need: String, count: Int): String = accessNeedWithCount
        .replace("{need}", need)
        .replace("{count}", count.toString())

    public fun accessibleSections(count: Int): String {
        // A host's own wording of the sentence for every count still stands.
        val own = accessibleSections.takeIf { it != SeatLayerStringTokens.ACCESSIBLE_SECTIONS }
        val pattern = own
            ?: if (count == 1) more.accessibleSectionsOne else more.accessibleSectionsOther
        return pattern
            .replace("{count}", count.toString())
    }

    public fun accessibleStep(index: Int, total: Int): String = accessibleStep
        .replace("{index}", index.toString())
        .replace("{total}", total.toString())

    public fun addMinutes(minutes: Int): String = addMinutes
        .replace("{count}", minutes.toString())

    public fun addTableFor(count: Int): String = addTableFor
        .replace("{count}", count.toString())

    public fun atThisTable(minimum: Int, maximum: Int): String = atThisTable
        .replace("{min}", minimum.toString())
        .replace("{max}", maximum.toString())

    public fun changeGuests(guests: String): String = changeGuests
        .replace("{guests}", guests)

    public fun chooseMinMaxGuests(minimum: Int, maximum: Int): String = chooseMinMaxGuests
        .replace("{min}", minimum.toString())
        .replace("{max}", maximum.toString())

    public fun chooseMore(count: Int): String = chooseMore
        .replace("{count}", count.toString())

    public fun continueWithTotal(money: String): String = continueWithTotal
        .replace("{money}", money)

    public fun couldNotFindSeatsTogether(count: Int): String = couldNotFindSeatsTogether
        .replace("{count}", count.toString())

    public fun couldNotRemoveLabel(label: String): String = couldNotRemoveLabel
        .replace("{label}", label)

    public fun fromPrice(money: String): String = fromPrice
        .replace("{price}", money)

    public fun heldFor(clock: String): String = heldFor
        .replace("{clock}", clock)

    public fun holdLapsedBody(minutes: Int): String {
        // A host's own wording of the sentence for every count still stands.
        val own = holdLapsedBody.takeIf { it != SeatLayerStringTokens.HOLD_LAPSED_BODY }
        val pattern = own
            ?: if (minutes == 1) more.holdLapsedBodyOne else more.holdLapsedBodyOther
        return pattern
            .replace("{n}", minutes.toString())
            .replace("{count}", minutes.toString())
    }

    public fun keepGuests(guests: String): String = keepGuests
        .replace("{guests}", guests)

    public fun labelNoLongerAvailable(label: String): String = labelNoLongerAvailable
        .replace("{labels}", label)

    public fun labelsNoLongerAvailable(labels: String): String = labelsNoLongerAvailable
        .replace("{labels}", labels)

    public fun listLast(first: String, second: String): String = listLast
        .replace("{first}", first)
        .replace("{second}", second)

    public fun listMiddle(first: String, second: String): String = listMiddle
        .replace("{first}", first)
        .replace("{second}", second)

    public fun listPair(first: String, second: String): String = listPair
        .replace("{first}", first)
        .replace("{second}", second)

    public fun maxTicketsForOrder(count: Int): String = maxTicketsForOrder
        .replace("{count}", count.toString())

    public fun moreCount(count: Int): String = moreCount
        .replace("{count}", count.toString())

    public fun onlyLeft(count: Int): String {
        // A host's own wording of the sentence for every count still stands.
        val own = onlyLeft.takeIf { it != SeatLayerStringTokens.ONLY_LEFT }
        val pattern = own
            ?: if (count == 1) more.onlyLeftOne else more.onlyLeftOther
        return pattern
            .replace("{count}", count.toString())
    }

    public fun peekSecured(count: Int, total: String): String = peekSecured
        .replace("{count}", count.toString())
        .replace("{total}", total)

    public fun perGuestPrice(price: String): String = perGuestPrice
        .replace("{price}", price)

    public fun placeSeat(place: String, seat: String): String = placeSeat
        .replace("{place}", place)
        .replace("{seat}", seat)

    public fun placeSeats(place: String, seats: String): String = placeSeats
        .replace("{place}", place)
        .replace("{seats}", seats)

    public fun placesAvailable(count: Int): String {
        // A host's own wording of the sentence for every count still stands.
        val own = placesAvailable.takeIf { it != SeatLayerStringTokens.PLACES_AVAILABLE }
        val pattern = own
            ?: if (count == 1) more.placesAvailableOne else more.placesAvailableOther
        return pattern
            .replace("{count}", count.toString())
    }

    public fun priceEach(price: String): String = priceEach
        .replace("{price}", price)

    public fun rowSeat(row: String, seat: String): String = rowSeat
        .replace("{row}", row)
        .replace("{seat}", seat)

    public fun rowSeats(row: String, seats: String): String = rowSeats
        .replace("{row}", row)
        .replace("{seats}", seats)

    public fun seatAlone(seat: String): String = seatAlone
        .replace("{seat}", seat)

    public fun seatIdentity(parts: List<String>): String = seatIdentity
        .replace("{parts}", parts.joinToString(separator = " \u00b7 "))

    public fun seatJustTakenByAnother(label: String): String = seatJustTakenByAnother
        .replace("{label}", label)

    public fun seatRange(from: String, to: String): String = seatRange
        .replace("{from}", from)
        .replace("{to}", to)

    public fun seatsAlone(seats: String): String = seatsAlone
        .replace("{seats}", seats)

    public fun seatsHeldForNeedMoreTime(time: String): String = seatsHeldForNeedMoreTime
        .replace("{time}", time)

    public fun seatsLeft(count: Int): String = seatsLeft
        .replace("{count}", count.toString())

    public fun seatsNotRecovered(count: Int): String {
        // A host's own wording of the sentence for every count still stands.
        val own = seatsNotRecovered.takeIf { it != SeatLayerStringTokens.SEATS_NOT_RECOVERED }
        val pattern = own
            ?: if (count == 1) more.seatsNotRecoveredOne else more.seatsNotRecoveredOther
        return pattern
            .replace("{n}", count.toString())
            .replace("{count}", count.toString())
    }

    public fun secureMoreAndCheckout(count: Int): String = secureMoreAndCheckout
        .replace("{count}", count.toString())

    public fun sightline(metres: String): String = sightline
        .replace("{m}", metres)

    public fun venueMap(venue: String): String = venueMap
        .replace("{venue}", venue)

    public fun wholeTableNote(guests: String): String = wholeTableNote
        .replace("{guests}", guests)

    public fun accessibilityFiltersActive(count: Int): String = (if (count == 1) accessibilityFiltersActiveOne else accessibilityFiltersActiveOther)
        .replace("{count}", count.toString())

    public fun activeFilters(count: Int): String = (if (count == 1) activeFiltersOne else activeFiltersOther)
        .replace("{count}", count.toString())

    public fun addSeats(count: Int): String = (if (count == 1) addSeatsOne else addSeatsOther)
        .replace("{count}", count.toString())

    public fun addTicketsFor(count: Int, price: String): String = (if (count == 1) addTicketsForOne else addTicketsForOther)
        .replace("{count}", count.toString())
        .replace("{price}", price)

    public fun findBestSeats(count: Int): String = (if (count == 1) findBestSeatsOne else findBestSeatsOther)
        .replace("{count}", count.toString())

    public fun guestCount(count: Int): String = (if (count == 1) guestCountOne else guestCountOther)
        .replace("{count}", count.toString())

    public fun holdLapsedAllTaken(count: Int): String = (if (count == 1) holdLapsedAllTakenOne else holdLapsedAllTakenOther)
        .replace("{count}", count.toString())

    public fun holdLapsedSomeTaken(count: Int): String = (if (count == 1) holdLapsedSomeTakenOne else holdLapsedSomeTakenOther)
        .replace("{count}", count.toString())

    public fun holdLapsedStillFree(count: Int): String = (if (count == 1) holdLapsedStillFreeOne else holdLapsedStillFreeOther)
        .replace("{count}", count.toString())

    public fun holdMinutesLeft(count: Int): String = (if (count == 1) holdMinutesLeftOne else holdMinutesLeftOther)
        .replace("{count}", count.toString())

    public fun holdSecondsLeft(count: Int): String = (if (count == 1) holdSecondsLeftOne else holdSecondsLeftOther)
        .replace("{count}", count.toString())

    public fun maintenancePaused(count: Int): String = (if (count == 1) maintenancePausedOne else maintenancePausedOther)
        .replace("{count}", count.toString())

    public fun removeSeats(count: Int): String = (if (count == 1) removeSeatsOne else removeSeatsOther)
        .replace("{count}", count.toString())

    public fun removeTickets(count: Int): String = (if (count == 1) removeTicketsOne else removeTicketsOther)
        .replace("{count}", count.toString())

    public fun reselectSeats(count: Int): String = (if (count == 1) reselectSeatsOne else reselectSeatsOther)
        .replace("{count}", count.toString())

    public fun salesCloseHeld(count: Int): String = (if (count == 1) salesCloseHeldOne else salesCloseHeldOther)
        .replace("{count}", count.toString())

    public fun seatsFree(count: Int): String = (if (count == 1) seatsFreeOne else seatsFreeOther)
        .replace("{count}", count.toString())

    public fun seatsLeftInSection(count: Int): String = (if (count == 1) seatsLeftInSectionOne else seatsLeftInSectionOther)
        .replace("{count}", count.toString())

    public fun soldTogether(count: Int): String = (if (count == 1) soldTogetherOne else soldTogetherOther)
        .replace("{count}", count.toString())

    public fun ticketCount(count: Int): String = (if (count == 1) ticketCountOne else ticketCountOther)
        .replace("{count}", count.toString())

    /** The translated name of one accommodation, or its wire key. */
    public fun accessNeed(key: String): String = accessNeeds[key] ?: key

    /** The translated name of a kind of booth, or null for a kind without one. */
    public fun boothType(key: String): String? = when (key) {
        "inline" -> boothTypeInline
        "corner" -> boothTypeCorner
        "peninsula" -> boothTypePeninsula
        "island" -> boothTypeIsland
        else -> null
    }

    public companion object {
        /** The English name of every accommodation the runtime reports. */
        @JvmStatic
        public val defaultAccessNeeds: Map<String, String> = mapOf(
            "wheelchair" to SeatLayerStringTokens.ACCESS_WHEELCHAIR,
            "companion" to SeatLayerStringTokens.ACCESS_COMPANION,
            "semi-ambulatory" to SeatLayerStringTokens.ACCESS_SEMI_AMBULATORY,
            "designated-aisle" to SeatLayerStringTokens.ACCESS_DESIGNATED_AISLE,
            "step-free" to SeatLayerStringTokens.ACCESS_STEP_FREE,
            "hearing" to SeatLayerStringTokens.ACCESS_HEARING,
            "cart" to SeatLayerStringTokens.ACCESS_CART,
            "sign-language" to SeatLayerStringTokens.ACCESS_SIGN_LANGUAGE,
            "low-vision" to SeatLayerStringTokens.ACCESS_LOW_VISION,
            "sensory-friendly" to SeatLayerStringTokens.ACCESS_SENSORY_FRIENDLY,
            "plus-size" to SeatLayerStringTokens.ACCESS_PLUS_SIZE,
            "lift-armrest" to SeatLayerStringTokens.ACCESS_LIFT_ARMREST,
        )

        @JvmStatic
        public val supportedLanguageTags: Set<String>
            get() = SeatLayerPickerLocaleData.dictionaries.keys

        /** Resolves an exact tag, then its base language, then English. */
        @JvmStatic
        @JvmOverloads
        public fun localized(
            languageTag: String = Locale.getDefault().toLanguageTag(),
            overrides: Map<String, String> = emptyMap(),
        ): SeatLayerPickerStrings {
            val tag = resolveLanguageTag(languageTag)
            val dictionary = SeatLayerPickerLocaleData.dictionaries.getValue(tag) +
                overrides.filterValues(String::isNotEmpty)
            return localizedPickerStrings(tag, dictionary)
        }

        private fun resolveLanguageTag(requested: String): String {
            val normalized = requested.trim().replace('_', '-')
            SeatLayerPickerLocaleData.dictionaries.keys.firstOrNull {
                it.equals(normalized, ignoreCase = true)
            }?.let { return it }
            val locale = Locale.forLanguageTag(normalized)
            if (locale.language == "zh") {
                val traditional = locale.script.equals("Hant", ignoreCase = true) ||
                    locale.country.uppercase(Locale.ROOT) in setOf("TW", "HK", "MO")
                return if (traditional) "zh-Hant" else "zh-Hans"
            }
            return locale.language.takeIf(
                SeatLayerPickerLocaleData.dictionaries::containsKey,
            ) ?: "en"
        }
    }
}
