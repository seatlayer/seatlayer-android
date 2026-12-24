// GENERATED — do not edit.
//
// Source: Design/tokens.json, Design/locale_strings.json,
//         Design/components.md, Design/picker-spec.md
// Regenerate: node tool/generate-picker-locales.mjs
//
// tokens.json         SHA-256: eb92a2e6e4b03ab4a2b48287c904064b2d419440af49834c4066e1aec82fb8fd
// locale_strings.json SHA-256: a9468ad9e38723a1b3f6f7dd8cefa368b3bf064c3b38d61cf343276161a5a054
// components.md       SHA-256: f9c99513350ebfa1d2ba90069be083cd89bedd381d778aab9c358f928562529f
// picker-spec.md      SHA-256: 9e38dc73f66d4610deb263a35bc9aaf6be5c6298dd50499a7042ceb9b618726d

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
    public val backOnline: String get() = more.backOnline
    public val backToSeatMap: String get() = more.backToSeatMap
    public val couldNotReachCheckout: String get() = more.couldNotReachCheckout
    public val dismissError: String get() = more.dismissError
    public val floorWord: String get() = more.floorWord
    public val free: String get() = more.free
    public val holdLapsedBodyOne: String get() = more.holdLapsedBodyOne
    public val holdLapsedBodyOther: String get() = more.holdLapsedBodyOther
    public val loadingTakingLonger: String get() = more.loadingTakingLonger
    public val offline: String get() = more.offline
    public val onlyLeftOne: String get() = more.onlyLeftOne
    public val onlyLeftOther: String get() = more.onlyLeftOther
    public val openInteractive3dVenue: String get() = more.openInteractive3dVenue
    public val placesAvailableOne: String get() = more.placesAvailableOne
    public val placesAvailableOther: String get() = more.placesAvailableOther
    public val seatCategories: String get() = more.seatCategories
    public val seatsNotRecoveredOne: String get() = more.seatsNotRecoveredOne
    public val seatsNotRecoveredOther: String get() = more.seatsNotRecoveredOther
    public val showSeatsFor: String get() = more.showSeatsFor
    public val stillHeld: String get() = more.stillHeld
    public val ticketPrices: String get() = more.ticketPrices
    public val ticketWord: String get() = more.ticketWord
    public val totalWord: String get() = more.totalWord
    public val updating: String get() = more.updating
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

    public fun labelNoLongerAvailable(label: String): String = labelNoLongerAvailable
        .replace("{labels}", label)

    public fun labelsNoLongerAvailable(labels: String): String = labelsNoLongerAvailable
        .replace("{labels}", labels)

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

    public fun placesAvailable(count: Int): String {
        // A host's own wording of the sentence for every count still stands.
        val own = placesAvailable.takeIf { it != SeatLayerStringTokens.PLACES_AVAILABLE }
        val pattern = own
            ?: if (count == 1) more.placesAvailableOne else more.placesAvailableOther
        return pattern
            .replace("{count}", count.toString())
    }

    public fun seatIdentity(parts: List<String>): String = seatIdentity
        .replace("{parts}", parts.joinToString(separator = " \u00b7 "))

    public fun seatJustTakenByAnother(label: String): String = seatJustTakenByAnother
        .replace("{label}", label)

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

    public fun accessibilityFiltersActive(count: Int): String = (if (count == 1) accessibilityFiltersActiveOne else accessibilityFiltersActiveOther)
        .replace("{count}", count.toString())

    public fun activeFilters(count: Int): String = (if (count == 1) activeFiltersOne else activeFiltersOther)
        .replace("{count}", count.toString())

    public fun findBestSeats(count: Int): String = (if (count == 1) findBestSeatsOne else findBestSeatsOther)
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

    public fun removeTickets(count: Int): String = (if (count == 1) removeTicketsOne else removeTicketsOther)
        .replace("{count}", count.toString())

    public fun reselectSeats(count: Int): String = (if (count == 1) reselectSeatsOne else reselectSeatsOther)
        .replace("{count}", count.toString())

    public fun seatsFree(count: Int): String = (if (count == 1) seatsFreeOne else seatsFreeOther)
        .replace("{count}", count.toString())

    public fun seatsLeftInSection(count: Int): String = (if (count == 1) seatsLeftInSectionOne else seatsLeftInSectionOther)
        .replace("{count}", count.toString())

    public fun ticketCount(count: Int): String = (if (count == 1) ticketCountOne else ticketCountOther)
        .replace("{count}", count.toString())

    /** The translated name of one accommodation, or its wire key. */
    public fun accessNeed(key: String): String = accessNeeds[key] ?: key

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
            val defaults = SeatLayerPickerStrings(languageTag = tag)
            fun text(key: String, fallback: String): String = dictionary[key] ?: fallback
            return defaults.copy(
                aboutBestSeats = text("aboutBestSeats", defaults.aboutBestSeats),
                accessExpiredCopy = text("accessExpiredCopy", defaults.accessExpiredCopy),
                accessExpiredTitle = text("accessExpiredTitle", defaults.accessExpiredTitle),
                accessFreeCount = text("accessFreeCount", defaults.accessFreeCount),
                accessJumpFirstSection = text("accessJumpFirstSection", defaults.accessJumpFirstSection),
                accessJumpNextSection = text("accessJumpNextSection", defaults.accessJumpNextSection),
                accessNeedWithCount = text("accessNeedWithCount", defaults.accessNeedWithCount),
                accessPausedCopy = text("accessPausedCopy", defaults.accessPausedCopy),
                accessPausedTitle = text("accessPausedTitle", defaults.accessPausedTitle),
                accessRefresh = text("accessRefresh", defaults.accessRefresh),
                accessRevokedCopy = text("accessRevokedCopy", defaults.accessRevokedCopy),
                accessRevokedTitle = text("accessRevokedTitle", defaults.accessRevokedTitle),
                accessUnverifiedCopy = text("accessUnverifiedCopy", defaults.accessUnverifiedCopy),
                accessUnverifiedTitle = text("accessUnverifiedTitle", defaults.accessUnverifiedTitle),
                accessibility = text("accessibility", defaults.accessibility),
                accessibilityTitle = text("accessibilityTitle", defaults.accessibilityTitle),
                accessiblePhysicalSeat = text("accessiblePhysicalSeat", defaults.accessiblePhysicalSeat),
                accessibleStep = text("accessibleStep", defaults.accessibleStep),
                addMinutes = text("addMinutes", defaults.addMinutes),
                addSeat = text("addSeat", defaults.addSeat),
                addTickets = text("addTickets", defaults.addTickets),
                added = text("added", defaults.added),
                addingEllipsis = text("addingEllipsis", defaults.addingEllipsis),
                adjustSelection = text("adjustSelection", defaults.adjustSelection),
                allFloors = text("allFloors", defaults.allFloors),
                allPrices = text("allPrices", defaults.allPrices),
                allSetTitle = text("allSetTitle", defaults.allSetTitle),
                anyTicketType = text("anyTicketType", defaults.anyTicketType),
                anyVenueZone = text("anyVenueZone", defaults.anyVenueZone),
                areas = text("areas", defaults.areas),
                backToMap = text("backToMap", defaults.backToMap),
                backToVenue = text("backToVenue", defaults.backToVenue),
                bestSeats = text("bestSeats", defaults.bestSeats),
                cancel = text("cancel", defaults.cancel),
                checkConnection = text("checkConnection", defaults.checkConnection),
                chooseGuestsCopy = text("chooseGuestsCopy", defaults.chooseGuestsCopy),
                chooseMinMaxGuests = text("chooseMinMaxGuests", defaults.chooseMinMaxGuests),
                chooseMore = text("chooseMore", defaults.chooseMore),
                chooseSeats = text("chooseSeats", defaults.chooseSeats),
                chooseTickets = text("chooseTickets", defaults.chooseTickets),
                close = text("close", defaults.close),
                closestGroupChosenInstantly = text("closestGroupChosenInstantly", defaults.closestGroupChosenInstantly),
                collapseCart = text("collapseCart", defaults.collapseCart),
                colorblindSafe = text("colorblindSafe", defaults.colorblindSafe),
                companionPairRequired = text("companionPairRequired", defaults.companionPairRequired),
                companionSeatsNote = text("companionSeatsNote", defaults.companionSeatsNote),
                confirmOrCancelSeat = text("confirmOrCancelSeat", defaults.confirmOrCancelSeat),
                confirmYourTickets = text("confirmYourTickets", defaults.confirmYourTickets),
                confirmedAndOnWay = text("confirmedAndOnWay", defaults.confirmedAndOnWay),
                continueToCheckout = text("continueToCheckout", defaults.continueToCheckout),
                continueWord = text("continueWord", defaults.continueWord),
                couldNotAddMoreTime = text("couldNotAddMoreTime", defaults.couldNotAddMoreTime),
                couldNotFindSeatsTogether = text("couldNotFindSeatsTogether", defaults.couldNotFindSeatsTogether),
                couldNotRemoveLabel = text("couldNotRemoveLabel", defaults.couldNotRemoveLabel),
                displayOptions = text("displayOptions", defaults.displayOptions),
                emptyTrayHint = text("emptyTrayHint", defaults.emptyTrayHint),
                emptyWheelchairSpace = text("emptyWheelchairSpace", defaults.emptyWheelchairSpace),
                errorMessage = text("errorMessage", defaults.errorMessage),
                eventUnavailable = text("eventUnavailable", defaults.eventUnavailable),
                expandCart = text("expandCart", defaults.expandCart),
                fewerGuests = text("fewerGuests", defaults.fewerGuests),
                fewerTickets = text("fewerTickets", defaults.fewerTickets),
                findBestSeatsOne = text("findBestSeats.one", text("findBestSeats.other", defaults.findBestSeatsOne)),
                findBestSeatsOther = text("findBestSeats.other", defaults.findBestSeatsOther),
                findBestSeatsCta = text("findBestSeatsCta", defaults.findBestSeatsCta),
                findSeats = text("findSeats", defaults.findSeats),
                findSeatsTogether = text("findSeatsTogether", defaults.findSeatsTogether),
                findingBestSeats = text("findingBestSeats", defaults.findingBestSeats),
                fitVenue = text("fitVenue", defaults.fitVenue),
                fitWholeVenue = text("fitWholeVenue", defaults.fitWholeVenue),
                flat2dMap = text("flat2dMap", defaults.flat2dMap),
                fromPrice = text("fromPrice", defaults.fromPrice),
                generalAdmission = text("generalAdmission", defaults.generalAdmission),
                guestChoiceClosed = text("guestChoiceClosed", defaults.guestChoiceClosed),
                guestsOnly = text("guestsOnly", defaults.guestsOnly),
                guestsWord = text("guestsWord", defaults.guestsWord),
                hideLimitedView = text("hideLimitedView", defaults.hideLimitedView),
                holdAlreadyHeldBody = text("holdAlreadyHeldBody", defaults.holdAlreadyHeldBody),
                holdAlreadyHeldTitle = text("holdAlreadyHeldTitle", defaults.holdAlreadyHeldTitle),
                holdAndCheckout = text("holdAndCheckout", defaults.holdAndCheckout),
                holdExpired = text("holdExpired", defaults.holdExpired),
                holdInCheckoutBody = text("holdInCheckoutBody", defaults.holdInCheckoutBody),
                holdInCheckoutTitle = text("holdInCheckoutTitle", defaults.holdInCheckoutTitle),
                holdLapsedAllTakenOne = text("holdLapsedAllTaken.one", text("holdLapsedAllTaken.other", defaults.holdLapsedAllTakenOne)),
                holdLapsedAllTakenOther = text("holdLapsedAllTaken.other", defaults.holdLapsedAllTakenOther),
                holdLapsedSomeTakenOne = text("holdLapsedSomeTaken.one", text("holdLapsedSomeTaken.other", defaults.holdLapsedSomeTakenOne)),
                holdLapsedSomeTakenOther = text("holdLapsedSomeTaken.other", defaults.holdLapsedSomeTakenOther),
                holdLapsedStillFreeOne = text("holdLapsedStillFree.one", text("holdLapsedStillFree.other", defaults.holdLapsedStillFreeOne)),
                holdLapsedStillFreeOther = text("holdLapsedStillFree.other", defaults.holdLapsedStillFreeOther),
                holdLapsedTitle = text("holdLapsedTitle", defaults.holdLapsedTitle),
                holdMinutesLeftOne = text("holdMinutesLeft.one", text("holdMinutesLeft.other", defaults.holdMinutesLeftOne)),
                holdMinutesLeftOther = text("holdMinutesLeft.other", defaults.holdMinutesLeftOther),
                holdSecondsLeftOne = text("holdSecondsLeft.one", text("holdSecondsLeft.other", defaults.holdSecondsLeftOne)),
                holdSecondsLeftOther = text("holdSecondsLeft.other", defaults.holdSecondsLeftOther),
                interactive3dVenueView = text("interactive3dVenueView", defaults.interactive3dVenueView),
                labelNoLongerAvailable = text("labelNoLongerAvailable", defaults.labelNoLongerAvailable),
                labelsNoLongerAvailable = text("labelsNoLongerAvailable", defaults.labelsNoLongerAvailable),
                levels = text("levels", defaults.levels),
                levelsAndAreas = text("levelsAndAreas", defaults.levelsAndAreas),
                loading = text("loading", defaults.loading),
                maintenancePausedOne = text("maintenancePaused.one", text("maintenancePaused.other", defaults.maintenancePausedOne)),
                maintenancePausedOther = text("maintenancePaused.other", defaults.maintenancePausedOther),
                maintenancePausedShortly = text("maintenancePausedShortly", defaults.maintenancePausedShortly),
                mapDidNotLoad = text("mapDidNotLoad", defaults.mapDidNotLoad),
                mapView = text("mapView", defaults.mapView),
                maxOneTicketForOrder = text("maxOneTicketForOrder", defaults.maxOneTicketForOrder),
                maxTicketsForOrder = text("maxTicketsForOrder", defaults.maxTicketsForOrder),
                moreCount = text("moreCount", defaults.moreCount),
                moreGuests = text("moreGuests", defaults.moreGuests),
                moreTickets = text("moreTickets", defaults.moreTickets),
                moreTimeAdded = text("moreTimeAdded", defaults.moreTimeAdded),
                moveVenue = text("moveVenue", defaults.moveVenue),
                nextSeat = text("nextSeat", defaults.nextSeat),
                nextSection = text("nextSection", defaults.nextSection),
                noSeatsSelected = text("noSeatsSelected", defaults.noSeatsSelected),
                noSelectableSeats = text("noSelectableSeats", defaults.noSelectableSeats),
                notAvailable = text("notAvailable", defaults.notAvailable),
                numberOfGuests = text("numberOfGuests", defaults.numberOfGuests),
                obstructedView = text("obstructedView", defaults.obstructedView),
                openVenue360 = text("openVenue360", defaults.openVenue360),
                openingCheckout = text("openingCheckout", defaults.openingCheckout),
                orbitMode = text("orbitMode", defaults.orbitMode),
                organizerNote = text("organizerNote", defaults.organizerNote),
                overview = text("overview", defaults.overview),
                panMode = text("panMode", defaults.panMode),
                passport = text("passport", defaults.passport),
                peekSecured = text("peekSecured", defaults.peekSecured),
                pickYourSeats = text("pickYourSeats", defaults.pickYourSeats),
                placeWord = text("placeWord", defaults.placeWord),
                poweredBy = text("poweredBy", defaults.poweredBy),
                premiumSeat = text("premiumSeat", defaults.premiumSeat),
                previousSeat = text("previousSeat", defaults.previousSeat),
                previousSection = text("previousSection", defaults.previousSection),
                recentre = text("recentre", defaults.recentre),
                releaseAndChangeSeats = text("releaseAndChangeSeats", defaults.releaseAndChangeSeats),
                reloadSeatMap = text("reloadSeatMap", defaults.reloadSeatMap),
                removeSeat = text("removeSeat", defaults.removeSeat),
                removeTicketsOne = text("removeTickets.one", text("removeTickets.other", defaults.removeTicketsOne)),
                removeTicketsOther = text("removeTickets.other", defaults.removeTicketsOther),
                removeWord = text("removeWord", defaults.removeWord),
                reselectSeatsOne = text("reselectSeats.one", text("reselectSeats.other", defaults.reselectSeatsOne)),
                reselectSeatsOther = text("reselectSeats.other", defaults.reselectSeatsOther),
                restrictedView = text("restrictedView", defaults.restrictedView),
                retry = text("retry", defaults.retry),
                rotateVenue = text("rotateVenue", defaults.rotateVenue),
                rowWord = text("rowWord", defaults.rowWord),
                salesClosed = text("salesClosed", defaults.salesClosed),
                salesClosedCopy = text("salesClosedCopy", defaults.salesClosedCopy),
                salesClosedCta = text("salesClosedCta", defaults.salesClosedCta),
                salesClosedPill = text("salesClosedPill", defaults.salesClosedPill),
                salesClosedToast = text("salesClosedToast", defaults.salesClosedToast),
                savedSeatsNotRestored = text("savedSeatsNotRestored", defaults.savedSeatsNotRestored),
                seatHeldForRenewal = text("seatHeldForRenewal", defaults.seatHeldForRenewal),
                seatJustTakenByAnother = text("seatJustTakenByAnother", defaults.seatJustTakenByAnother),
                seatRemoved = text("seatRemoved", defaults.seatRemoved),
                seatUnavailable = text("seatUnavailable", defaults.seatUnavailable),
                seatWord = text("seatWord", defaults.seatWord),
                seatsFreeOne = text("seatsFree.one", text("seatsFree.other", defaults.seatsFreeOne)),
                seatsFreeOther = text("seatsFree.other", defaults.seatsFreeOther),
                seatsHeldForNeedMoreTime = text("seatsHeldForNeedMoreTime", defaults.seatsHeldForNeedMoreTime),
                seatsJustTaken = text("seatsJustTaken", defaults.seatsJustTaken),
                seatsLeft = text("seatsLeft", defaults.seatsLeft),
                seatsLeftInSectionOne = text("seatsLeftInSection.one", text("seatsLeftInSection.other", defaults.seatsLeftInSectionOne)),
                seatsLeftInSectionOther = text("seatsLeftInSection.other", defaults.seatsLeftInSectionOther),
                seatsNoLongerAvailableTryAnother = text("seatsNoLongerAvailableTryAnother", defaults.seatsNoLongerAvailableTryAnother),
                seatsSecuredOpeningCheckout = text("seatsSecuredOpeningCheckout", defaults.seatsSecuredOpeningCheckout),
                sectionWord = text("sectionWord", defaults.sectionWord),
                secureMore = text("secureMore", defaults.secureMore),
                secureMoreAndCheckout = text("secureMoreAndCheckout", defaults.secureMoreAndCheckout),
                securingSeats = text("securingSeats", defaults.securingSeats),
                seeItIn3D = text("seeItIn3D", defaults.seeItIn3D),
                select = text("select", defaults.select),
                selectSeats = text("selectSeats", defaults.selectSeats),
                selectTable = text("selectTable", defaults.selectTable),
                showLess = text("showLess", defaults.showLess),
                sightline = text("sightline", defaults.sightline),
                soldOutCopy = text("soldOutCopy", defaults.soldOutCopy),
                soldOutEyebrow = text("soldOutEyebrow", defaults.soldOutEyebrow),
                soldOutTitle = text("soldOutTitle", defaults.soldOutTitle),
                tableWord = text("tableWord", defaults.tableWord),
                takingLonger = text("takingLonger", defaults.takingLonger),
                testMode = text("testMode", defaults.testMode),
                testModeExplained = text("testModeExplained", defaults.testModeExplained),
                testModeLong = text("testModeLong", defaults.testModeLong),
                ticketCountOne = text("ticketCount.one", text("ticketCount.other", defaults.ticketCountOne)),
                ticketCountOther = text("ticketCount.other", defaults.ticketCountOther),
                ticketOptionNotApplicable = text("ticketOptionNotApplicable", defaults.ticketOptionNotApplicable),
                ticketType = text("ticketType", defaults.ticketType),
                ticketTypeSoldOut = text("ticketTypeSoldOut", defaults.ticketTypeSoldOut),
                tierCompanionGuidance = text("tierCompanionGuidance", defaults.tierCompanionGuidance),
                tooManyAttempts = text("tooManyAttempts", defaults.tooManyAttempts),
                undo = text("undo", defaults.undo),
                updateTable = text("updateTable", defaults.updateTable),
                venue3D = text("venue3D", defaults.venue3D),
                venueMap = text("venueMap", defaults.venueMap),
                venueMapHint = text("venueMapHint", defaults.venueMapHint),
                venueView = text("venueView", defaults.venueView),
                venueZone = text("venueZone", defaults.venueZone),
                viewFromHere = text("viewFromHere", defaults.viewFromHere),
                viewFromThisSeat = text("viewFromThisSeat", defaults.viewFromThisSeat),
                viewFromYourSeat = text("viewFromYourSeat", defaults.viewFromYourSeat),
                viewGroupTitle = text("viewGroupTitle", defaults.viewGroupTitle),
                zoomIn = text("zoomIn", defaults.zoomIn),
                zoomOut = text("zoomOut", defaults.zoomOut),
                continueWithTotal = text("continueWord", defaults.continueWord)
                    .let { word -> "$word \u00b7 {money}" },
                accessNeeds = defaults.accessNeeds.mapValues { (key, name) ->
                    text("accessNeeds.$key", name)
                },
                more = defaults.more.copy(
                    accessibilityFiltersActiveOne = text("accessibilityFiltersActive.one", text("accessibilityFiltersActive.other", defaults.accessibilityFiltersActiveOne)),
                    accessibilityFiltersActiveOther = text("accessibilityFiltersActive.other", defaults.accessibilityFiltersActiveOther),
                    accessibleSectionsOne = text("accessibleSections.one", text("accessibleSections.other", defaults.accessibleSectionsOne)),
                    accessibleSectionsOther = text("accessibleSections.other", defaults.accessibleSectionsOther),
                    activeFiltersOne = text("activeFilters.one", text("activeFilters.other", defaults.activeFiltersOne)),
                    activeFiltersOther = text("activeFilters.other", defaults.activeFiltersOther),
                    backOnline = text("backOnline", defaults.backOnline),
                    backToSeatMap = text("backToSeatMap", defaults.backToSeatMap),
                    couldNotReachCheckout = text("couldNotReachCheckout", defaults.couldNotReachCheckout),
                    dismissError = text("dismissError", defaults.dismissError),
                    floorWord = text("floorWord", defaults.floorWord),
                    free = text("free", defaults.free),
                    holdLapsedBodyOne = text("holdLapsedBody.one", text("holdLapsedBody.other", defaults.holdLapsedBodyOne)),
                    holdLapsedBodyOther = text("holdLapsedBody.other", defaults.holdLapsedBodyOther),
                    loadingTakingLonger = text("loadingTakingLonger", defaults.loadingTakingLonger),
                    offline = text("offline", defaults.offline),
                    onlyLeftOne = text("onlyLeft.one", text("onlyLeft.other", defaults.onlyLeftOne)),
                    onlyLeftOther = text("onlyLeft.other", defaults.onlyLeftOther),
                    openInteractive3dVenue = text("openInteractive3dVenue", defaults.openInteractive3dVenue),
                    placesAvailableOne = text("placesAvailable.one", text("placesAvailable.other", defaults.placesAvailableOne)),
                    placesAvailableOther = text("placesAvailable.other", defaults.placesAvailableOther),
                    seatCategories = text("seatCategories", defaults.seatCategories),
                    seatsNotRecoveredOne = text("seatsNotRecovered.one", text("seatsNotRecovered.other", defaults.seatsNotRecoveredOne)),
                    seatsNotRecoveredOther = text("seatsNotRecovered.other", defaults.seatsNotRecoveredOther),
                    showSeatsFor = text("showSeatsFor", defaults.showSeatsFor),
                    stillHeld = text("stillHeld", defaults.stillHeld),
                    ticketPrices = text("ticketPrices", defaults.ticketPrices),
                    ticketWord = text("ticketWord", defaults.ticketWord),
                    totalWord = text("totalWord", defaults.totalWord),
                    updating = text("updating", defaults.updating),
                    yourSeats = text("yourSeats", defaults.yourSeats),
                ),
            )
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
