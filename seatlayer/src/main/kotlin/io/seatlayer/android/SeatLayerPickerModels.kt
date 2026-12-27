package io.seatlayer.android

import kotlinx.serialization.json.JsonElement

@JvmInline
public value class SeatLayerPickerThemeMode(public val raw: String) {
    public companion object {
        public val Auto: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode("auto")
        public val Light: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode("light")
        public val Dark: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode("dark")
    }
}

/** Renderer colour roles sent during a live native-theme update. */
public data class SeatLayerPickerMapTheme(
    val background: String,
    val rowLabel: String,
    val text: String,
    val selection: String,
)

public data class SeatLayerPickerEventDetails(
    val key: String,
    val name: String,
    val mode: EventMode,
    val currency: String,
    val venue: String?,
    val startsAt: Double?,
    val timezone: String?,
    val locale: String?,
    val posterUrl: String?,
    /** Whether tickets can not be bought online now. */
    val salesClosed: Boolean,
    /**
     * The date and time in the event's own time zone and the picker's language,
     * as the page writes it; null on a page that does not send it.
     */
    val startsAtLabel: String? = null,
    /**
     * Why [salesClosed], in the map's own word: `setup` or `testable` before
     * sales have opened, `paused` or `live` once online sales have closed,
     * `ended` after the event. Null when the map does not say.
     */
    val salesState: String? = null,
    /** Whether the box office sells on while [salesClosed] is true. */
    val venueSelling: Boolean = false,
)

public data class SeatLayerPickerBranding(
    val brandName: String?,
    val logoUrl: String?,
    val attributionRequired: Boolean,
    val accent: String?,
    val accentInk: String?,
    val background: String?,
    val surface: String?,
    val text: String?,
    val muted: String?,
    val line: String?,
    val fontFamily: String?,
    val radius: Double?,
)

/** Protocol-2 tier metadata, separate from the frozen raw-map [CategoryTier] ABI. */
public data class SeatLayerPickerCategoryTier(
    val id: String,
    val name: String,
    val price: Double,
    val currency: String?,
    val restriction: String?,
    val buyerMessage: String?,
    /**
     * The ticket offer that sets [price], or null. Known on the types of a
     * [SeatLayerPickerCategory]; a selected seat's own types never have it.
     */
    val onOffer: SeatLayerPriceOffer? = null,
)

public data class SeatLayerPickerCategory(
    val key: String,
    val label: String,
    val color: String,
    /**
     * The lowest price of the places a buyer can take now, every ticket type of
     * them.
     *
     * A page that names `category-prices-v1` counts seats with a price of their
     * own, private channels and whole suites. An older one gives the category's
     * own price here.
     */
    val priceMin: Double,
    /** The highest price of those places. */
    val priceMax: Double,
    val available: Int,
    val notForSale: Boolean,
    val tiers: List<SeatLayerPickerCategoryTier>,
    /**
     * Seats left in this category, when the runtime counts them.
     *
     * Absent is not zero: a runtime that does not offer live counts says
     * nothing here, and a rail that reads that as "sold out" strikes through a
     * category the buyer can still book.
     */
    val free: Int? = null,
    /** The ticket offer that sets this price, or one of its ticket types' prices. */
    val onOffer: SeatLayerPriceOffer? = null,
    /**
     * Whether the category has a price at all. One at 0 is free; one without a
     * price has nothing to print.
     */
    val hasPrice: Boolean = priceMin > 0 || priceMax > 0,
    /**
     * What a price list says of the whole suites of this category, where
     * [priceMin] and [priceMax] are not the whole answer; null otherwise.
     */
    val wholeSuites: SeatLayerCategorySuites? = null,
) {
    /** True only on affirmative evidence that nothing is left. */
    public val isSoldOut: Boolean get() = free != null && free <= 0
}

/**
 * What a price list says of a category's whole suites: suites that are sold to
 * one buyer, all seats together.
 */
public data class SeatLayerCategorySuites(
    /** What they are, for a line of their own: "Whole suite". */
    val label: String,
    /**
     * Single seats of the category sell too, so the suites have a line of their
     * own under the category's. Otherwise this stands in the place of the
     * category's price.
     */
    val beside: Boolean = false,
    /** The lowest price of a suite; null while buyers ask for all of them. */
    val priceMin: Double? = null,
    /** The highest price of a suite; null while buyers ask for all of them. */
    val priceMax: Double? = null,
    /**
     * What stands in the place of a price while buyers ask for all of them:
     * "On request", in the page's language.
     */
    val priceText: String? = null,
)

