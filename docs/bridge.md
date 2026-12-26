# Android bridge reference

SeatLayer Android exposes two intentionally separate hosted bridge profiles:

| Surface | Protocol | Native API |
| --- | --- | --- |
| Raw map | revision 1 | `SeatLayerView` and `SeatLayerController` |
| Native picker | revision 2 | `SeatLayerPickerStateHolder`, `SeatLayerPickerController`, and `SeatLayerPickerMapView` |

Adding the native picker does not renegotiate or change an existing raw
integration. Both profiles load the immutable
`seatlayer-js@1.7.19/mobile.html` runtime.

**Wire names are unchanged in 0.4.0.** The 0.4.0 release renames a number of
Kotlin symbols to the names every SeatLayer buyer SDK shares, but every
capability string, command name, event name and snapshot field on this page is
exactly what it was before. A runtime pinned to an older bridge sees no
difference, and a proxy or log that matches on these strings needs no change.
Where a Kotlin name and a wire name now differ — `setLimitedViewHidden` sends
`picker.setLimitedViewFilter`, `setMapInteractionEnabled` sends
`picker.setInteractionEnabled`, `set3DNavigationMode` sends
`picker.setVenue3DNavigationMode`, `setGeneralAdmissionQuantity` sends
`picker.holdGA`, `rejectCheckoutHandoff` sends `picker.rejectHandoff`,
`removeObject` sends `picker.removeCartLine`, and `refreshAccess` sends
`picker.refreshAvailability` — the wire name is the one on this page.

## Raw lifecycle

1. Create one `SeatLayerView`.
2. Collect `controller.events`.
3. Call `load(configuration)` from a coroutine.
4. Await `ReadyInfo` before sending commands.
5. Call `destroy()` when the owning screen is destroyed.

`destroy()` is terminal. Calling `load` again before destruction replaces the
active raw chart and rejects commands still awaiting replies.

The raw controller exposes `ready`, `bundle`, `events`, and `isReady`, plus the
existing selection, hold, GA, floor, accessibility, camera, and private-access
commands.

## Picker lifecycle

One `SeatLayerPickerStateHolder` owns one picker session and controller. A
ready-made `SeatLayerPicker` creates and closes it automatically. Custom
integrations bind the holder to one `SeatLayerPickerMapView` and collect
`stateHolder.state`.

Picker startup is:

1. Install the secure message listener and document-start native adapter.
2. Negotiate exactly protocol revision 2 and required native-picker
   capabilities.
3. Send `sys.init` with `surface.kind = picker`, `chromeOwner = native`, and
   renderer behavior options.
4. Accept `sys.ready` and its initial snapshot.
5. Apply only snapshots with the configured event key, current session id, and
   a strictly increasing revision.

Call `stateHolder.close()` for orderly shutdown. It serializes close, aborts
picker-owned inventory when ready, destroys the controller, and is idempotent.
`SeatLayerPickerMapView.close()` performs that sequence before destroying the
WebView.

## Picker capabilities

The handshake splits capabilities into two sets, and the split is the whole
contract: a required capability the runtime does not advertise fails startup,
an optional one it does not advertise withholds a surface in silence. A buyer
never meets a control whose command the runtime cannot answer.

**Required.** Ten are always required, and three more are required only when
the corresponding option is enabled:

| Capability | Required when |
| --- | --- |
| `picker-session-v2` | always |
| `picker-snapshot-v1` | always |
| `picker-actions-v1` | always |
| `native-picker-chrome-v1` | always |
| `native-chrome-contract-v1` | always |
| `checkout-handoff-v1` | always |
| `checkout-handoff-reject-v1` | always |
| `hold-ownership-v1` | always |
| `cart-line-remove-v1` | always |
| `table-quantity-v1` | always |
| `venue-3d-v1` | `enable3D` |
| `venue-3d-controls-v1` | `enable3D` |
| `seat-view-v1` | `enableSeatView` |

Thirty-four commands and the `picker.snapshot` event are required alongside
them; `enable3D` adds `picker.setBuyerView` and
`picker.setVenue3DNavigationMode`, and `enableSeatView` adds
`picker.openSeatView`.

**Optional.** Absent means the surface is not offered:

