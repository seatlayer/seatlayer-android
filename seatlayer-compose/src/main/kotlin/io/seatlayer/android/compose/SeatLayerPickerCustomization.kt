package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.time.Duration
import io.seatlayer.android.ReadyInfo
import io.seatlayer.android.SeatLayerChartLoad
import io.seatlayer.android.SeatLayerPickerHold
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayer3DTouchNavigation
import io.seatlayer.android.SeatLayerInitialBuyerView
import io.seatlayer.android.SeatLayerPickerBehavior
import io.seatlayer.android.SeatLayerPickerCheckoutHandoff
import io.seatlayer.android.SeatLayerPickerController
import io.seatlayer.android.SeatLayerPickerPresentationState
import io.seatlayer.android.SeatLayerPickerSeatConfidence
import io.seatlayer.android.SeatLayerPickerSectionSummary
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SelectionValidity
import io.seatlayer.android.SeatLayerPickerState
import io.seatlayer.android.SeatLayerPickerThemeMode

/**
 * `Adaptive` puts the prices and the cart in a panel beside the map where the picker is
 * wide enough, on a tablet. On a phone they stay under it, also when it is held sideways.
 */
public enum class SeatLayerPickerLayoutMode { Adaptive, Compact, Wide }

/**
 * Whether the cart stands beside the map. A phone held sideways is wide enough for that
 * and not tall enough: the shortest side of the device decides as well. All in dp.
 */
internal fun pickerLayoutIsWide(
    mode: SeatLayerPickerLayoutMode,
    width: Float,
    breakpoint: Float,
    shortestSide: Int,
): Boolean = when (mode) {
    SeatLayerPickerLayoutMode.Compact -> false
    SeatLayerPickerLayoutMode.Wide -> true
    SeatLayerPickerLayoutMode.Adaptive ->
        width >= breakpoint && shortestSide >= SeatLayerSizeTokens.TABLET_SHORTEST_SIDE
}

/**
 * Which pieces of native chrome the ready-made picker draws.
 *
 * The names are the ones every SeatLayer buyer SDK uses, so a team porting a
 * screen between platforms is reading the same switch. Each control also
 * remains a standalone public composable for hosts that build their own layout.
 */
