# SeatLayer SDK for Android: seat map and native seat picker for Kotlin and Jetpack Compose

[![CI](https://github.com/seatlayer/seatlayer-android/actions/workflows/ci.yml/badge.svg)](https://github.com/seatlayer/seatlayer-android/actions/workflows/ci.yml)
[![Maven Central](https://img.shields.io/maven-central/v/io.seatlayer/seatlayer-android)](https://central.sonatype.com/artifact/io.seatlayer/seatlayer-android)
[![Kotlin](https://img.shields.io/badge/Kotlin-coroutines-7F52FF.svg)](https://kotlinlang.org/)
[![Android](https://img.shields.io/badge/Android-API%2024%2B-3ddc84.svg)](https://developer.android.com/)
[![License: MIT](https://img.shields.io/badge/license-MIT-111827.svg)](LICENSE)

The official SeatLayer Android seat map SDK adds an interactive seating chart and
native seat picker to Kotlin and Jetpack Compose ticketing apps. It renders live
seat availability, creates temporary holds, finds best-available seats, and exposes every buyer action
through typed Kotlin coroutines while your trusted server completes booking.
The ready-made picker and public components use Jetpack Compose, with View/XML
interop for existing Android screens. SeatLayer is seating chart and
reserved-seat ticketing software built for venues up to stadium scale.

![The seat map picker of the Android SDK: the whole venue, a section, a seat's card with the view from it and its ticket types, both seats in the cart, the list of sections, and the venue in 3D](https://raw.githubusercontent.com/seatlayer/seatlayer-android/main/docs/media/picker-flow.gif)

## What SeatLayer is

SeatLayer is reserved-seat ticketing and seating software: organizers sell with hosted checkout,
a box office, door check-in and season tickets, and platforms add the same seat maps, with 3D
seat views, through the SeatLayer SDK and API. One chart drives the 2D map, the 3D venue and the
view from each seat (3D for venues up to 60,000 seats; the 2D map benchmarked at 200,000 seats).

[Website](https://seatlayer.io/) · [For developers](https://seatlayer.io/developers/) ·
[Season tickets](https://seatlayer.io/season-tickets/) · [Pricing](https://seatlayer.io/pricing/) ·
[Live demo](https://seatlayer.io/demo/)

Season tickets and runs open with `SeatLayerSeasonPicker` and `SeatLayerRunPicker`
([Sell a Season or a run](#sell-a-season-or-a-run)).

## Try it

- [Buyer seat-map demo](https://app.seatlayer.io/demo/play/grand-theatre) in your browser, no account needed · [All live demos](https://seatlayer.io/demo/)
- [Quickstart](https://docs.seatlayer.io/start/quickstart/): your first event and keys
- [Kotlin and Jetpack Compose seat-map guide](https://docs.seatlayer.io/buyer-sdk/android/) · [Holds and checkout](https://docs.seatlayer.io/buyer-sdk/holds-and-checkout/) · [SDK catalog](https://docs.seatlayer.io/sdk-catalog.json)
- [SeatLayer Android SDK on Maven Central](https://central.sonatype.com/artifact/io.seatlayer/seatlayer-android) · [Native picker reference](docs/native-picker.md) · [Moving from 0.x to 1.0](docs/migration-1.0.md) · [0.3.x migration guide](docs/migration-0.4.md) · [0.2.x migration guide](docs/migration-0.3.md) · [Commands and events](docs/bridge.md)
- [Pricing](https://seatlayer.io/pricing/): test mode is free; live, the first 100 sold seats each month are free, then 10¢ down to 5¢ per sold seat, with no subscription, and purchased credits never expire.

Two-step shape: the buyer picks and holds seats in the client with your public key, then your server confirms the booking with your secret key while your platform keeps checkout and its own payment provider.

More from SeatLayer:
[SeatLayer reserved-seating platform](https://seatlayer.io/) ·
[SeatLayer iOS seat map SDK](https://github.com/seatlayer/seatlayer-ios) ·
[SeatLayer Flutter seat map SDK](https://github.com/seatlayer/seatlayer-flutter) ·
[SeatLayer React Native SDK](https://github.com/seatlayer/seatlayer-react-native) ·
[SeatLayer AI Toolkit](https://github.com/seatlayer/seatlayer-ai-toolkit)

## Packages

| Artifact | Use it for |
| --- | --- |
| `io.seatlayer:seatlayer-android` | The low-level map API, plus the picker's state, controller and map View. No Compose dependency. |
| `io.seatlayer:seatlayer-android-compose` | Ready-made picker, all native components, themes/styles/builders, and View/XML host. Strictly version-aligned with core. |

Both artifacts ship on the same release train.

## Requirements

- Android API 24 or newer; compile SDK 36
- JDK 17 for local builds
- Oldest supported build tools: Gradle 8.13, Android Gradle Plugin 8.12.0 and Kotlin 2.3.10
- AndroidX
- Android System WebView with the `WEB_MESSAGE_LISTENER` feature, plus `DOCUMENT_START_SCRIPT` for the
  picker. Without them `SeatLayerView` or the picker stops with a transport error that asks for a WebView update.
- `android:enableOnBackInvokedCallback="true"` on picker activities when
  targeting Android 15 or lower and predictive-back animation is required
- `ACCESS_NETWORK_STATE` in your app's manifest, so that the map can say "You’re offline":

```xml
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
```

Without it the map's web view never learns that the phone went offline, and the
picker says "Updating…" where it should say "You’re offline". The SDK asks for
`INTERNET` itself and leaves this one to your app.

## Install

Version 1.0.0 is 0.9 without the old names, and from here on an update builds without a
change in your app: [what 1.x promises](#what-1x-promises). Apps on `0.4` to `0.9` have a
few lines to change, old and new code side by side in
[Moving from 0.x to 1.0](docs/migration-1.0.md). Apps on `0.3.x` start with the
[0.3.x migration guide](docs/migration-0.4.md). The `0.2.x` `SeatLayerView` API is unchanged.

> **Aligned release:** Use `1.0.0` for both Android artifacts. Pin the exact
> version in production so core and Compose cannot drift.

Add both aligned `1.0.0` artifacts for the native picker:

```kotlin
// app/build.gradle.kts
dependencies {
    implementation("io.seatlayer:seatlayer-android:1.0.0")
    implementation("io.seatlayer:seatlayer-android-compose:1.0.0")
}
```

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
```

Raw-only applications can omit `seatlayer-android-compose`.

Maven Central is the only supported channel. Releases before `0.2.0` used
JitPack coordinates (`com.github.seatlayer:seatlayer-android:v0.1.3`); those are
not maintained and never carried the Compose artifact. Always pin an exact
version; never depend on `main-SNAPSHOT`.

## Ready-made native picker

```kotlin
class CheckoutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            SeatLayerPicker(
                configuration = SeatLayerConfiguration(
                    event = "ev_your_event_key",
                    publicKey = "pk_test_your_key",
                    currency = "USD",
                    maxSelection = 6,
                ),
                modifier = Modifier.fillMaxSize(),
                onCheckout = { handoff ->
                    checkoutBackend.start(
                        holdId = handoff.holdId,
                        amount = handoff.total,
                        currency = handoff.currency,
                    )
                },
                onError = ::reportPickerError,
                onClose = ::finish,
            )
        }
    }
}
```

The default tree includes adaptive compact/wide layouts, native header and
price rail, floors and sections, accessibility filters, seat confirmation,
GA/table quantities, a ticket sheet of one card per ticket, best available,
checkout, 3D/seat-view controls, hold-lapse recovery, light/dark branding,
43 locale dictionaries, lifecycle reconciliation, and Android predictive back.

That is the complete buyer flow: live inventory, category and accessibility
filters, venue and floor navigation, Adult/Child and other ticket types,
reserved seats, general admission and tables, cart and holds, expiry recovery,
3D and the view from a seat (for venues up to 60,000 seats), and the checkout
hand-off. A control appears only when the event's map supports it.

Register the exact renderer origin `https://cdn.seatlayer.io` on the publishable
key. For login-gated, presale, partner, channel, or other private inventory,
omit `publicKey` and use the renewable in-memory buyer-access provider shown
under [Checkout and security boundary](#checkout-and-security-boundary).

Give the picker a definite size and do not place the map in a scrolling list.
The canvas owns pan and pinch gestures.

Recomposition retains the active picker. Activity/process destruction creates
a new session; recover an existing hold by restoring its opaque id through
`SeatLayerPickerOptions(initialHoldId = ...)` and the same renewable
buyer-access provider. Verify that runtime-owned resume path with real
inventory, and never log the hold id.

## Sell a Season or a run

A **Season** is a package of dates sold as the same seat for every date. A
**run** is a few performances sold to one buyer as one hold.

```kotlin
SeatLayerSeasonPicker(
    configuration = SeatLayerSeasonConfiguration(
        season = "sea_your_season",
        publicKey = "pk_test_your_key",
    ),
    onContinue = { handoff -> bookOnYourBackend(handoff.operationId) },
    onClose = { close -> finish() },
)
```

```kotlin
SeatLayerRunPicker(
    configuration = SeatLayerRunConfiguration(run = "pg_your_run"),
    onContinue = { handoff -> bookOnYourBackend(handoff.operationId) },
    onClose = { finish() },
)
```

- `onContinue` hands over the hold. Your server books it by `operationId`, at
  your prices, then the app calls `controller.markBooked`. A run's handoff
  carries no prices.
- With seats held, closing a Season asks the buyer whether to release or keep
  them. `onClose` says how it ended: `Kept` comes with the hold's
  `operationId`, to open it again with `initialOperationId`. Closing a run
  releases the seats that were not handed off.
- `initialOperationId` (and a run's `initialHoldId`) opens a hold again only
  for the buyer who placed it, so pass that buyer's `buyerAccessToken` or
  `buyerAccessTokenProvider` with it.
- For a Season, the hold belongs to the buyer access session that placed it.
  To open it again, give the page that same session's token while it is
  still valid: a new session made for the same buyer does not see the hold.
  The Season then opens with nothing held, and the controller's `errors` gets
  a `SeatLayerException` with code `season_operation_not_found`.
- With `themeMode = Auto` the Season page follows the system between light
  and dark without a reload.
- The bar (brand mark, name, hold clock, close) is Compose; the packages,
  dates, map and cart are SeatLayer's page, shown inside your app. Without
  Compose, `SeatLayerSeasonMapView` and `SeatLayerRunMapView` host the page
  in a View layout with your own bar.

## Works as a native Android picker

**Every piece of buyer chrome is native Android UI.** The header, price legend,
floor and section navigation, accessibility filters, seat confirmation, tier
choices, quantity prompts, cart, hold countdown, checkout action, loading and
error states, plus the controls around 3D and panorama are Jetpack Compose
components. `SeatLayerPickerView` hosts that same native tree in a View/XML
screen, and the headless API also supports an entirely host-owned View layout.

The seat map itself (seats, labels, sections, the 3D venue and the view from a
seat) is the SeatLayer map from the web, shown inside your app, so a seat looks
and behaves the same on Android, iOS, Flutter and the web. The map leaves the
tooltip, cart, test label and checkout button to the native controls, so nothing
is drawn twice.

The integration paths form a ladder. A more custom level keeps the same
inventory, snapshots, holds, lifecycle reconciliation, and secure checkout
handoff used by the ready-made picker.

| Level | You want | You use | You keep |
| --- | --- | --- | --- |
| **1** | The complete buyer flow | `SeatLayerPicker` | Adaptive Compose UI and everything below |
| **2** | The flow in your brand | Theme, strings, styles, options, or one of 29 builders | Stock layout, state, and hold ownership |
| **3** | Your own Compose screen | `SeatLayerPickerScope` plus public components | Inventory, controller, snapshots, lifecycle, checkout |
| **4** | A View/XML screen | `SeatLayerPickerView` | The same ready-made native picker without a Compose host screen |
| **5** | Your own Android Views | `SeatLayerPickerStateHolder` plus `SeatLayerPickerMapView` | The complete headless contract and map renderer |

`SeatLayerView` remains the low-level map for existing `0.2.x` integrations that
own every buyer control and the hold themselves.

```mermaid
flowchart TD
  A["SeatLayerConfiguration<br/>event + publishable access"] --> B{"How much UI<br/>do you own?"}
  B -->|"Nothing"| C["SeatLayerPicker"]
  B -->|"The look"| D["theme · strings · styles<br/>options · builders"]
  B -->|"A Compose screen"| E["SeatLayerPickerScope<br/>+ components"]
  B -->|"A View screen"| F["SeatLayerPickerView<br/>or headless Views"]
  C --> G["SeatLayerPickerCheckoutHandoff"]
  D --> G
  E --> G
  F --> G
  G --> H["Your backend inspects<br/>and books the hold"]
```

## What is included

- `SeatLayerPicker`, the complete adaptive Jetpack Compose seat-booking flow.
- `SeatLayerPickerBuilders`, themes, strings, options, and per-part styles for
  changing the product without forking it.
- `SeatLayerPickerScope` and every stock component for a host-owned Compose
  hierarchy.
- `SeatLayerPickerView` for the same ready-made picker in View/XML apps.
- `SeatLayerPickerStateHolder`, `SeatLayerPickerController`, and
  `SeatLayerPickerMapView` for a fully headless or custom-View integration.
- The frozen `SeatLayerView` and raw coroutine controller used by existing
  `0.2.x` applications.
- Typed immutable snapshots, capability-gated commands, readiness and chart-load
  telemetry, secure holds, and buyer-safe checkout handoff.
- The SeatLayer map from the web, shown inside your app. Each SDK release uses
  one matching map version.
- A generic sample covering ready Compose, branded/custom Compose, ready/custom
  View, and raw integrations.

## Customize or build your own UI

Three layers can be mixed without forking the SDK:

1. Pass `SeatLayerPickerOptions`, `SeatLayerPickerTheme`, localized
   `SeatLayerPickerStrings`, and `SeatLayerPickerStyles` to configure the
   ready-made picker. `SeatLayerPickerOptions(max3DSeats = ...)`: 3D opens for venues up to 60,000 seats; on a touch screen the default is 30,000 unless you set this option.
   A chart whose author chose "Opens in 3D" in the Designer opens in 3D. Set
   `initialBuyerView = SeatLayerInitialBuyerView.Map` or `.Venue3D` to decide it
   in the app. `open3DFromSeats = 500` opens a chart left on Automatic in 3D from 500
   seats on; it needs a page that names `first-view-by-size-v1`. Where 3D cannot be
   shown the map stays. `leaveSlow3D = true` takes a
   picker that opened in 3D back to the map, with a message, on a device that draws
   3D too slowly; it needs a page that names `leave-slow-3d-v1`. `enable3DCrowd = false`
   removes the standing crowd from 3D, and
   `touchNavigation3D = SeatLayer3DTouchNavigation.Classic` keeps the earlier 3D
   gestures with their button. While the buyer looks at the map the page makes 3D
   ready, so that it opens at once; `prepare3D = false` waits for the press and
   saves a download of about 330 kB for buyers who never open it. With a map page
   that names `seat-list-v1` the buyer can choose from a list too: the sections,
   the rows of the one that is open, and a button for every free seat. It is a
   third part of the Map | 3D control; `setBuyerView("list")` opens it from a
   button of your own, and `initialBuyerView = SeatLayerInitialBuyerView.List`
   opens the picker in it, with a page that names `first-view-list-v1`.
   `enableList = false` takes the list out, for a picker with only the map and 3D.
2. Use `SeatLayerPickerBuilders` to decorate, replace or remove any of 29
   independent parts.
3. Use `SeatLayerPickerScope` and public components such as
   `SeatLayerPickerMap`, `SeatLayerPickerHeader`, `SeatLayerPriceLegend`,
   `SeatLayerConfirmCard`, and `SeatLayerPickerCartSheet` in a host-owned
   hierarchy.

```kotlin
SeatLayerPickerScope(
    configuration = configuration,
    callbacks = SeatLayerPickerCallbacks(
        onCheckout = ::openCheckout,
        onClose = onClose,
    ),
) {
    SeatLayerPickerLifecycle()
    SeatLayerPickerBackHandler()

    Column(Modifier.fillMaxSize()) {
        SeatLayerPickerHeader(onClose)
        SeatLayerPriceLegend()
        Box(Modifier.weight(1f)) {
            SeatLayerPickerMap(Modifier.fillMaxSize())
            SeatLayerPickerMapControls()
            SeatLayerConfirmCard()
        }
        SeatLayerPickerCartSheet()
    }
}
```

**The seat card** opens with the view from the seat, names it, and offers the free
seats beside it with one count, so three seats together are one press on "Add 3
seats". Say what it shows, and add a line of your own:

```kotlin
options = SeatLayerPickerOptions(
    seatCard = SeatLayerSeatCardOptions(
        showSeatsTogether = true, // needs a page that names seats-together-v1
        text = { seat, _ ->
            if (seat.sectionLabel == "Floor") listOf("Standing room in front of you") else null
        },
    ),
)
```

**Your own prices.** Show the prices your backend charges on the price rail, the
seat card and the cart, by category and by single seat:

```kotlin
options = SeatLayerPickerOptions(
    pricing = SeatLayerPickerPricing(
        categories = mapOf(
            "stalls" to SeatLayerCategoryPricing(base = 45.0, tiers = mapOf("child" to 20.0)),
        ),
        objects = mapOf(
            "A-12" to SeatLayerSeatPricing(60.0),
            "A-13" to SeatLayerSeatPricing.tiers(mapOf("adult" to 60.0, "child" to 30.0)),
        ),
    ),
)
```

A seat's own price wins over its category's, and what you leave out keeps the
chart's price. `controller.setPricing(...)` changes the prices while the picker
is open, and null gives the chart's own back. They are for display only: charge
from your server.

See the [native picker reference](docs/native-picker.md) for the full component
catalogue, builder context, per-part styling, localization fallback, the
mandatory test-mode label, headless state guarantees, and custom View setup.

Custom View integrations get the same state guarantees as the ready-made picker:
[headless state guarantees](https://docs.seatlayer.io/buyer-sdk/android/native-picker/#headless-state-guarantees).
Which parts your app owns and which the SeatLayer SDK owns is listed in
[application and SDK ownership](https://docs.seatlayer.io/buyer-sdk/android/native-picker/#application-and-sdk-ownership).

## View and XML applications

Use `SeatLayerPickerView` for the exact ready-made tree in an existing View
screen:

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
    onReady = ::observeReady,
    onSnapshot = ::observeSnapshot,
    onClose = ::finish,
)
```

For fully custom Views, bind a `SeatLayerPickerStateHolder` to
`SeatLayerPickerMapView`, collect its `state`, and invoke its typed `controller`.

## Existing raw map API

The `0.2.x` low-level surface remains available and independent from the native
picker:

```kotlin
class RawMapActivity : ComponentActivity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var seatMap: SeatLayerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        seatMap = SeatLayerView(this)
        setContentView(seatMap)

        scope.launch {
            seatMap.controller.events.collect(::handleSeatLayerEvent)
        }
        scope.launch {
            seatMap.load(SeatLayerConfiguration(event = "ev_your_event_key"))
        }
    }

    override fun onDestroy() {
        seatMap.destroy()
        scope.cancel()
        super.onDestroy()
    }
}
```

`load` is a suspending function returning `ReadyInfo`: `protocolRevision`, the
event `mode` (`live` or `test`), `transport` and `eventKey`. Await it before sending
commands. You can call the controller from any thread; the SDK moves the work
to the main thread itself.
Collect `controller.events` inside `repeatOnLifecycle` when a raw screen should
stop observation outside its active lifecycle.

`SeatLayerView` keeps its `0.2.x` behavior, so adding the Compose picker never
changes an existing raw integration. See the [Android 0.3 migration guide](docs/migration-0.3.md)
for dependency choices, lifecycle differences, and an adoption checklist.

### Hold seats with the raw API

Seat selection happens inside the map. A raw integration creates a short-lived
hold and transfers only its opaque id to the host backend:

```kotlin
scope.launch {
    val hold = seatMap.controller.hold(ttlMillis = 10 * 60 * 1_000)
    if (hold != null) {
        checkoutWith(
            holdId = hold.holdId,
            expiresAt = hold.expiry,
            items = hold.items,
        )
    }
}
```

`HoldResult.timeRemainingMillis` can drive a host-owned countdown. The backend,
not the app, inspects those hold items and decides the payable amount.

### Raw commands, events, and configuration

The coroutine controller covers holds, best available, general admission,
tiers, selection, categories, floors, view modes, and camera operations:

```kotlin
val controller = seatMap.controller

val seats = controller.getSelection()
val hold = controller.getCurrentHold()
controller.extendHold()
controller.release()

controller.bestAvailable(quantity = 4)
controller.holdGeneralAdmission(areaId = "floor", quantity = 2)
controller.setSeatTier(seatId = "A-12", tierId = "adult")
controller.selectObjects(listOf("A-12", "A-13"))
controller.setFloor("balcony")
controller.setViewMode(SeatLayerViewMode.Isometric)
controller.setColorblindSafe(true)
controller.zoomToFit()
```

The complete raw command surface is `hold` · `resumeHold` · `extendHold` ·
`release` · `releaseLabels` · `bestAvailable` · `holdGeneralAdmission` ·
`setSeatTier` · `getSelection` · `getCurrentHold` · `selectObjects` ·
`deselectObjects` · `clearSelection` · `selectCategories` ·
`deselectCategories` · `setSelectableObjects` · `setMaxSelection` ·
`getSelectionValidity` · `refreshAccess` · `getGeneralAdmissionAreas` ·
`getFloors` · `setFloor` · `setColorblindSafe` · `setViewMode` · `getViewMode` ·
`zoomIn` · `zoomOut` · `zoomToFit` · `destroy`.

Before using an additive raw command against an older renderer, inspect the
negotiated bundle capability. Unknown events remain available as
`SeatLayerEvent.Unknown`, and unknown value-class strings are preserved rather
than crashing an older application.

```kotlin
if (controller.bundle.value?.supportsCommand("bestAvailable") == true) {
    controller.bestAvailable(quantity = 2)
}
```

`controller.events` emits `SelectionChanged` · `SelectionValidityChanged` ·
`SelectionValid` · `SelectionInvalid` · `SelectionLimitReached` ·
`BuyerAccessExpired` · `BuyerAccessUnavailable` ·
`SelectedObjectsUnavailable` · `HoldChanged` · `HoldRestored` · `HoldExpired` ·
`GeneralAdmissionClicked` · `Hint` · `Error` · `SeatHovered` · `DeckTapped` ·
`Checkout` · `Unknown`. See the [command and event reference](docs/bridge.md) for
the exact contract.

`SeatLayerConfiguration` accepts:

| Option | Purpose |
| --- | --- |
| `event` | Required public event key. |
| `apiBase` | Optional SeatLayer API endpoint override. |
| `publicKey` | Optional publishable SDK key; never provide a secret key. |
| `maxSelection` | Maximum buyer selection. |
| `selectedObjects`, `selectableObjects` | Initial selection and selectable allow-list. |
| `numberOfPlacesToSelect`, `selectionValidators` | Exact-count and adjacency/orphan rules. |
| `buyerAccessToken`, `buyerAccessTokenProvider` | One-shot or renewable private buyer access. |
| `locale`, `messages` | Locale and runtime message overrides. |
| `currency` | Buyer-facing currency. |
| `colorblindSafe` | Accessible palette preference. |
| `initialView` | Flat, isometric, or perspective view. |
| `showsWebSeatTooltip` | Shows the map's own seat tooltip; off by default. |
| `commandTimeoutMillis` | Per-command timeout; defaults to 15 seconds. A command that can place a hold waits at least 45 seconds. |
| `handshakeTimeoutMillis` | Initial ready timeout; defaults to 45 seconds. |
| `hostInfo` | Extra host identification sent with the handshake. |

Private bearer values remain memory-only and are never placed in the page URL
or emitted through public diagnostics. The provider is called with a typed
reason (`initial`, `expiring`, `expired`, `unauthorized`, `reconnect`, or
`manual`); a provider failure is reported without leaking its exception message.

### Layout

Give the map a definite height or make it full-screen. Do not place it in a
`ScrollView`, `NestedScrollView`, lazy list item, or another gesture-driven
container. The venue canvas owns tap, pan, pinch, panorama drag, and immersive
camera gestures; the SDK turns off the scrollbars, over-scroll and zoom controls
that would compete with it.

## Checkout and security boundary

The app selects and holds inventory. A trusted backend inspects and books the
hold after payment or order validation.

- Never ship a SeatLayer secret key in the APK or its configuration.
- Pass only the opaque checkout `holdId` and normal order context to the backend.
- Calculate payable totals from server-inspected hold items, not app input.
- Reuse a stable order id as the booking reference for safe retries.

Private events should use a renewable in-memory provider:

```kotlin
SeatLayerConfiguration(
    event = "ev_private",
    buyerAccessTokenProvider = { context ->
        buyerBackend.mintSeatLayerBuyerAccess(context.reason)
    },
)
```

The map accepts messages only from SeatLayer's own HTTPS address. The SDK blocks
navigation away from it, file access, pop-ups and third-party cookies.

## Selection, cart, holds, and checkout

Seat confirmation with ticket types, general admission and table prompts, and
cart undo are described in
[selection, cart and checkout](https://docs.seatlayer.io/buyer-sdk/android/native-picker/#selection-cart-and-checkout).

The picker serializes inventory mutations and repeated checkout taps. Checkout
returns one `SeatLayerPickerCheckoutHandoff` containing the opaque `holdId`,
server expiry, currency, priced line items, and display total. The ordinary
snapshot intentionally contains only hold status, expiry, and owner, not the
hold id. A successful handoff transfers ownership to the host; closing before
handoff releases picker-owned inventory, while closing afterwards never
releases the host-owned hold. If the host checkout callback throws, only that
exact handoff is rejected and ownership returns safely.

**After your server has booked,** say so to the picker:

```kotlin
controller.markBooked(handoff.holdId)
```

The map shows the seats booked, the clock stops and "You're all set" opens. It
answers false, and changes nothing, for another hold or no hold. `onBooked` comes
after this call, once for each hold. Take a sale from your own server, never from
`onBooked`.

**A big on-sale with a waiting line** needs no code in the ready-made picker:
the button counts down to the opening, says how many are ahead and joins again
after a turn went by, and the header counts the buyer's turn. In a layout of
your own, collect `stateHolder.waitingLine`. It has the page's words (`button`,
`note`, `turn`) and changes once a second during a countdown, apart from
`stateHolder.state`. `controller.joinLine()` joins, and `stateHolder.notices`
has the page's short messages, such as "It's your turn".

**A ticket offer,** such as an early bird, needs no code either. A banner says
its name, its price, how many tickets are left and when it ends. Each price it
sets has the offer's mark, with the price before it struck through. For your own
layout: the composable `SeatLayerPickerOfferBanner`, `snapshot.offer` for its
words, and `snapshot.priceOfferOf(categoryKey, tierId)` for one price.

**A section sold as one whole suite** needs no code either: one card, one cart
card and one price for all of its seats. In a layout of your own, a seat of
`snapshot.selection` that has a `suite` stands for the whole of it.
`snapshot.suites` has the suite's words and its price, the cart lines of one
suite share `suiteId`, and `snapshot.cartCountText` ("1 suite · 12 guests")
takes the place of a ticket count. Show the suite's `price`, never the price of
one of its seats. Removing any one of its lines gives back the whole suite.

On an event that sells whole suites, the handoff keeps one line per seat, each
with its part of the price and the `suite` it belongs to (`id`, `name`,
`seats`): group the lines by `suiteId` to show the order as the picker does.

**A suite sold on request** needs no code in the ready-made picker: a press on it
opens a card that says "Price on request" and a form, and the organizer answers by
email. Nothing joins the cart. In a layout of your own, set
`SeatLayerPickerOptions(suiteRequests = true)` and put a
`SeatLayerSuiteRequestCard` over the map. Or draw it yourself:
`controller.suiteRequest` has every word of the card and the form,
`controller.sendSuiteRequest(name = ..., email = ...)` answers with what is wrong
beside a field or that it was sent, and `controller.dismissSuiteRequest()` takes
the light off the suite. `suiteRequests = false` switches it off: a press on such a
suite then does nothing.

**The view from a seat** opens its card without any code: the venue's own
photograph, or else the picture the page draws, in 3D and on the map. On a card of
your own, `controller.seatStill(seatId)` answers that picture as a JPEG, or null
where there is none, and `controller.openSeatView(seatId)` opens the view itself.
`supportsSeatStill` (3D) and `supportsSeatStillOnMap` say whether the page draws one.
They are extensions: import them from `io.seatlayer.android`.

**Seats together** need no code either. On a card of your own, call
`controller.setSelectionFocus(seatId, count = 3)` for the pressed seat and two free
ones beside it. `snapshot.together` names them, and `confirmPending()` puts all of
them in the cart.

**A lost connection** is said on the map ("You’re offline", "Updating…", "Back
online"), once your app has [`ACCESS_NETWORK_STATE`](#requirements). In a layout
of your own, collect `controller.connectionShown` or draw
`SeatLayerPickerConnectionStatus`. `controller.connection` is the state the page
reports, on the event, run and Season controllers.

**A refused action** is told to the buyer in the picker's language. Your
`onError` gets the raw error with its code. In an error UI of your own, show
`error.buyerMessage` where it is not null: it is the page's own sentence for the
buyer. Never show `error.message`.

## Lifecycle, Back, and recovery

The ready picker installs lifecycle, haptic, and Android Back behavior. A
return from background or host checkout refreshes availability when supported,
reconciles server hold state, reports seats lost to another buyer, and presents
one hold-lapse recovery message. **Select them again** reselects only seats that
remain available; it never pretends an unavailable seat was recovered.

Hardware and predictive Back consume one semantic layer at a time: quantity
prompt → expanded cart → panorama → a suite sold on request → venue 3D → seat
confirmation → focused section → host close. Custom Compose hosts install `SeatLayerPickerLifecycle`,
`SeatLayerPickerBackHandler`, and `SeatLayerPickerHapticEffects`, or provide
equivalent behavior around the same controller.

Ordinary recomposition retains the session. A configuration-handled rotation or
window resize moves the renderer between compact and wide layouts without
discarding cart or camera state. Activity/process recreation creates a new
session; recover a host-retained hold with `initialHoldId` and the same renewable
buyer-access provider, then let the runtime authoritatively resume it. Android
saved state alone is not proof that inventory is still held.

## Adaptive UI, theme, and accessibility

`SeatLayerPickerLayoutMode.Adaptive` uses compact phone chrome, and on a tablet a
wide side panel where the picker has the space for it. A phone held sideways keeps
the phone's layout. Portrait, landscape, tablet, foldable, split-screen, and
resizable windows share one component tree. Safe-drawing and gesture insets keep stock checkout actions out
of system UI.

`SeatLayerPickerThemeMode.Auto` follows Android system light or dark appearance
and updates both native chrome and renderer color roles without remounting the
session. A host can pass an explicit mode or theme. Event branding supplies
the accent, and light or dark the ground; an explicit `SeatLayerPickerTheme`, `SeatLayerPickerStyles`, or
per-part style wins. Interactive geometry never shrinks below 48dp even when
visual padding or radius is customized.

All stock controls expose TalkBack labels, roles, state, enabled/disabled
semantics, and traversal order. The layouts support large font scale without
clipping the bottom action, mirror directional UI in RTL, preserve
runtime-authored accessibility groups, and avoid relying on color alone for
selection, errors, or availability.

## Native component catalogue

Every builder receives `SeatLayerPickerPartContext`: immutable state, the
accepted snapshot, native presentation state, typed controller, resolved theme,
strings, options, global styles, and the style for that part. Each builder also
gets the stock part as its second argument (`defaultContent` in the examples):
call it to decorate the stock component, or leave it out to replace only that
part.

| Builder part | Stock public component |
| --- | --- |
| `Header` | `SeatLayerPickerHeader` |
| `Legend` | `SeatLayerPriceLegend` |
| `FloorSelector` | `SeatLayerPickerFloorSelector` |
| `FloorStrip` | `SeatLayerFloorStrip` |
| `SectionNavigator` | `SeatLayerPickerSectionNavigator` |
| `DockBar` | `SeatLayerDockBar` |
| `AccessibilityFilters` | `SeatLayerPickerAccessibilityFilters` |
| `Map` | `SeatLayerPickerMap` |
| `MapControls` | `SeatLayerPickerMapControls`, `SeatLayerPickerZoomInButton`, and `SeatLayerPickerZoomOutButton` |
| `BestAvailable` | `SeatLayerBestSeatsForm` |
| `SeatConfirmation` | `SeatLayerPickerSeatConfirmation`, `SeatLayerPickerTierSelector`, and `SeatLayerPickerTierChoices` |
| `ConfirmCard` | `SeatLayerConfirmCard` |
| `GeneralAdmissionPrompt` | `SeatLayerPickerGeneralAdmissionPrompt` |
| `TablePrompt` | `SeatLayerPickerTablePrompt`: how many guests at a table. The ready-made seat card asks it itself; this is for a card of your own |
| `CartList` | `SeatLayerPickerCartList` |
| `CartSheet` | `SeatLayerPickerCartSheet` |
| `Venue3D` | `SeatLayerVenue3D` |
| `SeatViewChrome` | `SeatLayerSeatViewChrome` |
| `HoldCountdown` | `SeatLayerPickerHoldCountdown` |
| `HoldLapse` | `SeatLayerHoldLapseNotice` |
| `ActionError` | `SeatLayerPickerActionError` |
| `CheckoutBar` | `SeatLayerPickerCheckoutBar` and `SeatLayerBookButton` |
| `Loading` | `SeatLayerPickerLoadingView` |
| `Error` | `SeatLayerPickerErrorView` |
| `Empty` | `SeatLayerPickerEmptyView` |
| `SuiteRequest` | `SeatLayerSuiteRequestCard` |
| `AccessPanel` | `SeatLayerPickerAccessPanel` |
| `BookedOverlay` | `SeatLayerPickerBookedOverlay` |
| `Toast` | `SeatLayerPickerToastLayer` |

`DockBar`, `ConfirmCard` and `CartSheet` are parts of a phone.
`SectionNavigator` and `SeatConfirmation` are parts of the wide layout. All
others are in both. A view of your own for `Error` or `AccessPanel` loads the map
again with `controller.retry()`.

The test-mode label stays outside the replacement catalogue. Public standalone
controls also include fit, overview, step-out, view-mode, 3D navigation,
colorblind and limited-view actions, `SeatLayerPickerConnectionStatus` (what the map
says about the connection), `SeatLayerPickerLineNote` (what an event's
waiting line says above the cart), `SeatLayerPickerOfferBanner` (the ticket
offer that runs, or the next one), plus `SeatLayerPickerUndoNotice`. The detailed
[native-picker guide](docs/native-picker.md) documents the options, builders,
headless commands, lifecycle duties, and capability matrix.

## Prepare the picker in advance (optional)

Call `SeatLayerPickerPrewarmer.prewarm` when the event screen appears, with the
configuration you will open:

```kotlin
lifecycleScope.launch {
    SeatLayerPickerPrewarmer.prewarm(applicationContext, configuration)
}
```

The page is loaded and kept for the next picker that opens. The event's map comes in
advance too, for an event with a public key and with a page that names
`page-prepare-v1`. Nothing is selected or held, and a buyer's own access is never asked
for beforehand. The page is let go after five minutes, when Android asks for memory, or
with `SeatLayerPickerPrewarmer.cancelPrewarm()`.

`prewarm(applicationContext)` without a configuration starts Android's WebView engine
and fills its cache, and keeps no page. With both, `rendererPageLoaded` in the result is
`false` when only part of the preparation finished; the picker still opens normally. A
picker opened meanwhile waits for the engine.

## Run the sample

```bash
./gradlew :sample:installDebug
```

The sample launches the ready-made Compose picker by default. Every supported
integration path remains runnable through the `MainActivity` intent:

```bash
adb shell am start -n io.seatlayer.sample/.MainActivity \
  --es seatlayerIntegration custom-view \
  --es seatlayerEvent ev_your_event
```

Supported values are `ready-compose`, `branded-compose`, `custom-compose`,
`ready-view`, `custom-view`, and `raw-view`.

To build and test the SDK itself, see [CONTRIBUTING.md](CONTRIBUTING.md).

## What 1.x promises

An app that builds with one 1.x version also builds with every later one. Public names stay, and a setting keeps its meaning. A name that gets a better one is marked as deprecated and works until 2.0.

What can come in any update:

- New values in lists of values, such as error codes, notices and busy states. Keep a default case where you handle them.
- New settings. Pass settings by name, not by position.
- Changes to how the ready-made picker looks and moves. Your own theme, styles and parts stay as you set them.

Each version of the SDK loads one fixed version of the map page. That page changes only when you update the SDK.

## Frequently asked questions

### Which seat map SDK should I use for an Android ticketing app?

SeatLayer gives an Android app a ready-made seat picker in Jetpack Compose, with
View and XML support, live availability, seat holds, best available, and a 3D
view of the venue with the view from each seat for venues up to 60,000 seats.
Every control is native Android UI, and the seat map itself is the SeatLayer map
from the web, shown inside your app. You pay only for sold seats: 100 a month
are free, then 10 cents down to 5 cents a seat, and buyers see no SeatLayer
badge on any plan. The same charts run on the web, iOS, Flutter and React
Native, and your own server and payment provider keep the order and the money.

### How do I add a seat map to an Android app?

For the complete native flow, add the aligned core and Compose artifacts and
place `SeatLayerPicker` in a bounded screen with your event configuration. It
already includes the interactive seating chart, filters, seat confirmation,
cart, holds, 3D/panorama controls for venues up to 60,000 seats, and checkout
handoff. Existing production apps on `0.2.x` can continue to use
`SeatLayerView` and migrate to `1.0.0` when ready.

### What is native in the SeatLayer Android SDK?

Everything around the seat map: the header, filters, seat card, cart, hold timer
and checkout hand-off are Jetpack Compose components or Views you own, and your
code works with typed Kotlin models and controllers, never JavaScript. The seat
map itself is the SeatLayer map from the web, shown inside your app, so seats,
prices, 3D (for venues up to 60,000 seats) and the view from a seat match on
every platform.

### How much does the SeatLayer Android SDK cost?

Building and testing is free: test mode has no time limit, needs no card and
uses no credits. Live, you pay per sold seat: the first 100 sold seats each
month are free, then 10 cents down to 5 cents a seat, with no subscription, and
credits you buy never expire.

### How do temporary seat holds work?

When a buyer goes to checkout, the SeatLayer picker holds the seats they picked
for that buyer for a set time, which you can change per event, so no other buyer
can take them. A hold that is never booked lapses on its own at the server's
time limit, even if Android stops the app. When the app returns to the
foreground, the picker checks the hold with the server, tells the buyer once if
it lapsed, and offers back only the seats that are still free. With the raw
`SeatLayerView`, your code calls `hold()` itself.

### Can I write the integration in Java instead of Kotlin?

Yes, from a Java app with a small Kotlin part. `SeatLayerView` is an ordinary
Android View, and a Java screen can inflate the ready-made `SeatLayerPickerView`
through a short Kotlin binding. The API is Kotlin-first, so keep the code that
drives the map in Kotlin; the rest of the app can stay Java.

### Can I try the Android SDK without an account?

You can see the SeatLayer picker in the live browser demo with no account. To
run the Android sample on live seats, create a test event and start the sample
with `--es seatlayerEvent <your event key>`. Test mode is free, with no time
limit and no card, and it uses no credits.

### Does the Android seat picker support dark mode, RTL, and accessibility?

Yes. The stock UI follows the system light or dark setting live and takes event
or app branding. It mirrors for RTL, scales with large fonts, carries TalkBack
labels and 48dp minimum touch targets, offers the event's accessibility filters
and a colorblind-safe palette, and keeps clear of system bars.

## Continue your Android integration

- [Follow the Android seat-map integration guide](https://docs.seatlayer.io/buyer-sdk/android/)
  for setup, lifecycle, commands, events, and runtime requirements.
- [Read the native Android picker guide](docs/native-picker.md) for the ready
  widget, customization ladder, all 29 builders, public components, headless
  controller, adaptive UI, and capability behavior.
- [Read the command and event reference](docs/bridge.md) for snapshots, command
  availability, lifecycle, checkout ownership and security.
- [Move from 0.x to 1.0](docs/migration-1.0.md), with old and new code side by side.
- [Migrate from 0.3.x to 0.4.0](docs/migration-0.4.md) for the renamed public
  API, the removed parts, and the changed defaults.
- [Migrate from raw Android 0.2.x](docs/migration-0.3.md) without breaking the
  frozen low-level JVM surface.
- [Connect seat holds to secure server-side checkout](https://docs.seatlayer.io/buyer-sdk/holds-and-checkout/)
  without exposing booking credentials in the app.
- [Run the complete checkout example](https://docs.seatlayer.io/examples/complete-checkout/)
  to connect the buyer hold id to payment and idempotent booking.
- [Compare SeatLayer's mobile seat map SDKs](https://docs.seatlayer.io/buyer-sdk/mobile/)
  across native Android, iOS, Flutter, and React Native.
- [Explore SeatLayer 3D seating](https://seatlayer.io/3d-seat-map/) when
  evaluating immersive buyer experiences.
- [Point AI coding agents at the SeatLayer docs index](https://docs.seatlayer.io/llms.txt)
  (`llms.txt`) for an agent-readable map of the documentation.

## SeatLayer SDK ecosystem

| Surface | Package or source |
| --- | --- |
| JavaScript | [`@seatlayer/js`](https://www.npmjs.com/package/@seatlayer/js) |
| React | [`@seatlayer/react`](https://www.npmjs.com/package/@seatlayer/react) |
| Vue | [`@seatlayer/vue`](https://www.npmjs.com/package/@seatlayer/vue) |
| Angular | [`@seatlayer/angular`](https://www.npmjs.com/package/@seatlayer/angular) |
| React Native | [`@seatlayer/react-native`](https://www.npmjs.com/package/@seatlayer/react-native) |
| Flutter | [`seatlayer`](https://pub.dev/packages/seatlayer) |
| iOS | [`seatlayer-ios`](https://github.com/seatlayer/seatlayer-ios) |
| Android | [`seatlayer-android`](https://github.com/seatlayer/seatlayer-android) (this package) |
| Server SDKs | [Node.js, Python, PHP, Ruby, .NET, Java, and Go](https://docs.seatlayer.io/server-sdk/install/) |

## Scale evidence

Benchmarked on public 100,000-, 150,000- and 200,000-seat venue fixtures on 15 September 2026: 200,000 seats chart-ready in 1.95 s, desktop, local production build. Tested at 10,000 simulated concurrent buyers on one 12,000-seat event (18 September 2026): engine-side hold latency p99 9 ms, zero server errors. Method, fixtures and run files: https://github.com/seatlayer/seatlayer-performance. Live 200,000-seat stadium demo: https://app.seatlayer.io/demo/play/century-stadium-200k.

## Versions and support

See [CHANGELOG.md](CHANGELOG.md). Releases follow semantic versioning.

## License

[MIT](LICENSE)