| Capability | What it unlocks |
| --- | --- |
| `native-seat-view-chrome-v1` | native panorama caption/badge instead of the runtime's own |
| `viewport-insets-v1` | pushing native chrome bounds into the map's camera |
| `floor-stack-v1` | the floor selector and strip |
| `chart-load-trace-v1` | typed chart-load traces on `chartLoads` |
| `availability-refresh-v1` | `refreshAccess()` on foreground |
| `access-needs-v1` | the runtime-authored accessibility sheet |
| `hold-selection-v1` | `holdSelection()` |
| `seat-view-thumbnail-v1` | the seat-view thumbnail and sightline metadata on a seat |
| `accessibility-focus-v1` | `focusAccessibilityFilter` and `focusNextAccessibleSection` |
| `section-access-counts-v1` | per-section accessible counts |
| `connection-state-v1` | the page's line to the server: `connection.changed` and `snapshot.map.connection` |
| `host-pricing-v1` | the host's own prices: `init.config.pricing` and `picker.setPricing` |
| `hold-mark-booked-v1` | `picker.markBooked`: the host's server has booked the hold |
| `waiting-line-v1` | the waiting line of a big on-sale: `snapshot.line`, `picker.line`, `picker.notice` and `picker.joinLine` |
| `whole-suites-v1` | sections sold as one suite: `snapshot.suites`, `cart.countText`, and the suite of a seat and of a cart line |
| `ticket-offer-v1` | a ticket offer in the page's words: `snapshot.offer`, and `onOffer` on categories and their ticket types |
| `suite-ask-v1` | a suite buyers ask the organizer for: `init.config.askForSuites`, `suite.ask` and `picker.requestSuite` |
| `venue-sketch-v1` | the venue's own blocks on the page while it builds the map: `init.config.venueSketch` and `picker.venueShown` |
| `first-view-v1` | what the picker opens on: `init.config.initialBuyerView`, `chart`, `map` or `venue3d`; left out with `enable3D` off |
| `venue-3d-places-v1` | the levels and zones of the 3D view: `snapshot.map.view3dPlaces`, and `picker.setFloor`, `picker.focusSection` and `picker.overview` in 3D |
| `seat-still-3d-v1` | the view from a seat as a picture, for its card in 3D: `picker.seatStill` |
| `seat-still-map-v1` | the same picture on the map, where `snapshot.features.seatStillOnMap` is true |
| `seats-together-v1` | the free seats beside the pressed one: `count` in `picker.setSelectionFocus`, and `snapshot.selection.together` |
| `table-card-v1` | the map behind the card of a table: its guests as `count` in `picker.setSelectionFocus`, all of it in sight with `picker.frameSeat`, and `snapshot.selection[].screenSize` |
| `cart-lines-remove-v1` | several lines taken off the cart at once: `labels` in `picker.removeCartLine` |

**Present-only reads.** Three capabilities gate no command at all. They say only
that the runtime puts a field in its snapshot, and the SDK decodes that field
when it arrives:

| Capability | Snapshot field it announces |
| --- | --- |
| `category-availability-v1` | `categories[].available` |
| `category-prices-v1` | `categories[].priceMin` and `categories[].priceMax` over the places on sale, and `categories[].wholeSuites` |
| `seat-screen-point-v1` | `selection[].screenPoint` |

`supportsCapability`, `supportsCommand`, and `supportsEvent` expose all three
sets to a host that draws its own chrome.

## Command-table-gated commands

Three camera and focus commands are newer than the required contract and are
gated on the `hello` command table alone, not on a capability string. Each is a
no-op on a runtime that does not list it: the native chrome still works, it
simply does not ask the map for the extra move.

| Command | Kotlin | What it does |
| --- | --- | --- |
| `picker.setSelectionFocus` | `setSelectionFocus` / `forgetSelectionFocus` | marks the seat a card is asking about as the candidate, and clears the mark with the card; with `seats-together-v1` it takes the seats beside it too |
| `picker.setBlockedRegions` | `setBlockedRegions` | tells the map which rectangles native chrome covers, so it never parks a seat under them |
| `picker.frameSeat` | `frameSeat` | brings one seat into the free part of the map, at a given fraction of the visible height |