@Immutable
public data class SeatLayerPickerChromeOptions(
    val showHeader: Boolean = true,
    val showPriceRail: Boolean = true,
    /**
     * The level button, which names the level the map shows and opens the list
     * of them all. It stands on the map wherever the strip does not.
     */
    val showFloorSelector: Boolean = true,
    /**
     * The strip with a chip for each level: in the side panel of a wide layout,
     * and on a phone's map where [showFloorStripOnPhone] asks for it.
     */
    val showFloorStrip: Boolean = true,
    val showMapControls: Boolean = true,
    /**
     * Back to the venue from a framed section. Null is off on a phone, where
     * the whole-venue disc in the map's own column already releases a section.
     */
    val showOverviewControl: Boolean? = null,
    /** The `+` disc. Null is on at both widths. */
    val showZoomControls: Boolean? = null,
    /** The whole-venue disc. Null is on at both widths. */
    val showZoomToFitControl: Boolean? = null,
    /**
     * The colourblind-safe disc. Null is off on a phone, where the choice lives
     * inside the accessibility sheet rather than in a corner of the map.
     */
    val showColorblindControl: Boolean? = null,
    val showViewModeControl: Boolean = true,
    val showAccessibilityControl: Boolean = true,
    val showTicketPanel: Boolean = true,
    val showConfirmCard: Boolean = true,
    val showVenue3DChrome: Boolean = true,
    val showSeatViewChrome: Boolean = true,
    val showHoldPill: Boolean = true,
    // Kept so an app that sets it still builds. The picker draws no SeatLayer
    // credit, whatever this says.
    val showAttribution: Boolean = true,
    /** The strip of levels at the top of a phone's map, in place of the level button. */
    val showFloorStripOnPhone: Boolean = false,
    /**
     * The list of sections in the side panel of a wide layout. A buyer with a
     * screen reader has it either way: it is how they reach a section.
     */
    val showSectionNavigator: Boolean = false,
) {
    @Deprecated("Renamed to showHeader.", ReplaceWith("showHeader"))
    val header: Boolean get() = showHeader

    @Deprecated("Renamed to showPriceRail.", ReplaceWith("showPriceRail"))
    val priceLegend: Boolean get() = showPriceRail

    @Deprecated("Renamed to showFloorSelector.", ReplaceWith("showFloorSelector"))
    val floorSelector: Boolean get() = showFloorSelector

    @Deprecated("Renamed to showFloorStrip.", ReplaceWith("showFloorStrip"))
    val floorStrip: Boolean get() = showFloorStrip

    @Deprecated("Renamed to showMapControls.", ReplaceWith("showMapControls"))
    val mapControls: Boolean get() = showMapControls

    @Deprecated("Renamed to showOverviewControl.", ReplaceWith("showOverviewControl"))
    val overview: Boolean get() = overviewControlFor(phone = false)

    @Deprecated("Renamed to showZoomControls.", ReplaceWith("showZoomControls"))
    val zoom: Boolean get() = zoomControlsFor(phone = false)

    @Deprecated("Renamed to showColorblindControl.", ReplaceWith("showColorblindControl"))
    val colorblind: Boolean get() = colorblindControlFor(phone = false)

    @Deprecated("Renamed to showViewModeControl.", ReplaceWith("showViewModeControl"))
    val map3D: Boolean get() = showViewModeControl

    @Deprecated(
        "Renamed to showAccessibilityControl.",
        ReplaceWith("showAccessibilityControl"),
    )
    val accessibility: Boolean get() = showAccessibilityControl

    @Deprecated("Renamed to showTicketPanel.", ReplaceWith("showTicketPanel"))
    val cartSheet: Boolean get() = showTicketPanel

    @Deprecated("Renamed to showConfirmCard.", ReplaceWith("showConfirmCard"))
    val confirmCard: Boolean get() = showConfirmCard

    @Deprecated("Renamed to showHoldPill.", ReplaceWith("showHoldPill"))
    val holdCountdown: Boolean get() = showHoldPill

    @Deprecated("Renamed to showAttribution.", ReplaceWith("showAttribution"))
    val attribution: Boolean get() = showAttribution

    /**
     * Whether the strip of levels is drawn at this width.
     *
     * A phone has the level button in its place, unless the strip is asked for
     * or the button is turned off.
     */
    public fun floorStripFor(phone: Boolean): Boolean =
        showFloorStrip && (!phone || showFloorStripOnPhone || !showFloorSelector)

    /** Whether the `+` disc is drawn at this width. */
    public fun zoomControlsFor(phone: Boolean): Boolean = showZoomControls ?: true

    /** Whether the whole-venue disc is drawn at this width. */
    public fun zoomToFitControlFor(phone: Boolean): Boolean = showZoomToFitControl ?: true

    /**
     * Whether the back-to-venue disc is drawn at this width.
     *
     * Off on a phone by default: the whole-venue disc at the foot of the map's
     * own column releases a framed section with the same press that fits the
     * chart, and a second control for one move reads as a puzzle.
     */
    public fun overviewControlFor(phone: Boolean): Boolean = showOverviewControl ?: !phone

    /**
     * Whether the colourblind-safe disc is drawn at this width.
     *
     * Off on a phone by default: it lives in the accessibility sheet, where the
     * rest of the display choices are, rather than alone in a map corner.
     */
    public fun colorblindControlFor(phone: Boolean): Boolean = showColorblindControl ?: !phone

    /**
     * The dock bar moved to [SeatLayerPickerOptions.showDockBar] and is off by
     * default on every width: the section it named is already on the map.
     */
    @Deprecated(
        "Moved to SeatLayerPickerOptions.showDockBar, default off.",
        ReplaceWith("SeatLayerPickerOptions().showDockBar"),
    )
    val dock: Boolean get() = false

    /**
     * The zoom-to-fit control is retired: the whole-venue control does the same
     * thing without going stale under a pinch.
     */
    @Deprecated("Retired; use the whole-venue control.", ReplaceWith("showOverviewControl"))
    val fit: Boolean get() = false
}