/** Where a seat is on screen right now, in map-view pixels. */
public data class SeatLayerPickerScreenPoint(
    val x: Double,
    val y: Double,
)

/** How wide and high something is on screen right now, in map-view pixels. */
public data class SeatLayerPickerScreenSize(
    val width: Double,
    val height: Double,
)

/** A photograph of the view from a seat. Only a real photograph is offered. */
public data class SeatLayerPickerSeatViewThumbnail(
    val reference: String,
)

/**
 * What the picker may say about how a modelled view was produced.
 *
 * Every prose field is required: a partial disclosure reads as a complete one,
 * and a buyer deciding on a modelled view deserves the whole answer or none.
 */
public data class SeatLayerPickerSeatConfidence(
    val headline: String,
    val model: String,
    val reality: String,
    val coverage: String,
    val provenance: String,
    val freshness: String,
    val limitations: List<String> = emptyList(),
    val modeledTarget: String? = null,
)

/** Rich picker-only selection model without changing the raw protocol-1 seat ABI. */
public data class SeatLayerPickerSelectedSeat(
    val id: String,
    val label: String,
    val displayLabel: String?,
    val displayType: String?,
    val objectId: String?,
    val objectType: String?,
    val bookingMode: String?,
    val sectionLabel: String?,
    val rowLabel: String?,
    val seatNumber: String?,
    val categoryKey: String,
    val price: Double,
    val currency: String,
    val tiers: List<SeatLayerPickerCategoryTier>,
    val tierId: String?,
    val accessibility: List<String>,
    val wheelchairSpaceType: String?,
    val quantity: Int?,
    val capacity: Int?,
    val minOccupancy: Int?,
    val maxOccupancy: Int?,
    /** Where the seat is on screen, when the runtime reports it. */
    val screenPoint: SeatLayerPickerScreenPoint? = null,
    /**
     * What the runtime says can be done with this seat, where it says anything.
     *
     * An open string, and absent on every runtime shipped before the field: a
     * word this build does not recognise is not a reason to swallow a seat the
     * runtime selected.
     */
    val status: String? = null,
    /** The seat's own selling marks and the organizer's sentence. */
    val commercial: SeatLayerPickerSeatCommercial? = null,
    val seatViewThumbnail: SeatLayerPickerSeatViewThumbnail? = null,
    /** Distance to the stage, already rounded by the runtime. */
    val sightlineMetres: Double? = null,
    val seatViewConfidence: SeatLayerPickerSeatConfidence? = null,
    /** The whole suite this seat stands for, on an event that sells one. */
    val suite: SeatLayerPickerSeatSuite? = null,
    /** Whether the seat is at an aisle: the end of its row, or beside a way through it. */
    val aisle: Boolean = false,
    /**
     * How a booth stands, by its open sides: `inline`, `corner`, `peninsula` or
     * `island`. Null for anything else.
     */
    val boothType: String? = null,
    /** The way in to this seat ("Door 4"), in the organizer's own words. */
    val entrance: String? = null,
    /** Set on a seat that its holder sells on, with the seats that go with it. */
    val resale: SeatLayerPickerSeatResale? = null,
    /**
     * What a table that is sold as one takes of the screen round [screenPoint], its chairs
     * included. Null for a seat, and with a page that does not name `table-card-v1`.
     */
    val screenSize: SeatLayerPickerScreenSize? = null,
) {
    public val buyerFacingLabel: String get() = displayLabel ?: label
    public val isVariableTable: Boolean
        get() = objectType == "table" && bookingMode == "variable"
}

public data class SeatLayerPickerZone(
    val id: String,
    val label: String,
    val color: String?,
)

public data class SeatLayerPickerSectionSummary(
    val id: String,
    val label: String,
    val displayLabel: String?,
    val zoneId: String?,
    val zoneLabel: String?,
    val entrance: String?,
    val color: String?,
    val dominantCategoryKey: String?,
    val seatsLeft: Int?,
    val priceMin: Double?,
    val priceMax: Double?,
    /**
     * Accessible spaces left in this section, when the runtime counts them.
     *
     * Null means not counted, which is not the same as none: an empty report
     * is a runtime that does not offer the count, and a dock that prints zero
     * from it tells the buyer the section has nothing when it may have plenty.
     */
    val accessibleFree: Int? = null,
)

