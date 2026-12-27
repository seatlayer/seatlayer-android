# Native Android picker

SeatLayer Android `1.0.0` ships two aligned artifacts with one
release version:

- `seatlayer-android` contains the hardened map host, protocol-1 raw API, and
  protocol-2 headless picker state/controller.
- `seatlayer-android-compose` adds the ready-made adaptive picker, every
  reusable native component, per-part styling and replacement builders, plus a
  `ComposeView`-backed host for View/XML applications.

The venue map remains renderer-owned. Header, legend, navigation, filters,
confirmation, quantities, cart, checkout, loading/error/empty states, 3D
controls, seat-view chrome, hold recovery, and back behavior are native Android
UI. A custom integration can use the same state and controller without using
the default composition.

## Native ownership and integration paths

“Native picker” describes the buyer journey, not a replacement venue renderer.
SeatLayer deliberately divides ownership at the boundary where each side has
the strongest information:

| Native Android UI owns | Hosted SeatLayer renderer owns |
| --- | --- |
| Header, event identity, filters, floors, sections, confirmation, tiers, quantities, cart, hold UI, checkout, errors, test disclosure | Seats, labels, section shells, authoritative map focus, venue camera, real 3D scene, panorama photograph |
| Compact/wide layout, Compose/View hierarchy, TalkBack, 48dp targets, Android Back, safe areas, IME and cutout behavior | Chart pan/pinch, seat hit testing, panorama drag, 3D gestures, authoritative inventory projection |
| Theme and strings around the map; capability-gated controls over it | Runtime-authored categories, accessibility groups, tiers, immersive metadata and capability advertisement |

The renderer suppresses duplicate web chrome in protocol 2. A ready picker
therefore has one confirmation surface, one cart, one test badge, and one
checkout action, while the actual venue pixels remain consistent with the Web,
Flutter, React Native, and iOS SDKs.

The public entry points form a customization ladder:

| Path | Entry point | Host owns | SDK still owns |
| --- | --- | --- | --- |
| Ready Compose | `SeatLayerPicker` | Configuration and callbacks | Complete adaptive buyer flow |
| Branded/part-replaced Compose | `SeatLayerPicker` plus theme/styles/strings/options/builders | Visual identity or chosen parts | Layout, semantic state, holds and lifecycle |
| Custom Compose | `SeatLayerPickerScope` plus public components | Entire hierarchy | State holder, controller, map and checkout contract |
| Ready View/XML | `SeatLayerPickerView` | Existing View screen | Exact ready-made Compose tree |
| Custom Views/headless | `SeatLayerPickerStateHolder` plus `SeatLayerPickerMapView` | Entire View hierarchy | Protocol-2 state, commands and renderer |
| Existing raw map | `SeatLayerView` | All buyer UI and orchestration | Frozen protocol-1 map API |

## Install

Add the aligned `1.0.0` artifacts:

```kotlin
dependencies {
    implementation("io.seatlayer:seatlayer-android:1.0.0")
    implementation("io.seatlayer:seatlayer-android-compose:1.0.0")
}
```

The Compose artifact strictly aligns its core dependency to the same version.
Raw-only applications can keep only `seatlayer-android` and do not inherit a
Compose dependency.

Requirements are API 24+, JDK 17 for builds, and an Android System WebView that
supports AndroidX WebKit message listeners and document-start JavaScript.
For predictive-back animation on Android 15 and lower, set
`android:enableOnBackInvokedCallback="true"` on the picker activity (or its
application); Android 16 enables it by default for apps targeting API 36.

## Ready-made Compose picker

```kotlin
setContent {
    SeatLayerPicker(
        configuration = SeatLayerConfiguration(
            event = "ev_your_event_key",
            publicKey = "pk_test_your_key",
            currency = "USD",
            maxSelection = 6,
        ),
        modifier = Modifier.fillMaxSize(),
        themeMode = SeatLayerPickerThemeMode.Auto,
        onCheckout = { handoff ->
            checkoutBackend.start(
                holdId = handoff.holdId,
                total = handoff.total,
                currency = handoff.currency,
            )
        },
        onError = ::reportPickerError,
        onClose = ::finish,
    )
}
```

`SeatLayerPicker` supplies adaptive compact/wide layouts, lifecycle refresh,
hardware and predictive back, haptics, viewport insets, test-event disclosure,
and orderly hold-aware shutdown. Keep it in a
non-scrolling container with a definite size.

Register `https://cdn.seatlayer.io` as an allowed origin for the publishable key
used by public inventory. For private inventory, omit `publicKey` and provide a
renewable buyer-access provider from a trusted backend.

Android capability-gates the additive `picker.closeSeatView` command. When a
runtime advertises it, hardware/predictive Back closes panorama without changing
selection or the 3D target. Where a runtime exposes only its own close control,
native Back sends no unsupported command and does not claim to close panorama
there. Runtime rollout and live Back validation remain release gates.

Checkout transfers an opaque `SeatLayerPickerCheckoutHandoff` to the host.
Booking and price verification stay on your trusted server. If the host cannot
open checkout, throw from `onCheckout`; the picker rejects that exact handoff
and retains ownership safely.

## Configure behavior and chrome

```kotlin
SeatLayerPicker(
    configuration = configuration,
    options = SeatLayerPickerOptions(
        layout = SeatLayerPickerLayoutMode.Adaptive,
        confirmSelection = true,
        enableBestAvailable = true,
        enable3D = true,
        enableSeatView = true,
        holdTtl = 10.minutes, // kotlin.time.Duration.Companion.minutes
        panelInitiallyCollapsed = true,
        eventName = "Symphony No. 5",
        chrome = SeatLayerPickerChromeOptions(
            showHeader = true,
            showPriceRail = true,
            showFloorSelector = true,
            showAccessibilityControl = true,
            showTicketPanel = true,
        ),
    ),
    onClose = onClose,
)
```

Unsupported optional capabilities remain hidden. Capabilities enabled in
`SeatLayerPickerOptions` are negotiated before ready, so an incompatible
runtime fails clearly instead of showing controls that cannot work.

### Option and callback reference