@Immutable
public data class SeatLayerPickerOptions(
    val layout: SeatLayerPickerLayoutMode = SeatLayerPickerLayoutMode.Adaptive,
    val chrome: SeatLayerPickerChromeOptions = SeatLayerPickerChromeOptions(),
    val readOnly: Boolean = false,
    val confirmSelection: Boolean = true,
    val enableBestAvailable: Boolean = true,
    val enable3D: Boolean = true,
    val enableSeatView: Boolean = true,
    /**
     * How long a hold this picker makes should last.
     *
     * Left unset, the server's own window applies and the SDK never names a
     * number: a countdown the SDK invents is a promise the server did not make.
     */
    val holdTtl: Duration? = null,
    val initialHoldId: String? = null,
    val max3DSeats: Int? = null,
    val hideEventDetails: Boolean = false,
    val panelInitiallyCollapsed: Boolean = true,
    val refreshOnResume: Boolean = true,
    val announceHoldLapse: Boolean = true,
    val haptics: Boolean = true,
    val languages: List<String> = emptyList(),
    /** The event's name, where the host would rather say it than the chart. */
    val eventName: String? = null,
    /** Whether a hold that is booked raises the booked overlay. */
    val showBookedOverlay: Boolean = true,
    /**
     * The dock bar naming the focused section. Null is off on every width: the
     * section it names is already on the map, under the buyer's thumb.
     */
    val showDockBar: Boolean? = null,
    /**
     * The card offering more time on a hold. Null is off on a phone, where the
     * header's own clock already carries the hold.
     */
    val showExtendHoldPrompt: Boolean? = null,
    /** Whether the seat card is drawn on glass over the map. */
    val seatCardGlass: Boolean = true,
    /** Whether a colourblind choice outlives the session on this device. */
    val persistColorblindPreference: Boolean = true,
    /** Whether the picker takes over the status and navigation bars. */
    val manageSystemOverlays: Boolean = true,
    val pricing: SeatLayerPickerPricing? = null,
    /**
     * What the picker opens on: the view the chart's author chose, the map, the
     * venue in 3D, or the list of seats.
     *
     * The buyer can always go to the map. A runtime without `first-view-v1` opens
     * on the map.
     */
    val initialBuyerView: SeatLayerInitialBuyerView = SeatLayerInitialBuyerView.Chart,
    /**
     * How fingers move the 3D venue. [SeatLayer3DTouchNavigation.Classic] keeps
     * the earlier gestures, with the button they need.
     */
    val touchNavigation3D: SeatLayer3DTouchNavigation = SeatLayer3DTouchNavigation.Map,
    /** Whether the 3D venue draws people in its standing areas. */
    val enable3DCrowd: Boolean = true,
    /**
     * Whether the buyer may ask the organizer for a suite that shows no price.
     *
     * An event can sell a suite on request (runtime capability `suite-ask-v1`).
     * With this on, a press on one raises `SeatLayerPickerController.suiteRequest`
     * and the picker shows [SeatLayerSuiteRequestCard] with a form behind its
     * button. With this off, such a press does nothing.
     *
     * Null is on in the ready-made picker while its
     * [SeatLayerPickerChromeOptions.showConfirmCard] is on, and off in a layout
     * of your own: place the card there and pass true. A read-only picker never
     * asks. The page reads this when it opens.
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
    /** What the seat card shows, and your own words on it. */
    val seatCard: SeatLayerSeatCardOptions = SeatLayerSeatCardOptions(),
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
     * [io.seatlayer.android.SeatLayerConfiguration.selectableObjects] show as unavailable.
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
     * It decides only while [initialBuyerView] is [io.seatlayer.android.SeatLayerInitialBuyerView.Chart].
     * Needs a page that names `first-view-by-size-v1`; an older one opens the map.
     */
    val open3DFromSeats: Int? = null,
    /**
     * Whether the Map | 3D | List control offers the list.
     *
     * False makes a picker with only the map and 3D, and
     * [io.seatlayer.android.SeatLayerInitialBuyerView.List] then opens the map.
     * [io.seatlayer.android.SeatLayerPickerController.setBuyerView] still opens the list, and the
     * control names it for as long as it is up.
     */
    val enableList: Boolean = true,
) {
    @Deprecated("Renamed to enable3D.", ReplaceWith("enable3D"))
    val enableVenue3D: Boolean get() = enable3D

    @Deprecated("Renamed to holdTtl, which takes a Duration.", ReplaceWith("holdTtl"))
    val holdTtlMillis: Int? get() = holdTtl?.inWholeMilliseconds?.toInt()

    /** Resolves [suiteRequests] for the ready-made picker, or for a layout of your own. */
    public fun suiteRequestsFor(readyMadeLayout: Boolean): Boolean =
        !readOnly && (suiteRequests ?: (readyMadeLayout && chrome.showConfirmCard))

    internal fun behavior(): SeatLayerPickerBehavior = SeatLayerPickerBehavior(
        readOnly = readOnly,
        confirmSelection = confirmSelection,
        enableBestAvailable = enableBestAvailable,
        enable3D = enable3D,
        enableSeatView = enableSeatView,
        holdTtlMillis = holdTtl?.inWholeMilliseconds?.toInt(),
        initialHoldId = initialHoldId,
        max3DSeats = max3DSeats,
        hideEventDetails = hideEventDetails,
        panelInitiallyCollapsed = panelInitiallyCollapsed,
        refreshOnResume = refreshOnResume,
        announceHoldLapse = announceHoldLapse,
        languages = languages,
        pricing = pricing?.forPage(),
        initialBuyerView = initialBuyerView,
        touchNavigation3D = touchNavigation3D,
        enable3DCrowd = enable3DCrowd,
        suiteRequests = suiteRequests,
        prepare3D = prepare3D,
        leaveSlow3D = leaveSlow3D,
        unselectableAsUnavailable = unselectableAsUnavailable,
        open3DFromSeats = open3DFromSeats,
        enableList = enableList,
    )
}