public data class SeatLayerPickerCartLine(
    val lineKey: String,
    val label: String,
    val displayLabel: String?,
    val displayType: String?,
    val objectId: String,
    val objectType: String,
    val categoryKey: String,
    val tierId: String?,
    val unitPrice: Double,
    val currency: String,
    val quantity: Int,
    val seatId: String?,
    val sectionLabel: String?,
    val rowLabel: String?,
    val seatNumber: String?,
    /**
     * The whole suite this line is one seat of, or null.
     *
     * [unitPrice] is then only a part of the suite's price: draw the lines of
     * one suite as one, at [SeatLayerPickerSuite.price].
     */
    val suiteId: String? = null,
    /** The same suite with its name; on every seat of a suite in a handoff. */
    val suite: SeatLayerPickerSeatSuite? = null,
    /**
     * While a hold runs, whether this line is on it. A seat the buyer chose
     * since is not, and nobody keeps it for them until the next hold.
     *
     * Null without a hold, and with a map page that does not name
     * `cart-line-held-v1`: every line counts as held there.
     */
    val held: Boolean? = null,
) {
    public val total: Double get() = unitPrice * quantity
}

/**
 * Opaque checkout capability transferred to the host application.
 *
 * The hold id is deliberately absent from ordinary snapshots and appears only
 * in this handoff.
 */
public data class SeatLayerPickerCheckoutHandoff(
    val holdId: String,
    val expiresAt: Double,
    val currency: String,
    val lineItems: List<SeatLayerPickerCartLine>,
    val total: Double,
)

public data class SeatLayerPickerHold(
    val active: Boolean,
    val expiresAt: Double?,
    /** `picker`, `host`, or a future additive value. */
    val owner: String?,
)

@JvmInline
public value class SeatLayerPickerRecovery(public val raw: String) {
    public companion object {
        public val All: SeatLayerPickerRecovery = SeatLayerPickerRecovery("all")
        public val Partial: SeatLayerPickerRecovery = SeatLayerPickerRecovery("partial")
        public val None: SeatLayerPickerRecovery = SeatLayerPickerRecovery("none")
    }
}

public data class SeatLayerPickerAvailabilityOutcome(
    val refreshed: Boolean,
    val lostLabels: List<String> = emptyList(),
    val holdLapsed: Boolean = false,
    val lapsedLabels: List<String> = emptyList(),
    val recoverableLabels: List<String> = emptyList(),
    val revision: Int? = null,
    val heldForMillis: Int? = null,
) {
    public val recovery: SeatLayerPickerRecovery
        get() = when {
            recoverableLabels.isEmpty() -> SeatLayerPickerRecovery.None
            recoverableLabels.size >= lapsedLabels.size -> SeatLayerPickerRecovery.All
            else -> SeatLayerPickerRecovery.Partial
        }

    public val isQuiet: Boolean get() = lostLabels.isEmpty() && !holdLapsed

    public companion object {
        public val Unsupported: SeatLayerPickerAvailabilityOutcome =
            SeatLayerPickerAvailabilityOutcome(refreshed = false)
    }
}

public data class SeatLayerPickerHoldLapse(
    val lapsedLabels: List<String>,
    val recoverableLabels: List<String>,
    val heldForMillis: Int? = null,
) {
    public val recovery: SeatLayerPickerRecovery
        get() = when {
            recoverableLabels.isEmpty() -> SeatLayerPickerRecovery.None
            recoverableLabels.size >= lapsedLabels.size -> SeatLayerPickerRecovery.All
            else -> SeatLayerPickerRecovery.Partial
        }

    public val unrecoverableCount: Int
        get() = (lapsedLabels.size - recoverableLabels.size).coerceAtLeast(0)
}

public data class SeatLayerPickerLifecycleResult(
    val snapshot: SeatLayerPickerSnapshot? = null,
    val outcome: SeatLayerPickerAvailabilityOutcome? = null,
)

public data class SeatLayerPickerViewportInsets(
    val top: Double = 0.0,
    val right: Double = 0.0,
    val bottom: Double = 0.0,
    val left: Double = 0.0,
    /**
     * What the buttons in the map's bottom right corner cover.
     *
     * Not a strip the map keeps clear: a venue short enough to fit above the
     * buttons stands there, and a taller one keeps the whole map. Only in a
     * venue with levels may they never cover seats, so it stands above them or
     * beside them. An older map ignores it.
     */
    val corner: SeatLayerPickerMapCorner? = null,
) {
    init {
        require(listOf(top, right, bottom, left).all { it.isFinite() && it >= 0 }) {
            "viewport insets must be finite numbers greater than or equal to zero"
        }
    }

    public companion object {
        public val Zero: SeatLayerPickerViewportInsets = SeatLayerPickerViewportInsets()
    }
}