`picker.closeSeatView`, `picker.focusAccessibilityFilter` and
`picker.focusNextAccessibleSection` are gated the same way, the last two behind
`accessibility-focus-v1` as well.

`picker.joinLine` (`joinLine`) takes the buyer into the waiting line, with
`waiting-line-v1`. It takes nothing and answers `{ joined }`. It is sent once for
each press and never again by itself.

`picker.setPricing` (`setPricing`), with `host-pricing-v1`, takes
`{ pricing: { prices, objects } }`, or `{ pricing: null }` for the chart's own
prices. `prices` is by category key and `objects` by seat or table label; a price
is a number, or `{ base, tiers }` with prices by ticket type. The same value goes
into `init.config.pricing` when the page starts.

`picker.markBooked` (`markBooked`), with `hold-mark-booked-v1`, takes
`{ holdId }`, or nothing for the hold that was handed to checkout. It answers
`booked`, `already_booked`, `no_hold` or `different_hold`.

`picker.requestSuite` (`sendSuiteRequest`), with `suite-ask-v1`, takes
`{ suiteId, name, email, phone, message }` and asks the organizer for the suite of
the last `suite.ask`. It answers `{ sent: true }`, or `{ sent: false }` with
`fields` (`name`, `email`: what is wrong with each) and `messageText`, in the
buyer's language. It does not wait for other commands, and they do not wait for it.

`picker.removeCartLine` takes `{ label }`. With `cart-lines-remove-v1` it takes
`{ labels }` too and gives all of those lines back in one step, such as the standing
tickets of one area (`removeCartLines`). A page without it is sent one command for each
line.

`picker.setSelectionFocus`, with `seats-together-v1`, takes `{ seatId, count }`: the
pressed seat, and how many seats the buyer wants in all. The page selects free seats
beside it and names them in `selection.together` of the next snapshot:
`{ seatId, seatIds, most }`, the seats in the order of their row and the most there
can be. The seat card sends `count: 1` when it opens and the new number at each press.
`{ seatId: null }` ends the question: seats that were added stay, and when the
pressed seat is given back, the page gives back the others with it.

For a table that is sold to a party, the `count` is its guests, and a page with
`table-card-v1` marks as many of its chairs. The number the table is sold for changes with
`picker.setTableQuantity` only. `screenSize: { w, h }` of a selected table is what it takes of
the map round its `screenPoint`, its chairs included.

A seat that its holder sells on has `resale: { seatIds }` in the snapshot's
selection: the seats that go together, itself among them. One id is a seat that is sold
on its own. With `resale-together-v1` the page keeps them together: one chosen chooses
the others, and one given back gives back the others, in one snapshot. Where the
buyer's limit leaves no room for all, none is chosen. For such seats
`selection.together` has all of the ids and `whole: true`: there is no other number of
them. A seat that comes up for sale while the page is open is named alone at first, and
with the others in the next snapshot.

`picker.seatStill` (`seatStill`), with `seat-still-3d-v1`, takes `{ seatId, width }`,
`width` being from 160 to 960 and 720 when it is left out. It answers
`{ image: "data:image/jpeg;base64,…" }`, a 16:9 picture as the 3D view draws it, or
`{ image: null }` where nothing can be drawn. On the map it draws one with
`seat-still-map-v1` too, and only where `features.seatStillOnMap` is true: a page can
know the command and have nothing to draw this venue with. It can take three seconds,
while the camera flies back from another seat. It does not wait for other commands,
and they do not wait for it.

## Picker events

| Event | What it carries |
| --- | --- |
| `picker.snapshot` | the authoritative state; required |
| `seatView.changed` | seat id, title, caption, badge, real/generated flag, drag hint |
| `seat.retap` | the buyer tapped a seat already in the cart; raises that seat's removal question |
| `telemetry.chartLoad` | a typed chart-load trace, with `chart-load-trace-v1` |
| `picker.line` | what the waiting line says now, once a second during a countdown, with `waiting-line-v1` |
| `picker.notice` | `{ message, tone }`: a short message for the buyer, with `waiting-line-v1` |
| `selection.limit` | `{ maxSelection }`: a tap went past the ticket limit and selected nothing |
| `connection.changed` | `{ state }`: `live`, `reconnecting`, `polling` or `offline`, on each change, with `connection-state-v1`; run and Season pages send it too |
| `suite.ask` | `{ suite }`: a press on a suite that shows no price, with `suite-ask-v1` |
| `picker.venueShown` | nothing: the venue's own blocks stand on the page, once and before `sys.ready`, with `venue-sketch-v1` |
| `picker.focusPoint` | `{ seatId, x, y }`: where the seat `picker.setSelectionFocus` names is on screen, with `seat-focus-point-v1` |