/** Visual-only defaults. Geometry cannot reduce interactive targets below 48dp. */
@Immutable
public data class SeatLayerPickerPartStyle(
    val containerColor: Color? = null,
    val contentColor: Color? = null,
    val cornerRadius: Dp? = null,
    val elevation: Dp? = null,
    val horizontalPadding: Dp? = null,
    val verticalPadding: Dp? = null,
)

@Immutable
public data class SeatLayerPickerStyles(
    /**
     * The wash drawn over the map while a card is up.
     *
     * Null takes the design source's own confirm scrim over the theme's
     * background, which is what keeps the wash in step with a rebranded
     * picker; a host that names a colour here owns it outright.
     */
    val scrimColor: Color? = null,
    val buttonRadius: Dp = SeatLayerRadiusTokens.BUTTON.dp,
    val cardRadius: Dp = SeatLayerRadiusTokens.CARD.dp,
    val sheetRadius: Dp = SeatLayerRadiusTokens.SHEET.dp,
    val horizontalGutter: Dp = SeatLayerSizeTokens.CONFIRM_CARD_GUTTER.dp,
    val panelWidth: Dp = SeatLayerSizeTokens.WIDE_PANEL_WIDTH.dp,
    val wideBreakpoint: Dp = SeatLayerSizeTokens.WIDE_BREAKPOINT.dp,
    val parts: Map<SeatLayerPickerPart, SeatLayerPickerPartStyle> = emptyMap(),
) {
    public operator fun get(part: SeatLayerPickerPart): SeatLayerPickerPartStyle =
        parts[part] ?: SeatLayerPickerPartStyle()
}