/** A size measured from the map's bottom right corner, with the air around what stands there. */
public data class SeatLayerPickerMapCorner(
    val width: Double,
    val height: Double,
) {
    init {
        require(listOf(width, height).all { it.isFinite() && it >= 0 }) {
            "a map corner must have finite sides greater than or equal to zero"
        }
    }
}

public data class SeatLayerPickerFloorInfo(
    val id: String,
    val name: String,
    val level: Int?,
)

public data class SeatLayerPickerAccessNeed(
    val key: String,
    /** How many are left, when the runtime counts them. Null is not zero. */
    val count: Int?,
) {
    /** A need with no count is offered; only an affirmative zero disables it. */
    public val isAvailable: Boolean get() = count == null || count > 0
}

/** Protocol-2 general-admission inventory with full native tier metadata. */
public data class SeatLayerPickerGeneralAdmissionArea(
    val id: String,
    val label: String?,
    val capacity: Int?,
    val available: Int?,
    val categoryKey: String?,
    val price: Double?,
    val currency: String?,
    val tiers: List<SeatLayerPickerCategoryTier>,
    /** What the buyer reads: the area's own name and kind, where the organizer gave them. */
    val displayLabel: String? = null,
    val displayType: String? = null,
    /** The way in to the area ("Door 4"), or to its section. */
    val entrance: String? = null,
    /**
     * `whole` or `variable` where the area is sold to one party and to nobody
     * beside it: all of its places, or any number from [minOccupancy] to
     * [maxOccupancy]. Null where its tickets are sold one by one.
     */
    val bookingMode: String? = null,
    val minOccupancy: Int? = null,
    val maxOccupancy: Int? = null,
    /** How many of its places are wheelchair spaces, and how many of those are left. */
    val wheelchairPlaces: Int? = null,
    val wheelchairAvailable: Int? = null,
)

public data class SeatLayerPickerMapState(
    val rung: String,
    val viewMode: String,
    val buyerView: String,
    val view3DNavigationMode: String,
    val view3DTargetSeatId: String?,
    val activeFloorId: String?,
    val focusedSectionId: String?,
    val focusedSection: SeatLayerPickerSectionSummary?,
    val colorblindSafe: Boolean,
    val hideLimitedView: Boolean,
    val canZoomIn: Boolean,
    val canZoomOut: Boolean,
    /**
     * Whether the camera is already showing the whole venue.
     *
     * Present-only: absent means the renderer cannot answer, never false. A
     * control that dims on absent is a control that never lights up.
     */
    val atVenueFit: Boolean? = null,
    val categoryFilter: List<String>,
    val accessibilityFilter: List<String>,
    val accessNeeds: List<SeatLayerPickerAccessNeed>,
    val floors: List<SeatLayerPickerFloorInfo>,
    val floorMode: String?,
    val floorLabelStyle: String?,
    val viewportInsets: SeatLayerPickerViewportInsets?,
    /** Explicit 3D target, including a seat outside the current selection. */
    val view3DTargetSeat: SeatLayerPickerSelectedSeat? = null,
    /** Null is an authored row boundary when [reportsView3DPosition] is true. */
    val view3DPreviousSeatId: String? = null,
    /** Null is an authored row boundary when [reportsView3DPosition] is true. */
    val view3DNextSeatId: String? = null,
    /** Section focused by the 3D camera; independent of the 2D focus. */
    val view3DFocusedSectionId: String? = null,
    /** False means the older runtime omitted all additive 3D-position keys. */
    val reportsView3DPosition: Boolean = false,
    /** The page's line to the server; null on a page that does not say it. */
    val connection: SeatLayerConnectionState? = null,
    /**
     * The levels and areas of the 3D view. Null while the map is up, and on a
     * page without `venue-3d-places-v1`.
     */
    val view3DPlaces: SeatLayerPickerVenuePlaces? = null,
    /**
     * The section whose rows are open, while the list of seats is up in two steps. Null
     * on the list of sections, and where both stand side by side.
     */
    val listSectionId: String? = null,
    /**
     * Where the way back from 3D leads, when it is not the map: `"list"` after a look
     * from a seat of the list.
     */
    val view3DReturnsTo: String? = null,
) {
    public val isVenue3D: Boolean get() = buyerView == "venue3d"

    /** Whether the seats are up as a list, over the map. */
    public val isList: Boolean get() = buyerView == SEAT_LIST_VIEW
    public val showsAllFloors: Boolean get() = floorMode == SEATLAYER_ALL_FLOORS
}