`seat.retap` is read only when the runtime advertises it. Without it, a tap on
a seat already in the cart is whatever the runtime does with it, and the SDK
raises no removal question of its own.

`picker.line` carries no snapshot and never changes one. Its `button`, `note` and
`turn` are texts in the page's language, ready to print; a part that is null has
nothing to say. `SeatLayerPickerStateHolder.waitingLine` holds the newest one,
from the event or from a snapshot.

`connection.changed` carries no snapshot. A state this SDK does not know is
ignored. `SeatLayerPickerController.connection` holds the newest one, and
`connectionShown` is what the picker says about it: "You’re offline" after three
seconds, "Updating…" while it comes back, and "Back online" once a snapshot
showed that the seats were read again.

`suite.ask` carries no snapshot, and the suite is no selection: the page lights its
seats and counts them nowhere. It has every word of the card and of the form, ready
to print. The page sends it only to a picker that says
`init.config.askForSuites: true` at its start.
`SeatLayerPickerPresentationState.suiteRequest` holds the newest one until
`dismissSuiteRequest`, a press on another place or a new page.
`picker.deselectObjects` with its `seatId` takes the light off.

`picker.venueShown` comes only to a picker that says `init.config.venueSketch` at its
start: `{ ground, ink, insets, insets3D }`, the colour under the map and the colour
of the text as `#rrggbb`, and what the buttons cover of the map: `insets3D` in a
venue with a 3D view, where a Map/3D control stands on it, and `insets` otherwise.
Both are what `picker.setViewportInsets` takes: `{ top, right, bottom, left, corner }`,
where `corner` is `{ width, height }` from the map's bottom right corner, left out
where no buttons stand there. `SeatLayerPickerStateHolder.venueShown` is true from
then until a new page. The page takes the blocks away with the first
`picker.setViewportInsets` after `sys.ready`, or half a second after `sys.ready`
without one.

`picker.focusPoint` comes once when the focus is set, then on every camera
frame while it stands, in the space of `selection[].screenPoint`. It is read
only when the runtime names `seat-focus-point-v1`, and only for the seat the
card asks about; `SeatLayerPickerStateHolder.focusPoint` holds the newest one.
The glass behind the seat card cuts its hole there. Without the capability it
uses the snapshot's point plus the card's own pans.

## Picker snapshots

The accepted schema is `seatlayer.picker.snapshot/1`. Schema, session id,
revision, and event key are structural identity fields; a malformed value
rejects the snapshot. Optional malformed collections or fields are skipped so
one future or corrupt optional value does not erase otherwise valid live state.

Snapshots include native-chrome truth for event/branding, categories, zones,
floors, sections, selection, confirmed cart lines, hold status, map rung and
filters, availability, optional 3D state, and optional seat-view state.

These additive fields are decoded when a runtime sends them and simply absent
when it does not:

| Field | What the native chrome does with it |
| --- | --- |
| `map.atVenueFit` | dims the whole-venue and zoom-out controls at the exact whole-venue pose |
| `map.canZoomIn` | retires the `+` control at the zoom ceiling |
| `sections[].accessibleFree` | the accessible count beside a section |
| `selection[].screenPoint` | where the seat is on screen, so a card can be placed off it |
| `features.seatStillOnMap` | the seat card asks for a drawn view on the map too |
| `selection.together` | the seats one card asks about: their names, their prices and the count on it |
| `gaAreas[].displayLabel`, `displayType` and `entrance` | what the card of a standing area calls it, and the way in |
| `gaAreas[].bookingMode`, `minOccupancy` and `maxOccupancy` | an area that is sold to one party: its card asks for guests |
| `gaAreas[].wheelchairPlaces` and `wheelchairAvailable` | how many wheelchair spaces of an area are left |
| `selection[].aisle`, `entrance` and `boothType` | where the seat is, on the seat card |
| `selection[].accessibility`, `wheelchairSpaceType`, `restrictedView`, `obstructedView`, `premium`, and the organizer's note | the seat notes on the seat card, and the same words on the cart card |
| `selection[].seatViewThumb`, `sightlineMetres`, `seatViewConfidence` | the photograph from the seat, its distance to the stage, and how the view was produced |
| `line` | the waiting line as of this snapshot |
| `suites[]` | each whole suite that is chosen or held, with its words and its price |
| `selection[].suite` and `cart.items[].suiteId` | the seats and lines of one suite, drawn as one |
| `cart.countText` | "1 suite · 12 guests", in the place of the ticket count |
| `offer` | the ticket offer that runs, or the next one, in the page's words |
| `categories[].onOffer` and `categories[].tiers[].onOffer` | the offer that sets the price: its name, its mark and the price before it |
| `categories[].priceMin` and `categories[].priceMax` | the lowest and the highest price of the places a buyer can take now. Absent on an older page: then the category's own price, or those of its ticket types |
| `categories[].wholeSuites` | what the whole suites of a category cost, or that buyers ask, on a line of their own or in the place of the category's price |
| `cartCompletedFromSelection` | a cart the runtime completed from the current selection |
| error `code` `hold_selection_mismatch` | the hold no longer matches the cart, so Continue replaces it |

The error `code` is an open set: the API's own 409 reasons are promoted into
it. Never treat it as a closed enum. `line_waiting` is a hold asked for outside
the buyer's turn: the seats are free and the cart stays. An error can carry
`details.buyerMessage`, a sentence for the buyer in the page's language; it is
said before any words for the code.

Additive 3D position fields preserve old-runtime compatibility. When all
target/previous/next/3D-section keys are omitted,
`map.reportsView3DPosition` is `false`. When the keys are present, an explicit
`null` previous or next id is retained as an authored same-row boundary rather
than treated as missing data. The explicit 3D target and 3D-focused section are
independent from current selection and 2D section focus.

`seatView.changed` carries typed seat id, title, caption, badge, real/generated
flags, and drag hint. Renderer pixels and gestures remain runtime-owned; native
chrome consumes only the advertised metadata.

Picker categories, selections, and GA inventory use
`SeatLayerPickerCategoryTier`, which retains per-tier currency, restriction,
and buyer guidance. The older raw-map `CategoryTier` remains byte-for-byte
compatible with 0.2.x applications.

After ready, `SeatLayerPickerPhase.Ready.timing` reports monotonic
document-to-hello and document-to-ready spans without changing legacy
`ReadyInfo`. If the runtime advertises both `chart-load-trace-v1` and
`telemetry.chartLoad`, typed traces are emitted from
`SeatLayerPickerStateHolder.chartLoads`; unknown additive fields remain in the
trace's raw JSON.

The SDK does not treat missing availability evidence as sold out. Empty UI is
permitted only when the event reports sales closed or all known inventory is
affirmatively unavailable.

## Picker commands

All inventory mutations are suspending and serialized. Commands that return a
snapshot first wait for a newer revision; when a runtime response omits it, the
controller reconciles with `picker.getSnapshot`.

The public controller groups these behaviors:

- selection: select/deselect/clear, categories, tiers, table quantity, cart-line
  removal and undo;
- policy and filters: selectable objects, maximum selection, price/category,
  accessibility, limited-view seats;
- navigation: section focus, rung, venue overview, floor and all floors;
- map: theme, viewport insets, view mode, 2D/3D buyer view, seat-view open and
  capability-gated close,
  interaction state, camera and 3D navigation;
- inventory: GA, best available, selection hold, resume/extend, abort;
- lifecycle: foreground/background reconciliation and availability refresh;
- checkout: one in-flight handoff, exact-hold rejection on host failure, close
  and back reducers.