/**
 * Host callbacks the picker raises.
 *
 * The names match every SeatLayer buyer SDK, so the whole shared surface is
 * declared here at once. Every one of them is raised by this SDK's own chrome:
 * a callback that is declared and never invoked is a promise a host wires an
 * integration against and then never hears from.
 */
public data class SeatLayerPickerCallbacks(
    val onCheckout: suspend (SeatLayerPickerCheckoutHandoff) -> Unit = {},
    val onClose: () -> Unit = {},
    val onError: (SeatLayerException) -> Unit = {},
    val onReady: (ReadyInfo) -> Unit = {},
    val onSnapshot: (SeatLayerPickerSnapshot) -> Unit = {},
    val onSelectionChanged: (List<SeatLayerPickerSelectedSeat>) -> Unit = {},
    val onHoldChanged: (SeatLayerPickerHold) -> Unit = {},
    val onChartLoad: (SeatLayerChartLoad) -> Unit = {},
    val onSelectionValidityChanged: (SelectionValidity?) -> Unit = {},
    val onHoldExpired: () -> Unit = {},
    /**
     * The hold the host took to checkout is booked. Comes once per hold, after
     * `SeatLayerPickerController.markBooked`. Take a sale from your own server,
     * never from here.
     */
    val onBooked: (SeatLayerPickerCheckoutHandoff) -> Unit = {},
    val onAccessExpired: () -> Unit = {},
    val onAccessUnavailable: (String?) -> Unit = {},
    val onSelectedObjectUnavailable: (List<String>) -> Unit = {},
    val onThemeResolved: (SeatLayerPickerTheme) -> Unit = {},
    val onSectionFocused: (SeatLayerPickerSectionSummary?) -> Unit = {},
    /**
     * A seat is in the cart, in the ticket type chosen on its card. Several seats added
     * together come one after the other, the one the buyer has pressed first.
     */
    val onSeatSelected: (SeatLayerPickerSelectedSeat) -> Unit = {},
    val onSeatRemoved: (SeatLayerPickerSelectedSeat) -> Unit = {},
    val onSeatViewOpened: (String) -> Unit = {},
    /**
     * The buyer asked how a modelled view was produced.
     *
     * Null on purpose rather than an empty lambda: the card offers the passport
     * as a control ONLY where a host can act on it, and a chip that opens
     * nothing is worse than the sentence it replaced.
     */
    val onSeatConfidence: ((SeatLayerPickerSeatConfidence) -> Unit)? = null,
    val onContinue: () -> Unit = {},
)

public enum class SeatLayerPickerPart {
    Header,
    Legend,
    FloorSelector,
    FloorStrip,
    SectionNavigator,
    DockBar,
    AccessibilityFilters,
    Map,
    MapControls,
    BestAvailable,
    SeatConfirmation,
    ConfirmCard,
    GeneralAdmissionPrompt,
    TablePrompt,
    CartList,
    CartSheet,
    Venue3D,
    SeatViewChrome,
    HoldCountdown,
    HoldLapse,
    ActionError,
    CheckoutBar,
    Loading,
    Error,
    Empty,
    /** The card of a suite without a price. Unstyled, it takes the look of [ConfirmCard]. */
    SuiteRequest,

    /** Why the map is closed to this buyer: a lapsed or revoked access, or paused sales. */
    AccessPanel,

    /** The thank-you once the hold that went to checkout is booked. */
    BookedOverlay,

    /** The short messages on the map, such as the one after a ticket was removed. */
    Toast,
}