/** One immutable, revision-ordered native picker state from the renderer. */
public data class SeatLayerPickerSnapshot(
    val schema: String,
    val sessionId: String,
    val revision: Int,
    val event: SeatLayerPickerEventDetails,
    val branding: SeatLayerPickerBranding,
    val categories: List<SeatLayerPickerCategory>,
    val zones: List<SeatLayerPickerZone>,
    val sections: List<SeatLayerPickerSectionSummary>,
    val generalAdmissionAreas: List<SeatLayerPickerGeneralAdmissionArea>,
    val bestAvailableZones: List<SeatLayerPickerZone>,
    val map: SeatLayerPickerMapState,
    val selection: List<SeatLayerPickerSelectedSeat>,
    val selectionValidity: SelectionValidity?,
    val maxSelection: Int,
    val ticketCount: Int,
    val cartLines: List<SeatLayerPickerCartLine>,
    /**
     * True when [cartLines] carries seats the runtime's own cart did not.
     *
     * The count and the total are then this SDK's arithmetic, not the
     * runtime's, until the hold is replaced.
     */
    val cartCompletedFromSelection: Boolean = false,
    val cartTotal: Double,
    val currency: String,
    val hold: SeatLayerPickerHold,
    val accessConfigured: Boolean,
    val accessStatus: String,
    val accessReason: String?,
    val capabilities: Set<String>,
    /** Complete additive payload for diagnostics and future projections. */
    val raw: JsonElement,
    /** The whole suites that are chosen or held; empty on every other event. */
    val suites: List<SeatLayerPickerSuite> = emptyList(),
    /**
     * "1 suite · 12 guests", in the place of the ticket count.
     *
     * Null without a suite: the count is then [ticketCount], in your own words.
     */
    val cartCountText: String? = null,
    /**
     * The waiting line as of this snapshot, or null on an event without one.
     *
     * It changes without a snapshot, once a second during a countdown.
     * [SeatLayerPickerStateHolder.waitingLine] is always the latest.
     */
    val line: SeatLayerWaitingLine? = null,
    /**
     * The ticket offer that runs, or the next one, in the page's words; null
     * without one, and on a page without `ticket-offer-v1`.
     */
    val offer: SeatLayerTicketOffer? = null,
    /**
     * The seats an open seat card asks about together, or null where it asks about
     * one. They are in [selection], and in no cart yet.
     */
    val together: SeatLayerSeatsTogether? = null,
)

public data class SeatLayerSeatView(
    val seatId: String?,
    val title: String?,
    val caption: String?,
    val badge: String?,
    val real: Boolean,
    val generated: Boolean,
    val dragHint: String?,
)

/** Monotonic protocol-2 handshake timing without changing legacy [ReadyInfo]. */
public data class SeatLayerPickerReadyTiming(
    val timeToHelloMs: Long? = null,
    val timeToReadyMs: Long? = null,
    /** Complete additive ready payload for diagnostics and future projections. */
    val raw: JsonElement? = null,
)

public sealed interface SeatLayerPickerPhase {
    public data object Idle : SeatLayerPickerPhase
    public data object Loading : SeatLayerPickerPhase
    public data class Ready(
        val info: ReadyInfo,
        val timing: SeatLayerPickerReadyTiming = SeatLayerPickerReadyTiming(),
    ) : SeatLayerPickerPhase
    public data class Failed(val error: SeatLayerException) : SeatLayerPickerPhase
    public data object Destroyed : SeatLayerPickerPhase
}