| `SeatLayerPickerOptions` | Behavior |
| --- | --- |
| `layout` | Adaptive, forced compact, or forced wide native composition |
| `chrome` | Visibility for header, legend, floor UI, map controls, cart, dock, confirmation and hold surfaces |
| `readOnly` | Refuses inventory mutation in native controller and renderer |
| `confirmSelection` | Keeps reserved seats pending until native confirmation |
| `enableBestAvailable` | Negotiates and exposes the Best Available flow |
| `enable3D` / `enableSeatView` | Negotiates and exposes supported immersive experiences |
| `initialBuyerView` | What the picker opens on: the view the chart's author chose (`Chart`, the default), `Map` or `Venue3D`. Needs `first-view-v1`; not sent with `enable3D = false` |
| `suiteRequests` | Whether a press on a suite that shows no price opens a card and a form to ask the organizer for it. Unset is on in the ready-made picker while `showConfirmCard` is on, and off in a layout of your own. Needs `suite-ask-v1`; a read-only picker never asks |
| `touchNavigation3D` | How fingers move the 3D venue. `Map`, the default: one finger moves it, a pinch zooms, a two-finger twist turns it and a two-finger drag tilts it. `Classic` keeps the earlier gestures: one finger turns it until the buyer presses the move button |
| `enable3DCrowd` | Whether the 3D venue draws people in its standing areas. On by default |
| `prepare3D` | Whether 3D is made ready while the buyer looks at the map, so that a press on 3D shows it at once. On by default. It downloads about 330 kB the first time, also for a buyer who never opens 3D. Needs `prepare-3d-v1` |
| `open3DFromSeats` | From how many seats on a chart opens in 3D whose author left "Opens in" on Automatic, standing places not counted. Unset opens such a chart in the map. It decides only while `initialBuyerView` is `Chart`. Needs `first-view-by-size-v1` |
| `leaveSlow3D` | Whether a picker that opened in 3D goes back to the map on a device that draws 3D too slowly. A buyer who chose a seat there, or pressed 3D, stays; a message says that 3D is slow either way, once. Off by default. Needs `leave-slow-3d-v1` |
| `unselectableAsUnavailable` | Whether the free seats left out of the configuration's `selectableObjects` show as unavailable, on the map, in 3D and in the list. They look free otherwise, and a press on one does nothing. Off by default. Needs `unselectable-unavailable-v1` |
| `holdTtl` | Requested picker-owned hold duration as a `Duration`. Left unset, the server's own window applies and the SDK never names a number |
| `initialHoldId` | Restores an opaque host-owned hold into a new session |
| `max3DSeats` | Caps the selected-seat set offered to venue 3D |
| `hideEventDetails` | Suppresses duplicate host-provided event details in picker chrome |
| `panelInitiallyCollapsed` | Chooses the compact cart sheet's initial state |
| `refreshOnResume` | Requests availability/hold reconciliation on foreground |
| `announceHoldLapse` | Controls native lapse notice; expiry callbacks/state still update |
| `haptics` | Enables semantic Android haptic cues |
| `languages` | Advertises the host's preferred language sequence to the runtime |
| `eventName` | The event's name, where the host would rather say it than the chart |
| `showBookedOverlay` | Whether a hold that is booked raises the booked overlay |
| `showDockBar` | The section dock bar. Unset is off on every width |
| `showExtendHoldPrompt` | The card offering more time on a hold. Unset is off on a phone |
| `seatCard` | What the seat card shows, and your own words on it: `SeatLayerSeatCardOptions`. See [The seat card](#the-seat-card) |
| `seatCardGlass` | Whether the map goes behind glass while a seat card asks, clear around the seat. On by default |
| `persistColorblindPreference` | Whether a colourblind choice outlives the session on this device |
| `manageSystemOverlays` | Whether the picker takes over the status and navigation bars |
| `pricing` | Your own prices per category, tier and single seat, and the money formatter. The prices need `host-pricing-v1`; a changed value is sent to the open page |

`SeatLayerPickerChromeOptions` independently controls `showHeader`,
`showPriceRail`, `showFloorSelector`, `showFloorStrip`, `showMapControls`,
`showOverviewControl`, `showZoomControls`, `showColorblindControl`,
`showViewModeControl`, `showAccessibilityControl`, `showTicketPanel`,
`showConfirmCard`, `showVenue3DChrome`, `showSeatViewChrome`, `showHoldPill`,
`showFloorStripOnPhone` and `showSectionNavigator`. All but the last two are the
names every SeatLayer buyer SDK uses. Hiding a stock surface does not disable the
underlying controller capability for a custom host.

A venue with two or more levels has one control for them. A phone has the level
button in the map's lower corner, and a wide layout the strip in its side panel:

| Option | Phone | Wide layout |
| --- | --- | --- |
| Defaults | level button | strip in the side panel |
| `showFloorStripOnPhone = true` | strip on the map | strip in the side panel |
| `showFloorStrip = false` | level button | level button on the map |
| `showFloorSelector = false` | strip on the map | strip in the side panel |

The side panel of a wide layout lists the sections only with
`showSectionNavigator = true`, with your own `sectionNavigator` builder, or for a
buyer with a screen reader.

In 3D both widths have the level button, and it lists the zones too. See
[Levels and zones in 3D](#levels-and-zones-in-3d).

Your own `floorStrip` builder is drawn on every width, and the level button stays
on the map with it.

The picker draws no "Powered by SeatLayer" line, on any plan.

| `SeatLayerPickerCallbacks` | Delivered value |
| --- | --- |
| `onReady` | Negotiated `ReadyInfo` after protocol-2 readiness |
| `onSnapshot` | Every accepted, monotonic `SeatLayerPickerSnapshot` |
| `onSelectionChanged` | Typed selected seats after authoritative mutation |
| `onHoldChanged` | Hold status, server expiry, and owner without the hold id |
| `onChartLoad` | Optional runtime-authored local chart-load trace |
| `onCheckout` | One opaque `SeatLayerPickerCheckoutHandoff` |
| `onError` | Typed bridge, runtime, access, validation, or host-callback error |
| `onClose` | Host dismissal after orderly picker close |

| `onContinue` | The same handoff, once `onCheckout` has taken it without an error |
| `onAccessExpired` | `BuyerAccessExpiredEvent`: the reason, and `refreshed` where the page has a new access already |
| `onAccessUnavailable` | `BuyerAccessUnavailableEvent`: the reason, the server's status, and `retryable` |
| `onSelectedObjectUnavailable` | `SelectedObjectUnavailableEvent`: the labels that went to someone else, and why |
| `onSeatViewOpened` | The seat whose view the buyer opened, or that they went to look around in 3D |

`SeatLayerPickerCallbacks` has the rest of the callbacks that every SeatLayer SDK
has: `onSelectionValidityChanged`, `onHoldExpired`, `onBooked`, `onThemeResolved`,
`onSectionFocused`, `onSeatSelected`, `onSeatRemoved` and `onSeatConfidence`. Each
does nothing until you set it.

## Theme, localized copy, and per-part styles

The picker follows light/dark system appearance by default and applies event
branding when the host does not supply an explicit theme. Branding is the accent, the
ink on it and the corner radius. The ground, its words and its lines are those of the
light or dark side, also for a chart that was drawn on another ground.

```kotlin
val styles = SeatLayerPickerStyles(
    cardRadius = 20.dp,
    panelWidth = 400.dp,
    parts = mapOf(
        SeatLayerPickerPart.Header to SeatLayerPickerPartStyle(
            containerColor = Color(0xFF101828),
            contentColor = Color.White,
            elevation = 0.dp,
        ),
        SeatLayerPickerPart.CheckoutBar to SeatLayerPickerPartStyle(
            cornerRadius = 18.dp,
            horizontalPadding = 20.dp,
        ),
    ),
)

SeatLayerPicker(
    configuration = configuration,
    strings = SeatLayerPickerStrings.localized(
        languageTag = "fr-CA",
        overrides = mapOf("continueWord" to "Passer au paiement"),
    ),
    styles = styles,
    onClose = onClose,
)
```

The source-locked catalogue contains 43 locale dictionaries. Resolution tries
the exact BCP-47 tag, then the base language, then English. App overrides win.
Supplemental Android-only copy that is absent from a locale dictionary falls
back to its typed English value.

The default colors, radii, spacing, elevations, type sizes, motion durations,
haptic decisions, breakpoints, and minimum targets come from `Design/tokens.json`.
`node tool/generate-picker-tokens.mjs` generates the `*.g.kt` token objects, and
the release gate re-runs it in `--check` mode and rejects drift between them. Theme roles also include a paired
`SeatLayerPickerMapTheme`, so live light/dark or brand changes repaint native
chrome and renderer-owned map roles together without recreating the session.

`SeatLayerPickerPartStyle` can override container/content color, corner radius,
elevation, and horizontal/vertical padding for one part. Visual customization
cannot reduce semantic interaction targets below 48dp or remove required
TalkBack state.

## Replace individual parts

`SeatLayerPickerBuilders` has one independent replacement point for each of the
29 canonical parts. A builder receives current state, snapshot, presentation,
controller, resolved theme, strings, options, and the part style. Calling
`defaultContent()` decorates the stock component; omitting it replaces that
part, and a builder that draws nothing removes it.

```kotlin
val builders = SeatLayerPickerBuilders(
    header = { context, defaultContent ->
        Surface(color = context.theme.surface) {
            Column {
                MyCheckoutProgress()
                defaultContent()
            }
        }
    },
    empty = { context, _ ->
        MyEmptyVenue(
            eventName = context.snapshot?.event?.name,
            onClose = onClose,
        )
    },
)

SeatLayerPicker(
    configuration = configuration,
    builders = builders,
    onClose = onClose,
)
```

Test-event disclosure is intentionally outside the replacement catalogue in the
ready-made tree.

### All 29 replacement parts

The enum, builder property, stock implementation, state and style slot stay
one-to-one. This table is also the custom-host checklist. A part is in both
layouts unless the last column says otherwise:

| `SeatLayerPickerPart` | Builder property | Stock public implementation | Where it is drawn |
| --- | --- | --- | --- |
| `Header` | `header` | `SeatLayerPickerHeader` | On top of both layouts |
| `Legend` | `legend` | `SeatLayerPriceLegend` | Phone: chips on the map. Wide: the list in the side panel |
| `FloorSelector` | `floorSelector` | `SeatLayerPickerFloorSelector` | On the map of a venue with levels. Wide: in 3D, beside a `floorStrip` of your own, and with `showFloorStrip = false` |
| `FloorStrip` | `floorStrip` | `SeatLayerFloorStrip` | Wide: in the side panel. Phone: with `showFloorStripOnPhone = true`, or when it is your own |
| `SectionNavigator` | `sectionNavigator` | `SeatLayerPickerSectionNavigator` | **Wide layout only**, in the side panel |
| `DockBar` | `dockBar` | `SeatLayerDockBar` | **Phone only**, with `showDockBar = true` |
| `AccessibilityFilters` | `accessibilityFilters` | `SeatLayerPickerAccessibilityFilters` | In the map's column of buttons. With `mapControls` of your own: in the side panel, and nowhere on a phone |
| `Map` | `map` | `SeatLayerPickerMap` | Both |
| `MapControls` | `mapControls` | `SeatLayerPickerMapControls` / `SeatLayerPickerZoomInButton` / `SeatLayerPickerZoomOutButton` | On the map |
| `BestAvailable` | `bestAvailable` | `SeatLayerBestSeatsForm` | Phone: in the open cart sheet. Wide: in the side panel |
| `SeatConfirmation` | `seatConfirmation` | `SeatLayerPickerSeatConfirmation`, tier selector and tier choices | **Wide layout only**, on the map |
| `ConfirmCard` | `confirmCard` | `SeatLayerConfirmCard` | **Phone only**, on the map |
| `GeneralAdmissionPrompt` | `generalAdmissionPrompt` | `SeatLayerPickerGeneralAdmissionPrompt` | Both, where the card of a seat stands |
| `TablePrompt` | `tablePrompt` | `SeatLayerPickerTablePrompt` | Both, where the card of a seat stands. The ready-made seat card asks for the guests of a table itself; this is for a card of your own |
| `CartList` | `cartList` | `SeatLayerPickerCartList` | Phone: in the open cart sheet. Wide: in the side panel |
| `CartSheet` | `cartSheet` | `SeatLayerPickerCartSheet` | **Phone only**: the whole cart |
| `Venue3D` | `venue3D` | `SeatLayerVenue3D` | Over the 3D venue |
| `SeatViewChrome` | `seatViewChrome` | `SeatLayerSeatViewChrome` | Over the view from a seat |
| `HoldCountdown` | `holdCountdown` | `SeatLayerPickerHoldCountdown` | In the header |
| `HoldLapse` | `holdLapse` | `SeatLayerHoldLapseNotice` | Over the checkout button, when a hold ran out |
| `ActionError` | `actionError` | `SeatLayerPickerActionError` | Over the checkout button, when an action was refused |
| `CheckoutBar` | `checkoutBar` | `SeatLayerPickerCheckoutBar` / `SeatLayerBookButton` | Phone: the button under the cart. Wide: the whole foot of the side panel, with the total and with `holdLapse` and `actionError` |
| `Loading` | `loading` | `SeatLayerPickerLoadingView` | Over the map |
| `Error` | `error` | `SeatLayerPickerErrorView` | Over the map |
| `Empty` | `empty` | `SeatLayerPickerEmptyView` | Over the map |
| `SuiteRequest` | `suiteRequest` | `SeatLayerSuiteRequestCard` | Over the picker, for a suite without a price |
| `AccessPanel` | `accessPanel` | `SeatLayerPickerAccessPanel` | Over the map, while this buyer may not see the seats or sales are paused |
| `BookedOverlay` | `bookedOverlay` | `SeatLayerPickerBookedOverlay` | Over the map, after `markBooked()` |
| `Toast` | `toast` | `SeatLayerPickerToastLayer` | The short messages at the foot of the map |

A builder whose part comes and goes is called only while there is something to
show. `holdCountdown`, `venue3D`, `seatViewChrome`, `generalAdmissionPrompt` and
`tablePrompt` are called at other times too: read the context's state in them, and
draw nothing where it has nothing for them.

What a part of your own calls in place of the stock buttons:

| Builder | Reads | Calls |
| --- | --- | --- |
| `holdLapse` | `state.holdLapse` | `reselectLapsedSeats()`, `dismissHoldLapse()` |
| `actionError` | `presentation.lastActionError` | `dismissError()` |
| `error` | `state.lastError` | `retry()` |
| `accessPanel` | `snapshot.accessReason` | `refreshAccess()`; `retry()` where the reason is `paused` or the refresh failed |
| `bookedOverlay` | `controller.bookedHandoff` | `dismissBookedOverlay()` |
| `suiteRequest` | `controller.suiteRequest` | `sendSuiteRequest()`, `dismissSuiteRequest()` |

A `toast` builder can wrap the message or remove it. The text itself is not handed
over. A message that you remove is not said by TalkBack either.

`SeatLayerPickerPartContext` gives every builder the same immutable
`SeatLayerPickerState`, accepted snapshot, presentation state, typed
controller, resolved theme mode/theme, localized strings, options, global
styles, and per-part style. A custom part must use those semantic values rather
than reverse-engineering UI text or renderer pixels.

### Load the map again

`SeatLayerPickerController.retry()` loads the map again, as the stock "Try again"
does. Each call is one load:

```kotlin
val builders = SeatLayerPickerBuilders(
    error = { context, _ ->
        MyErrorView(context.state.lastError, onRetry = context.controller::retry)
    },
    accessPanel = { context, _ ->
        MyAccessPanel(
            reason = context.snapshot?.accessReason,
            onRetry = context.controller::retry,
        )
    },
)
```

It works in the ready-made picker and with `SeatLayerPickerMap` in a layout of
your own. An app that collects `stateHolder.reloadRequests` and changes the map's
`reloadKey` at once still gets one load; a key that changes later loads the map
once more. A `SeatLayerPickerMapView` of your own does not hear it, so load the
page yourself:

```kotlin
lifecycleScope.launch {
    stateHolder.reloadRequests.collectLatest {
        try {
            mapView.load(stateHolder)
        } catch (error: SeatLayerException) {
            reportPickerError(error)
        }
    }
}
```

### When the system ends the page

Android can end the process that draws the map, mostly to free memory while the app
is in the background. `SeatLayerPickerMapView` then loads the map again by itself: at
once when it is on the screen, and otherwise when the buyer comes back. The new page is
asked for the hold the buyer had, if your app knows it: the one that
`SeatLayerPickerBehavior.initialHoldId` named, or the one that was handed to your
checkout. Seats the buyer had only selected are chosen again.

Two pages that end within a minute are replaced. The third ends in the error view with
its "Try again", which starts the count again. `reloadRequests` hears each of these
loads too, so an app that answers them as above needs nothing more.

`SeatLayerSeasonMapView`, `SeatLayerRunMapView` and their ready-made pickers do the same.
Their new page opens on the buyer's last hold and, for a season, on the side
`setThemeMode` painted last; `phase` is `Loading` until it is up.

### Controls outside the catalogue

Standalone public controls outside the builder catalogue include
`SeatLayerPickerFitControl`, `SeatLayerPickerOverviewControl`,
`SeatLayerPickerStepOutControl`, `SeatLayerPickerViewModeControl`,
`SeatLayerPicker3DNavigationControl`, `SeatLayerPickerColorblindControl`,
`SeatLayerPickerLimitedViewControl`, `SeatLayerPickerConnectionStatus`,
`SeatLayerPickerLineNote`, `SeatLayerPickerOfferBanner`, and
`SeatLayerPickerUndoNotice`. Lifecycle,
Back, haptic and test-mode components are public as well.

## Build a fully custom Compose picker

Use `SeatLayerPickerScope` when the app owns the hierarchy. Every stock
component is public and reads the same scoped state/controller.

```kotlin
SeatLayerPickerScope(
    configuration = configuration,
    callbacks = SeatLayerPickerCallbacks(
        onCheckout = ::openCheckout,
        onClose = onClose,
        onError = ::reportPickerError,
    ),
) {
    SeatLayerPickerLifecycle()
    SeatLayerPickerBackHandler()
    SeatLayerPickerHapticEffects()

    Column(Modifier.fillMaxSize()) {
        SeatLayerPickerHeader(onClose)
        SeatLayerPickerTestModeIndicator()
        SeatLayerPriceLegend()
        Box(Modifier.weight(1f)) {
            SeatLayerPickerMap(Modifier.fillMaxSize())
            SeatLayerPickerMapControls(Modifier.align(Alignment.CenterEnd))
            SeatLayerConfirmCard(Modifier.align(Alignment.BottomCenter))
        }
        SeatLayerPickerCartSheet()
    }
}
```

Custom layouts decide placement but must preserve these product truths:

- show `SeatLayerPickerTestModeIndicator` for test events;
- use the controller's semantic actions instead of mutating snapshots;
- keep 48dp minimum interactive targets and accessible labels;
- install lifecycle/back handling or provide equivalent host behavior;
- call `SeatLayerPickerStateHolder.close()` before abandoning a live session.

Public components include the map, header, legend, floor selector/strip,
section navigator, dock, accessibility filters, map and individual camera/view
controls, best-available form, seat/tier confirmation, GA/table prompts, the
cart list and ticket sheet, checkout actions, 3D and seat-view chrome, hold
countdown and lapse recovery, undo/error notices, the short messages, the access
panel, the booked overlay, and all loading/error/empty disclosures.

## View and XML applications

`SeatLayerPickerView` hosts the exact ready-made Compose tree without requiring
the application screen to be written in Compose.

```xml
<io.seatlayer.android.compose.SeatLayerPickerView
    android:id="@+id/picker"
    android:layout_width="match_parent"
    android:layout_height="match_parent" />
```

```kotlin
binding.picker.bind(
    lifecycleOwner = this,
    configuration = configuration,
    onCheckout = ::openCheckout,
    onError = ::reportPickerError,
    onReady = ::observeReady,
    onSnapshot = ::renderHostAnalytics,
    onSelectionChanged = ::observeSelection,
    onHoldChanged = ::observeHold,
    onClose = ::finish,
)

// Prefer explicit orderly shutdown when the host closes the picker.
lifecycleScope.launch {
    binding.picker.close()
}
```

For a completely custom View hierarchy, create one
`SeatLayerPickerStateHolder`, bind it to `SeatLayerPickerMapView`, collect
`stateHolder.state`, and render your own Views around the map. Invoke only
`stateHolder.controller` commands, and call `stateHolder.close()` before
destroying the map.

## Buyer capability reference

Ready Compose, custom Compose, ready View/XML, and headless custom Views share
the same protocol-2 state and controller. The visual host changes; the buyer
contract does not.

### Startup, disclosure, failure, and empty inventory

- `Idle` and `Loading` render native skeleton/progress UI while document load,
  hello, compatibility negotiation, and the first accepted snapshot complete.
- Test inventory always renders `SeatLayerPickerTestModeIndicator`.
- Handshake, bridge, timeout, renderer, access, and action failures retain a
  typed `SeatLayerException`. The ready widget presents Retry when retry is
  meaningful and Close when the host must leave.
- Missing or malformed optional inventory never becomes a false “sold out.”
  Empty UI requires affirmative sales-closed, sold-out, or all-unavailable
  evidence from an accepted snapshot.
- Disabled actions keep their semantics and explain their state; unsupported
  optional capabilities are absent instead of appearing as dead controls.

### Venue overview, sections, floors, and filters

- The map can move from venue overview into one focused section and one level
  back out. The dock and section navigator use runtime-authored labels, zone,
  entrance, category, price, and seats-left metadata.
- Multi-floor venues expose an active floor and, only with `floor-stack-v1`, an
  all-floors mode. Older runtimes receive no all-floors command.
- Category legend chips are filters, not decorative price swatches. Runtime
  availability decides enabled state and map focus.
- Accessibility filters are authored by the runtime through access-need keys and
  counts. Unknown future access groups remain selectable because the SDK does
  not hard-code a closed list.
- Limited-view and colorblind-safe controls update the authoritative renderer;
  a host theme alone never pretends those inventory filters changed.

### Reserved seats, tiers, general admission, and tables

- A seat can open a native confirmation card before mutation. Adult, Child,
  guided, restricted, or future tiers use typed id/name/price/currency,
  restriction, and buyer-message metadata.
- `confirmPending(tierId)` dispatches `picker.setSeatTier` before accepting the
  pending seat. A tier failure leaves confirmation open and cannot momentarily
  add the wrong-priced line to cart.
- A press on a standing area opens the look of the seat card: what the area is and
  costs, its notes and ticket types, how many tickets, and a button with the number and
  the total. An area that is sold to one party (`bookingMode` `whole` or `variable`)
  asks for its guests. The answer creates one authoritative hold mutation; a refused one
  leaves the card up with the reason, and `setGeneralAdmissionQuantity` throws it.
- `snapshot.amountsOf(area)` is what a buyer can ask for there now: `least`, `most` and
  how many are `available`. Null is nothing, and then no prompt comes up. Where only the
  order's limit is in the way, `stateHolder.selectionLimits` reports it, and
  `stateHolder.refusedPresses` reports an area that is sold out. An area adds nothing to a
  hold your app owns: a press there is refused like any other change of that hold.
- A table that is sold as one (`bookingMode` `whole` or `variable`) has the seat card.
  One for a party of any size it has room for asks for the guests on it. Nothing is sent
  while the buyer counts: the answer calls `setTableQuantity`, which checks the number
  again, and then adds the table. A refused one leaves the card up with the reason.
- "Change" on the table's line in the cart, or a second press on the table, opens the
  card again with the guests it has. `SeatLayerPickerCartList(changesGuests = true)` shows
  "Change" in a layout of your own that has `SeatLayerConfirmCard`.
- `SeatLayerPickerTablePrompt` asks the same without the view. The ready-made picker uses
  it where the seat card is your own or switched off, and where `confirmSelection` is off.
  While it is up, `SeatLayerConfirmCard` leaves the table to it.
- A dialog of your own can ask instead, for the table in `presentation.pendingTable`. Give
  `SeatLayerConfirmCard(asksForGuests = false)`, so that the card does not ask as well, and
  answer with `controller.confirmTable(table, guests)`. It sets the guests and puts that
  table in the cart, whatever the buyer has pressed since. `SeatLayerPickerSeatConfirmation`
  takes the same parameter.
- `snapshot.amountsOf(table)` is what a buyer can ask for at a table for a party: `least`
  and `most`, with the order's limit counted in. Null is a table that asks for no number.
- Selection validity, maximum selection, in-flight mutations, read-only mode,
  and host-owned holds all participate in enabled/disabled state.

### Cart, removal, undo, holds, and checkout

- `SeatLayerPickerProjections.confirmedCart` excludes an unconfirmed pending
  seat. Every ticket is its own line: GA, tables, tiers, and multi-quantity
  lines remain individually actionable.
- Removal targets an authoritative line identity. Undo is session-scoped and is
  offered only after the line is absent; a revision from another session cannot
  restore it.
- Hold countdown uses server expiry. Foreground reconciliation catches expiry
  even when Android suspended the process and no local timer fired.
- Lapse recovery reports all/partial/none, offers only runtime-confirmed
  recoverable seats, and leaves conflicting seats unclaimed.
- Repeated Continue taps share one serialized checkout operation.
  `SeatLayerPickerCheckoutHandoff` is the only ordinary API carrying the opaque
  hold id; snapshots expose status, expiry, and owner but not that capability.
- Successful checkout transfers ownership to the host. Close before handoff
  releases picker-owned inventory; close after handoff never releases a
  host-owned hold. Callback failure rejects only the exact handoff just issued.

### Refused actions and the ticket limit

- `SeatLayerPickerActionError` says a refusal in the buyer's language. It never
  prints a code, the server's text or an exception's text. Where the page wrote
  a sentence for the buyer, that sentence is shown as it is.
- `onError` gets the raw `SeatLayerException` with its code. `buyerMessage` on
  it is the page's sentence, or null. `presentation.lastActionFailure` names the
  command, the quantity and the ticket the buyer had asked for.
- A tap past the ticket limit selects nothing and says the limit in a toast.
  `stateHolder.selectionLimits` reports it to a layout of your own.
- While sales are closed, a press on a seat, a table or a standing area opens no card and
  puts nothing in the cart. The seat goes back to the page, and a toast says that sales are
  closed. `stateHolder.refusedPresses` reports it to a layout of your own, with
  `SeatLayerPickerRefusedPress.SalesClosed`. Tickets the buyer has already stay in the
  cart, can be removed there, and can be paid for where they are held.

### When the connection goes

- With `connection-state-v1`, the map says "You’re offline", "Updating…" and
  "Back online". Your app needs `ACCESS_NETWORK_STATE` in its manifest: without
  it the web view never learns that the phone went offline.
- `controller.connection` is the page's line to the server and
  `controller.connectionShown` what the picker says about it; both are a
  `StateFlow`. In a layout of your own, put `SeatLayerPickerConnectionStatus`
  over your map. It takes no touches.
- A hold clock that reaches 0:00 meanwhile stays there in grey. The server says
  what became of the hold once the line is back.
- A page that could not be reached at all shows "You’re offline" and "Try
  again", and is opened again after 10 and 20 seconds, then every 30, while the
  app is in front. Your `onError` gets a `SeatLayerException.Transport` whose
  `cause` is an `IOException`. An error part of your own takes the place of all
  of this.
- `SeatLayerRunController` and `SeatLayerSeasonController` have `connection` too.
  Their pages say it on their own map.

### While the map loads

- With `venue-sketch-v1`, the page draws the venue's own blocks where its map will
  stand, a second or more before a large map is there. The loading picture and its
  ground give way to them, and a load of more than 8 seconds says so on a pill over
  the foot of the map. A venue without blocks, and an older page, keep the picture.
- A `Loading` part of your own stays over the page, so the page is not asked. The
  same goes for a theme whose map ground is see-through.
- In a layout of your own, use `SeatLayerPickerMap(showVenueWhileLoading = true)`.
  `SeatLayerPickerLoadingView` gives way by itself. Take a cover of your own away
  once `stateHolder.venueShown` is true. It is a `StateFlow`, and false again on a
  new page.
- The blocks go once the page hears `controller.setViewportInsets(...)`, also with
  nothing covered, or half a second after it is ready. Call it as soon as the
  picker is ready where your bars cover the map.
- For a `SeatLayerPickerMapView` of your own, set `stateHolder.venueSketch` before
  `load`. The page reads it once, when it opens.

### An event with a waiting line

- With `waiting-line-v1`, a big on-sale lets buyers hold seats only in their
  turn. The page runs the line and writes its words. `stateHolder.waitingLine`
  has the newest ones: `button`, `note` and `turn`, each null when the page has
  nothing to say there.
- The line reports once a second during a countdown, without a snapshot. It is a
  `StateFlow` of its own, so only the button, the note and the hold clock draw
  again. `snapshot.line` is the line as of that snapshot.
- While `button` is there and no seats are held, it is the checkout button. A
  press does something only when `joins` is true: it calls
  `controller.joinLine()`. A call made while another waits for its answer is that
  same call, and a failed one is never sent again.
- Seats already held keep their button and their clock. Without a hold,
  `turn.endsAt` runs in the hold clock's place.
- Before the sale opens, `event.salesClosed` is true. While `button` or `note`
  is there (`line.speaks`), do not say that sales are closed: the buyer can
  already choose.
- Without a line, `event.salesState` says why `salesClosed` is true: `setup` or
  `testable` before sales open, `paused` or `live` once online sales have closed
  (`venueSelling` where the box office sells on), and `ended` after the event.
- `stateHolder.notices` has the page's short messages with their tone. The
  ready-made picker shows each as a toast, and plays the hold haptic for
  `SeatLayerPickerNoticeTone.Success`.

### A ticket offer

- With `ticket-offer-v1`, `snapshot.offer` has an early bird, or another offer
  of the organizer, in the page's words: `kicker`, `name`, `line` and `detail`.
  The page counts it down, and a new snapshot comes with each minute. Show the
  words as they are.
- `kicker` and `detail` are null for an offer on some ticket types only: it says
  its name and its end.
- `onOffer` on a category or a ticket type is there only while an offer sets
  that price. `previousPrice` is the price before it, to strike through. It is
  null where the price was not higher, and on a category whose ticket types
  alone are on offer.
- `snapshot.priceOfferOf(categoryKey, tierId)` finds the offer of one price,
  such as a cart line's. A whole suite has a price of its own, which no
  category's offer sets.
- `SeatLayerPickerOfferBanner` draws nothing without an offer. It is read as
  one, and a new minute is not announced again.
- A price that is sold out shows neither the mark nor the price before.

### What a category costs

- `category.priceMin` and `category.priceMax` are the lowest and the highest price
  of the places a buyer can take now, every ticket type of them. With
  `category-prices-v1` they count seats with a price of their own, private channels
  and whole suites, and follow what is still on sale. An older page gives the
  category's own price.
- `category.hasPrice` is false for a category without a price, which has nothing to
  print. One at 0 has a price and is free.
- `category.wholeSuites` is there only where those two prices are not the whole
  answer. With `beside`, single seats of the category sell too: give the suites a
  line of their own, with their `label`. Without it, their price stands in the place
  of the category's. While buyers ask for all of them, both prices are null and
  `priceText` stands there.
- The ready-made list prints both ends, "€30–€40", and a chip its lowest, "€30+".
  Both lines of a category filter the map by it.
- Exactly 0 reads `strings.free` everywhere in the ready-made picker. A formatter
  of your own writes that amount too, and so does
  `SeatLayerMoneyFormatter.localized()` where you call it yourself.
- Where nothing on sale costs anything, the prices are names only, under
  `strings.seatCategories`.

### The seat card

- A press on a free seat opens one card: the view from the seat, where it is with its
  category, its number and price, its notes, its ticket types, "Seats together" and
  the answer. A part with nothing to say is not there. A press on a seat in the cart
  opens the same card with "Remove seat". A table that is sold as one asks for its
  guests there, and keeps, changes or removes them once it is in the cart.
- On a phone it stands on the foot of the screen, over the cart, and the map brings
  the seat into the part that stays clear. In the wide layout it stands beside its
  seat. Its cross, a press beside it, a push down and Back all close it without an
  answer: a new seat is given back, and one in the cart stays there.
- The view is the venue's photograph. Without one it is the picture the page draws,
  with `seat-still-3d-v1` in 3D and `seat-still-map-v1` on the map. Where none comes
  the card folds its place away. A press on it opens the view.
- `SeatLayerPickerOptions(seatCard = SeatLayerSeatCardOptions(...))` hides the price,
  the category, the view, "Seats together" or the entrance. `text` adds words of your
  own: at most two lines of 160 letters, the first in stronger ink. It is called with
  the seat and with what the card asks, `Add` or `Remove`. Where it throws, the card
  has no words of yours.
- With `seats-together-v1` the buyer chooses how many free seats beside theirs to
  take. They are in `snapshot.selection` and lit on the map while the card asks, and
  in no cart: `SeatLayerPickerPresentationState.confirmedCart` leaves them out. One
  ticket type counts for all of them.
- On a card of your own, call `controller.setSelectionFocus(seatId, count)` at each
  step. `snapshot.together` has the seats in the order of their row and the most there
  can be, and `snapshot.seatsTogetherWith(seatId)` gives the seats themselves.
  `confirmPending(tierId)` adds them all, and `cancelPending()` gives them all back.
  Then call `forgetSelectionFocus()`.

### Whole suites

- With `whole-suites-v1`, an event can sell a section as one suite, all of its
  seats to one buyer. The page keeps the seats together: a tap takes or gives
  back all of them, and the ticket limit counts a suite as one.
- `snapshot.suites` lists each suite that is chosen or held, with its name,
  guests, words and `price`, the price of the whole suite. A seat or a cart line
  carries only a part of it: never show that part, and never add the parts up.
- A seat of `snapshot.selection` with a `suite` stands for all of it. Ask once,
  for the first of its seats. `snapshot.suiteOf(seat)` is null for a moment when
  the page has not described the suite yet: show `seat.suite` without a price.
- The cart lines of one suite share `suiteId`. Draw them as one, and remove the
  suite with one `removeWithUndo(line)` for any of them.
  `SeatLayerPickerPresentationState.confirmedCart` leaves out every line of a
  suite whose card is still open.
- `presentation.cartCountText` ("1 suite · 12 guests") takes the place of the
  ticket count. It is null without a suite.
- `SeatLayerPickerCallbacks.onSeatSelected` and `onSeatRemoved` are called once
  for a suite, with one of its seats.

### A suite without a price

- With `suite-ask-v1`, an organizer can sell a suite on request. It is no question
  about the cart: the page selects nothing, lights the suite and sends it, and
  `controller.suiteRequest` holds it until `dismissSuiteRequest()`, a press on
  another place or a new page.
- `SeatLayerSuiteRequestCard` shows it at the foot of the map on every width, with
  the form its button opens. The form stands over the whole picker and over the
  keyboard. In the ready-made picker the map keeps its size meanwhile. What the
  buyer typed stays as long as the card.
- `sendSuiteRequest(name, email, phone, message)` sends what was typed. The
  `SeatLayerSuiteRequestAnswer` says `sent`, or what is wrong: `nameText` and
  `emailText` beside those fields, and `messageText` for the form as a whole. It
  throws a `SeatLayerException` when the page gives no answer.
- The page sends the suite only to a picker that asked for it at its start. The
  ready-made picker does. In a layout of your own, set
  `SeatLayerPickerOptions(suiteRequests = true)` and place the card, or draw both
  from `controller.suiteRequest`.
- A press on the map beside your card is yours to notice. Call
  `leaveSuiteRequest()` for it: it waits a moment for the page's answer and takes
  the card down only if no other suite came.

### Venue 3D and seat-view panorama

- `venue-3d-v1` gates the Map/3D choice. Runtime snapshots author the explicit
  target seat, same-row previous/next boundaries, 3D-focused section, and
  recenter state. Omitted additive position keys mean an older runtime; explicit
  null neighbours mean a real row boundary.
- Orbit/pan rotation controls are sent only with
  `venue-3d-controls-v1` plus the exact command. Native controls stand down when
  the runtime does not support the requested operation.
- `seat-view-v1` gates panorama. Panorama pixels and drag gestures stay inside
  the renderer; native UI owns caption, badge, close coordination, and the
  unavailable state. Closing restores the same target rather than changing the
  selection or 3D seat.
- Hardware/predictive Back walks prompt → expanded cart → panorama → a suite sold
  on request → 3D → seat confirmation → list of seats → focused section → host close. A card
  about a ticket of the cart closes before the open sheet under it, and the view from a
  table before the card that asks for its guests. `picker.closeSeatView` is sent
  only when advertised. A runtime that does not advertise it keeps its own
  panorama close affordance authoritative, and native Back is not claimed for
  that path.
- Ordinary 2D controls stand down during immersive scenes while cart/Continue
  remains reachable when the buyer has held inventory. With `venue-3d-places-v1`
  they stay over the 3D view until a seat is the target.

### Choosing from a list

- `seat-list-v1` gates the list: `controller.supportsSeatList`. `setBuyerView("list")`
  shows it over the map, `setBuyerView("map")` takes it down, and an older page is not
  asked for it. `SeatLayerPickerViewModeControl` has a part for it.
- `snapshot.map.isList` is true while it is up. Put away what belongs to the map alone,
  the zoom buttons and the levels. Your seat card, filters and cart work as over the map.
- On a phone the list opens one section at a time. `snapshot.map.listSectionId` is the
  open one, and `overview()` goes back to the sections. `back()` walks both steps.
- A look in 3D from a seat of the list has `snapshot.map.view3DReturnsTo == "list"`, and
  `venue3D(SeatLayerPickerVenue3DAction.Back)` goes back there.

### Levels and zones in 3D

- With `venue-3d-places-v1`, `snapshot.map.view3DPlaces` says where a buyer can
  go in the 3D view. It is null on the map, and in 3D until the page has read
  the places.
- `floors` has the levels, lowest first. `areas` has the chart's zones, or the
  sections of a chart without zones. An area's `note` is what it starts at, in
  the page's words. A list that offers no choice is empty.
- `floorId` is the level shown alone, and `areaId` the area last gone to. Each
  is null while there is none.
- `controller.setFloor(id)` shows one level alone, and
  `controller.setFloor(SEATLAYER_ALL_FLOORS)` every level.
  `controller.focusSection(area.id)` flies to an area, and
  `controller.overview()` shows the whole venue again.
- The filters for prices and accessible seats work in 3D as on the map, with the
  same commands.
- While no seat is the target, the ready-made picker keeps the map's own buttons
  over the 3D view: accessibility, zoom, the whole venue, and the level button.
  That button says "Levels & zones", then where the buyer is. With an older page
  the 3D view keeps its own row of buttons at the foot.
- In your own layout, `SeatLayerVenue3D(modifier, showSceneControls = false)`
  leaves that row out where `SeatLayerPickerMapControls` stands over the scene.
  With an older page the row stays.

### Adaptive layout, system UI, and accessibility

- `Adaptive` takes the wide panel where the picker is wide enough and the shortest
  side of the screen is 600 dp or more, so a phone held sideways keeps the phone's
  layout. Tablets, foldables, split-screen, and freeform resize use one state
  holder while native chrome moves between bottom-sheet and wide-panel layouts.
- The map receives viewport insets for native overlays. System bars, display
  cutouts, gesture navigation, and host IME interactions remain part of the
  physical-device release matrix; the API 35 evidence proves safe-drawing and
  gesture insets, not every physical configuration.
- Every stock action has a 48dp minimum target, TalkBack label/role/state,
  disabled semantics, and predictable traversal order. Selection and errors do
  not rely on color alone.
- With TalkBack on, every section, standing area and free seat of the map is a
  button and every row a heading, so a buyer can choose a seat by touch or by
  swiping. It needs a page with `screen-reader-map-v1`; on an earlier one the
  map is one named region, and the sections are listed beside it on a wide
  screen.
- Large font scale may grow content or make a panel scroll internally but does
  not clip confirmation or checkout. RTL mirrors directional controls and
  padding while preserving authored seat, row, section, and price text.
- `Auto` appearance follows Android system light or dark mode; a host can pass
  an explicit mode or theme. Theme changes update native roles and the renderer
  map theme without reloading, dropping cart, or moving the camera.

## Headless state guarantees

`SeatLayerPickerStateHolder` exposes a lifecycle-neutral `StateFlow` containing
the latest accepted protocol-2 snapshot and native presentation state. It:

- rejects snapshots from another event/session and stale or duplicate
  revisions;
- tolerates malformed optional fields while rejecting invalid snapshot
  identity fields;
- never infers an empty/sold-out venue from missing data;
- serializes inventory mutations and prevents duplicate checkout handoffs;
- models confirmation, table quantity, cart expansion, removal undo, hold
  lapse, and the back ladder independently of UI;
- refreshes availability on foreground when the runtime supports it and
  reconciles with a fresh snapshot otherwise.

The ready widget owns one Activity-scoped picker session and performs an
orderly hold-aware close when that lifecycle is destroyed. Ordinary
recomposition does not remount the session. Its renderer is movable across the
compact/wide adaptive branches, so a configuration-handled rotation or resize
does not dispose the WebView or cart. An Activity or process recreation does
create a new session; a host that must recover an existing hold should
retain the opaque hold id in appropriate host state and pass it back as
`SeatLayerPickerOptions(initialHoldId = restoredHoldId)` together with the same
renewable buyer-access provider. Do not log or place the hold id in screenshots
or command-line evidence. Real cart restoration must be verified against the
target hosted runtime and inventory; it is not implied by Compose saved state.

Protocol-2 models are additive without changing the frozen raw-map ABI.
`SeatLayerPickerCategoryTier` carries per-tier currency, restriction, and buyer
guidance, including tiers inside `SeatLayerPickerGeneralAdmissionArea`.
`SeatLayerPickerPhase.Ready.timing` exposes document-to-hello,
document-to-ready, and the complete additive ready payload through
`SeatLayerPickerReadyTiming`. Optional runtime-authored `chart-load-trace-v1`
records are emitted on `stateHolder.chartLoads` and through `onChartLoad`. A
successful load arrives once the picker is ready, with `tapToReadyMs` and
`hostMs`; a failed one arrives at once.

### Headless controller groups

`SeatLayerPickerController` is the only mutation path for ready and custom
hosts. Inventory-changing calls are serialized; presentation-only calls retain
the same capability checks but do not pretend to change authoritative inventory.

| Group | Public operations |
| --- | --- |
| Synchronization | `synchronize`, `lifecycle`, `setLifecycle`, `refreshAccess`, `refreshAvailability`, `retry` |
| Reserved selection | `selectObjects`, `deselectObjects`, `clearSelection`, `setSeatTier`, `setSelectableObjects`, `setMaxSelection` |
| Categories and access | `selectCategories`, `deselectCategories`, `setCategoryFilter`, `setAccessibilityFilter`, `setLimitedViewHidden`, `setColorblindSafe`, `focusAccessibilityFilter`, `focusNextAccessibleSection` |
| Venue navigation | `focusSection`, `overview`, `setRung`, `setFloor`, `showAllFloors`, `setViewMode`, `zoomIn`, `zoomOut`, `zoomToFit`, `frameSeat`, `setSelectionFocus`, `forgetSelectionFocus`, `setBlockedRegions` |
| GA, tables, best available | `setGeneralAdmissionQuantity`, `setTableQuantity`, `confirmTable`, `bestAvailable`, `holdSelection` |
| Immersive views | `setBuyerView`, `showSeatIn3D`, `venue3D`, `set3DNavigationMode`, `openSeatView`, `closeSeatView`, `seatStill` |
| Native-overlay coordination | `setThemeMode`, `setMapInteractionEnabled`, `setViewportInsets`, `setScreenReaderEnabled` |
| Cart and holds | `removeObject`, `removeCartLines`, `removeWithUndo`, `removeTogether`, `undoLastRemoval`, `resumeHold`, `extendHold`, `abort`, `reselectLapsedSeats`, `releasePickerOwnedHold` |
| Waiting line | `joinLine` |
| Host prices | `setPricing` |
| A suite without a price | `suiteRequest`, `sendSuiteRequest`, `dismissSuiteRequest`, `leaveSuiteRequest` |
| Checkout and ownership | `checkout`, `handoffCheckout`, `rejectCheckoutHandoff`, `markBooked`, `bookedHandoff`, `dismissBookedOverlay`, `setResumeAfterCheckout` |
| Native presentation | `confirmPending`, `confirmPendingTable`, `cancelPending`, `cancelPendingTable`, `setCartSheetExpanded`, `setCartSheetDetent`, `setCartLanding`, `openSeatCard`, `closeSeatCard`, `liftSeat`, `restoreSeatLift`, `seatAwaitingRemoval`, `dismissSeatRemoval`, `dismissError`, `dismissRemovalUndo`, `dismissHoldLapse`, `emitHaptic` |
| Exit | `back`, `close`, `destroy` |

`supportsCapability`, `supportsCommand`, and `supportsEvent` expose the exact
negotiated surface. Helpers such as `supportsVenue3D`, `supportsSeatView`,
`supportsSeatViewClose`, `supportsNativeSeatViewChrome`, `supportsFloorStack`,
`supportsViewportInsets`, `supportsHoldSelection`, `supportsAccessNeeds`,
`supportsAccessibilityFocus`, `supportsSectionAccessCounts`,
`supportsSeatViewThumbnail`, `supportsWaitingLine`, `supportsHostPricing`,
`supportsMarkBooked`, `supportsScreenReader`, `supportsSuiteRequests`,
`supportsSeatStill`, `supportsSeatStillOnMap`, `supportsSeatsTogether`, and
`supportsAvailabilityRefresh` combine the required capability and command.
When an optional operation is unavailable, the controller sends no bridge
message; the ready UI also omits its control.

`snapshot`, `presentation`, `isReady`, `canCheckout`, and `nextBackStep` are
immediate controller projections of the accepted state. `chartLoads` is a local
`SharedFlow` for runtime-authored load traces and must not be treated as an SDK
telemetry upload.

## WebView engine prewarm and startup measurement

`SeatLayerPickerPrewarmer` optionally starts the process-wide Android System
WebView engine asynchronously. Invoke it before any other Android WebView or
AndroidX WebKit call for the greatest benefit:

```kotlin
lifecycleScope.launch {
    val result = SeatLayerPickerPrewarmer.prewarm(applicationContext)
    Log.d(
        "PickerStartup",
        "engine=${result.engineStarted} " +
            "page=${result.rendererPageLoaded} " +
            "session=${result.pickerSessionCreated}",
    )
}
```

`rendererPageLoaded` is `true` when the pinned credential-free mobile document
finishes warming and `false` when that optional page step times out or fails
after the engine starts. `pickerSessionCreated` is always `false`. This call
receives no event identity, credentials, or hold; stores only
application context; and destroys its temporary hardened WebView immediately
after the attempt.

`prewarm(applicationContext, configuration)` also keeps the page, for the next
`SeatLayerPickerMapView` that loads, and asks for the event's map in advance where
the event has a public key and the page names `page-prepare-v1`. The page is let go
after five minutes, when Android asks for memory, or with `cancelPrewarm()`. Concurrent calls share the process startup. Cancelling a
caller stops its wait, not the platform startup already in flight.

The raw and picker map Views are created lazily during `load` and wait for an
in-flight prewarm first. Their load-to-ready spans are named
`SeatLayer.Raw.Load` and `SeatLayer.Picker.Load` in system traces on Android 10
and newer.

The repository's Macrobenchmark target measures cold, warm, and
runtime-prewarmed startup against a release-like, minified sample:

```bash
./gradlew :benchmark:connectedBenchmarkAndroidTest
```

Run benchmarks on physical Android hardware with a current System WebView when
you need representative device timings.

The sample launches `MainActivity` and supports every public integration path:

```bash
adb shell am start -n io.seatlayer.sample/.MainActivity \
  --es seatlayerIntegration ready-compose \
  --es seatlayerEvent ev_your_event
adb shell am start -n io.seatlayer.sample/.MainActivity \
  --es seatlayerIntegration custom-compose \
  --es seatlayerEvent ev_your_event
adb shell am start -n io.seatlayer.sample/.MainActivity \
  --es seatlayerIntegration ready-view \
  --es seatlayerEvent ev_your_event
```

`ready-compose` is the default when the extra is absent or unrecognized.

## Private buyer access

Use a renewable provider for private inventory. It is called off the UI thread,
and neither bearer values nor provider exception messages enter bridge
diagnostics.

```kotlin
SeatLayerConfiguration(
    event = "ev_private",
    buyerAccessTokenProvider = { context ->
        buyerBackend.mintSeatLayerBuyerAccess(context.reason)
    },
)
```

Never put a SeatLayer secret key in the APK. Send the handoff hold id to your
backend, inspect the hold server-side, calculate the payable amount there, and
book only after payment/order validation.

## Existing raw API

`SeatLayerView` and `SeatLayerController` remain available from
`seatlayer-android` for existing low-level integrations. Their protocol-1
surface is separate from the protocol-2 picker and remains source/binary
compatible with `0.2.x`. New native-picker work should prefer the ready-made
picker or the headless picker state/controller described above.

Where the hosted runtime does not advertise native panorama close,
hardware/predictive Back does not claim to close a hosted panorama; the
runtime-owned close control remains authoritative.