@Immutable
public data class SeatLayerPickerPartContext(
    val part: SeatLayerPickerPart,
    val state: SeatLayerPickerState,
    val snapshot: SeatLayerPickerSnapshot?,
    val presentation: SeatLayerPickerPresentationState,
    val controller: SeatLayerPickerController,
    val themeMode: SeatLayerPickerThemeMode,
    val theme: SeatLayerPickerTheme,
    val strings: SeatLayerPickerStrings,
    val options: SeatLayerPickerOptions,
    val styles: SeatLayerPickerStyles,
    val style: SeatLayerPickerPartStyle,
)

public typealias SeatLayerPickerPartBuilder =
    @Composable (SeatLayerPickerPartContext, @Composable () -> Unit) -> Unit

/**
 * Whole-part replacement points of the ready-made picker.
 *
 * A builder gets the ready-made part as its second argument: call it to wrap
 * that part, leave it out to replace it, and draw nothing to remove it. Each
 * works on a phone and in the wide layout, except where it says otherwise.
 *
 * A builder whose part comes and goes is called only while there is something to
 * show, but these are called at other times too: [holdCountdown], [venue3D],
 * [seatViewChrome], [generalAdmissionPrompt] and [tablePrompt]. Read the context's
 * state in them, and draw nothing where it has nothing for them.
 */