Tier confirmation is intentionally ordered: Android sends
`picker.setSeatTier` and waits for its accepted mutation before it sends the
seat confirmation command. A tier failure therefore cannot confirm the seat at
an unintended price.

Hardware and predictive Back use the same semantic reducer. In panorama the
controller sends additive `picker.closeSeatView` only when both seat-view
support and that exact command are advertised. On an older runtime it sends no
unknown command, keeps the session/target unchanged, and leaves the
runtime-owned close affordance authoritative.

Use `supportsCapability`, `supportsCommand`, and `supportsEvent` before invoking
an optional negotiated feature. Required enabled features fail during startup
instead of failing on a buyer action.

## Checkout ownership

`picker.continue` transfers a typed `SeatLayerPickerCheckoutHandoff` containing
the opaque hold id, expiry, currency, line items, and total. Only one handoff
may be in flight. The host callback is invoked exactly once.

If the host callback fails, Android invokes `picker.rejectHandoff` with the
exact transferred hold id and refreshes picker state. Closing a ready picker
uses `picker.abort` before renderer destruction. This prevents ambiguous hold
ownership between the picker and checkout host.

## Lifecycle reconciliation

The ready-made picker reports foreground/background state. On foreground, the
controller uses `picker.lifecycle`; when the runtime does not return a fresh
outcome it optionally calls `picker.refreshAvailability`, then obtains a fresh
snapshot. Hold-lapse recovery is modeled independently from transport errors.

The Compose renderer is movable between compact and wide adaptive branches, so
a host-handled rotation/resize does not recreate the WebView session. Activity
or process destruction is a different boundary: create a new session with
renewed buyer access and, when applicable, the opaque prior hold through
`initialHoldId`.

## Private buyer access

When a `buyerAccessTokenProvider` is configured, picker negotiation requires
native access-provider support. `access.token.request` invokes the provider away
from the UI thread and answers with `access.token.provide` or
`access.token.unavailable`.

Bearer values stay in memory. Provider exception text is intentionally not
sent to the hosted runtime, logs, snapshots, callbacks, or diagnostics.

## Errors and forward compatibility

Both profiles throw the sealed `SeatLayerException` family:

- `Transport`: WebView load, secure bridge, renderer, or timeout failure.
- `Incompatible`: no common protocol or a missing required capability.
- `Bridge`: structured runtime/command rejection.
- `Destroyed`: use after terminal teardown.

Unknown raw protocol-1 events remain `SeatLayerEvent.Unknown`; open value
classes preserve unknown strings. Picker snapshot optionals are additive and
tolerantly decoded while structural identity stays fail-closed.

Every command carries a correlation id and timeout. A command that can place a
hold waits at least 45 seconds, longer than the page waits for the server.
Replies arriving after a timeout, reload, or destroyed session are discarded.

## Bridge security

The exact production page is:

```text
https://cdn.seatlayer.io/seatlayer-js@1.7.19/mobile.html
```

The AndroidX WebKit listener accepts only main-frame messages from the exact
`https://cdn.seatlayer.io` HTTPS origin; omitted port and explicit port 443 are
equivalent, and all other ports/paths/user-info/query/fragment forms are
rejected. Top-level navigation is locked to the exact page URL.

The implementation has no unrestricted `addJavascriptInterface`. File access,
content access, mixed content, automatic popups, multiple windows, and
third-party cookies are disabled. Renderer-process exit becomes a typed
transport failure instead of a silent blank view.

## Version pairing

Use matching versions of the Android core and Compose artifacts. 0.4.0 moves
the hosted renderer pin from `0.71.5` to `1.2.0`, 0.5.0 to `1.2.1`, 0.6.0 to
`1.7.9`, 0.7.0 to `1.7.14`, 0.8.0 to `1.7.16` and 0.9.0 to `1.7.19`. Wire names are
unchanged; a command that can place a hold waits at least 45 seconds, and the page has
45 seconds to report ready.

| Component | Version |
| --- | --- |
| Android core | `0.9.0` |
| Android Compose | `0.9.0` |
| Hosted SeatLayer mobile runtime | `1.7.19` |
| Raw bridge protocol | `1` |
| Native picker bridge protocol | `2` |
| Picker snapshot schema | `seatlayer.picker.snapshot/1` |