/** Runtime behavior owned by the headless core rather than a visual toolkit. */
public data class SeatLayerPickerBehavior(
    val readOnly: Boolean = false,
    val confirmSelection: Boolean = true,
    val enableBestAvailable: Boolean = true,
    val enable3D: Boolean = true,
    val enableSeatView: Boolean = true,
    val holdTtlMillis: Int? = null,
    val initialHoldId: String? = null,
    val max3DSeats: Int? = null,
    val hideEventDetails: Boolean = false,
    val panelInitiallyCollapsed: Boolean = true,
    val refreshOnResume: Boolean = true,
    val announceHoldLapse: Boolean = true,
    val languages: List<String> = emptyList(),
    /** Your own prices from the first picture on; see [SeatLayerPickerController.setPricing]. */
    val pricing: SeatLayerHostPricing? = null,
    /** What the picker opens on. Where [enable3D] is off it is the map, or the list if you ask for it. */
    val initialBuyerView: SeatLayerInitialBuyerView = SeatLayerInitialBuyerView.Chart,
    /** How fingers move the 3D venue. */
    val touchNavigation3D: SeatLayer3DTouchNavigation = SeatLayer3DTouchNavigation.Map,
    /** Whether the 3D venue draws people in its standing areas. */
    val enable3DCrowd: Boolean = true,
    /**
     * Whether a press on a suite without a price raises
     * [SeatLayerPickerController.suiteRequest].
     *
     * Null leaves it to the layout; see
     * [SeatLayerPickerStateHolder.layoutAsksForSuites]. A read-only picker never asks.
     */
    val suiteRequests: Boolean? = null,
    /**
     * Whether the venue in 3D is made ready while the buyer looks at the map, so
     * that a press on 3D shows it at once.
     *
     * It begins a few seconds after the last touch on the map, never while seats
     * are held, and is let go after three minutes. The first time it downloads
     * about 330 kB, also for a buyer who never opens 3D; false waits for the
     * press, as a page without `prepare-3d-v1` always does.
     */
    val prepare3D: Boolean = true,
    /**
     * Whether a picker that opened in 3D goes back to the map on a device that
     * draws 3D too slowly: fewer than 8 pictures in each of the first 3 seconds
     * of movement.
     *
     * A buyer who chose a seat there, or pressed 3D, stays in it. A message says
     * that 3D is slow either way, once. Needs a page that names
     * `leave-slow-3d-v1`; an older one does nothing.
     */
    val leaveSlow3D: Boolean = false,
    /**
     * Whether the free seats left out of
     * [SeatLayerConfiguration.selectableObjects] show as unavailable.
     *
     * They look free otherwise, and a press on one does nothing. Needs a page
     * that names `unselectable-unavailable-v1`; an older one does nothing.
     */
    val unselectableAsUnavailable: Boolean = false,
    /**
     * From how many seats on a chart opens in 3D whose author left "Opens in" on
     * Automatic. Standing places are not counted. Null opens such a chart in the
     * map.
     *
     * It decides only while [initialBuyerView] is [SeatLayerInitialBuyerView.Chart].
     * Needs a page that names `first-view-by-size-v1`; an older one opens the map.
     */
    val open3DFromSeats: Int? = null,
    /**
     * Whether the Map | 3D | List control offers the list.
     *
     * False makes a picker with only the map and 3D, and
     * [SeatLayerInitialBuyerView.List] then opens the map.
     * [SeatLayerPickerController.setBuyerView] still opens the list, and the
     * control names it for as long as it is up.
     */
    val enableList: Boolean = true,
) {
    @Deprecated("Renamed to enable3D.", ReplaceWith("enable3D"))
    val enableVenue3D: Boolean get() = enable3D

    init {
        require(holdTtlMillis == null || holdTtlMillis > 0) {
            "holdTtlMillis must be positive"
        }
        require(initialHoldId == null || initialHoldId.isNotBlank()) {
            "initialHoldId must not be blank"
        }
        require(max3DSeats == null || max3DSeats > 0) {
            "max3DSeats must be positive"
        }
        require(languages.all(String::isNotBlank)) {
            "languages must contain non-blank values"
        }
    }
}

/** Immutable state exposed to custom Compose and View/XML applications. */
public data class SeatLayerPickerState(
    val phase: SeatLayerPickerPhase = SeatLayerPickerPhase.Idle,
    val snapshot: SeatLayerPickerSnapshot? = null,
    val seatView: SeatLayerSeatView? = null,
    val lastError: SeatLayerException? = null,
    val availabilityOutcome: SeatLayerPickerAvailabilityOutcome? = null,
    val holdLapse: SeatLayerPickerHoldLapse? = null,
    val presentation: SeatLayerPickerPresentationState = SeatLayerPickerPresentationState(),
    val bundleInfo: BundleInfo? = null,
) {
    public val isReady: Boolean get() = phase is SeatLayerPickerPhase.Ready
}