@Immutable
public data class SeatLayerPickerBuilders(
    val header: SeatLayerPickerPartBuilder? = null,
    /** The prices: chips over a phone's map, a list in the wide layout's side panel. */
    val legend: SeatLayerPickerPartBuilder? = null,
    /**
     * The level button on the map. The wide layout has it in 3D, beside a
     * [floorStrip] of your own, and with
     * [SeatLayerPickerChromeOptions.showFloorStrip] off.
     */
    val floorSelector: SeatLayerPickerPartBuilder? = null,
    /** The strip of levels. One of your own is drawn on a phone too. */
    val floorStrip: SeatLayerPickerPartBuilder? = null,
    /** The list of sections. Only the wide layout has one. */
    val sectionNavigator: SeatLayerPickerPartBuilder? = null,
    /** The bar that [SeatLayerPickerOptions.showDockBar] asks for. Only a phone has one. */
    val dockBar: SeatLayerPickerPartBuilder? = null,
    /**
     * The accessibility button in the map's column of buttons. Where [mapControls]
     * is yours, the wide layout has it in the side panel, and a phone has none.
     */
    val accessibilityFilters: SeatLayerPickerPartBuilder? = null,
    val map: SeatLayerPickerPartBuilder? = null,
    val mapControls: SeatLayerPickerPartBuilder? = null,
    val bestAvailable: SeatLayerPickerPartBuilder? = null,
    /** The seat card of the wide layout. A phone has [confirmCard]. */
    val seatConfirmation: SeatLayerPickerPartBuilder? = null,
    /** The seat card of a phone. The wide layout has [seatConfirmation]. */
    val confirmCard: SeatLayerPickerPartBuilder? = null,
    val generalAdmissionPrompt: SeatLayerPickerPartBuilder? = null,
    val tablePrompt: SeatLayerPickerPartBuilder? = null,
    val cartList: SeatLayerPickerPartBuilder? = null,
    /** A phone's whole cart. The wide layout has a side panel, whose parts are replaced one by one. */
    val cartSheet: SeatLayerPickerPartBuilder? = null,
    val venue3D: SeatLayerPickerPartBuilder? = null,
    val seatViewChrome: SeatLayerPickerPartBuilder? = null,
    val holdCountdown: SeatLayerPickerPartBuilder? = null,
    /**
     * The notice that a hold ran out, over the checkout button.
     *
     * Offer the seats back with `SeatLayerPickerController.reselectLapsedSeats`,
     * and take the notice down with `dismissHoldLapse`.
     */
    val holdLapse: SeatLayerPickerPartBuilder? = null,
    /**
     * What a refused action says, over the checkout button. Take it down with
     * `SeatLayerPickerController.dismissError`.
     */
    val actionError: SeatLayerPickerPartBuilder? = null,
    /**
     * The checkout button. In the wide layout it is the whole foot of the side
     * panel: the total, the button, and [holdLapse] and [actionError] over them.
     */
    val checkoutBar: SeatLayerPickerPartBuilder? = null,
    val loading: SeatLayerPickerPartBuilder? = null,
    /** The map did not load. `SeatLayerPickerController.retry` loads it again. */
    val error: SeatLayerPickerPartBuilder? = null,
    val empty: SeatLayerPickerPartBuilder? = null,
    /**
     * The card of a suite that buyers ask the organizer for.
     *
     * Read `SeatLayerPickerController.suiteRequest`, send the answers with
     * `sendSuiteRequest` and take it down with `dismissSuiteRequest`.
     */
    val suiteRequest: SeatLayerPickerPartBuilder? = null,
    /**
     * The panel that says why the map is closed to this buyer.
     *
     * `SeatLayerPickerSnapshot.accessReason` has the reason. Offer
     * `SeatLayerPickerController.refreshAccess`, or `retry` where sales are paused
     * or the refresh failed.
     */
    val accessPanel: SeatLayerPickerPartBuilder? = null,
    /**
     * The thank-you after a completed sale.
     *
     * Read `SeatLayerPickerController.bookedHandoff`, and give the map back with
     * `dismissBookedOverlay`.
     */
    val bookedOverlay: SeatLayerPickerPartBuilder? = null,
    /**
     * The short messages on the map. Wrap or remove them: the text itself is not
     * handed over. Removed, they are not said to a screen reader either.
     */
    val toast: SeatLayerPickerPartBuilder? = null,
) {
    internal operator fun get(part: SeatLayerPickerPart): SeatLayerPickerPartBuilder? =
        when (part) {
            SeatLayerPickerPart.Header -> header
            SeatLayerPickerPart.Legend -> legend
            SeatLayerPickerPart.FloorSelector -> floorSelector
            SeatLayerPickerPart.FloorStrip -> floorStrip
            SeatLayerPickerPart.SectionNavigator -> sectionNavigator
            SeatLayerPickerPart.DockBar -> dockBar
            SeatLayerPickerPart.AccessibilityFilters -> accessibilityFilters
            SeatLayerPickerPart.Map -> map
            SeatLayerPickerPart.MapControls -> mapControls
            SeatLayerPickerPart.BestAvailable -> bestAvailable
            SeatLayerPickerPart.SeatConfirmation -> seatConfirmation
            SeatLayerPickerPart.ConfirmCard -> confirmCard
            SeatLayerPickerPart.GeneralAdmissionPrompt -> generalAdmissionPrompt
            SeatLayerPickerPart.TablePrompt -> tablePrompt
            SeatLayerPickerPart.CartList -> cartList
            SeatLayerPickerPart.CartSheet -> cartSheet
            SeatLayerPickerPart.Venue3D -> venue3D
            SeatLayerPickerPart.SeatViewChrome -> seatViewChrome
            SeatLayerPickerPart.HoldCountdown -> holdCountdown
            SeatLayerPickerPart.HoldLapse -> holdLapse
            SeatLayerPickerPart.ActionError -> actionError
            SeatLayerPickerPart.CheckoutBar -> checkoutBar
            SeatLayerPickerPart.Loading -> loading
            SeatLayerPickerPart.Error -> error
            SeatLayerPickerPart.Empty -> empty
            SeatLayerPickerPart.SuiteRequest -> suiteRequest
            SeatLayerPickerPart.AccessPanel -> accessPanel
            SeatLayerPickerPart.BookedOverlay -> bookedOverlay
            SeatLayerPickerPart.Toast -> toast
        }
}
