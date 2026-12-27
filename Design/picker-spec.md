# SeatLayer buyer picker — implementation specification

The buyer picker is one design with four implementations. The Flutter package
in this repository is the reference: it is built entirely from
[`tokens.json`](./tokens.json), and the iOS (SwiftUI), Android (Compose) and
React Native SDKs are expected to be built from the same file plus this
document, without reading Dart.

This document is the contract. [`components.md`](./components.md) is the
catalogue of names and slots that goes with it; where the two disagree, this
document is newer. Every number, colour, duration, curve, haptic strength and
buyer-facing string cited here is a **token name**, and every token name
resolves in `tokens.json`. Literals appear only where the design deliberately
has no token — a percentage tint, a hairline, a ratio — and each of those is
called out as a fixed recipe constant.

Names in **Dart file** rows are the reference implementation's files, given so
a porting engineer can find the behaviour if a sentence here is ambiguous. They
are not part of any public contract.

---

## 1. Principles

**1.1 One snapshot model.** Every surface in the picker reads one *picker
snapshot* and calls back into one *controller*. No component fetches, computes
availability, or holds its own copy of the cart. A snapshot carries `event`,
`map`, `sections[]`, `categories[]`, `zones[]`, `selection[]`, `cart`, `hold`,
`access`, `capabilities` and `branding`. When two surfaces would disagree, they
are reading different things and one of them is wrong.

**1.2 Native chrome over a web-drawn map.** The venue itself — seats, sections,
labels, the 3D scene — is drawn by the SeatLayer runtime inside a web view. Every
other pixel in this document is drawn natively, over it or beside it. The
runtime never draws buyer chrome on a native host: a runtime advertising
`native-chrome-contract-v1` is told at `init` to suppress its own panel, rail,
dock, tray and seat-view words, and the native SDK owns them from that moment.

**1.3 The web picker's phone layout is the floor, and its numbers are the
tokens.** The design was not invented natively. Every size, weight, radius,
duration and curve in `tokens.json` was extracted from the web picker's phone
stylesheet, so a buyer who meets the product on the web and then in an app meets
one thing. A native port may not "improve" a number; it may only add what a
native platform can do that a browser cannot.

**1.4 Native adds physics, haptics and gestures on top.** The web picker
animates with fixed-duration tweens. A native picker answers a finger with a
simulation: the cart sheet and a swiped row settle from wherever the finger left
them, at the speed it left them at (`motion.physics.*`). Native also adds the
haptic vocabulary in `haptics` and platform gestures — swipe-to-open, swipe-to-
remove, swipe-down-to-dismiss. Nothing in this layer may change *what* happens,
only how it feels.

**1.5 Everything is a token or a style slot.** A host retunes the picker
without forking it. Sizes come from a layout token set, colours and type from a
theme, per-element looks from named style slots, and every buyer-facing string
from an overridable string set. A port that hard-codes a number has broken the
contract even if it looks right.

**1.6 Reduced motion is a first-class state.** When the viewer asks for less
movement, every duration in `motion.duration` collapses to zero. Motion that has
no reduced form — the fly-to-cart indicator, a staggered arrival, the seat
card's invitation — is **skipped**, not played instantly (`motion.reducedMotion`).
Sequenced work must not wait on a skipped animation: the seat card commits on
the press and departs on the same tick under reduced motion.

**1.7 44 pt is the floor.** `size.minimumHitTarget` is the smallest touch
target anywhere in the picker. Ink may be smaller — a price chip is
`size.legendChipHeight` of ink, a remove glyph is `size.denseRemoveSize` — but
the target that receives the press is never below the floor. Where ink and
target differ, the larger target is centred on the ink and must not steal
presses from a neighbour.

On a phone the close ring, the price chips, the halves of Map | 3D and the
map's discs are laid out smaller than the floor and keep that size and place.
`PickerTapArea` (`lib/src/picker/picker_tap_area.dart`) gives each the square
of 44 around it: the picker's root takes a press that lands on no control,
inside that square, for the control. The square moves off a neighbour where it
has room on its other side, and between two close controls the nearer takes
the press. It never takes a press from a control, from anything drawn over the
control that answers a tap or covers it, or for a control that does nothing. A
press given to a control on the map still puts the map in the arena and marks
it as chrome's, so the map is turned down as it is for a press on the control.

**1.8 Both themes, always.** `color.light` and `color.dark` are complete ground
sets. A mode owns only the ground roles; the accent, the accent ink, the font
and the host radius are the organizer's brand and are identical in both modes.
Three surfaces deliberately ignore the resolved mode and are always dark: the 3D
scene chrome (`color.dark.immersive*`), the seat card's photo-strip pills, and
the seat-view caption — each floats over imagery that can be any colour.

**The picker keeps its look around the 3D scene.** The header, the price band,
the cart sheet with its button, the map's buttons and the Map | 3D control are
drawn in the resolved mode while the scene is up, exactly as over the flat map,
and the system bars stay with them. Only what is written straight on the scene
is dark glass: the scene's own controls and captions (§3.14), the test chip, the
connection status, the toasts and the notices.

---

## 2. Layout and breakpoints

### 2.1 Two compositions, keyed off the container

Measure the **picker's own container width**, and take the wide composition
only on a tablet:

| Composition | Rule |
| --- | --- |
| compact (phone) | container width below `size.phoneBreakpoint`, or any phone |
| wide | container width at or above `size.wideBreakpoint`, on a device whose shortest side is `size.tabletShortestSide` or more |

Between the two the compact composition holds.

**A phone is a phone however it is held.** Turned sideways a phone is 844 to
932 wide but only 390 to 430 tall. That is past both breakpoints, but the side
panel is built for a tablet's height: on a phone its column overflowed. So the
device's shortest side decides, never its width alone. The same rule holds for
`showSeatLayerPicker`'s adaptive presentation: the dialog is for a tablet 700
or more wide, and a phone held either way opens full screen.

**The sides are the picker's own to keep clear.** Held sideways, a phone's
camera cutout or curved edge is a side inset (52 points on a Pixel 7). The
picker keeps every part of itself inside the side insets, on its own ground,
whether or not the host wraps it in a SafeArea; the top and bottom stay with
the header and the cart, as before. Everything in §3 describes the
compact composition unless a row says otherwise; the wide composition moves the
cart into a side pane and the Map/3D control into the corner-control stack, and
otherwise reuses the same components.

**The wide composition.** The header spans the width; under it the map and a
side panel `size.widePanelWidth` wide share a row. The panel stands at the end
edge, on `color.*.surface`, with a `color.*.divider` hairline on its **start**
edge — the edge that meets the map, so the hairline mirrors with the panel in a
right-to-left locale.

```
Header   brand · name over "date · venue" · sales-closed pill · hold pill · close
┌ map surface ──────────────────────────┐┌ panel ───────────────────────┐
│ top-start  test chip                   ││ strings.ticketPrices heading │
│ seat card / prompts / status overlays  ││ price list (named rows)      │
│ bottom-start (empty by default)        ││ floor strip (multi-floor)    │
│ bottom-end control column, top down:   ││ strings.yourSeats heading    │
│              Venue (section framed)    ││ best-seats card              │
│              Map | 3D · Rotate / Move  ││ cart list (scrolls)          │
│              ♿ · + · −                 ││ action error                 │
│                                        ││ summary line                 │
│                                        ││ full-width checkout button   │
└────────────────────────────────────────┘└──────────────────────────────┘
```

- **Panel headings.** `strings.ticketPrices` over the price legend
  (`strings.seatCategories` where everything is free, §3.2), drawn only
  while the chart has a for-sale category; `strings.yourSeats` over the
  best-seats card and the cart, drawn in every phase but the first load.
  `size.widePanelHeadingFontSize` at w700 in `color.*.mutedText`, padded
  `size.widePanelPadX` at both sides, `size.widePanelHeadingPadTop` above
  (`size.widePanelSeatsHeadingPadTop` above the seats heading) and
  `size.widePanelHeadingPadBottom` below, start-aligned. **Drawn as given**: no
  port upper-cases them in code, which breaks Turkish. Each is exposed to
  assistive technology as a heading.
- **The tickets keep the panel's padding**: the cart's cards stand
  `size.widePanelPadX` from both edges, in line with the headings and the
  checkout button.
- **The best-seats card belongs to the empty cart**, as in the phone's sheet
  (§3.11). The first ticket takes its place under the heading, and the card is
  back when the cart is empty again. A seat whose card still asks is not a
  ticket yet, and leaves it standing.
- **The control column stands at the map's bottom end**, `size.mapAnchorInset`
  from both edges, and grows upward: the way back joins its top, so nothing
  below it moves.
- **The prices are a list**, one row per for-sale category (§3.2, wide).
- **The foot is the phone sheet's foot**: the summary line —
  `strings.noSeatsSelected`, or `strings.ticketCount(n)` with the total at the
  end — `size.footTotalGap` over one full-width button at
  `size.checkoutButtonHeight`, padded `size.widePanelPadX` at the sides, 8
  above and 12 below. The button follows the checkout button's label ladder
  (§3.10) with
  `strings.holdAndCheckout` as its label, and `strings.continueToCheckout` once
  the seats are held. With an empty cart it reads `strings.findBestSeatsCta`
  and is **off** — the best-seats card above it is the way to seats — but only
  where that card can exist, the gate the phone's button uses
  (`enableBestAvailable` and not `readOnly`); otherwise it reads
  `strings.selectSeats`, off. The state comes from the ladder's own
  find-best-seats flag, never from comparing label text.
- **Large text keeps the tickets in reach.** The tickets scroll in the height the
  prices leave them. Above a text size of 1.3 those can take all of it, so there
  the prices, the best-seats card or the tickets scroll as one list over the
  foot. The foot's button takes a second line where its
  words need one: they are never cut.
- **The checkout button closes the panel.** The bottom safe inset is taken once,
  under the button.
- **The header's second line** is `event.startsAtLabel` and `event.venue`,
  joined by ` · ` (§3.1).

### 2.2 The compact column

```
Header                                     size.headerHeight  + top safe area
Price rail band                            size.topRailHeight          (row)
┌ map surface (runtime web view) ─────────────────────────────────────────┐
│  top-left anchor    test chip · 3D back pill                            │
│  top-right anchor   Map | 3D control                                    │
│  left-rail anchor   floor rail (host opt-in)                            │
│  bottom-left        level button (multi-floor)                          │
│  bottom-right       ♿ control, then the zoom discs                      │
│  bottom-centre      toast · hold-extend prompt                          │
│  seat card / prompts / status overlays                                  │
│  (no section dock on any width by default — host opt-in; see 3.6)       │
└─────────────────────────────────────────────────────────────────────────┘
Cart sheet (collapsed)          the cart's row + bottom safe area
```

**Corners follow the reading direction.** "left" and "right" in the diagram
are the start and end edges: in a right-to-left locale the test chip, the
floor rail and the section way-back stand on the right, and the control column,
the Map | 3D control and the 3D Rotate / Move pair on the left, as the header and
the price rail already mirror. The venue itself never mirrors: it is the
runtime's drawing of a real place.

The header, the price rail and the cart sheet are **rows of the same column**:
the map surface begins and ends where they do. Everything else in the diagram is
**stacked on the map**.

### 2.3 Viewport insets

The runtime frames a section, a floor or a fitted venue inside the rectangle it
believes it owns. Chrome that stands *on* the map must therefore be reported to
it, or a focused section lands half underneath the dock. A runtime advertising
`viewport-insets-v1` accepts a report of the bands the native chrome covers.

Reported (they stand on the map):

- the test chip, and the 3D back pill it steps below
- the Map | 3D control
- the floor rail
- the section dock **only where a host has opted in** — it has no phone form of
  its own — plus the lift it then applies to the bottom anchors
- the immersive scene's own top and bottom chrome

Not reported (they are rows, and the map surface already ends at their edge):

- the header
- the price rail band
- the cart sheet, collapsed or open
- the **seat card**, on a runtime that can pan a seat (`picker.frameSeat`,
  runtime 0.80.2+): the card's band is folded into the pan instead (§3.8.2).
  Only an older runtime gets it as an inset.

Rules for the reporter: coalesce to at most one report per frame, never send
the same numbers twice, floor negative or non-finite sides to zero, and forget
what was sent when a runtime goes away — a fresh runtime frames against its
whole surface until it is told otherwise. Dart file:
`lib/src/picker/picker_viewport_report.dart`.

### 2.4 Chrome over the map takes the whole touch

Everything in 2.3's "reported" list stands *on* the map, and the map is a
platform view on every mobile platform. One physical tap on a control drawn
over it must reach the control and nothing else — never the control and a seat.

The hazard is platform-level, not layout-level. On iOS the embedded web view
lives in the engine's touch-intercepting view, which holds each touch until the
gesture layer says who won it: given to the map it is released to the web view,
given to someone else it is swallowed, and **given to nobody it is delivered to
the web view anyway**. Hiding the map from hit testing is therefore the leak,
not the fix — the map has to take part in the contest and lose it.

Every port holds three rules:

1. The map takes part in gesture resolution for **every** touch inside its
   band, including touches that landed on chrome. It must never be excluded
   from hit testing while chrome is up.
2. The map claims eagerly — on press, before any movement, which is what its
   pan and pinch feel is built on — **except** where the same press landed on
   chrome, where it resigns and the platform view is told it lost.
3. Chrome over the map must be a control that competes for the touch. A
   passive observer that watches touches without claiming them leaves the map
   as the only claimant, and the tap lands twice again.

The controls this covers are every one in 2.3's reported list plus the corner
discs (3.5), the Map | 3D control (3.3), the test chip (3.4), the floor rail
(3.7), toast actions (3.12) and the buyer-facing state prompts (3.13) — that
is, anything at all that is drawn inside the map's rectangle.

Surfaces that take the whole map — the seat card, loading and error states —
additionally tell the runtime to stop accepting input at all
(`picker.setInteractionEnabled`), so the map is quiet as well as unclaimed
while a decision is open.

**The second guard, on the runtime's side.** The three rules
above are necessary and, on iOS 26, not sufficient: measured on the
simulator, the platform view is told it lost 134 ms before the finger lifts
and WKWebView is handed the touch regardless, so a tap on a corner disc still
selected the seat under it. A guard sent on pointer-down cannot win that race
(a bridge round trip is ~180 ms against a 24 ms tap). So every piece of
chrome standing on the map also reports its **rectangle** — in the map's own
logical px, from the map surface's top-left — and a runtime advertising
`picker.setBlockedRegions` in its `hello` command table swallows any pointer
sequence that starts inside one, before its gesture machine or canvas sees it.

Rules for the reporter, the same shape as the insets: the whole list on every
send, replaced not merged; at most one send per frame; never the same list
twice; a control that unmounts takes its rectangle with it; the list is
cleared (`[]`) when the composing layout leaves; and nothing is sent to a
runtime whose command table lacks it. Every control in this section's list
carries the region: the corner discs and their columns, the Map | 3D control,
the test chip, the floor rail, the floor selector, the dock and the wide
layout's rail. The region draws nothing and takes no pointer of its own — the
control underneath still competes for the touch exactly as rules 1–3 require.

Dart files: `lib/src/seat_layer_map_chrome.dart` (the stack, the scope and the
recognizer), `lib/src/picker/picker_blocked_regions.dart` (the region, the
registry and the command), `lib/src/picker/picker_adaptive_layout.dart` and
`lib/src/picker/picker_map_controls.dart` (which compose them).

### 2.5 Safe areas

The bottom safe inset is absorbed once, by whichever surface owns the bottom
edge at that moment:

- open sheet — the sheet's own container carries it, and every height ceiling
  adds the same amount so no content box shrinks
- collapsed — the same container carries it, and it is the foot that sits
  above it in both states. Padding the foot instead would shorten the pay
  button inside it rather than lifting it off the home indicator
- section dock — where a host has opted into one, the dock carries it, and the
  lift it applies to the bottom anchors is `size.dockBarHeight` plus the same
  inset. With no dock — the default on every width — the bottom anchors sit at
  `size.mapAnchorInset` from the map's own bottom edge and nothing is reported

---

## 3. Components, in buyer order

Each section gives: anatomy, tokens, states, copy, motion, gestures and haptics,
accessibility semantics, the snapshot fields it reads and the capabilities that
gate them, and the reference file.

### 3.1 Header

The header's hold pill is drawn for as long as a hold is live: it is the
picker's ONE clock. There is no hold clock anywhere on
the cart sheet, in either state, and no "display buffer" on it — the pill shows
the full server hold. This deliberately departs from the web's
`data-peek-clock` rule, under which the pill stepped aside while a peek bar
carried the clock; there is no peek bar any more (§3.9), and a clock inside a
button read as clutter on the phone.

**Name** `SeatLayerPickerHeader` · **slot** `headerStyle` · **file**
`lib/src/picker/picker_header.dart`

**Anatomy.** A row of `size.headerHeight`, on the picker's own ground — the
header's own style slot, which defaults to `color.*.surface` with `color.*.text`
on it; a ground and its ink are always resolved as a pair, never from two
independent tokens (a host that darkens `background` for the map must not
lose the event name) — with a hairline of `color.*.divider` under it. Start
(the left in a left-to-right language, the right in Arabic or Hebrew): the
brand mark, a square of `size.headerLogoSize` at `radius.headerLogo`, filled
with the accent and carrying either the organizer's logo image (cover-fitted) or
the first letter of the brand or event name in `color.*.onAccent` (on a brand
accent: the organizer's ink where it reads at 3:1, else white where white
does, else `#1A1200`, the web picker's rule from runtime 1.0.1). Centre: the
event name at `size.headerNameFontSize` w700, one line, ellipsized. End, in
order: the hold pill, the sales-closed pill, the close ring. The row's padding
is directional: 12 before the mark on a phone (16 / 12 / 4 / 12 start / top /
end / bottom on the wide header), so the mark stands as far from its edge in
Arabic as it does in English.

**The wide header's second line.** Under the name (16, w800), one line at 12 in
`color.*.mutedText`, ellipsized: `event.startsAtLabel`, then `event.venue`,
joined by ` · ` — "Sat 15 Aug · 15:00 · Wrenmoor Park". Either part may be
absent, and with neither there is no second line. **The date comes only from
`event.startsAtLabel`**, which the runtime writes in the event's own time zone
and the picker's language. `event.startsAt` is an instant: a port never formats
it on the device, because the device's zone is not the venue's, and a buyer
abroad would read a wrong hour, which is worse than none. The phone header
stays one line and draws no date.

The venue-and-date meta line is **not drawn** on a phone. The event name alone
is the identity.

**Close ring.** A circle of `size.headerCloseSize` at `radius.pill`, hairline
`color.*.divider`, glyph in `color.*.mutedText`; the press target is expanded to
`size.minimumHitTarget` centred on it. Copy `strings.close`. The event's name is a heading of its own and Close its
own button; merged, a screen reader read them as one button.

**Hold pill.** Drawn for as long as a live hold exists, whoever owns it
(the clock is always in the header; a host that draws
its own clock turns it off with the `showHoldPill` option). A true pill (`radius.pill`), a
dot and `m:ss` in `type.pill`, tabular figures, with a `size.minimumHitTarget`
reach. Resting look is the accent mixed lightly into the surface with accent-
toned ink; while expiring it inverts to the full accent with `color.*.onAccent`
and its dot pulses. Copy `strings.heldFor`. It is never hidden while the hold
lives: the countdown is said once, here.

**Sales-closed pill.** Same pill geometry, deliberately neutral — the text
colour on a lightly text-tinted surface, never the accent. Copy by the reason
(§3.13.4). A padlock glyph leads it. It takes at most half of the header and ends
in an ellipsis past that: the cart says the same in full.

**States.** compact / wide; with and without a hold; expiring; sales closed;
event name known from the host before the runtime reports it (the runtime's name
wins once it arrives, and the swap must not be visible as a second load).

**Motion.** Pill entrance uses `motion.duration.enter` on
`motion.curve.easeEnter`, sliding a few points from the trailing edge with a
slight scale-up. The expiring dot pulse is a slow infinite breath and is skipped
under reduced motion.

**Haptics.** `haptics.holdCreated` when a hold appears, `haptics.holdEnding`
when the countdown crosses into its final minute, `haptics.holdExpired` when it
runs out. The first snapshot of a session fires none of them
(`haptics.note`).

**Accessibility.** The header is a banner. The event name is a heading. The
countdown updates politely, not assertively — it must not interrupt a screen
reader every second; announce it on the minute and on the expiring transition.

**Snapshot.** `event.name`, `event.venue`, `event.startsAtLabel` (optional
string; absent until the runtime sends it), `event.salesClosed`, `event.salesState`
(optional string), `branding.logoUrl`,
`branding.brandName`, `hold.active`, `hold.expiresAt`, `hold.owner`.

### 3.2 Price rail, chips and All prices

**Name** `SeatLayerPriceLegend` · **slots** `legendChipStyle`, `chipShape` ·
**file** `lib/src/picker/picker_legend.dart`

**Anatomy.** A band of its own between the header and the map, height
`size.topRailHeight`, on `color.*.surface` with a `color.*.divider` hairline
beneath. It is not floated over the map: on a busy chart the seat numbers read
through the gaps, and the last chip clipped under the Map/3D control. Inside it,
one horizontally scrolling row of chips, indented by the rail's own 10 pt of
horizontal margin (12 on wide).

**On the wide composition the prices are a list, not a rail.** The panel has
the room to name every price, so under the `strings.ticketPrices` heading each
for-sale category is a row: a disc of its colour at `size.widePriceDotSize`,
`size.widePriceDotGap`, its name (`size.widePriceFontSize`, w600, one line,
ellipsized, flexible), `size.widePriceDotGap`, and its price at the end
(`size.widePriceFontSize`, w800, tabular figures; a spread has both ends,
`{min}–{max}`, because a row has the room a chip has not; where large text and a
long price would leave the name under 40 per cent of the row, the price goes
under the name, still at the end). Rows are at least `size.widePriceRowHeight`
tall, padded `size.widePriceRowPadX`, so the words line up with the headings at
`size.widePanelPadX`. A row is the chip's toggle: pressed, the map shows only
that category (with focus); pressed again, everything. The selected row takes
the accent at 9 per cent behind it, at `radius.control`, and its words in the
accent's readable ink. A sold-out price is struck through, its words in
`color.*.mutedText`, its disc at `opacity.legendSoldOut`, and it stays a toggle.
The list scrolls inside `size.widePriceListMaxHeight`, so a long one never
pushes the buyer's seats out of the panel. The phone's grey "not available"
key is not part of the list. Accessible name: the chip's (name — price, and
`strings.soldOutTitle` when sold out), as a button with its selected state.

The band keeps the picker's own palette and its place while the 3D scene is up.

**Chips.** Height `size.legendChipHeight` of ink inside a
`size.minimumHitTarget` reach, `radius.chip`, ground `color.*.background`,
hairline `color.*.divider`, label at `type.legendChip` with tabular figures. The
chip's padding is 7 leading and 9 trailing, not symmetric. A leading dot of
`size.legendChipDotSize`. Selected chips take the accent ground and
`color.*.onAccent`, and the dot gains a ring in the ink colour so the colour key
survives the inversion.

On the **light** theme the dot is drawn as the category colour mixed into the
surface with a full-strength ring of the category colour — matching how the map
tints sections on light. That ring is 1.5 pt drawn **outside** the dot and takes
no layout room, so a `size.legendChipDotSize` swatch of 7 measures 10 pt of ink.
Dark keeps the flat dot. This is a fixed recipe, not a token.

**Amount rule.** A single price prints as itself; equal minimum and maximum
print once; otherwise `{min}+` via `strings.fromPrice`'s sibling formatting. A
category with no configured price shows its **name** instead of an amount.
`priceMin` and `priceMax` are what the page counted over the places a buyer can
take now (`category-prices-v1`); without them they are the category's own price,
or the lowest and highest of its ticket types.

**Free.** An amount of exactly 0 reads `strings.free`, here and on every surface
that prints one: the seat card, the ticket types, the cart and its total. An app
that formats amounts itself writes that amount too. On an older page a category
at 0 may be one without a price, so there it shows its name. Where nothing on
sale costs anything, the chips and the rows show **names only** and no offer, and
the panel's heading reads `strings.seatCategories`.

**Whole suites.** `wholeSuites` on a category is there only where its two prices
are not the whole answer. With `beside`, single seats of the category sell too:
the suites get a line of their own right after the category's, with the
category's colour, `wholeSuites.label` as its name and the suites' prices. Without
it, the suites' prices stand in the place of the category's. Both prices are null
while buyers ask for all of them, and `priceText` ("On request", in the page's
words) stands there. Every line of a category is the same toggle, and an offer's
mark and struck price belong to the category's line alone.

**All prices.** Always the first chip, pinned so it never scrolls away, and
inset a further 1 pt inside the rail's own margin. The way out of a filter wears
the band's own `color.*.surface` at w750, where a named category wears
`color.*.background` at w800. Copy `strings.allPrices`. It is selected whenever
no filter narrows the map, and pressing it clears both the band filter and any
pinned category. While the scroller has scrolled, the pinned
chip carries a halo of the band ground so chips slide *under* it rather than
through it; at rest the halo is off so the first price keeps its rounded end.

**Framing — both directions carry it.** Turning a band **on** frames that
band's seats. Turning a band **off** — by `All prices` or by re-pressing the lit
chip — frames the **whole venue**: every section on screen, section focus
released. Not the pose the band was entered from, and not the section the buyer
had drilled into before that.

Both exits must ask the runtime for the framed path
(`setCategoryFilter(…, focus: true)`). The unframed path applies the filter and
leaves the camera alone, which strands the buyer inside their drill-in while the
block melt runs underneath seats drawn at full strength — the map returns washed
out, its seats behind grey shells. Restoring only the camera, or camera plus
section, were both tried and both read as a failure: the honest reading of "all
prices" is the venue.

One exception the runtime owns: while the accessibility filter is still on,
clearing the band returns to *that* filter's framing rather than to the whole
venue — the map must keep answering the filter that is still active.

**Edge fade.** The scroller masks `size.legendRailEdgeFade` of its leading edge
once scrolled, and of its trailing edge while more chips remain. Mirrored for
right-to-left.

**The key at the end.** One grey swatch, `strings.notAvailable`, after the last
price. The map paints ONE inert grey disc for every seat a buyer cannot take —
someone else's hold, a sale, a seat never put on sale — so the key explains it
once. It used to be two entries with two drawings, a padlock for "held" and a
diagonal for "sold", which taught a buyer a distinction they can act on either
way. It is deliberately **not a chip**: it filters nothing, so it wears no
pill, no hairline and no press target, and it is not a toggle to assistive
technology.

**Sold out.** A sold-out category keeps its chip, struck through, at
`opacity.legendSoldOut`, its dot in `color.*.mutedText` (the grey the map paints
on a seat nobody can take) — removing it would silently rewrite the price ladder
the buyer was reading. It **stays a toggle**: a tap switches the filter on and
off like any other chip, so a buyer who pinned it can switch it off from the
chip they switched it on with. Selected, it takes the accent ground at full
strength and keeps the strike. Its accessible name ends with
`strings.soldOutTitle`. Only a runtime that advertises
`category-availability-v1` reports `free`, and only there is `free: 0` sold out:
an **absent** figure means *unknown*, never zero, and is never struck.

**States.** idle / selected / sold out (struck, still a toggle) / selected and
sold out; empty (the band is not drawn); over the 3D scene (as over the map).

**Motion.** On first reveal the chips stagger in on `motion.duration.stagger`
between children, each on `motion.curve.easeEnter`. Filtering does not re-animate
the rail.

**Accessibility.** Each chip is a toggle with a pressed state; its label is the
category name and amount, plus a sold-out suffix where it applies. The rail is
a single group named for ticket prices.

**Snapshot.** `categories[]` (`key`, `label`, `color`, `priceMin`, `priceMax`,
`wholeSuites`, `available`, `notForSale`), `map.categoryFilter`, `event.currency`. Live free
counts are the runtime's `category-availability-v1` reporting, sent per category
only once it is counted (`free`); `available`, which reads zero before counts
arrive, is never taken as sold out, because a figure the buyer cannot trust is
worse than no figure.

**Command.** `picker.setCategoryFilter { keys, focus }` — the first press
filters and drills in, the second clears.

### 3.3 Map | 3D | List control

**Name** `SeatLayerPickerViewModeControl` · **file**
`lib/src/picker/picker_map_controls.dart`

3D is there where the event offers it **and** the device can render it, List
where the page names `seat-list-v1` and the app has not switched it off
(`enableList: false`). With neither there is no control. The list is a part for as
long as it is up, also where it is switched off: an app can open it from a button of
its own, and the buyer can leave it here.

**Anatomy.** A segmented track at `radius.pill` on the plate of the map's
buttons (§3.5), height `size.viewModeControlHeight`, holding two or three
segments of `size.viewModeButtonMinWidth` × `size.viewModeButtonHeight` at
`size.viewModeLabelFontSize`, letter-spaced, in `color.*.mutedText`. The
segments sit on a 3 pt bed **inside** the track's own line — the hairline is
part of the track's measured height, not painted over it. The active segment
takes the accent ground and `color.*.onAccent`.

On a phone it lives in the map's **top-right** corner, on the line below the
price rail — the rail owns the band, the control owns the corner. On wide it
joins the corner-control stack as two discs: Map / 3D
(`SeatLayerPickerViewModeButton`) and Map / List (`SeatLayerPickerListButton`).

**Copy.** First `strings.mapView` (accessible name `strings.flat2dMap`), then
`strings.venue3D` (accessible name `strings.interactive3dVenueView`), last
`strings.listView` (accessible name `strings.chooseFromList`). The group is
named `strings.venueView`.

**Behaviour.** Prefetch the 3D bundle once on first hover, focus or press-down,
so the switch is instant. Report the control's band as a viewport inset.

**The list.** The page draws it over the map: the sections, the rows of the one
that is open, and a button for every free seat in them. A press on one is a tap
on the map, so the seat card and the cart are the ones of the map. Over it the
zoom discs, the whole-venue disc, the way back to the venue, the floor strip and
the level button are away; the accessibility disc stays, as its filters count
for the list too. On wide the column's own width is reported as an inset, so no
seat is under a disc. Back goes from the rows (`map.listSectionId`) to the
sections, then to the map. 3D opened from a seat of the list has
`map.view3DReturnsTo`: the back pill says `strings.back` and leads to the list.

**Snapshot.** `map.isVenue3D`, `map.isList`, `capabilities` (`venue3d`, plus the
runtime's `venue-3d-v1` and `seat-list-v1`). **Command** `picker.setBuyerView`.

### 3.4 Test chip

**Name** `SeatLayerPickerTestModeIndicator` · **file**
`lib/src/picker/picker_status_views.dart`

Required chrome for a test event. It has no host switch, and exactly one may
render.

**Anatomy.** One recipe in both themes: height `size.testChipHeight`,
`radius.pill`, label at `size.testChipFontSize` w700 in warning ink, ground the
warning colour at `opacity.warnPillWash` over the surface, hairline the warning
colour at half strength, leading dot of `size.testChipDotSize` in
`color.*.warning` inside a hard 3 pt halo of the warning at `.22`, drawn with no
blur. The chip's padding is 8 leading and 10 trailing. Amber, never the accent
— an environment flag must not wear "buy" gold.

**Ink — measured against the wash, not the surface.** The chip is not painted
on the surface; it is painted on the wash *over* it, which is a different and
always-warmer colour. Resolve the ink in three steps, in order of how much of
the brand hue they keep:

1. the warning hue itself, when it already clears **4.5:1** on its own wash;
2. the hue walked toward `color.*.text` in 0.05 steps from 0.15 until it clears;
3. a neutral ink chosen by contrast between `#172033` and `#EEF1F8`, when the
   hue cannot get there at all.

Step 3 is the one a fixed blend has no answer for: on a mid-tone ground no mix
of a mid-tone gold and a mid-tone ink clears 4.5:1, and a walk with no fallback
runs out and returns the ground's own ink. Giving up the hue is the right trade
— the chip is a safety notice, and a legible neutral beats an illegible brand
colour. A fixed blend measured against the bare surface produced a 2.3:1 chip
on a mixed theme (a light host theme over a chart saved dark).

The walk stops at the **first** candidate that clears, so the chip keeps as much
amber as the floor allows rather than driving to maximum contrast.

**Copy.** Sentence case `strings.testMode`; the accessible name keeps
`strings.testModeLong`. The chip is a label: a tap on it does nothing.
`strings.testModeExplained` is accepted and drawn nowhere.

**Placement.** The map's top-left corner in both 2D and 3D, at
`size.mapAnchorInset`. It steps down by the back pill's height plus
`size.mapAnchorGap` **only while the immersive scene's back pill is actually
drawn** — not merely whenever the scene is up.

**Snapshot.** `event.mode`.

### 3.4.2 Connection status

**Name** `SeatLayerPickerConnectionStatus` · **file**
`lib/src/picker/picker_connection_status.dart`; the rules in
`lib/src/picker/picker_connection.dart` (`SeatLayerConnectionWatch`).

Drawn only when the page names the capability `connection-state-v1`. The page
reports its line with the event `connection.changed {state}` and the snapshot's
`map.connection`: `live`, `reconnecting`, `polling` or `offline`. A value the
SDK does not know is ignored. An older page draws nothing new.

**What it says, and when.**

| Page reports | Shown |
| --- | --- |
| `offline` for `3 s` | `strings.offline`; with a hold the server confirmed and time left on its clock, a second line `strings.stillHeld` until `0:00` |
| `reconnecting` after an outage that was shown | `strings.updating` |
| `reconnecting` for `10 s`, nothing shown before | `strings.updating`; when the line returns it goes without `Back online` |
| `live` or `polling` after an outage that was shown | `strings.updating` until the next snapshot (the seats read again), then `strings.backOnline` for `2.5 s` |
| `offline` again while still out | `strings.offline` at once |

A new page (reload) forgets what the old one said.

**Anatomy.** `size.connectionStatusHeight` high with one line,
`size.connectionStatusTwoLineHeight` with two; title
`size.connectionStatusTitleFont` w600 in `color.*.text`, the second line
`size.connectionStatusLineFont` w400 in `color.*.mutedText`. `radius.pill`, or
`radius.connectionStatusTwoLines` with two lines. Ground `color.*.background`
(dark: `color.*.surface`), a 1 px `color.*.divider` line and the map buttons'
shadow. Padding `size.connectionStatusPadStart` / `…PadEnd`. A sign of
`size.connectionStatusSign` (growing with the text to the `type.scaleClamp.sheet`
clamp), then `size.connectionStatusSignGap`. The three signs differ in shape
and colour: a crossed-out wifi sign in `color.*.connectionLost`, a ring in the
muted text colour, a tick in `color.*.connectionBack`. A club's accent never
colours them.

**Placement.** The map's top line at the start side, after the test chip (and
on a phone after the back pill or the floor strip, wherever the chip stands),
as wide as its words up to the Map / 3D switch less
`size.connectionStatusSwitchGap`. When the words do not fit there on one line
each (large text, a narrow phone), it goes under the chip and the switch and
takes the map's whole width between the insets. On a wide map it is at most
360 wide. When the levels share the phone's top line (sideways), it goes under
that line.

**Motion.** Arrives over `motion.duration.connectionIn`, rising
`size.connectionStatusRise` and fading; the words change in place over
`motion.duration.connectionWords`; the ring turns once per
`motion.durationOutsideBudget.connectionRing`. Reduced motion: the ring stands
still and every change is a fade of `motion.duration.crossfade`.

**Touch and reading.** It takes no touches: the map under it still pans.
`strings.offline` (with `strings.stillHeld`) and `strings.backOnline` are
announced once; `strings.updating` is not announced.

**Messages by the button.** A press that got no answer (no network, a time
limit, a request the browser could not send) is told in the small message,
amber, as `strings.checkConnection`, not in the red line; the red line stays
for refusals (a seat taken, sales closed). A server that answered a hold or the
step to checkout with a fault (5xx) is told as `strings.couldNotReachCheckout`
with `strings.retry`, which runs the app's checkout again; another press it
failed is told as `strings.checkConnection`. From
`seatLayerSlowPressAfter` (10 s) into a hold or a best-seats search without an
answer the small message says `strings.takingLonger`. The hold commands' own
time limit stays 45 s.

**Opening.** The loading view's line becomes `strings.loadingTakingLonger`
after 8 s. A page that did not load because nothing answered (no network) shows
its own panel: the crossed-out wifi sign in a 56 circle, `strings.offline`,
`strings.checkConnection` and `strings.retry`; while the app is in front it
tries again by itself after 10 s, 20 s, then every 30 s. A page whose server
answered with a fault shows `strings.mapDidNotLoad` and `strings.retry`
without the connection line. A page that only answered too slowly keeps the
panel as before. An app's own error builder still takes the place of all of
them, the access panel included.

### 3.5 Map corner controls

**Name** `SeatLayerPickerMapControls` · **slot** `iconButtonStyle` · **file**
`lib/src/picker/picker_map_controls.dart`

Every floating control belongs to one of seven **anchor regions** — top-left,
top-centre, top-right, left-rail, bottom-left, bottom-centre, bottom-right —
inset `size.mapAnchorInset` from the map's edges, with `size.mapAnchorGap`
between members. Regions do not receive presses; their children do. Nothing
free-floats.

**One column, bottom-right, on both compositions.**
The ♿ filter disc heads it; the zoom discs follow. It used to stand alone in
the bottom-left region — one control facing a stack of them, in the corner the
floor rail already owns — and read as something the layout had forgotten. Who
can sit where is an earlier question than how close the camera is, so it is the
disc above `+`.

**The phone column is three discs, and only three**, top to bottom:

| Disc | Name | Command | Retires when |
|---|---|---|---|
| ♿ | `strings.accessibility` / `strings.displayOptions` | opens the accessibility sheet (§4.10) | never |
| `+` | `strings.zoomIn` | `picker.zoomIn` | `map.rung` is `seats`, or `map.canZoomIn` is false |
| the corners of a frame | `strings.fitWholeVenue` | `picker.overview` | never — it is always live |

Every disc is `size.mapControlSize` across, the ♿ disc
`size.accessibilityControlSize`, and the column's gap is
`size.zoomColumnGap`; the head disc's stepper rides beside it at
`size.accessStepGap` (§3.4.1).

**There is no `−` disc on the phone.** It only ever
had a rung of its own while the buyer was already among the seats: at a
section's own frame the one step back is the whole venue, and that is the disc
below it. Two discs for one move reads as a puzzle, and a disc that only
sometimes has something to do reads as a control that only sometimes works.
**Pinch steps out**, and the whole-venue disc goes home from any depth.
`SeatLayerPickerZoomOutButton` stays a public component for a host composing
its own column. There and on the wide rail it is live while `map.rung` is
`seats`, and only then. `map.atVenueFit` is not asked: a hall whose seats show
from the start is zoomed in without a change of rung, so no new pose is
reported, and `−` stayed dim with the hall zoomed in.

**The whole-venue disc is never dimmed.** The camera facts in the snapshot are
only as fresh as the last state change, and a pinch changes no state — so
dimming this disc on a stale "already at the venue" reading stranded a buyer
with the venue unframed and nothing left to press. At the venue already, the
press is a harmless no-op. **A port must never dim the escape hatch.**

**`+` stays and dims.** Once `map.rung` is `seats` or `map.canZoomIn` is false
there is nothing more to step in to: the disc keeps its place and is drawn
disabled, so the ♿ disc over it never moves.

**On a short map the column flows; it never climbs over the chrome above it.**
The column's ceiling is the foot of whatever stands on the map's top line on
its side — the Map | 3D control, or the floor strip across the map's full
width — plus `size.mapAnchorGap`. The test badge stands on the other side and
does not count. A column that fits under the ceiling is drawn exactly as
above. On a map too short for it, as on a phone held sideways, the discs that
would climb past the ceiling flow into a second column on the start side, at
full size and in the same order from the foot, so the whole-venue disc keeps
the corner and the dimmed `+` keeps its slot. A map shorter than one disc
(`size.mapControlSize`), as under an open cart sheet on a small phone at a
large text size, draws no column at all rather than a sliver of one.

**Over the 3D scene the same column stands**, where the page names the scene's
places (§3.7.3) and no seat is the target: ♿ with its stepper, `+` and the
whole-venue disc on the phone, with `−` under `+` on wide, where the
whole-venue disc takes the head of the column. `+` and `−` are always live
there: the scene has no rungs. The filters dim the seats they leave out in 3D as
on the map, and the camera goes to the rest, so the disc has the same work to do.

**A disabled disc looks disabled, and keeps its place.** These controls dim in
place rather than disappearing, which only works as an answer if the buyer can
see that it is one. The whole disc is drawn at `opacity.mapControlDisabled`
(0.42), and **the shadow is dropped**: it is no longer lifted off the map,
because it is no longer a thing to press.

**The plate.** Every control that floats on the map stands on one plate, a
white one on a light map and a raised dark one on a dark map:

| Part | Value |
|---|---|
| Ground | `color.*.chrome`: white on light, `#2B3550` on dark. Lighter than the map in both |
| Edge | one point of `color.*.chromeLine`: 8 per cent of the ink on light, 14 per cent of a pale ink on dark. It is hardly there |
| Shadow | `color.*.chromeShadow`, `size.mapControlShadowBlur` (14) wide and `size.mapControlShadowDrop` (4) down, and the same colour at half its strength 2 wide and 1 down, which draws the plate's edge on a map of its own colour |
| Glyph | `size.mapControlIconSize` (20) in `color.*.text`; the accent while what it turns on is on, and then 13 per cent of the accent is laid over the ground and the edge is the accent at 52 per cent. A host's accent that does not reach 3:1 on that ground is blended toward the ink until the glyph does |

The plate is the same over the flat map and over the 3D scene, and its colours
are its own. The panel's `surface` and `divider` are the colours of a plate
the map is drawn *beside*: a translucent dark surface on a dark map measured
1.14:1, a dark blob on dark. The glyph names the control and reads at 7:1 or
better on its plate in both themes. **Where the platform asks for more
contrast**, the edge is drawn in `color.*.text`.

This covers every floating control on the map, the accessibility control, its
stepper pill and the Map/3D track included, and not only the corner discs.

**The column steps out of the way of a seat card.** While a card is up on the
phone the whole control stack fades to opacity 0 over
`motion.duration.crossfade` and is made inert: a column of discs poking out
beside the sheet asking about a seat reads as clutter, and none of them may be
pressed while it asks. It fades — it is not unmounted — so nothing else on the
map moves.

**The wide composition's column** stands at the map's bottom end and grows
upward. Top to bottom: the way back to the venue
while a section is framed, the Map | 3D control, the 3D Rotate / Move pair while
the scene is up under the older gestures (§3.14), the same ♿ disc, then `+` and `−`. The way back joins the top
and leaves again, so it never moves a control below it. Where the layout draws
the scene's own chrome over the map, as the ready-made one does, the column has
neither the way back nor the pair in 3D: the scene has both. While the scene's
bottom row is drawn the column stands over it, `size.minimumHitTarget` plus a
gap higher, and in a right-to-left locale over the small plan of the venue the
page draws at the left, 104 high. The standalone
colourblind toggle is **off by default on both widths** — the palette is a
switch in the accessibility sheet — and `showColorblindControl: true` adds it
last, under `−`. The column has **no fit control of its own**. It carried a plain fit-to-screen
button until then; two ways to frame the same flat venue on one composition is
one too many, and the one that went is the one a pinch already does. Over the
3D scene the whole-venue disc stands at its head; on a page that does not name
the scene's places, the scene keeps its own Fit chip (§3.14), which says
`strings.fitWholeVenue` like the disc.
`SeatLayerPickerZoomToFitButton` stays a public component for a host that wants
it back in a composition of its own.

Back-to-overview is a different question and keeps its own condition: it renders
only while a section is actually framed — top-left on the phone, at the head of
the column on the wide layout.

**Dock lift.** Only where a host has opted into a section dock. While one is
mounted and neither a seat card nor the immersive scene is up, the three bottom
regions lift by the dock's height plus the bottom safe inset. By default no
composition mounts a dock (§3.6), the lift is zero, and the corner controls
rest at `size.mapAnchorInset`.

#### Accessibility control (head of the control column)

A circle of `size.accessibilityControlSize` (40) on the plate of every other
floating disc (above). With filters on it is drawn as an active disc and
carries a badge with the number of active provisions. Where a host draws the control as a labelled
button instead (`compact: false`), the label reads `strings.activeFilters(n)`
("1 filter", "2 filters") while any filter is on. The round disc's tooltip
and accessible name with filters on is
`strings.accessibilityFiltersActive(n)` ("1 accessibility filter active",
"2 accessibility filters active"). The **same disc on both compositions**: it
floats on the map either way, so the wide side does not get a labelled button
of its own, and the wide panel no longer repeats the control under the
best-seats card. The glyph is **drawn**, never an emoji: a
wheelchair mark where the chart authors accessible seats, otherwise a
display-options glyph. Names: `strings.accessibility`, or
`strings.displayOptions` where the chart offers no provisions.

**The sheet is bounded, and scrolls inside the bound.** A chart carrying the
whole vocabulary gives it twelve accommodation rows plus the limited-view and
colourblind switches; an unbounded scroll-controlled sheet answers that by
taking the entire screen, and the map the buyer is filtering disappears behind
the filter. The bound is
`size.accessSheetMaxHeightFraction` of the screen, floored at
`size.accessSheetMinHeight` and never taller than the screen itself, and the
row list scrolls within it. (The web bounds its popover to the room above the
♿ button *inside the map*, for the mirror-image reason: a panel measured
against the window opens straight through the ticket sheet below it.)

**On the wide composition it is a popover, not a sheet.** The ♿ control in the
wide column opens the same content — title, the two map switches, the
provisions under `strings.showSeatsFor` — in a card beside itself, so the map
it filters stays in view. The card is `size.accessPopoverWidth` wide (less where
the screen is narrower), bounded in height exactly as the sheet is, on
`color.*.surface` at `radius.sheet` and `elevation.sheet` with a
`color.*.divider` hairline, padded `size.accessPopoverPadX` at the sides,
`size.accessPopoverPadTop` above and `size.accessPopoverPadBottom` below. It
stands on the control's **start** side, `size.accessPopoverGap` from it — away
from the column, towards the map, so it mirrors in a right-to-left locale — its
top level with the control's top; where that would run off the foot it is
level with the control's bottom instead, and it is always held
`size.accessPopoverMargin` inside the safe area. There is no scrim. It is modal:
a tap outside, the system back gesture or Escape closes it with nothing (a tap
outside never reaches the map), a pressed count closes it and starts the walk,
exactly as on the sheet, and focus returns to the control. It is announced as
a dialog (`SemanticsRole.dialog`, naming its route with
`strings.accessibilityTitle`). It closes itself when the window changes size
while it is open — a rotation or a split-screen resize moves the control, or
takes the wide layout away — rather than pointing at where the control was. It fades
in over `motion.duration.pop`, and appears at once under reduced motion. The
phone keeps the bottom sheet.

Its sheet opens upward from the button. Its title, `strings.accessibilityTitle`,
is the picker's own type, never the host's: `size.accessSheetTitleFontSize`
w800, line height 1.2, in `color.*.text` and the picker font. It contains
switch rows:

- **first**, under the title, the two switches that act on the MAP rather
  than on seats: `strings.hideLimitedView`, only where some seat is restricted
  or obstructed, and `strings.colorblindSafe`. Neither of them reserves a count
  column.
- then, **under a group heading** `strings.showSeatsFor`, drawn exactly as
  given — the string is written in capitals by its translator (English
  `SHOW SEATS FOR`), and no port upper-cases it in code, which breaks Turkish,
  Greek and Lithuanian — 11 /
  w700 in `color.*.mutedText`, letter-spaced `size.accessGroupHeadingTracking`
  em (1.1 at 11), inset 8 with 18 above (0 when
  no map switch is drawn) and 4 below — the provisions (next bullet). The
  heading is what stops the two map switches from reading as two more
  provisions; it is drawn only where at least one provision exists. (`strings.viewGroupTitle` is no
  longer drawn by the sheet; it stays a public string.)
- each provision row: one per access need the chart actually authors, in the
  runtime's order, each with its live free count — `strings.accessFreeCount`, or **`0`** with
  the row disabled when the last space goes. A figure, not a sentence: the
  count column carries numbers on every other row, "Not available" needed a
  chip to hold it and made the sold-out row the loudest line on the sheet, and
  the dimmed switch beside it is already what says the provision cannot be
  had. The absence is still spoken — the count is part of the row's name.
  (`strings.notAvailable` stays the picker's one word for a seat nobody can
  take, on the legend and the seat card; `strings.accessNoneLeft` is retired.)
  A count that is *not counted* shows no number and is never disabled. **A provision the venue has
  but has sold out of stays on the sheet and goes dark; a provision it never had
  is absent** — "this venue has none" and "these are taken" are different
  answers. A wheelchair row carries the note `strings.companionSeatsNote` where
  the chart has companion places — **behind an ⓘ**, not on a second line of the
  row: see "one line per row" below.

**Every row wears a drawing, and it is the drawing that row is about.** Each
provision row takes its own glyph from the shared per-attribute set (§3.8.9) by
the runtime's own key — one wheelchair standing for twelve different provisions
told the buyer nothing about which row was which. The limited-view switch wears
the mark those seats carry (`restrictedView`), and the colour row wears a
**contrast disc**, which is authored beside the shared set rather than in it:
that row recolours the map, it does not choose seats, so it must not wear a
seat's mark or an eye. Glyphs are `size.accessRowIconSize` inside the
`size.accessRowIconCell` cell, in `color.*.mutedText`, and hidden from
assistive technology — the row says the same fact in words.

**Every switch applies as it is flipped, and there is no apply step.** The
command goes to the runtime out of the row's own handler, exactly as the web
menu has always done it (`pickerAccessibilityMenu.wire()` calls
`setColorblindSafe` / `setLimitedViewHidden` / `applyFilter()` straight from
the click). A switch IS the action, so staging the flips behind an
`Apply filters` button asked twice for one decision — and left a buyer who
dragged the sheet away, the gesture that closes every other sheet, with a map
that had ignored everything they just did. **The sheet stays open** after a
toggle: a buyer with more than one need flips more than one row. Its drag
handle and its scrim are the only ways out, plus the count-as-jump below.

**Opening the sheet clears a pending seat card.** Only one decision surface may
hold the screen; the web picker clears them all before another goes up
(`SeatPicker.clearDecisionSurfaces`). An unanswered confirm card is cancelled
first — the seat given back, exactly as an outside tap on
the card does it — so the sheet never comes up over a dimmed question the buyer
can neither read nor answer.

**One line per row.** A row used to be able to grow a second, muted line under
its label — the companion sentence — and with twelve provisions that turned a
sheet of switches into a page of prose. The sentence rides an ⓘ beside the
label now (`size.accessNoteIconSize`, muted, accent while open, inside a
`size.minimumHitTarget` target) and opens *under* the row that owns it, so the
line is a line whether or not the buyer has asked for it. The ⓘ carries the
sentence as its own accessible name, so it is spoken either way, and it is a
separate node from the row's switch because the two do different things. The
label itself is never cut: a name too long for its cell wraps and its row
grows.

**The line reads icon · name · ⓘ · count · switch**, and the ⓘ shares ONE cell
with the label: it explains the words beside it, not the switch at the far end.
The count keeps a column of its own so every figure lines up down the sheet,
with `size.accessRowSwitchGap` holding it clear of the switch.

The names are the SHORT ones. The runtime's own taxonomy labels
(`picker.access.*`) are written for a seat popup, where "Designated aisle /
transfer seat" is the honest length; every place this SDK prints a provision is
a single line in a narrow column. The English defaults in `design/tokens.json`
have always been short, and the locale extractor takes every other locale
from `picker.accessShort.*` so they agree. The wire key `cart` is the CART
live-caption provision (its glyph is the CC mark), so its English name is
"Live captions"; it is not a mobility vehicle.

Row anatomy, leading to trailing, at **a height of 50 for every row whose name
fits**; a row whose name wraps grows, with 6 above and below the name:

| Cell | Width | Contents |
| --- | --- | --- |
| icon | `size.accessRowIconCell` (20) | the attribute's own drawing at `size.accessRowIconSize`, in `color.*.mutedText` |
| gap | `size.accessRowGap` (10) | — |
| label + ⓘ | flexible | the short name at `size.accessRowLabelFontSize` / w600 in `color.*.text`, wrapping (never cut); then, only where the row has a note, the ⓘ in a 36-wide column |
| count | at least 68, trailing-aligned | `strings.accessFreeCount`, or `0`, on one line and never cut: a language with longer words takes the room from the name. At a text size over 1.3 it stands under the name instead, at its leading edge, and the row has no count column |
| gap | `size.accessRowSwitchGap` (12) | — |
| switch | `size.accessSwitchWidth` × `size.accessSwitchHeight` | drawn, not the platform's |

Side padding is `size.accessRowPaddingX`, the press ripple takes
`radius.button`, and each row is closed by a hairline of `color.*.divider`
as it is — the last row of a group carries none. **The whole line is the
control**, so the buyer aims at the words rather than at the toggle. The switch
is a track at `radius.pill` with a knob of `size.accessSwitchKnob`; off is the
muted colour at low opacity, on is the accent. Disabled rows dim and stop
responding, and a sold-out provision keeps its name, its icon and its `0`.

The whole sheet is bounded to the screen (`size.accessSheetMaxHeightFraction`,
floored at `size.accessSheetMinHeight`, never taller than the screen) and the
provision list scrolls **inside** that bound, so the two map switches and the
title stay put.

Filters combine as a **union**; the whole union is sent on every flip. Turning
one on moves the camera to the matching
seats — the runtime's own flight since 0.77.1, see 3.13. The choice survives the
session where the host allows it, and is restored only for provisions that are
still free.

**The count as a jump.** Where the runtime advertises `accessibility-focus-v1`
and a provision has a positive count, its trailing `strings.accessFreeCount`
becomes a **button**: a stadium chip at `radius.pill` of height
`size.accessStepHeight` with `size.accessStepPaddingX` of side padding, on a
quiet ground of `color.*.text` at 6 per cent — not the accent, because twelve
pink pills down a sheet were the loudest thing on it — with the figure in
`color.*.text`, drawn inside a `size.minimumHitTarget` target so the number does
not have to be aimed at. The number itself does not move or change size when it
becomes pressable; a count that is only a fact is the same figure in
`color.*.mutedText` with no chip around it. Pressing
it turns that provision's switch on if it was off, applies the filter, **closes
the sheet** — the one control on it that does — and takes the first step of the
accessible-section tour
(3.4.1). Name: `label, strings.accessFreeCount(n),
strings.accessJumpFirstSection`. The row's own toggle stays a separate node —
the two do different things. Where the count is not pressable it is the static
muted figure it has always been.

This is where the web and the phone diverge on purpose. The web's menu is a
popover over the map, so its `12 available` button steps the camera with the menu
still open; a modal bottom sheet covers the map, so the phone hands the walk to
a control that lives where the map is visible.

Opening staggers the rows on `motion.duration.stagger`; **closing is immediate**
and deliberately has no exit animation.

Capability: the per-chart need list and its counts require `access-needs-v1`;
an older runtime gets the full static list from `strings.access*`. The
colourblind row additionally requires the runtime to advertise its own
colourblind-safe support. Commands `picker.setAccessibilityFilters`,
`picker.setColorblindSafe`. File: `lib/src/picker/picker_accessibility.dart`.

##### 3.4.1 Accessible-section stepper (beside the control)

**Name** `SeatLayerPickerAccessibleStepper` · **file**
`lib/src/picker/picker_accessibility.dart` · state in
`lib/src/picker/picker_accessibility_focus.dart`

`♿ 2 of 6 ›` — a stadium pill sitting **beside** the accessibility control at
the head of the bottom-right control column, `size.accessStepGap` from it, on
its inner side so the column's own right edge stays the discs'. Height
`size.accessStepHeight` drawn inside a `size.minimumHitTarget` target, side
padding `size.accessStepPaddingX`, ground `color.*.surface`, hairline
`color.*.divider`, glyph in the accent, chevron in the muted ink, figure at
`type.accessStep` (`size.accessStepFontSize`, weight 800, tabular).

Drawn only while an accessibility filter is active **and** the runtime
advertises `accessibility-focus-v1`. Pressing it sends
`picker.focusNextAccessibleSection { types }` with the active provisions and
redraws from the returned `step`:

- a step → `strings.accessibleStep(index, total)`;
- before the first step → `strings.accessibleSections(count)` counted from the
  sections whose `accessibleFree` holds a positive entry for an active
  provision, where `section-access-counts-v1` is advertised. Where it is not,
  the pill draws the glyph and chevron with no figure until the first step
  answers — a runtime that flies but does not count still has a tour;
- a `null` step → the pill **goes**. Nothing matches, and that is an answer,
  not a failure;
- where the counts ARE reported and none is positive, the pill is never drawn.

A filter the buyer changes abandons the walk; the pill returns to its first
appearance. Name: `strings.accessibleStep(...)` (or nothing) followed by
`strings.accessJumpNextSection`.

**Motion.** The runtime owns the camera and already does the right thing under
reduced motion. The pill itself only ever cross-fades one figure into the next,
on `motion.duration.crossfade`.

**Haptics.** None of its own: the walk changes the focused section, so the
dock's existing `haptics.sectionFocused` fires from the snapshot that follows.

`strings.accessibleStep` and `strings.accessibleSections` are **native-only** —
the web has no such sentence, because its popover never leaves the map — as are
`strings.accessJumpFirstSection` and `strings.accessJumpNextSection`.

#### Zoom column (bottom-right)

A column of round controls of `size.mapControlSize` (40), gap
`size.zoomColumnGap` (6), on the plate described above. The glyphs are drawn at
20 — an arm of 11.33 and a stroke of 1.33, not 14 across at a stroke of 2.

The wide composition draws `+` and `−`. The phone draws `+` and the
whole-venue disc and **no `−`** — see "The phone column is three discs" above.
Both columns are headed by the ♿ disc.

`strings.fitWholeVenue` is the one name for "put the whole thing on screen",
shared with the immersive scene's Fit chip. `strings.fitVenue` survives as the
label of the retired `SeatLayerPickerZoomToFitButton`, and takes the same
runtime key, so a host that mounts that component itself is not left with a
word the rest of the picker no longer uses.

**Commands.** `picker.zoomIn`, `picker.overview` (the phone's whole-venue
disc), and `picker.zoomOut` for the wide column's `−`.

An overview thumbnail (minimap) is **not built on a phone**, and neither are
level-of-detail rung pills: measured against the map's top edge they restated
what the pinch had already done and covered most of it.

### 3.6 Section dock

**Name** `SeatLayerDockBar` · **slot** `dockBarStyle` · **file**
`lib/src/picker/picker_dock_bar.dart`

**THE DOCK IS OFF BY DEFAULT ON EVERY WIDTH.** `dockBarFor` resolves
`showDockBar ?? false`, so no composition — phone or wide — mounts a bar unless
the host asks for one with `showDockBar: true`. It also remains mountable
standalone. Nothing below applies to a default picker of any width.

Focusing a section used to dock a bar onto the map's bottom edge — "406 · 302
seats left ‹ › ‹ Venue". "Pinch-out and the zoom-out stepper already walk a
buyer back to the venue, so the prev/next arrows bought a two-tap version of a
gesture the finger does better", and "the bar's 52px plus the home-indicator
inset pushed every bottom-corner control up the screen to make room for it".
The per-section "N seats left" is therefore **not shown by default** anywhere.

The way back on the phone is: **pinch out past the melt point** — the runtime
releases the focus, F3 — the **back-to-overview control** top-left while a
section is framed, or the **whole-venue disc** at the foot of the map's control
column (§3.5). The wide layout keeps `−` as well.

A host that sets the switch gets the bar back exactly as specified below, and
the dock lift in §3.5 applies while it is mounted.

**Anatomy.** A **full-width bar pinned to the map's bottom edge**, never a
floating pill: edge to edge, height `size.dockBarHeight` plus
the bottom safe inset, square corners, a hairline on its top edge only, opaque
`color.*.surface` (never translucent), elevation `elevation.dockBar`. On the
light theme it additionally carries a real separating shadow above and below and
a slightly stronger top line, because a light bar on a light map has no edge of
its own.

Contents, leading to trailing:

1. A dot of `size.dockDotSize` in the section's colour, inset
   `size.dockLeadingInset`.
2. The section name at `size.dockNameFontSize` with the weight of
   `type.dockSection` (its size field is not read here), taking the free
   space, ellipsizing.
3. The seats-left count at `type.dockCount` / `size.dockCountFontSize`, which
   **collapses before the name does** and may never be clipped.
4. Previous / next section steps, `size.dockNavWidth` × `size.dockNavHeight`,
   gap `size.dockNavGap`, glyphs at `size.dockNavIconSize`, at `radius.pill`
   with a hairline. Disabled at the ends of the section list — they never wrap
   around.
5. The labelled way out: height `size.dockBackHeight`, `radius.pill`, ground
   `color.*.surface`, hairline the accent mixed into the divider, ink the
   accent-toned text colour, chevron at `size.dockBackChevronSize`, label
   `strings.overview` at `size.dockBackFontSize`. A tinted ground was measured
   below contrast and removed; the ground is the plain surface.

**Price is deliberately absent** from the dock. The rail answers cost.

**Count fit ladder.** Measure after mount and on every resize, and degrade
**full → short → hidden**: `strings.seatsLeftInSectionOne` /
`…Other` first, then `strings.seatsLeft`, then nothing. The full count always
stays in the bar's accessible name. Where `sections[].seatsLeft` is unknown, no
count is drawn.

**Matching spaces.** While an accessibility filter is on and the runtime
advertises `section-access-counts-v1`, the focused section's matching free
spaces are appended to the count as ` · ♿ N`, in the same style — summed over
the active provisions from `sections[].accessibleFree`. The suffix rides on
both rungs of the ladder, so it is measured with the count rather than
discovered after layout, and it joins the accessible name too. A section with
**no entry** for any active provision was not counted and says nothing: absent
is not zero, and a bar that drew `♿ 0` would tell a buyer the section is full
when the truth is that nobody counted it.

**States.** Not mounted at all unless the host asked for it. Where it
is mounted: hidden at the venue rung; visible when a section is focused; hidden
while a seat card owns the bottom edge; hidden in the immersive scene.

**Motion.** Slides up on `motion.duration.dock`. A pan onto a new section
**updates in place** and cross-fades the name and count on
`motion.duration.crossfade` rather than rebuilding. Departure uses
`motion.duration.exit`.

**Haptics.** `haptics.sectionFocused` when the focused section changes to a real
section. Returning to the overview fires nothing — the buyer already felt the
tap that took them there, and leaving a place is not the same news as arriving.

**Accessibility.** The bar is a group named for the focused section, carrying
the full seats-left sentence whatever the visible ladder chose. The steps are
buttons named `strings.previousSection` / `strings.nextSection`.

**Snapshot.** `sections[]` (`id`, `label`, `displayLabel`, `color`,
`dominantCategoryKey`, `seatsLeft`, `accessibleFree`), `map.rung`,
`map.focusedSectionId`, `map.accessibilityFilter`.
Prefer `dominantCategoryKey` over a copied colour when painting the dot: the key
survives a colourblind-safe palette and a category recolour.
**Commands** `picker.focusSection { id }`, `picker.overview`.

### 3.7 Level button and floor rail

A venue with two or more floors has **one level selector**:

| | Phone | Wide |
| --- | --- | --- |
| By default | the level button | the floor rail, in the side panel |
| `showFloorStrip: true` | the floor rail, on the map | the floor rail, in the side panel |
| `showFloorStrip: false` | the level button | the level button, on the map |
| `showFloorSelector: false` | the floor rail, unless it is off as well | the floor rail, unless it is off as well |

A host's own `builders.floorStrip` is drawn on every width, with the level
button beside it. In the immersive scene the rail is not drawn, and the level
button lists the scene's places (§3.7.3) on both widths; on a page that does not
name them it is drawn there only with `showVenue3DChrome` off.
A host that wants both places `SeatLayerPickerFloorSelector` itself.

#### 3.7.1 Level button

**Name** `SeatLayerPickerFloorSelector` · **slot** `floorStripStyle` ·
**file** `lib/src/picker/picker_level_button.dart`

One small button that says which level the map shows, and opens the list. The
rail across the top of a phone's map took the line the venue needs, for a choice
most buyers make once.

**Place.** The map's bottom **start** corner, `size.mapAnchorInset` from its
edges and on the middle of the disc at the foot of the control column opposite.
It never reaches that column: a name too long for the room between ends in an
ellipsis. It rides above a dock, and above the colour-blind toggle where a host
puts that in the same corner. While a seat card is up it fades and is made inert
with the other controls.

**Anatomy.** The plate of every control that floats on the map (§3.5), a pill
`size.levelButtonHeight` (36) tall that takes a tap over
`size.minimumHitTarget`: a glyph of stacked layers at
`size.levelButtonIconSize`, the name of the active level at
`size.levelButtonFontSize` (13 / w600) in `color.*.text`, and a small up-and-down
mark in `color.*.mutedText`. While every level is drawn the name is
`strings.allFloors` ("All levels").

**The list** opens over the button, away from the cart: the plate's ground,
corner `size.levelListRadius` (14), at least `size.levelListMinWidth` wide, one
row of `size.minimumHitTarget` for each level in the snapshot's own order.
`strings.allFloors` comes first where the runtime offers it. A name too long for
one line takes another, and its row grows: in the list no name is cut. The active
level is in the accent with a check; an accent that does not reach 4.5:1 on the
plate is blended toward the ink until it does. The list has the picker's own
reading direction and text size, also where the platform draws it over the whole
app, and opens at once where the buyer asked for less motion. A press on another level sends `picker.setFloor`
once and closes the list. A press on the active one, or beside the list, closes
it and sends nothing. While the list is open the whole map is a blocked region
(§2.4).

**Accessibility.** A button named `strings.floorWord` and the active level; each
row says whether it is selected.

#### 3.7.2 Floor rail

**Name** `SeatLayerFloorStrip` · **slot** `floorStripStyle` · **file**
`lib/src/picker/picker_floor_strip.dart`

Drawn only on a multi-floor venue, and never in the immersive scene. On a phone,
where a host asks for it, it flows in the **left-rail** region, starting at the
map's own top edge and stepping below the Map/3D control where that is drawn.

**Anatomy.** A track at `radius.pill` on the surface at high opacity over a
blur, hairline `color.*.divider`, padding `size.floorRailPadding`, gap
`size.floorRailGap`, horizontally scrollable. Each chip: height
`size.floorChipHeight`, padding `size.floorChipPaddingX`, label at
`size.floorChipFontSize`, `radius.pill`; idle ink `color.*.mutedText`,
selected the accent ground with `color.*.onAccent`. An info glyph of
`size.floorInfoSize` closes the track, inside a `size.minimumHitTarget` target,
and is drawn only where the host takes an `onFloorInfo` action for it — a
control that opens nothing is not drawn.

`strings.allFloors` is the first chip where the runtime offers an all-floors
view.

**Touch area.** In the ready-made layout a chip takes a tap over
`size.minimumHitTarget` of height: the room above and below the track (in the
wide panel, above it) is the nearest chip's. Nothing drawn moves.

**Capability.** `floor-stack-v1`. Without it the floor list is not offered.

**Accessibility.** A group named for floors; each chip a toggle with a pressed
state.

**Snapshot.** the runtime's floor list and the active floor; on a chart with
two or more levels, each `selection.seats[]` entry carries `floorId` and, when
the level is named, `levelName` (runtime 1.0.0+).
**Command** `picker.setFloor`.

#### 3.7.3 Levels and zones in 3D

While the 3D scene is up without a seat as its target, the level button says
where the buyer is in it and lists where they can go: `map.view3dPlaces`, from a
page that names `venue-3d-places-v1`. A venue can have levels, zones (or its
sections, where it has no zones), or both. A list the page sends empty is no
choice and is left out; with both empty there is no button. `showFloorSelector:
false` takes it away here too.

**The button** says the area the camera was sent to last, else the level on
show, else what there is to choose: `strings.levelsAndAreas` ("Levels & zones"),
`strings.levels` ("Levels") or `strings.areas` ("Zones"). It keeps its glyph, its
place and its plate, and it is the same button that stands on the map.

**The list** is that of §3.7.1 with up to two groups: the levels,
`strings.allFloors` first, then the areas. With both there, each group has its
title, `strings.levels` and `strings.areas`, in `color.*.mutedText` at
`size.levelButtonFontSize` less 2, and a hairline of `color.*.divider` stands
between them. An area's `note` ("From €140") stands at the end of its row in
`color.*.mutedText`, in the page's words; a long name wraps before the note does.
A section on another level than the one on show is left out. The level on show and
the area the camera was sent to last each have the accent and the check.

A press on a level sends `picker.setFloor` with its id, or with `all`. A press on
an area sends `picker.focusSection` with its id, a zone's id too. Every press
sends, also on the chosen row: the buyer may have turned the scene since, and the
press brings the place back. The list closes on the press.

**Accessibility.** The button is named by what there is to choose and the place it
shows; a title is a heading; a row reads its name and its note.

### 3.8 Seat card

**Names** `SeatLayerConfirmCard`, on the wide layout
`SeatLayerPickerSeatConfirmation` · **slots** `confirmCardStyle`,
`primaryButtonStyle`, `secondaryButtonStyle`, `scrimColor` · **options**
`SeatLayerSeatCardOptions` (§3.8.3b) · **files** `lib/src/picker/`
`picker_confirm_card.dart` and `picker_seat_confirmation.dart` (the public
widgets), `picker_seat_card.dart` (what it says and does), and
`picker_seat_card_parts.dart`, `_view`, `_words`, `_layout`, `_primary`,
`_shell`, `_placement`

The card is the picker's one native *moment*: the map dims behind it, it rises
from the foot of the screen, and it asks one question. The question can be about
one seat, or about several beside each other (§3.8.3a).

#### 3.8.1 Box

On a phone the card is a **sheet on the foot of the screen**, over the map and
the cart: from side to side, no wider than `size.confirmSheetMaxWidth`, corner
`radius.confirmSheet` at the top only, a hairline of `color.*.divider` along
that edge. It covers the cart, which waits, dimmed, until the question is
answered.

In a layout of the host's own, and on the wide layout, it floats: width
`size.confirmCardMaxWidth` (wide: `size.confirmCardWideMaxWidth`), capped at the
room less `2 × size.confirmCardGutter`, corner `radius.confirmCard`, a hairline
all around. Either way the ground is `color.*.surface` over one deep soft
shadow. `confirmCardStyle` changes the ground, the shape and the shadow.

Everything quiet on the card (a note, a ticket type, a step, the way to look)
stands on one ground: `color.*.text` at `opacity.confirmQuiet` over the surface.
Ink that does not reach 4.5:1 on it moves toward the text until it does.

Behind it, the map goes **behind glass with a hole in it**. The card rests over
a map that is otherwise fully legible, so the moment of decision competed with
several thousand other seats: the runtime's per-seat paling already recedes the
candidate's neighbours (opacity .16 outside the focused section, a six-seat-pitch
disc on a section-less chart, neighbours keeping full ink and numbers), but
nothing quieted the MAP.

So while a seat card is up the map is **softly blurred** at
`size.confirmScrimBlur` under a light black veil at `opacity.confirmScrim`. Both
are fully clear to `size.confirmScrimClearRadius` around the tapped seat and
reach full strength at `size.confirmScrimFeatherRadius`. The hole is what makes
this a spotlight rather than a curtain — the buyer is being asked about one seat
and can still see it. The feather is what stops the hole reading as a drawn
circle.

**Where the card asks about several seats, one hole is over all of them**
(§3.8.3a). Its centre is the middle of the box round their `screenPoint`s, and
both radii grow by the distance from there to the farthest one, so the feather
is as wide as for one seat. Both are measured from the pressed seat, on one
snapshot, and the hole keeps following the pressed seat (§3.8.2): a pan moves
all of them by the same way. A seat without a point is left out. When the number
changes the hole moves and grows over `motion.cardEnter`, and jumps under reduced
motion.

A platform that cannot mask a blur with a gradient draws it in rings that do not
overlap, each stronger than the one inside it. The blur grows and clears on a
clock of its own, outside the card's fade: inside a fading layer it would find
nothing behind it. It ends at the map's edge, also where the seat is so near the
edge that its rings reach past it: the prices beside the map stay sharp.

**Where the platform cannot leave a round hole clear in a blur, the veil stands
alone** at `opacity.confirmScrimFlat`. That is iOS: the map is a platform view,
and a backdrop blur over one is clipped to rectangles there, so it would cut
straight edges through the seats around the hole. A buyer who asked for more
contrast gets the veil alone as well.

Two rules bind it:

- **Only with a seat to spotlight.** No anchor — a prompt about no one seat, or
  the immersive scene, where the seat IS the picture — means no glass.
- **It never takes a pointer event.** A press over the glass reaches the map
  underneath and cancels the card, exactly as a press on bare map does.

`scrimColor` stays a style slot for a host that wants a flat wash over the
whole map instead; its default is transparent. While the card is up, the rest of the chrome is *paused*: the
anchors dim and stop receiving presses, and the cart sheet dims and goes inert.
The **bottom-centre** region is the exception — it comes forward at full opacity
above the card, because it carries the toast that is the *reply* to the tap, and
it stays press-through so it can never steal Cancel or Add seat.

#### 3.8.1a Selection focus — the runtime paints the candidate

The glass quiets the map; it does not tell the buyer which seat the question is
about. A tapped seat is in `selection` from the moment it is tapped, and every
selected seat is drawn alike, so on a busy chart the seat under the spotlight
was a plain ring among the ones the buyer had already settled.

So the card names its seat to the runtime. **On open** it sends
`picker.setSelectionFocus` with `{ seatId }`, and where the page can seat several
together a `count` as well (§3.8.3a); **on close** it sends the same
command with `{ seatId: null }`. Both questions focus — an add card and a
remove card each stand over one seat the buyer has to find — and only one card
is ever up, so only one seat is ever the candidate.

What the runtime paints for a focused seat: a 4 pt ring on the seat itself, a
halo answering the canvas around it, and its neighbours paled. Nothing else. The
command selects nothing, holds nothing and moves no camera, so it is safe on a
read-only picker and carries **no busy action** — a buyer must not watch the
chrome grey out because a card opened. It reports no state either: the reply is
`{}`, and the runtime drops the focus itself when the seat leaves the selection,
so the native side only ever mirrors what it last asked for.

It is gated on the bundle advertising `picker.setSelectionFocus` in its own
`hello` command table — the command table IS the whole contract, since nothing
in the snapshot changes — and an older runtime is simply never asked. One that
advertises it and still answers `unsupported_command` is swallowed rather than
raised: the seat is painted the way it was before, and there is nothing there
for a buyer to act on. Every other failure surfaces as usual.

Flutter: `controller.setSelectionFocus(seatId)` in
`lib/src/picker/picker_selection_focus.dart`, driven from
`picker_seat_answers.dart` beside the two questions themselves. The send is
coalesced — the card's seat is reported from the chrome's build, which runs on
every frame — and deferred to a microtask, so a command never publishes state
in the middle of a build.

#### 3.8.2 Placement — a fixed sheet, and the map moves

| Token | Meaning |
| --- | --- |
| `size.confirmCardRestInset` | daylight under a card that floats |
| `size.confirmCardSeatGap` | daylight between the card's top edge and the band the map is framed into |
| `size.confirmCardTopInset` | the closest the card may come to the map's top |

The card has **one home**, at the foot, on every tap, for every seat: nothing
about the tapped seat is read when it is placed. On a phone it stands on the
foot of the screen itself. The words of its last row keep the screen's own inset
(a home indicator) and 8 more under them, at least `size.confirmActionPadBottom`.
In a layout of the host's own it stands `restInset` above the foot of what it is
given.

**How tall.** `room = map + cart − 72` for its words. With a view on top
(§3.8.7) the card also stops under the chrome at the map's top and leaves two hit
targets under that, so the seat stays in sight: a picture is no reason to hide
it. What does not fit gives way in this order:

1. the view is drawn lower, down to `size.confirmViewMinHeight`;
2. it leaves altogether, and the way to look moves into the button row;
3. the words above the buttons scroll (*Short of room*, §3.8.3);
4. only a card taller than the whole screen is drawn scaled down.

The buttons and the way out are always whole and in view.

Keeping the seat and its card together is then the **map's** job, and it is
done the way the web sheet does it — by a **pan**, never a zoom:

```
band     = max(0, mapHeight - cardTop + seatGap)   // from the map's foot
clear    = mapHeight - chromeTop - band            // what the sheet leaves
fraction = 0.48 * clear / (mapHeight - chromeTop - chromeBottom)
cmd picker.frameSeat { seatId, fraction, gestures? } → { dy, gestures }
```

`cardTop` is measured from the map's top. A card no taller than the cart it
stands on covers none of the map, and its band is 0.

The runtime pans so the seat rests at `fraction` of the band the reported
insets leave (`chromeTop` … `mapHeight − chromeBottom`), x untouched, zoom
untouched; the sheet is folded into the fraction rather than reported as an
inset, because an inset re-frames the whole section and changes the zoom. The
first frame is sent the frame after the card is measured — its height depends
on the seat's own facts, a view on top, ticket types, notes — and re-sent after every snapshot the runtime publishes so a
glide that lands with the card up is followed; the runtime answers `dy: 0`
when the seat is already in place. The reply's `gestures` — the runtime's
count of the BUYER's own camera moves — is handed back on every later frame,
and the runtime declines once it has moved on. When the card leaves — Cancel,
Add seat or an outside tap alike — one restore pans the map back by the sum
of every lift, with the same count, so a buyer who has since taken the wheel
is left where they are. A card replaced by another seat's card without a
dismiss in between keeps the first lift standing and adds to it; the one
restore at the end puts the map back where the buyer had it. Dart file:
`lib/src/picker/picker_seat_lift.dart`.

**In the 3D scene nothing is panned: the view is told what the card covers.**
With `seat-over-card-3d-v1` the shell sends `picker.frameSeat { seatId, covered }`,
`covered` being the band above, 50 ms after the scene and the card hold still. The
view brings a seat pressed under the card out over it, and while the buyer looks
from a seat it aims at the part over the card. It is sent again when the height
changes, and when the buyer goes to the view from a seat or comes back from it.
Without the capability nothing is sent.
Dart file: `lib/src/picker/picker_seat_over_card_3d.dart`.

**Why, and what was tried.** The card used to move to the seat: first tracking
the tapped seat's own y, then choosing between a resting and a raised home. On
a 440×956 phone that read badly in both forms. The seat is a small ring inside
a small hole in the glass, the card is at the foot of a tall map, and the two
halves of one question could be some 600 pt apart — the buyer had to hunt for
the seat they had just tapped, and with the sliding form the buttons moved out
from under the thumb that had just used them. Web 0.80.0 answers the same
complaint from the other end, and this is now the same answer: pin the card and
move the map.

**On an older runtime** (before 0.80.2, no `picker.frameSeat` in the `hello`
command table) the lever is the viewport inset instead — `bottom:
max(chromeBottom, band)` — and what the runtime does with it is
`refitCurrentView`: it re-frames the focused section into the band left clear,
so the seat lands *inside* the clear band rather than at a constant fraction
of it, and a pinch the buyer had made inside the section is refit away with
it. That was the closest the bridge allowed until the pan primitive landed;
it is kept only as the fallback.

The sheet rises from the foot of the screen, always: one home, one entrance. The
**spotlight hole** in the glass is what ties it back to the seat it is asking
about; the hole is cut in the map surface's own coordinates — the glass fills
the same box as the map, so nothing is added for the chrome above it — from
`selection[].screenPoint` **plus the pan standing over that snapshot**.

That sum is the whole geometry rule, and the second half of it is easy to
lose. `screenPoint` is computed when the runtime BUILDS a snapshot, and
`picker.frameSeat` publishes none — it is camera only, no revision, no
selection — so the reported point is where the seat sat BEFORE the lift. Cut
the hole at the reported point alone and it lands one lift band below the
seat, showing its neighbours while the seat itself stays under the blur (seen
on device, iOS 26.5). So the lift reports what it has panned since the
snapshot the chrome is reading (`PickerSeatLift.anchorDy`), the hole moves by
it, and the count resets the moment a newer snapshot arrives — that snapshot's
points already stand where the map now is, and adding the pan again would push
the hole as far above the seat as it used to sit below it. It follows the
re-frames too: the 350/800 ms re-asks and every later revision each move the
hole with the seat.

**On a runtime with `seat-focus-point-v1` the page says where the seat is.**
The sum above counts only the pans the lift made itself. The page also moves
the map on its own — keeping the seat above the card after a resize or new
insets, a glide still under way — and publishes no snapshot for those either,
so the counted hole could stay where the seat had been or land rows above it.
While a seat is focused (§3.8.1a) the runtime sends `picker.focusPoint
{ seatId, x, y }`, in the same space as `screenPoint`: once when the focus is
set, then on every camera frame, whoever moved the camera. The hole is cut at
the newest point for the card's own seat, and the sum is not used.

- Until the first point for that seat arrives, and on a runtime without the
  capability, the hole is placed by the sum, as above.
- A point for another seat is ignored. A point heard before the card opened is
  never used, even for the same seat: the map may have moved since.
- When the focus is cleared the last point is kept, so the glass fading out
  with its card does not jump.
- Only the glass redraws for a point. It is one small message a frame while the
  camera moves (a lift is about 25 to 70), and nothing at rest.

Dart files: the event and its store in `picker_selection_focus.dart`, heard in
`picker_seat_answers.dart`; the glass in `picker_prompt_presentation.dart`.

**Capability.** The seat's screen point requires `seat-screen-point-v1`
(`selection[].screenPoint`). It no longer decides where the card goes — the
sheet has one home either way — but it is what cuts the spotlight hole around
the seat and what shows that the re-frame landed. A runtime without it gets the
same card over flat glass, which is a correct state, not a degraded one.

#### 3.8.3 Anatomy

From top to bottom. Every part but the first lines and the answers is there only
when it has something to say. Side padding `size.confirmBodyPadX`; the parts
stand `size.confirmBodyGap` apart.

1. **The view**, edge to edge, `size.confirmPhotoHeight` tall
   (`size.confirmViewWideHeight` on the wide layout): §3.8.7. On it, in the
   trailing bottom corner, the way to look (item 8); in the leading top corner
   the sight line; in the trailing top corner the way out.
2. **The way out**, a round button of `size.confirmCloseSize` with a cross of
   `size.confirmCloseIconSize`. On the view it is a dark plate
   (`opacity.confirmPlate`) with white ink in both themes. Without a view it is a
   quiet circle, 36 to the eye and 44 to the finger, at the end of the first
   line. Its spoken name is `strings.cancel`: it gives the seat back.
3. **Where the seat is**, small: the category's colour as a dot of
   `size.confirmDot`, then "Stalls D · Standard" at `size.confirmMetaFontSize` in
   `color.*.mutedText`. A category named like its section is said once. No
   remaining count: it is no help in choosing one seat.
4. **What it is called, and its price**, on one line:
   "Row D, seat 3" at `size.confirmNameFontSize` w700, and the price at its end at
   `size.confirmPriceFontSize` in tabular figures. A name that does not fit beside
   the price is drawn at `size.confirmNameLongFontSize` and wraps. **Nothing is
   ever cut**, and the price gives up nothing.

   The sentence is the translator's (`strings.rowSeat`), not words put together.
   A chart that calls its rows something else ("Box B") has its word in place of
   the row's: `strings.placeSeat`. A seat without a row is `strings.seatAlone`; a
   booth, and any seat without a number, is its own `displayLabel`. **Print the
   row with its section prefix stripped**, or the card reads "Row Stalls D C".

   **A table booked as one** (`objectType` table with a `bookingMode`) is
   "Table T2": `strings.tableWord` with the table's own name, or that name alone
   where it starts with the word already. Its guests have a part of their own
   (item 7). The 3D view's caption says them with the name, "Gallery · Guests
   2–6 · Table T2" (`capacity` for a whole table, `minOccupancy`–`maxOccupancy`
   for a party table).

   The price is that of the chosen ticket type. A table's is the one of all its
   guests, with `strings.priceEach` over it.
5. **Seat notes**: §3.8.9.
6. **Ticket types**, where the seat has more than one: a row each, at least
   `size.confirmTierHeight`, `size.confirmTierGap` apart, with a mark of
   `size.confirmTierMark`, its name, its own words under it and its price. The
   chosen one has a border of 2 in the accent, blended toward the ink where the
   accent does not reach 3:1. `strings.ticketType` is only spoken. One type alone
   is no choice: only its guidance is said (`strings.tierCompanionGuidance` and
   its kin).
7. **The passport** (§3.8.7), the **host's own words** (§3.8.3b), **the guests of
   a table** (§3.13.12) and **Seats together** (§3.8.3a), in that order.
8. **The answers**, `size.confirmActionHeight` tall:
   - **Add seat**, the accent, `radius.confirmPrimary`, at
     `size.confirmPrimaryFontSize` w700. Copy: `strings.addSeat` for a seat,
     `strings.select` for a booth or a general-admission unit,
     `strings.addSeats` for several, `strings.addTable` for a table sold whole and
     `strings.addTableFor` ("Add table for 4") for a party. **No price on the
     button.**
   - **The way to look**, one and only one. Where the seat can be flown to in 3D
     and the buyer is not at it yet it is `strings.lookAround`, with a cube.
     Otherwise it is `strings.viewFromHere`, with an eye, spoken as
     `strings.viewFromThisSeat`: on the wide layout and in the scene wherever the
     page can show the view, on a phone's map only where the venue has a
     photograph of it. It stands on the view, as a plate of
     `size.confirmPillHeight`, or beside Add seat where there is none.

   Side by side the two share the row in proportion to their words. Before they
   give up the row they keep 8 points at the sides of their words in place of
   `size.confirmBodyPadX`. Where they do not fit beside each other each has a row
   of its own, Add seat at the foot. No word is cut and none is drawn smaller.

**Short of room**, the words scroll above the answers, from the first line down.
The way out keeps its corner. For as long as more follows, the foot of the list fades into
the card's own colour over 18 points, or 30 per cent of a list shorter than 60:
a list cut exactly between two rows looks complete.

**The wide layout's card** is the same card. It stands **beside the seat it asks
about**: centred over it, `size.confirmCardWideSeatGap` from the seat's centre,
under it where the map has no room above, and kept `size.confirmCardTopInset`
inside the map. A card too tall for both is as tall as the larger room and
scrolls. Where that room is under `size.confirmCardWideMinHeight` the card keeps
its height and stands at the side of the seat with more room, the same gap away.
It follows the seat as the phone's clear hole does. The map takes no wash then,
because the card never covers its seat, and the control column fades out. Without
a seat point it stands in the middle of the map over the wash.

**The card of a table sold as one** leaves its chairs free: it stands
`size.confirmCardTopInset` from them, and where the map has no more room a third of
that, from them and from the map's edge. Beside a table that fills the map it stands as beside a seat.

#### 3.8.3a Seats together

A buyer who wants three seats beside each other asks once, on the card of the
first one: `strings.seatsTogether`, a minus, the count and a plus, each step
`size.confirmStepSize`.

**The page finds the seats.** With `seats-together-v1` the selection focus
(§3.8.1a) carries a count:

```
cmd picker.setSelectionFocus { seatId, count }
  → snapshot.selection.together { seatId, seatIds, most } | null
```

- The card sends `count: 1` when it opens, and the new count on every step.
- `seatIds` are the pressed seat and the free ones beside it, in the order of
  their row. The page selects them and frames them on the map. `most` is how many
  there can be: what is free beside the seat at its price, and what the buyer's
  limit leaves. The line is drawn only where `most` is over 1.
- `together` is null for a seat that is sold on its own (a wheelchair space and
  its companion, a table, a booth, a suite), on a read-only map, and on a page
  without the capability. Then there is no such line.
- The seats can change while the card is open: another buyer takes one, and the
  next free one may come in. The card says what the last snapshot says.

**On the card.** The name says all of them, `strings.rowSeats`: "seats 3 and 4",
"seats 3 to 5" where the row counts in ones, "seats 1, 3, and 5" where it does
not. The price is what they cost together; where they all cost the same,
`strings.priceEach` stands at the end of the line above it. The button is
`strings.addSeats`. One ticket type counts for all of them, set with one
`picker.setSeatTier` for the pressed seat.

**The count answers the finger.** It shows what was pressed at once; the name and
the price follow with the page's answer. A step counts from the newest number
asked for, not from the one drawn, so of several quick presses each one counts.
An Add pressed in between waits for that answer, and takes the seats it names.

**None is in the cart yet.** All of them are one question: they stay out of the
count and the total, and the answer is the answer for all of them.

- **Add**: the host is told of each seat, and the focus goes back to
  `{ seatId: null }`; the next snapshot has no `together`.
- **Cancel** gives back the pressed seat alone, as before. The page gives the
  others back in the same snapshot, also where another buyer takes the pressed
  seat.

A host's own layout asks with `controller.setSelectionFocus(seat.id, count: 1)`
when its card opens.

#### 3.8.3c Seats that their holders sell on

On an event with resale the page sells the seats that ticket holders give back,
and draws two arrows on them. Seats that one holder put up together are bought
together or not at all. With `resale-together-v1`:

```
snapshot.selection.seats[].resale { seatIds }
snapshot.selection.together { seatId, seatIds, most, whole: true }
```

- **The page keeps them together.** One chosen chooses the others and one given
  back gives back the others, in one snapshot. `resale.seatIds` names them all,
  the seat itself too; one id is a seat that is sold on its own.
- **On the card** a row says so before the seat's notes: `strings.resale` over
  `strings.resaleHolder`, or over `strings.soldTogether` for several. The name, the
  price and the button are those of several seats (§3.8.3a), and there is no count
  to change: `whole` leaves the line out.
- **The remove card** is about all of them as well: `strings.removeSeats`, and
  what they cost together.
- **In the cart** each has its own card with `strings.resale` among its notes. The
  × of one is named `strings.removeSeats`, takes them all, and fades all of their
  cards at once.
- **One answer is the answer for all**, also for a seat the page adds to them
  after the buyer has answered: a seat that comes up for sale while the picker is
  open is named alone at first, and with the others in the next snapshot.

#### 3.8.3b What a host changes

`SeatLayerPickerOptions.seatCard`:

| Option | Leaves out |
| --- | --- |
| `showPrice` | every price on the card |
| `showCategory` | the category's name and its dot |
| `showView` | the view on top; the way to look stays |
| `showSeatsTogether` | the line, and the count sent with the focus |
| `showEntrance` | the entrance among the notes |

`text(seat, mode)` gives the card up to two lines of the host's own, 160 letters
each: the first in the text's own weight, the second softer. They stand in a quiet
box. A function that throws is a card without them.

#### 3.8.4 Motion

| Moment | Duration token | Curve | What moves |
| --- | --- | --- | --- |
| entrance | `motion.duration.cardEnter` | `motion.curve.easeEnter` | opacity in, and 14 points up, however tall the card is |
| press sweep | `motion.duration.pressSweep` | `motion.curve.easeEnter` | the button fills with its own ink from the leading edge |
| press tick | `motion.duration.pressSweep` | `motion.curve.easeEnter` | the check mark draws itself |
| label swap | immediate | — | `strings.addSeat` → `strings.added` |
| a view that does not come | `motion.duration.thumbOut` | `motion.curve.easeExit` | its frame folds |
| card exit | `motion.duration.exit` after the sweep | `motion.curve.easeExit` | opacity out, and the same 14 points down |
| flight chip | `motion.durationOutsideBudget.confirmFlight` | `motion.curve.spring` | a small pill in the category colour carrying the seat label flies from the card to the cart summary; to a cart beside the map on `motion.curve.easeEnter` |

**A card that waits stands still.** Nothing on it moves until it is touched.

**The add choreography runs in one fixed order**, and each beat waits for the
one before it (web 0.84.1):

1. the press lands — `haptics.seatConfirmed`, the button locks, and the
   inventory command goes out;
2. the **confirm sweep** fills the button with its own ink under a drawn tick,
   `motion.duration.pressSweep`, and the label turns to `strings.added`;
3. only then does the card fly: a **chip in the category's own colour carrying
   the seat's label** leaves the card's centre for the foot and travels for
   `motion.durationOutsideBudget.confirmFlight` on `motion.curve.spring`, or on
   `motion.curve.easeEnter` to a cart beside the map, where the spring would carry
   it off the screen,
   while the card itself is dismissed;
4. **on landing** the chip tells the controller the flight is over
   (`beginCartLanding` / `endCartLanding` in
   `lib/src/picker/picker_seat_answers.dart`, read as `cartLanding`);
5. the landing releases the footer's **swell**: the count and the total scale
   1 → 1.3 → 1 over `motion.duration.bump`, anchored on their own edges, with
   the ink lerping from `color.*.text` to the accent and back;
6. and only after that does the **map's lift pull back** —
   `PickerSeatLift.release` is gated on `cartLanding` in
   `picker_adaptive_layout.dart`. A map moving under a chip still in flight
   read as two motions fighting.

The chip is a labelled pill, not an anonymous dot: what left the card is a
specific seat, and the buyer should be able to read which one on its way to a
summary that has already counted it. It flies straight, is at the cart early,
goes a little past it and comes back. It appears at just over half size, reaches
full size after a fifth of its time, and shrinks and fades with the time, not
with the way, until the count takes over; its ink is black or white chosen
against the category colour, which nobody picked for legibility. For several seats it carries their number. Dart: `PickerFlyingSeat`
in `lib/src/picker/picker_seat_card_primary.dart`.

**Commit-on-press ordering is fixed.** The cart, the totals and every snapshot-
derived surface update on the **press tick**. Only the card's *departure*, the
footer swell and the map's pull-back are sequenced behind it. The button locks
on the press without losing focus, and a second press while it is committing is
ignored. Under reduced motion the sweep and the tick do
not play, the flight chip is not created at all — so no landing is begun and
nothing waits on one — and the card departs on the press without waiting.

The **flight target** is measured *before* the count reflows: on a phone that is
the words of the cart's row, aimed 24 points above the foot of the screen.

**While the card is up, the rest of the phone stands down.** The circle in the
cart's row is not drawn, its place is kept, and the row is drawn at 58 per cent
(§3.9): the card is the only question on the screen until it is answered. The map's control
column fades to opacity 0 and goes inert (§3.5). The footer's count and total
**exclude the candidate**: a tapped seat is in the runtime's `selection` — and
therefore in the raw cart — from the moment it is tapped, so everything a buyer
reads as a commitment is counted from `confirmedCartLines`,
`confirmedTicketCount` and `confirmedCartTotal`
(`lib/src/picker/picker_seat_answers.dart`). And the footer's call to action
stays a **disabled button carrying the label it already had** — not a sentence
about the card: the card is the question, and the buyer's cart should still
read as their cart underneath it. Not even the finder is offered while the card
asks.

While a card is up and a toast is showing, the whole bottom-centre region moves
so the message sits **above** the card — unless that would push it within a
short distance of the map's top, in which case it stays where it is.

#### 3.8.4a Remove — the same card, asking the opposite question

A second tap on a seat that is **already in the cart** used to drop it in
silence: the ring went, the cart emptied and the total moved, with no card, no
notice and nothing to undo it with. A buyer checking which seat they had picked
lost it by looking at it.

A runtime that speaks it now **keeps the seat selected** and reports the tap as
the bridge event `seat.retap`, payload `{ seat: <one selection[] entry> }` — no
`selection.changed` comes with it, and it is not coalesced. The chrome raises
the SAME card over the seat in `SeatLayerConfirmCardMode.remove`: same box,
same placement, same spotlight glass, same lines and view. Only the primary answer
changes, and it asks about one seat, or about all that are sold only together
(§3.8.3c): there is no line for seats together. There
is no ticket type to choose either; where there was, the one that was bought stands
with where the seat is: "Stalls · Standard · Adult".
On the wide layout it stands beside its seat as the add card does (§3.8.3).

**A table that a party of another size could have** is asked about differently:
the guests stand on the card, at the number the cart has, and the answer on the
accent is `strings.keepGuests` ("Keep 4 guests") until the buyer chooses another
number, and then `strings.changeGuests` ("Change to 5 guests"). It sends
`picker.setTableQuantity`, and the host hears of no seat selected or removed.
`strings.removeTable` stands beside it on the quiet ground. A table sold whole has
that one answer alone.

- **Primary** reads `strings.removeSeat` ("Remove seat", the runtime's own
  `picker.removeSeat`, so both pickers say it the same way in every locale). It
  stands on the quiet ground, not on the accent: taking a seat back is nothing
  the card recommends.
  Pressing it takes the seat back out down the **same path the cart's ✕ uses**
  (`picker.removeCartLine`), and the seat is then answered for. The host hears of
  it as of the ✕: `onSeatRemoved`, once for each seat that goes.
- **Cancel keeps the seat.** So does the tap outside, the downward drag and the
  platform's back gesture: they are ways out of the question, not answers to
  it. A stray press on the map must never be the thing that empties a cart.
- **The seat stays counted the whole time.** It is not a candidate — the buyer
  already owns it — so unlike an unanswered add it keeps its ticket, its line
  and its money in `confirmedCartLines`, `confirmedTicketCount` and
  `confirmedCartTotal` until the question is actually answered.

An unanswered ADD outranks a retap, and a retap of the seat an add card is
already open about is ignored: that card is asking about this very seat, and
turning its own question round under the buyer's finger is a worse surprise
than the silence it replaces. A read-only picker never raises it at all.

The controller reports the candidate as `seatAwaitingRemoval` and puts the
question away with `dismissSeatRemoval()`; both live in
`lib/src/picker/picker_seat_answers.dart` beside `seatAwaitingConfirmation`.
The remove card focuses its seat exactly as the add card does (§3.8.1a) — the
buyer has to find the seat they are being asked to give back too.

#### 3.8.4b A seat that is given back and tapped again

**An answer belongs to one time the seat is chosen.** It leaves with the seat:
kept, it would put the next tap on the same seat in the cart with no card. So
once `picker.removeCartLine` has answered, nothing about the seat is remembered
as answered, and its next time in the selection is a **new question** with a
card of its own — also for the very same seat, and also when the card on screen
is the one that was just cancelled.

The page merges the snapshots of one frame, so a removal and the tap after it
can arrive as ONE snapshot that never shows the seat gone. The revision tells
them apart. With `r` the revision in the reply to `picker.removeCartLine`:

| The selection in hand | The seat is in it | What to do |
| --- | --- | --- |
| newer than `r` | yes | the buyer has tapped it again: ask at once |
| any | no | nothing; ask when it comes back |
| `r` itself, or a reply without a revision | yes | no card until the next snapshot; ask if the seat is still in that one |

**A removal the page refuses answers nothing.** The card stays up, the error is
shown as any action error is, and the seat stays out of the count and the total.

A second tap of a double tap can overtake the snapshot of the first as a
`seat.retap`. The add question outranks it, and the answer to the add question
clears it, so a double tap never adds a seat by itself.

#### 3.8.5 Gestures and haptics

- Tap outside the card, on the dimmed map, gives the seat back.
- A downward drag past a comfortable flick distance, or a fast downward flick
  however short, dismisses it. (The distance and velocity are native tuning
  constants, not tokens; the rubber-band feel comes from
  `motion.physics.rubberBand`.)
- `haptics.cardArrived` when the card lands, `haptics.seatConfirmed` on Add
  seat, `haptics.cardCancelled` on any dismissal, `haptics.ticketRemoved` on
  Remove (§3.8.4a).
- In the remove state the drag and the tap outside still dismiss the card, but
  they leave the seat where it is.

#### 3.8.6 Accessibility

The card is a dialog: it names itself, it scopes the route, everything painted
before it is hidden from assistive technology, and dismissing returns focus to
the map region. Its name is one sentence: the seat, where it is, what it costs.
The name on the card is a live region, so "seats 3 to 5" is said when the count
changes; the minus and the plus are named `strings.fewerSeats` and
`strings.moreSeats`. Both answers are also custom actions on the card, so a rotor can
say yes or no without hunting for the buttons.

The first focusable is `Add seat`, not `Cancel`, though `Cancel` is drawn
first: the focus lands on the answer the card exists to collect. Escape and the
platform's back gesture both give the seat back — except in the remove state
(§3.8.4a), where they keep it. Both answers are custom actions under whichever
word the primary is currently offering. The card's type is clamped at
`type.scaleClamp.card`, and its action row's height grows with that scale
rather than clipping the word the card exists to offer. §4.10 has the whole
picture, of which this is one surface.

#### 3.8.7 The view, the sight line and the passport

The photograph, the sight line and the passport need the capability
`seat-view-thumbnail-v1`; without it their fields are not read even when they are
present.

**The wire.** Each `selection[]` entry may carry:

| Field | Meaning |
| --- | --- |
| `seatViewThumb` | `{reference, kind}` — an EVENT-SCOPED API path `/pub/events/{key}/assets/{asset}`, and what kind of image it is (`real` today, decoded as an open string) |
| `sightlineMetres` | metres to the stage, already rounded the way the web prints it; only on charts with a stage |
| `seatViewConfidence` | `{headline, model, reality, coverage, provenance, freshness, limitations[], modeledTarget?}` — buyer-safe copy the runtime resolved |

All three are present-only. `seatViewThumb` is absent unless the runtime's own
predicate accepted the reference, and **absent means there is no photograph**,
never a licence to draw a stand-in. The older top-level `seatViewKind` is
emitted by no runtime; ports that carry it should fall back to
`seatViewThumb.kind`.

**Fetching it.** The reference is not an image URL a view can load on its own:
a private event answers that path only for the buyer's bearer. Every port
fetches the bytes itself — `GET {apiBase}{reference}` with
`Authorization: Bearer …`, no cookies — validating first that the path matches
`^/pub/events/([^/]+)/assets/([a-zA-Z0-9._-]+)$` **and** that the event segment
is the event the picker is showing; anything else is refused without a request.
A small LRU (12 references) holds the bytes for the session, concurrent readers
of one reference share one request, and the bearer is cached until thirty
seconds before its stated expiry, re-minted through the host's provider with
the refresh reason `asset`. Every failure — a bad reference, 403, 404, no
bearer, a dead network — is "no photograph"; nothing throws into the card and
nothing about the bearer is ever logged.

**Drawing it.** The view is the first thing on the card, edge to edge, and it has
its place before it has its picture: while the bytes are in flight the frame is
the quiet ground, and on arrival the picture fills it (cover) over
`motion.duration.crossfade`. On a miss the frame folds over
`motion.duration.thumbOut` and the way to look moves into the button row. The
reference is evicted so reopening the seat tries again. Under reduced motion both
transitions are instant. What this card has been given once it keeps for as long
as it is up.

**A press on the picture** opens what it shows: the photograph the view from the
seat (`picker.openSeatView`), a drawn view the seat in 3D
(`picker.setBuyerView`). It is a button named `strings.viewFromThisSeat`.

**Sight line.** Copy `strings.sightline` ("≈ {m} m to stage"), with the metre
figure printed as the runtime rounded it, in a pill at `size.confirmSightFont`
w700 on the dark plate. It belongs to the photograph: without one it is not
printed.

**Without a photograph, the view the page draws.** Where the seat can be flown to
in 3D and the buyer is not at it, the page draws what it sees from there:
`picker.seatStill`, on `seat-still-map-v1` also while the flat map is up
(`features.seatStillOnMap` says whether to wait for it), on `seat-still-3d-v1`
over the scene. The first one takes a second or more, later ones about half of
that. A page that answers null has none, and the frame folds. A photograph comes
first; one that cannot be fetched leaves its place to the drawn view. A whole
suite has no drawn view: it is no one seat.

**The passport.** In the scene, where a model is on the screen to be honest
about, a seat with `seatViewConfidence` says how it was made: `headline` in a
quiet box, `modeledTarget ?? reality` under it. Where the host can open the
passport (`onSeatConfidence`, §4.9) the box is a button and ends with
`strings.passport` in the readable accent; elsewhere it is a sentence.

**Accessibility.** The sight line is plain text. The passport is a button ONLY
where the host can act on it (§4.9); otherwise it has no button semantics and no
focus stop.

**Snapshot.** the newest unconfirmed `selection[]` entry (`label`,
`sectionLabel`, `rowLabel`, `seatNumber`, `price`, `currency`, `objectType`,
`tiers`, `screenPoint`, and on `seat-view-thumbnail-v1` also `seatViewThumb`,
`sightlineMetres`, `seatViewConfidence`), the matching `categories[]` entry,
`capabilities` (`seatView`, `venue3d`).
**Commands** `picker.openSeatView`, `picker.showSeatIn3D`, `picker.deselect`.

#### 3.8.8 The card inside the 3D scene

Inside the venue scene the card asks the same question, in the same place and in
the same size.

**Every question is asked in the scene**, on a phone and on a wide layout: the
add card, the remove card, the card of a standing area (§3.13.11) and the table
prompt (§3.13.12). The scene gets **no wash** behind any of them, whatever `scrimColor`
says. On the wide layout a seat in the scene gets this card at the foot of the
map: the scene does not say where a seat is drawn, so a card in the middle could
stand on the seat it asks about; a tap beside the card gives the seat back, and the control column
fades out while the card is up, as on a phone. So does the seat deck at the foot
of the scene, on both: the card rests in its place, and names the seat itself.
The band reported to the page stays the deck's, so the scene doesn't move. Only the panorama hides the
question, because it is the seat's own view; the question waits under it.

While the buyer looks at the venue the card has its view on top, and the button
on it goes to the seat. **Once they are at the seat the scene is that view**: the
card drops the picture, and the way to look is `strings.viewFromHere`.

**The web's `Save to compare` chip has no port.** Nothing in
`seatlayer.picker.snapshot/1` carries a compare set, and a control that cannot
say anything true is worse than an absent one.

#### 3.8.9 Seat notes — one row model, one icon set

A seat can carry twelve accommodations, a wheelchair provision, three selling
marks and the organizer's own sentence. Five surfaces used to answer "what is
special about this seat?" with their own subset and their own emoji, and they
disagreed: the tap card showed a wheelchair line and ONE limited-view line in
which restricted beat obstructed — so a seat behind both a rail and a pillar
reported only the rail — the phone card showed a different pair, the cart
showed markers, and premium reached two surfaces out of five.

**The answer is a model, and the surfaces only draw it.** Dart:
`seatLayerSeatNoteRows` in `lib/src/picker/picker_seat_notes.dart`, mirroring
`core/seatNotes.ts` in the runtime row for row. Ports implement the same
function, not the same screen.

Rows, in this order, and the order is not discovery order:

1. one row per `accessibility[]` key the chart reports, in the runtime's own
   order, named through `strings.accessNeeds[key]` (the runtime's
   `picker.access.*` dictionary);
2. the wheelchair provision — `strings.emptyWheelchairSpace` for
   `wheelchairSpaceType: 'no-seat'`, `strings.accessiblePhysicalSeat` for
   `'seat-present'`. A `wheelchair` accommodation with a provision reported
   yields the PROVISION row only: "empty wheelchair space" already says
   everything "wheelchair space" would, and more precisely;
3. `strings.restrictedView`, and
4. `strings.obstructedView` — **separate rows**, never collapsed;
5. `strings.premiumSeat`;
6. the organizer's sentence. It attaches as a second line under the FIRST
   selling mark on the seat, because an organizer writing "pillar at the aisle
   end" is explaining the restriction rather than adding a fact. With no mark
   to explain it becomes its own row, titled `strings.organizerNote`.

A key this build has no name for is dropped rather than printed raw; two seats
with the same attributes always produce the same list.

**On the card** there are two kinds of row, and tone is what tells them apart.

*Something to weigh* stands in a quiet box: `radius.confirmNote`, padding
`size.confirmNotePadY` × `size.confirmNotePadX`, the drawing at
`size.confirmNoteIconSize` with `size.confirmNoteGap` beside it, the title at
`size.confirmNoteFontSize` w600 in `color.*.text` and the organizer's sentence
under it in the softer ink. Only the drawing has a colour, `color.*.warnText` for
a restricted or obstructed view and `color.*.premiumText` for a premium seat: a
card of coloured bands shouts about a seat that has two facts to it.

*Where the seat is* needs no box: a drawing and a line at the same size, for a
booth's kind (`strings.boothTypes`: how many sides are open), an aisle seat
(`strings.aisleSeat`) and the entrance (`strings.entrance`, "Entrance: Gate B,
stairs 2"). They come from `selection[].boothType`, `aisle` and `entrance`. The
booth's kind is the first row; the aisle follows the accommodations; the entrance
is the last.

**The icons.** Nineteen drawings — the twelve accommodations, the three selling
marks, the organizer's `note`, the aisle, the entrance and the booth —
transcribed verbatim from the runtime's shared set (`core/render-assets/seatTypeIcons.ts`), which is the designer's own
artwork. Dart: `lib/src/picker/picker_seat_icons.dart`. Authored in a 20-unit
box, stroke-only at 1.45 units with round caps and joins, and inheriting the
row's ink, so a tone is one colour away rather than a second icon set. **No
emoji and no platform icon**: an emoji arrives in a colour, weight and baseline
the host font decides and no theme can reach, and the nearest Material icon is
not the drawing the map and the web popups use. A key this build does not know
draws nothing rather than a broken box. A port transcribes the same path data;
redrawing a glyph "close enough" is how the surfaces drifted apart in the first
place.

**The cart chip is deliberately NOT this block.** It is the one surface that is
not a popup — a bordered ticket in a narrow list, where a tinted band reads as
a card inside a card and wraps a two-word title onto two lines. It says the
same attributes in words on one line (§3.10).

**Unavailable seats raise no card at all**, so they raise no notes either: see
§3.8.10.

#### 3.8.10 No card over a seat nobody can take

A seat that is sold, blocked, or in another buyer's hold is **inert**. The
engine swallows the tap — no pinned card with a reason in 2D, no state card in
the scene — and the native side keeps the same rule for the case an older
runtime still reports such a tap: `selection[].status` of `booked` or `blocked`
never raises a card, and `held` raises one only while the picker's own hold is
active, because that is when the buyer's own seats report as held and the card
is what offers them back. A status this build does not recognise is left alone:
an unknown word is not a reason to swallow a seat the runtime selected, and
every runtime shipped before the field omits it entirely.

There is therefore **no "held by another buyer" and no "already booked" card**
anywhere in the picker, and no string for one. A reason the buyer can do
nothing about is worse than being left on the map.

### 3.8a Hover card and tooltip — web only, nothing to port

The web runtime draws a card beside the cursor naming whatever it is over:
the section block below the seats rung, the seat itself above it
(`engine/render/hoverCard.ts` for the DOM, `hoverCardContent.ts` for the pure
model). It has no Dart name, no style slot and no token, and **the native SDKs
implement nothing for it.**

**Mouse only, by construction.** Every update is gated on
`pointerType === 'mouse'`, a touch or pen pointer hides the card, and a
pointer-leave takes it down. A tap synthesizes `mousemove`/`mouseover`, never
`pointermove`, so a touch sequence can never raise one. It is decoration over a
canvas that already has a keyboard path — `aria-hidden`, no pointer events, no
focus — and it adds nothing a keyboard user does not already have. A platform
without a hovering pointer is therefore not missing a feature; the seat card
(§3.8) is the whole answer to "what is this seat" on touch.

**What it says**, for the record rather than for porting:

- **Two modes, one reused card.** The switch is the renderer's own
  `seatsPickable()` — the same test that decides whether a click picks a seat
  or zooms — so the card can never describe a seat the buyer cannot hit.
- **The head is the seat card's head** (§3.8.3), so a hover reads as the first
  frame of the card a click opens rather than a differently shaped restatement
  of it. A section
  card's head is just the section name. Rows are category name and price only.
- **A full-bleed category band**, edge to edge like a legend chip, its ink from
  `categoryBandInk()` — chosen by the FILL, not by strongest contrast. Under
  strongest-contrast the arena red took black ink (6.3 : 1 against white's
  3.3 : 1) and the band read as a warning stripe rather than as a price.
- **It stands down for the host.** While the host has its own card up about the
  same seat — the pinned "cannot be taken" explanation, or the confirm card —
  `hostCardOpen()` answers true, the model resolves to nothing and the card
  hides, so one seat never gets two cards.

The hover card draws the seat-note block too (§3.8.9), in its compact form.
That is a consequence of the shared model, not a second thing to port: there is
no hovering pointer to raise it on a phone, and the seat card is the whole
answer to "what is this seat" on touch.

Full entry: `components.md` › HoverCard.

### 3.9 The collapsed sheet

**Name** `SeatLayerCartSheet` · **slots** `sheetStyle`, `continueButtonStyle`
· **file** `lib/src/picker/picker_cart_sheet.dart`

**THE COLLAPSED SHEET IS ONE ROW, AND NOTHING ELSE**: a circle that opens the
list, what the cart holds and what it comes to, and the checkout button at the
end. The buyer's news stands over the row. **The cards wait behind the circle.** A list that unrolled itself every time a seat was
added read as a panel the buyer had not opened, so the collapsed cart region has
height zero and every add leaves the sheet exactly as it was.

It used to be a bespoke one-liner — `From €25 · Find seats` with nothing
picked, `2 tickets · Continue €60` once seats existed — with its own markup,
its own resolver and its own type scale, restating in fifty points of chrome
what the foot eight lines below already said. Two summaries of one cart is two
things to keep in step, and they drifted: the hold clock moved between the pill
and the header as the sheet opened, and a buyer with seats already held could
not see the button that takes their money, because the foot that carries it was
hidden at peek. **Ports must not reintroduce a peek bar**, and must not rest
cards in the collapsed sheet either.

**One surface.** Ground `color.*.background` — the PANEL's ground, not the
card's, or the cart cards inside have nothing to sit on. A hairline on the top
edge and **nothing above it**: an upward shadow read as a grey band over the
map, a few points of nothing between the venue and the row. `radius.sheet`.
`elevation.sheet` stays available through `sheetStyle` and is 0 by default.

**The row.** 12 of padding at each side and 10 over it, 10 between its parts,
and at least 44 high.

- **The circle** stands at the start: 28 across, pressed over 44, on
  `color.*.background` with a hairline of `color.*.divider` and a 16-point
  chevron in `color.*.text`. The chevron points **up when the list is shut and
  down when it is open**, so the state and the control that changes it are one
  thing.
- **The words.** `strings.ticketCount` at 13.5 / w600 and the total at
  14.5 / w800 in tabular figures, 7 apart on one line. Under them the names of
  the seats at 12.5 in `color.*.mutedText`, one line, ellipsized: each cart
  line's label with `-` replaced by ` · `, joined by a comma and two spaces —
  `204 · Q · 7,  204 · U · 13`. "2 tickets" alone tells a buyer they have bought
  something and not what. Where the count and the total do not fit on one line
  the total takes the names' line. A total is never cut: a longer one is drawn
  smaller. An empty cart says `strings.noSeatsSelected`.
- **The button** stands at the end and is as wide as its words, at least 112 and
  at most 46 per cent of the row, on one line or two balanced ones. Its corner is
  7.7 unless the app sets a radius of its own. The words that stay on it
  (`findBestSeatsCta`, `holdAndCheckout`, `continueToCheckout`) are all measured:
  where one of them needs more than that, as with very large text, the button
  goes under the words at full width, in every state. Other words, such as a
  waiting line's, try 14, 12.5 and 11.5 before they take a third line.
- **An app's own button** stands at the end of the row where it takes no more
  than that share of it, and under the words where it is wider.
- **While a seat card is asking** the circle is not drawn and its place is kept,
  the row is drawn at 58 per cent, and nothing in it can be pressed (§3.8.4).
- **While sales are closed**, with no seat held, the words are the title of the
  reason (§3.13.4) over the event's date, and there is no button.

**Collapsed height is the height of the foot** and the bottom safe inset. Never
a fixed peek: a surface clipped to a *different* height than the content it
holds cuts the bottom off its own buttons, which is exactly what a 50 px clip under a 58 px head did on the web. Below the collapsed height there
is nowhere to shrink, so an over-drag translates the whole surface off the
bottom edge instead and the spring puts it back.

**Pressing the words opens and closes the list** as the circle does. They are a
live region, and the count and total swell once on `motion.duration.bump` when
they change — but only when the flying chip lands (§3.8.4), never on the press.

**The wide panel's foot** says the same in two lines over a button as wide as the
panel: the count at `type.footTotalLabel` with the total on the trailing edge at
`type.footTotalAmount`, and the names of the seats at 12 / w600 under them.

**There is no `From <min>` anywhere.** It stated a price and offered nothing to
do about it, on the one line a buyer reads to find out what they are about to
pay. `fromAmount` / `fromPriceText` and every path that carried them are gone.

**The foot** is the lapse notice, the inline action error and the row,
`size.footMinInset` (10) over the sheet's bottom edge. The wide panel's foot has
the same order inside `size.footPadX` (16) / `size.footPadTop` (4) /
`size.footMinInset`. The phone's foot carries a hairline on its top edge **only
when the sheet is open and there are tickets above it** — the collapsed sheet has
nothing above the foot but its own top edge, and a second hairline a few points
under the first read as two lines for one edge.

**Accessibility.** There is exactly ONE named toggle for the sheet, in both
states: the circle, with a button role, the expanded state, its own tap action
and `strings.expandCart` / `strings.collapseCart`. Never two — two controls
over one action read as two different things to press. The words' tap is an
affordance on the live region, not a second named control.

**Gestures.** The sheet's own drag runs under the whole row. A drag up past a
small threshold opens; a drag down past it collapses; a press with almost no movement toggles. A tap on the map collapses
an open sheet, and so does a tap on a cart card (§3.10.2).

Springs, not tweens: `motion.physics.sheetSpringMass`, `…Stiffness`,
`…Damping`, with `motion.physics.sheetFlingVelocity` as the threshold at which
a flick decides on its own and `motion.physics.rubberBand` for over-drag. The
value the physics moves is the cart region's height ABOVE what the collapsed
sheet already shows — which is now zero — so peek stays zero and the detent
table below is unchanged.

**Snapshot.** `cart.ticketCount`, `cart.cartTotal`, `cart.lines[]`, `hold`,
`event.currency`, `event.salesClosed`, `event.salesState`, `event.venueSelling`,
`capabilities.bestAvailable`.

### 3.10 The open sheet, cart cards and foot

#### 3.10.1 The sheet

Content-height, growing ticket by ticket, capped at:

| State | Ceiling |
| --- | --- |
| open with tickets | the lesser of `size.sheetMaxHeightFraction` of the height and `size.sheetMaxHeight`, plus the safe inset |
| open with an empty cart | the lesser of `size.emptyTrayMaxHeightFraction` and `size.emptyTrayMaxHeight`, plus the safe inset |
| a native-only full detent | `size.sheetFullHeightFraction` |
| collapsed | the foot, plus the safe inset |

Opening reveals the cart itself and adds the closed-sales statement and, on an
empty cart, the best-seats form. The open cart region is capped at
240 points — **three whole cards and a good part of the fourth**, so that it is
seen to go on — and scrolls inside its own box. Where a port lets an app set
`size.cartPeekMaxHeight`, that is the height instead.
Ten tickets used to grow the sheet until it owned the phone. On a short device
the sheet's own ceiling wins instead, the region shrinks and scrolls, and the
button is never what gets cut off.

The extras stay LAID OUT while the sheet is shut — offstage, not unmounted — so
the sheet always knows how tall it would open to and opens straight to it rather
than springing to a guess and correcting.

**The sheet never opens itself.** Only the buyer opens it — the circle, a
swipe, the row's words (§3.9), or the empty cart's `Find best seats`.
It collapses again when the buyer taps the map. A cart card framing its own
seat (§3.10.2) leaves the sheet where the buyer put it.

#### 3.10.2 Cart cards

**Name** `SeatLayerCartList` / `SeatLayerCartCard` ·
**file** `lib/src/picker/picker_cart_list.dart`

THE SEATS OF ONE ROW SHARE A CARD, a place alone in its row has one of its own,
and both are the same cards on every width. The section and the row are said
once, so four seats beside each other take the room that one of them took
before, and the open sheet shows a whole cart more often than it scrolls. It
caps the list and scrolls past that.

Every card stands on `color.*.surface` with a hairline border and the corner
`size.cartCardRadius` (12). Cards are separated by `size.cartCardGap` (6). All
the words are one size on lines of `size.cartLineHeight` (20): a place and a
value at `type.cartValue` (14 / w700) in `color.*.text`, the words before a
value at `type.cartText` (14 / w500) in `color.*.mutedText`, an amount at
`type.cartAmount` (14 / w700) in `color.*.text`, tabular. ` · ` stands between
two facts.

**One ticket.** `SeatLayerCartCard`: a line of words in the padding
`size.cartCardPadX` (12) by `size.cartCardPadY` (8), at least
`size.cartCardMinHeight` (46) high.

- A 9 pt category dot with a hairline of the ink at 22 per cent, so a pale
  category on the panel's own surface is still a disc you can find, and
  `size.cartCardMarkGap` (8).
- The **name** and then the **facts**, as one run of text:
  `Stalls B · Row C · Seat 9`. The name is the section, or the ticket type where
  the chart has no sections. A text that does not fit wraps between two facts,
  and nothing is cut. The dot stands on its first line.
- The amount, the **eye** and the **×** at the end, in the middle of the card's
  height. The amount is never cut. The actions are `size.cartActionIconSize`
  (18) glyphs in `color.*.mutedText` inside TIGHT `size.minimumHitTarget`
  boxes. The eye is drawn only where the host allows it, the runtime advertises
  `seatView`, and the seat carries an authored photograph.

| The line is | The name | The facts |
| --- | --- | --- |
| a seat alone in its row | its section | `Row D`, `Seat 6` |
| a table booked as one | `Table T2` | `4 guests` (`strings.guestCount`), the guests on the line |
| a whole suite (§3.13.17) | its name | `guestsText`, `kindText`, and `placeText` on a line of its own |
| a standing area | the area's name | the number of tickets, `strings.ticketCount` |

A ticket type the buyer had a choice of ends the facts (`Row D · Seat 6 ·
Child`). The category's own name is not drawn: its colour leads the card. It is
read out before the name, unless it is the name.

**A table whose guests can be changed has `strings.changeWord`** behind them,
"Table V6 · 4 guests · Change": a small button with a hairline border and round
ends, its word a point smaller than the line, in a target of
`size.minimumHitTarget`. It raises the seat card about
that table (§3.8.4a), as a second press on it in the map does. Its spoken name is the
word with the table's own line. It is there where the ready-made seat card is: a host
with a seat card of its own, or a cart on its own, says so
(`changesGuests`).

**Standing tickets that are the same are one line**: the same area, category,
ticket type and price, and on the hold or not. Nothing tells one from another, so
the line has their number ("Dance Floor", "3 tickets · Student") and their sum, and
its × takes all of them off, spoken as `strings.removeTickets` and the area's name.
With `cart-lines-remove-v1` that is one command, `picker.removeCartLine { labels }`,
and the hold is made again once; an older page gets one command for each ticket. The
runtime names a place of an area `__sl_ga__<area>__<number>`, which is how the lines
of one area are known. The booked list (§3.13.10) counts them the same way:
"Dance Floor × 3".

**The seats of one row.** `PickerCartRowCard`: two or more numbered seats with
the same section and the same row, or at the same table. The card stands where
the first of them was chosen, and its seats stand in the order of their numbers
(6 before 10), in the padding `size.cartCardPadX` (12) by `size.cartRowPadY`
(10).

- **The heading**: the section and the row, all of it in `color.*.text`:
  `215 · Row 28`. When all of the seats cost the same, their price ends the line:
  `4 × €80`. Otherwise the heading counts them, `215 · Row 28 · 6 seats`, and
  each price stands beside its own seats.
- **The seats**, `size.cartRowGap` (6) under it: chips of `size.cartChipHeight`
  (36), at least `size.cartChipMinWidth` (78) wide and `size.cartChipGap` (6)
  apart, with a hairline border and round ends. A chip has the category's dot,
  the number and a × of `size.cartChipIconSize` (16). The × is a whole
  `size.minimumHitTarget` box that reaches 4 pt past the chip on every side, and
  the number's half is nearly as wide, so that a press meant for the number does
  not land on the ×.
- **A price** has the ticket type before it where the buyer had one to choose
  (`Adult · 2 × €480`) and the offer's mark behind it. One longer than half of
  the line stands under what it is about, at the end of a line of its own, and is
  never cut.
- **Seats with more to say.** Where one of the row's seats has a note or an eye,
  the row lists them one under the other instead, each a line of
  `size.minimumHitTarget` under a hairline: the dot, `Seat 3`, its amount and its
  actions, and its notes under the number.

**A press on a card's own face or on a seat of a row — not on the × and not on
the eye — takes the buyer to the seat.** It sends `picker.frameSeat { seatId, fraction: 0.5 }`, so
the map pans the seat to the middle of the band the chrome leaves. **The sheet
stays where the buyer put it**: the phone map sits above the sheet in the same
column, so the seat lands in the room the open sheet leaves it, and a buyer can
check one seat after another without reopening the cart each time. A card
whose line carries no selected seat is not pressable.

**Notes.** What the organizer said about the seat, said ONCE and in WORDS, on
the card of one ticket, under a hairline of `color.*.divider` as it is inside it, with
`size.cartNotePadTop` above and below the rule and `size.cartNoteGap` between
lines. The rows are exactly the rows of §3.8.9 — `seatLayerCartNoteLines` maps
`seatLayerSeatNotesFor` one to one — so the order is fixed: accommodations,
then the wheelchair provision, then **Restricted view**, **Obstructed view**
and **Premium seat** as separate lines, then the organizer's own sentence.
Title at `type.cartNoteTitle` in `color.*.text`, sentence after it at
`type.cartNoteText` in `color.*.mutedText`.

No plate, no ground and no icon: the card is already a bordered ticket, a
tinted band inside one reads as a card inside a card, and the column is narrow
enough that a plate's padding wrapped "Restricted view" onto two lines. **The
glyph bands belong to the seat card (§3.8.9), not here** — the card used to
carry markers AND rows, and since both drew the same icon set the line read as
the same fact printed twice.

**Held cards** wear a wash of the accent at 7 per cent over the surface and a
border blended 45 per cent toward the accent, and the dot becomes a **lock** —
a lock is not a colour. A held card is never swipeable; its × stays, because
hiding it left a buyer back from checkout with a washed card and no way to
change anything, and the runtime's refusal is drawn as a state with a way out.

**A seat chosen after the hold.** The buyer who takes the best seats, which the
picker holds, and then taps one more has a cart that is kept in part.
`cart.items[].held` (`cart-line-held-v1`) says which lines are on the hold. While
the picker owns it, a line with `held: false` is dashed: its chip or its own card
has a dashed outline in `color.*.mutedText` instead of the hairline, and in a row
that lists its seats the hairline over it is dashed. Dashes of 3 stand in gaps of
2, a whole number of them round the outline where the platform leaves that to the
port. The button counts them (§3.10.3,
`strings.secureMoreAndCheckout`), and the next hold makes them solid. While the
host owns the hold the lock says which seats are on it and nothing is dashed: a
line with `held: false` is an ordinary card, on a card of its own beside the held
seats of its row, and can be swiped. A runtime that leaves `held` out holds every
line.

**Motion.** A card arrives on `motion.duration.enter` with a small rise and
scale-up, staggered across a set that lands together. A card whose removal has
been asked for fades to `opacity.removing` in the same frame as the press and
its × goes inert, against a decision that has already been taken; the mark is
dropped by the snapshot that no longer carries the line, or restored if the
mutation fails.

**A ticket that has gone leaves its place behind, and the place closes** over
`motion.duration.sheet` on `motion.curve.easeEnter`: its height goes to nothing,
with the gap beside it, while the card fades, and the cards under it move up. A
seat of a row does the same, a chip in its width and a line in its height, and
the heading counts without it from the first frame. A row of two that becomes the
card of one ticket changes its height in the same time, and so does a card that
gets one line of chips more or less. What is closing is not there to press or to
read out, and a ticket that is back before the end opens its place again. The
last ticket leaves with the list. With less movement asked for there is no place
to close.

A swipe on a card settles from the finger, committing past
`motion.physics.swipeCommitFraction` of its width or above
`motion.physics.swipeFlingVelocity`; the red plate under it is clipped to the
card's own corner. The ticket is asked for with the release. The card goes on
out at the finger's speed and fades on the way as one picture with the red under
it, which at `opacity.removing` would show through the card. It stays out until
its ticket has gone and its place closes, and it comes back the same way when
the ticket stays in the cart.

**Haptics.** `haptics.ticketRemoved`.

**Nothing is said.** A removal is silent: no toast, and no Undo. The card has
gone from the tray, the total has moved and the checkout action has recounted,
so a sentence naming what the buyer just did adds nothing. A removal that
*fails* still speaks, through the inline action error.

**Commands.** `picker.deselect { label }`, the runtime's `cart-line-remove-v1`
for a line the selection cannot name, and `picker.frameSeat` for the card tap.

#### 3.10.3 Foot

Order: the lapse notice if there is one, the inline action error, the row (in the
wide panel the total line and the button). The whole foot is drawn in both sheet
states, and it carries a hairline above it **only while the sheet is open with
tickets in it** (§3.9).

**Checkout button** — `SeatLayerBookButton`, slot `primaryButtonStyle` (the
sheet merges its own `continueButtonStyle` over it). In the phone's row as wide
as its words (§3.9), in the wide panel full width inside the foot's gutters.
Height `size.checkoutButtonHeight`, corner `radius.button`, `type.bookButton`,
accent ground with `color.*.onAccent`. It carries **its own label only**; the
total is beside it or on the line above it. Disabled is a designed state,
not a Material grey: a surface-toned ground, muted ink, an inset hairline.

Label ladder, in priority order. No seats held and a `line.button` from a waiting
line (§3.13.15) → its words, before anything below. Otherwise:

1. sales closed and no seats held, or the event has ended → disabled, the
   button's words of the reason (§3.13.4)
2. a general-admission prompt is unanswered → disabled,
   `strings.confirmYourTickets`
3. a seat card is open → the button **keeps the label the ladder would give it
   with no card up** and is simply disabled, and it offers no finder either.
   The card is the question; the footer says nothing about it, so the buyer's
   cart still reads as their cart underneath.
4. securing → disabled, `strings.securingSeats`
5. opening checkout → disabled, `strings.openingCheckout`, or
   `strings.seatsSecuredOpeningCheckout` where the port has it: the hold has
   succeeded by now. A port may draw a spinner beside either of the two.
6. the selection breaks the event's rules → disabled,
   `strings.chooseMore` / `strings.removeTickets…` / `strings.adjustSelection`
7. **an empty cart on a surface that may offer the finder** → ENABLED,
   `strings.findBestSeatsCta`, and a press opens the sheet on the best-seats
   form. The wide foot's `Select seats` is a disabled label telling a buyer to
   use the map beside it, which is fair on a width that shows both at once; on
   a phone the foot IS the sheet, so a disabled button would be the largest thing
   on it saying no. Gated exactly as the tray's own card is —
   best-available enabled, not read-only, no existing hold — because a door
   into an empty room is worse than none.
8. a hold exists and tickets were chosen since → `strings.secureMoreAndCheckout`
   with how many (the sum of `quantity` over the lines with `held: false`)
9. a hold exists, nothing pending → `strings.continueToCheckout`
10. tickets, no hold → `strings.holdAndCheckout`
11. nothing picked, and no finder to offer → disabled, `strings.selectSeats`

**Commands.** `picker.checkout`, then `picker.rejectHandoff`
(`checkout-handoff-reject-v1`) if the host refuses the handoff, so a rejected
hold is never stranded. Checkout phases run idle → holding → checkout and each
phase ends where the work ends, never on a timer.

**No credit line.** The picker draws no "Powered by SeatLayer", whatever
`branding.attributionRequired` says: the foot ends with its button.
`SeatLayerPickerAttribution` is kept, deprecated, and draws nothing.

The total is said ONCE, on the foot's own line, and there is no separate
"secured" strip on a phone: the header pill is the clock, and each held card's
× releases one seat.

### 3.11 Best-seats form

**Name** `SeatLayerBestSeatsForm` · **file** `lib/src/picker/picker_best_seats.dart`

Shown in the sheet and in the wide panel while the cart is empty, and hidden the
moment the cart has anything — once a cart has tickets it stays a cart. It
stands on one
plate: padding 8, corner 11, a hairline of the accent at `.34` over
`color.*.divider`, and a diagonal wash of the accent from `.05` to `.11` over
`color.*.surface`.

**It exists only inside the OPEN sheet.** The collapsed sheet is the foot
alone, so the empty cart's way in is the footer's own call to action
(`strings.findBestSeatsCta`, §3.10.3) — pressing it opens the sheet on this
form. Two entry points for one action is the duplication the web round removed.

**Row order** — one decision per row, with the semantic order unchanged so
focus order still follows the page:

0. the title line, with its ⓘ and the explanation it opens
1. ticket type, full width
2. venue zone, full width, **only where the venue has zones**
3. the quantity stepper, leading, on the last row
4. the action, trailing, on the same row

**There is no premium quick-pick chip.** The web card offers one; the bridge
snapshot carries no chart-level premium fact for the native side to gate it on,
and a chip that cannot know whether the chart has premium seats would be
guessing. Listed as a known gap in §4.9 — do not fake it.

Names take full lines; the narrow fixed-width stepper shares the last one. Rows
are 6 apart, and so are the stepper and the action beside it.

**Title line** — a `✦` in the accent at 14 with a 6 pt gap, then
`strings.findSeatsTogether` at 12.5 / w800 in `color.*.text`, `maxLines: 1`
with an ellipsis, then an **ⓘ button immediately after the title** — not at the
far end of the row, because it explains the words beside it. Pressing it
toggles a one-line explanation, `strings.closestGroupChosenInstantly`, **under
the title** at 12 in `color.*.mutedText`, revealed with an animated size change
over `motion.duration.crossfade`. The glyph is 15, muted when shut and the
accent when open; its accessible name is `strings.aboutBestSeats` and it
carries its expanded state. SHORT title on purpose: the long form ("Find the
closest seats together") is a sentence, and in the 300-point column it wrapped
onto a second line above a card whose whole point is that it is compact. The
words are the only part of the line that may shrink, and they shrink by
truncating. The card still needs the line even though the action below says
what pressing it does — while the action is busy it says
`strings.findingBestSeats` instead, and nothing else on the card names the
feature.

**Selects** — height `size.bestSeatsSelectHeight`, corner `radius.control`,
ground `color.*.surface`, hairline `color.*.divider`, label at
`type.bestSeatsSelect`, with a drawn chevron. Copy `strings.anyTicketType`,
`strings.anyVenueZone`, and the chart's own names. Where there is exactly one
category the select is omitted and takes no row.

**Stepper** — width `size.bestSeatsStepperWidth`, height
`size.minimumHitTarget`, corner `radius.control`, hairline, with a tabular value
between two filled 34 pt keys at a 7 pt corner, their glyphs 14 at w800. Copy
`strings.fewerTickets`, `strings.moreTickets`.

**Action** — height `size.minimumHitTarget`, corner `radius.control`, accent
ground, `type.bestSeatsGo`, with a leading `✦` flourish at 13. Large text takes
a second line and the button grows with it: its words are never cut. Copy
`strings.findBestSeatsOne` / `strings.findBestSeatsOther`; busy is
`strings.findingBestSeats` with a spinner, keeping the accent at slight
transparency rather than going grey. Disabled uses the same designed disabled
language as the checkout button.

**Replace-confirm face.** Where the buyer already has manual picks, the form
asks before replacing them, as an alert with a two-button row. The manual
tickets are removed **only after** a new group is secured.

**Capability.** `capabilities.bestAvailable`.

**Motion.** Each returned seat pops in on `motion.duration.pop`, staggered by
`motion.duration.stagger`.

### 3.12 Toasts

**Names** `SeatLayerPickerToast`, `…ToastQueue`, `…ToastCard`, `…ToastLayer` ·
**file** `lib/src/picker/picker_toast.dart`

**Anatomy.** One centred card in the bottom-centre region, lifted by the dock
when it is up and moved above the seat card when one is open. On a phone it is as
wide as the map, so it stands over the level button (§3.7.1) where there is one.
Ground `color.*.surface`, hairline, corner 16 pt (a fixed recipe), ink `color.*.text`,
type at `type.peekSummary` weight, and it **wraps** — a toast is a sentence, not
a chip. With an action it becomes a row: the sentence, then a pill at
`radius.pill` on the accent.

**Tones** change only the border: neutral takes `color.*.divider`, error takes
`color.*.error` and shakes once, warning takes the accent, success takes a green.

**Motion.** Rises on `motion.duration.toast` on `motion.curve.easeEnter`, dwells
for `motion.durationOutsideBudget.toastDwell`, then leaves and resets to
neutral. One queue: a second toast replaces the first rather than stacking.

**Accessibility.** A polite live region. A toast is never the only place a
consequence is stated — anything that outlives 4 seconds also has a persistent
form (see 3.13.7).

### 3.13 Buyer-facing states

**Booked overlay is a host option.** `options.showBookedOverlay` (default
true = web) — a host with its own confirmation screen sets it false; the sale
is still known (`bookedHandoff`, `onBooked`), only the telling is the host's.
Ports: same option, same default.

**Removing a line from a held cart is slow by nature, and the sheet no longer
waits with the buyer.** `picker.removeCartLine` re-holds the rest of the cart on
the server; on the pilot the sheet sat busy (CTA greyed, row unchanged) for
~1.7 s and then swapped `103 · A · 9–10` to `103 · A · 10` in one frame. The
latency is the server's. Everything else was ours, and is now built:

- **The press is answered by the row.** In the same frame as the × (or a
  committed swipe), the line is marked *removing*: it fades to
  `opacity.removing` over `motion.duration.crossfade`, its × goes inert, and
  it can no longer be swiped. The mark is dropped by the first snapshot that
  no longer carries the line; a mutation that fails restores the row and the
  failure is stated by the inline action error as before.
- **The answer is the row, not a sentence.** `haptics.ticketRemoved` fires
  before the command is sent, so the gesture is confirmed under the finger
  rather than whenever the server finishes. Nothing else is said; a removal
  that then *fails* restores the row and states itself through the inline
  action error.
- **The removal does not grey the sheet.** `busyAction` for this one command is
  `removingCartLine`, and it is the only busy action that does not block
  checkout: the call to action stays live and says what it always says.
  Pressing it during a removal is safe because inventory mutations are
  serialised — `picker.continue` is sent *after* `picker.removeCartLine`,
  against the cart the buyer can see. Every other control that goes down on a
  busy state still does.
- **Changed cells cross-fade, the list does not.** When a line's own words
  change between snapshots — `9–10` → `10`, `2 × €25` → nothing, `€50` → `€25`
  — only the cell that changed swaps, over `motion.duration.crossfade`, keyed
  on the words themselves. The sheet's count (`2 tickets` → `1 ticket`) swaps
  the same way, alongside the swell it already had. Under reduced motion there
  is no cross-fade at all: the new words are simply there.

Ports: same four rules. `opacity.removing` and the `removingCartLine` busy
action are token and contract, not Dart.

**Card after a hold.** A hold present when the picker starts, or created by
a best-available pick, adopts its seats as answered on arrival; a card that is
already open keeps its question. Every seat tapped after that is asked about
— a live hold never silences the card (it did until 0.6.2, which turned every
second tap into a silent add). Ports: adopt-on-arrival + ask-every-tap.

**Best-available landing.** Since runtime 0.77.1 `picker.bestAvailable` lands
the camera itself: once the hold is made the map frames the found seats with
their neighbours, falling back to the section centroid, and it does so under
reduced motion too. **Native calls nothing after the command.** The interim
that framed the section of the newly added seats is gone; the web's own pops
and chip flights stay web-only.

**Seat removed.** No toast. See §3.10.2's removal rules: the tray is the answer.

**Accessibility filter flight.** Since runtime 0.77.1
`picker.setAccessibilityFilter` takes the web menu's own focus path: turning a
filter ON flies to the matching spaces, or holds the sections rung with the
spread hint where they span the venue; turning it OFF keeps the camera.
Price-chip counts and the minimap follow whichever door the filter came
through. **Native calls nothing after the command** — the interim
`picker.overview` is gone. `picker.focusAccessibilityFilter` re-runs the same
flight without toggling, for a buyer who has panned away from it.

The same is true of the other camera moves under a filter, engine-side and
with nothing to call: a section tap, `picker.focusSection` and the dock's own
arrows frame a section's matching spaces at pickable depth when it holds any,
and frame it as before when it does not.

Capability `accessibility-focus-v1` gates all three. An older runtime applies
the filter and leaves the camera where it was, so every control below is
withheld from it rather than degraded.

**Booked ("You’re all set").** Never shown on the hand-off: a buyer on the way
to pay has not paid. It appears only when the handed-off hold settles to
booked — the hold vanishes from the snapshot with no `hold.expired` announced
first — which is the web picker's `detectBooked` rule. The expiry is read off
the bridge on the same hop as the snapshot that follows it, so the order on the
wire (expiry, then snapshot) is the order the decision sees. A host hears the
same moment once through `onBooked(handoff)`. Port note: RN / iOS / Android
must gate their success screen the same way; showing it on hand-off was the
bug a pilot host hit when a buyer backed out of checkout without paying.

A host whose server has booked says so with `markBooked({holdId?})`
(`picker.markBooked`, capability `hold-mark-booked-v1`). The runtime paints the
bought seats booked, stops the clock, never releases that hold, and sends the
snapshot without it, so the rule above reaches the same "booked" at once
instead of on the next map read. Without `holdId` it means the hand-off hold
only. It resolves true for `booked` and `already_booked`, false (nothing
changed) for `no_hold`, `different_hold`, or a runtime without the capability,
where nothing is sent. Allowed while read-only.

Every state below is a **designed state**, not a set of disabled controls.

#### 3.13.1 Loading

`SeatLayerPickerLoadingView` — `lib/src/picker/picker_status_views.dart`.
Fills the map area on `color.*.background`. It draws the **venue silhouette**,
not a spinner: three concentric seating shells around a stage, in the accent at
low opacity, breathing slowly over
`motion.durationOutsideBudget.loadingBreath`, with a thin
indeterminate progress strip at the top of the map. The sentence
`strings.loading` is announced but not drawn.

Where the map area is shorter than the silhouette and its line, as on a phone
held sideways (145 to 170 points of map), the two scale down together to fit;
they are never cut.

**The venue itself**, on a page with `venue-sketch-v1`. The chart reaches the page a
second or more before a phone can show its map. The SDK asks the page to draw the
venue's own blocks in that time, with `init.config.venueSketch`: `ground`, the colour
under the map (`color.*.mapBackground` or the host's own); `ink`, `color.*.text`; and,
where the phone's Map/3D control stands on the map, `insets3D` with the band it covers.
These are read once for each page. `evt picker.venueShown` says the blocks are up. From
then on:

- the silhouette, its line and the 84 % ground fade out over `motion.duration.exit`, or
  go at once under reduced motion; the map area belongs to the page;
- the loading surface still takes every tap, and `strings.loading` is still there for a
  screen reader;
- after 8 seconds `strings.loadingTakingLonger` stands on a pill over the foot of the
  map: `color.*.surface`, a `color.*.divider` hairline, 16 / 8 inside, 24 from the edge.

The page moves the blocks to the map and fades them once it has the first
`picker.setViewportInsets` after ready. So that report is sent even when nothing covers
the map. Where the host draws the loading surface itself, or a see-through ground, the
SDK does not ask, and nothing above applies. A chart without blocks sends no event.

Reveal sequence, once the runtime has framed the map: the loading surface fades
out over `motion.duration.exit`-scale time, a sweep passes over the shells for
`motion.durationOutsideBudget.shellSweep`, the rail chips stagger in, and the
cart sheet rises last; the whole arrival is done by
`motion.durationOutsideBudget.revealDelay`. Under reduced motion the loading
surface is simply removed — no fade, no sweep, no stagger.

**The wide panel while loading.** Until the first snapshot arrives, the wide
panel keeps the shape it is about to have instead of standing empty: the
`strings.ticketPrices` heading; three bars at 70, 55 and 62 per cent of the
panel's inner width, `size.widePanelPlaceholderBarHeight` tall at
`radius.pill`, `size.widePanelPlaceholderBarGap` apart, inset
`size.widePanelPadX`; and at the foot a bar at 40 per cent over a block
`size.widePanelPlaceholderButtonHeight` tall at `radius.peekButton`, the full
inner width — where the summary and the button will stand. Every bar is
`color.*.divider`. They breathe with the venue silhouette — opacity 55 to 100
per cent over `motion.durationOutsideBudget.loadingBreath`, eased both ways —
and stand still at full strength under reduced motion. They are hidden from
assistive technology; the map's loading surface already announces the load.
No "Your seats" heading, best-seats card, cart or checkout bar is drawn until
the snapshot lands.

The load itself: adopt a prewarmed runtime page only **after** the picker has
been laid out, so the chart's first paint is at its final size; hold the loading
surface until the runtime reports that it has framed the map inside the native
chrome, with a short backstop for a runtime that never answers.
`chart-load-trace-v1` carries what the load cost, for the host's own analytics;
the SDK logs and sends nothing.

#### 3.13.2 Error

`SeatLayerPickerErrorView`. Replaces the loading content, on the same ground:
a title `strings.mapDidNotLoad`, a line `strings.checkConnection`, and an action
`strings.retry` at `radius.button` on the accent. Retry fully remounts the
picker rather than patching a half-built one.

Between the title and that line stands the host's own sentence (`message`, else
the page's sentence for the buyer, `details.buyerMessage`, else
`strings.errorMessage`) only when it says something the title does not; the
default `errorMessage` is the title's words, so by default there is none. **The
error's own message is never drawn**: it is a developer's line in English
("SeatLayer bridge error [code]: …"), and it reaches the app through `onError`.

#### 3.13.3 Access

`SeatLayerPickerAccessPanel` — `lib/src/picker/picker_states.dart`. A veiled
overlay over the whole picker: the ground at high opacity over a blur, a centred
card at `radius.base`-scale corner on `color.*.surface` with a hairline and a
deep shadow, a circular icon badge in an accent tint, a title, a body and an
action pill.

**Every reason has exactly one action.** Two of these used to have none, which
left the buyer behind a panel with nothing to press and only the header's close
to get out of it. A recovery that might not work is still a way forward; a dead
end is not.

| Reason | Title | Body | Action |
| --- | --- | --- | --- |
| paused | `strings.accessPausedTitle` | `strings.accessPausedCopy` | `strings.retry` |
| revoked | `strings.accessRevokedTitle` | `strings.accessRevokedCopy` | `strings.accessRefresh` |
| expired (no token, provider failed) | `strings.accessExpiredTitle` | `strings.accessExpiredCopy` | `strings.accessRefresh` |
| unverified (default) | `strings.accessUnverifiedTitle` | `strings.accessUnverifiedCopy` | `strings.accessRefresh` |

`strings.accessRefresh` is its own word, not `strings.retry`: that one is the
paused screen's "Try again", and one string cannot carry two verbs. Refresh is
worth offering even to a revoked link — on the public-key path a fresh
bootstrap IS the recovery, on a grant path it re-resolves the grant, and a link
that is still revoked simply shows this panel again, which is the honest
answer.

**What the button does — in place first, always.** `refreshAccess()`
re-bootstraps the session and re-reads the chart through the live runtime, so
the map never goes away and the buyer keeps their camera and their picks. Only
if that fails does the picker fall back to `retry()`, which destroys the
runtime and mounts a fresh one — and **only when no host is listening**. A host
that passed `onAccessUnavailable` has been told already and may be running its
own recovery; remounting under it would destroy that.

The paused screen keeps its plain `retry()`: nothing is wrong with the session
there, the organizer has simply stopped selling.

All four are set as plain text and never parsed as markup. While retrying, the
icon spins and the action is disabled. Under reduced motion the card is simply
present, with no entrance.

A polite live region.

#### 3.13.4 Sales closed

Said in five places, each a different job:

- header — the short words below, neutral
- cart region — the tray statement below, drawn only in the open sheet
- checkout button — disabled, the button's words below
- toast when the sale closes while the picker is open — the toast below, warning
  tone
- **tray statement** (`SeatLayerPickerSalesClosedStatement`) — a card on a
  neutral text-tinted ground with the title, the sentence, and the event's own
  date line

**Why it is closed.** The event says why (`event.salesState`,
`event.venueSelling`), and all five say the same reason. An event that has not
opened yet is never said to have ended.

| `salesState` | Title | Sentence | Header | Button | Toast |
| --- | --- | --- | --- | --- | --- |
| `setup`, `testable` | `salesNotOpenPill` | `salesNotOpenCopy` | the title | the title | `salesNotOpenCopy` |
| `paused`, `live` | `salesCloseTitle` | seats held: `salesCloseHeld`; the box office sells on: `salesCloseVenue`; otherwise none | `salesClosedPill` | `salesClosedCta` | `salesCloseSwitch` |
| `ended` | `eventEndedTitle` | none, the date line says when | the title | `salesClosedCta` | `eventEndedToast` |
| absent, or a value not known | `salesClosed` | `salesClosedCopy` | `salesClosedPill` | `salesClosedCta` | `salesClosedToast` |

A press on a seat, a table or an area is given back while sales are closed, and the
toast says why. With `paused` and `live` that is `salesCloseTap`: sales may have
closed long before the press.

Seats held before online sales closed can still be paid for, so the button stays
in use for them. After the event has ended it does not.

The best-seats card is not drawn in any layout while sales are closed: it asks for
seats that can not be had. In the side panel the statement stands over the
checkout button, and an empty cart has no "Your seats" heading then.

Neutral throughout, never the accent. None of the five is said while a waiting
line (§3.13.15) has a button or a note: that sale has not opened yet, or runs by
turns.

#### 3.13.5 Sold out

`SeatLayerPickerSoldOutOverlay`. A veil over the map on the ground at high
opacity over a blur, centred: an uppercase letter-spaced eyebrow — the brand or
event name, falling back to `strings.soldOutEyebrow` — then a large
`strings.soldOutTitle`, then `strings.soldOutCopy` in `color.*.mutedText`.

The predicate: **every seated category's live free count is zero, there is at
least one seated category, and the chart has no general-admission areas.** It
clears live. Informational only — there is no waitlist.

#### 3.13.6 Hold pill and countdown

The clock is `m:ss`, floored at zero, ticking twice a second so a second never
appears to skip. It is the picker's only clock. `is-expiring` begins at
one minute remaining. The countdown **stops the moment a read finds the hold
gone**, even when the snapshot in hand still describes a live one: it was read
before the reconciliation that ended it, and a clock still running over released
seats is the one thing that can leave a buyer reassured right up to a failed
checkout.

While the connection status says `strings.offline` or `strings.updating`, a
clock that reaches `0:00` stays at `0:00` in the muted text colour on a muted
wash, without the expiring accent: the hold's end is the server's to say, and
it is asked once the line is back (§3.4.2).

#### 3.13.7 Hold expired, and hold lapsed

A plain expiry is `strings.holdExpired`, warning tone — but it is deferred by
one tick, because a richer telling may cancel it.

When a refresh can explain the lapse (`availability-refresh-v1`), the telling is
counted on what the offer would re-take:

| Shape | Copy | Tone | Action |
| --- | --- | --- | --- |
| all recoverable | `strings.holdLapsedStillFreeOne` / `…Other` | warning | `strings.reselectSeatsOne` / `…Other` |
| some taken | `strings.holdLapsedSomeTakenOne` / `…Other`, counted on how many are **gone** | warning | same |
| none recoverable | `strings.holdLapsedAllTakenOne` / `…Other` | error | — |

Because a toast is gone in four seconds, the same sentence is repeated as a
**persistent line in the cart sheet** on a warning-tinted ground with the same
action. The recoverable set comes from the refresh outcome, never from local
memory. A seat sold between the offer and the tap is a real race and is reported
the way every failed hold is: the seats stay selected and unheld, never claimed.
`strings.holdLapsedTitle` / `strings.holdLapsedBody` /
`strings.seatsNotRecovered` cover the fuller telling.

`haptics.holdExpired` fires from the runtime's own expiry signal, never from a
snapshot: a snapshot only shows a hold going inactive, and a buyer releasing
their seats deliberately must not feel like a loss.

**Divergence from the web picker (decided 2026-09-04).**

Web 0.79.0 answers an expiry with a BLOCKING interrupt card over the live map:
a veil at 35 %, a card at 24 px padding (20 px on a narrow layout), a title at
20 px / 18 px weight 700, and one full-width action — `Choose seats again` —
which drops the dead selection, re-reads availability and returns the buyer to
the venue. It closes any other card or dialog first, and a press on the veil or
Escape does the same thing as the button rather than dismissing into the broken
state. Catalogue entry: `components.md` › InterruptCard.

Flutter deliberately does not, and keeps the non-blocking model described
above. `SeatLayerHoldLapseNotice` (`lib/src/picker/picker_hold_lapse.dart`)
says it on two surfaces and blocks neither: the persistent line in the cart
sheet, where the buyer's tickets were and where they will look for them, and a
toast for a buyer who is looking at the map instead.
`reselectLapsedSeats()` (`lib/src/picker/seat_layer_picker_controller.dart`) is
the `Choose seats again` analogue — it re-selects what the refresh still calls
free and re-holds it, and reports the race honestly when it fails.
`SeatLayerPickerOptions(announceHoldLapse: false)` hands the whole moment to a
host that would rather own it, and `onHoldExpired` fires either way.

**Why the divergence stands.** A dialog was considered and rejected. The buyer
has usually just come back from somewhere else, and a modal is a second thing
to dismiss before they can see whether their seats are still there — over a map
that is still entirely usable, and a lapse that is often fully recoverable. A
host may also be running its own recovery for this moment, which a blocking
surface the SDK draws on top would step on.

**Porting SDKs follow Flutter here, not web.** Swift, Kotlin and React Native
build the cart-sheet line, the toast and the reselect action, and no interrupt
card.

#### 3.13.8 Need more time

`SeatLayerPickerExtendHoldPrompt`. A card in the bottom-centre region above the
toast: `strings.seatsHeldForNeedMoreTime` with a live `m:ss`, a pill
`strings.addMinutes(5)` → `strings.addingEllipsis`, and a `strings.close`
dismiss at `size.minimumHitTarget`. Due while the hold has under a minute left
and the booked overlay is not up — and mounted only where the layout asks for
it, which by default is the wide layout alone.

**Not shown on the phone by default.** The phone picker
gives the buyer ONE timer — the header's hold countdown
(`SeatLayerPickerHoldCountdown`), which fills with the accent, breathes its
status light, and counts the last minute out second by second to a screen
reader. A card that arrives over the map inside that last minute is a second
decision at the worst moment, and a countdown that can always be pushed back is
not a deadline. If the hold does lapse, the non-blocking recovery of §3.13.7 —
`SeatLayerHoldLapseNotice` and `reselectLapsedSeats` — offers the seats back.

The card is not deleted: it stays a public component and a **host opt-in**, via
`SeatLayerPickerChromeOptions(showExtendHoldPrompt: true)`. The option is
layout-resolved like the other nullable chrome controls — `null` means auto,
which is **off on the phone and on in the wide layout**, where the card sits
beside the clock rather than over the map.

**Porting SDKs follow Flutter here.** Swift, Kotlin and React Native default the
prompt off on phone-width layouts and expose the same host opt-in. The web
narrow layout still shows the floating pill by default; that is the current
divergence, and it is the web side that is out of step.

**Where a host opts it back in, it stays a floating pill.** Native is always
narrow, and docking it beside the hold clock at 390 px collapses the header's
own information from 198 px to 64 px against a venue name that needs 201 px.
The pill is the only shape that fits.

**One named step.** One tap asks for a fixed five minutes, and the button
prints the number. The offer used to send the host's whole configured hold
window behind a button reading only "Add time" — neither the copy nor the buyer
knew the amount, and "Add time" beside a countdown reads like an invitation to
choose one. The server keeps the last word: an organizer's configured TTL wins
over a requested one, the new expiry is `max(current, now + ttl)` so an extend
can never shorten a hold, and the server caps how many extensions one hold may
have. What the buyer reads afterwards is the countdown, not this step.

**One per hold, three endings.**

| Outcome | What happens |
|---|---|
| Granted | `strings.moreTimeAdded`, success tone; the control retires |
| Refused | **Silence**; the control retires |
| Transport failure | `strings.couldNotAddMoreTime`, warning tone; the control stays |

A buyer who can keep asking has been handed a way to sit on inventory by reflex
rather than by decision, and a countdown that can always be pushed back is not
a deadline — so the control does not come back for this hold. A refusal is not
a fault: a hold resumed from the host carries extensions this picker never
offered, and there is no sentence the buyer needs about it. A transport failure
decided nothing, so it alone is offered again.

Dismissing spends nothing. It retires the control for this hold the same way,
because an offer with no refusal is a thing in the way.

Retirement is cleared when there is no hold — the only honest boundary, since
snapshots deliberately never carry the hold id. A fresh selection after a lapse
therefore gets its own extension rather than inheriting the last one's.

#### 3.13.9 Seat taken

`strings.seatJustTakenByAnother`, error tone, for one seat;
`strings.seatsJustTaken` for a bulk conflict. While a seat card is up this toast
is the *reply to the tap*: its region comes forward at full opacity above the
card, and stays press-through.

#### 3.13.10 Booked overlay

`SeatLayerPickerBookedOverlay`. Covers the whole picker on `color.*.background`:
a round accent badge that pops and draws a check; `strings.allSetTitle`; a
subtitle of the ticket count plus `strings.confirmedAndOnWay`; a scrolling list
of the seats as pills; and a way back, `strings.backToMap`, at `radius.pill`,
focused on the next frame. The copy rises in sequence behind the badge.

#### 3.13.11 Standing tickets

`SeatLayerPickerGeneralAdmissionPrompt`. A press on a standing area, or on any
place without a number, asks how many. **It is the seat card (§3.8) with another
question on it**: the same box, the same place at the foot of a phone, the same
way out and the same answer key. Beside the panel it stands in the middle of the
map, over the wash. From top to bottom:

1. **What it is, its name and its price**, as items 3 and 4 of §3.8.3. The small
   line is the area's `displayType`, or `strings.generalAdmission`. The name is
   its `displayLabel`, or its `label`. The price is that of one ticket, of the
   ticket type that is chosen.
2. **Notes** (§3.8.9): the wheelchair places of the area with how many of them
   are left (`wheelchairPlaces`, `wheelchairAvailable`), and the `entrance`.
3. **Ticket types**, where the area sells more than one, as item 6 of §3.8.3. An
   answer carries one type.
4. **How many**, the line of §3.8.3a: `strings.howManyTickets`, under it how many
   are left (`strings.seatsLeft`), then a minus, the number and a plus
   (`strings.fewerTickets`, `strings.moreTickets`). At the most tickets of one
   order the small line says so instead (`strings.maxTicketsForOrder`,
   `strings.maxOneTicketForOrder`). A key that can do nothing is drawn faint. The
   number starts at one, and keeps what was chosen when the type changes.
5. **The answer** carries the number and the total, `strings.addTicketsFor`: "Add
   2 tickets · €50". Without a price it is `strings.addTickets`.

A refused answer stands above the button in `color.*.error`, in the buyer's words,
and is read out. The card stays, with the number that was asked for.

**An area that is sold to one party** (`bookingMode`) counts guests. The price
says so, `strings.perGuestPrice`, in the quiet ink of a sentence, and the question
is `strings.numberOfGuests`.

| `bookingMode` | the number | under the question | the answer |
| --- | --- | --- | --- |
| `whole` | all of its places, without keys | nothing | `strings.bookWholeArea` · the total |
| `variable` | from `minOccupancy` to `maxOccupancy` | `strings.chooseMinMaxGuests` | `strings.bookWord` · the total |

**The map behind it** has the seat card's veil without the clear hole: there is no
one seat to leave open. In the scene there is no wash (§3.8.8). A press beside the
card puts it away, as the way out, Escape and Back do. Nothing is ordered before
the answer, so putting it away gives nothing back.

In a layout of the host's own the prompt opens over the whole screen, on the same
veil, with the card at the foot of a phone and in the middle of a larger window.

#### 3.13.12 Guests at a table

**A table that is sold as one has the seat card**, with its view, its name and the
price of all its guests (§3.8.3), and the light on the map takes in the table with
its chairs: `size.confirmTableLight` more on every side than one seat.

**Sold whole** (`bookingMode` `whole`) it has a box in place of a question, as the
host's own words have (§3.8.3b): `strings.wholeTable` over `strings.wholeTableNote`,
"6 guests. Nobody else sits here." The answer is `strings.addTable`.

**For a party of any size it has room for** (`bookingMode` `variable`, capability
`table-quantity-v1`) it asks for the guests on the line of §3.8.3a:
`strings.guestsWord`, under it `strings.atThisTable` ("2 to 6 at this table"), and
the keys `strings.fewerGuests` and `strings.moreGuests`.

- The number starts at the count the page sends with the table, which is the fewest
  it takes, and goes to `maxOccupancy`. Where the order takes fewer tickets than the
  table has chairs, the last number is the one that still fits beside the rest of the
  cart, and the small line says why (`strings.maxTicketsForOrder`).
- Nothing is sent while the buyer counts. The answer, `strings.addTableFor`, sends
  `picker.setTableQuantity` and then takes the table. A refusal leaves the card up
  with its number.
- In the cart: §3.8.4a and §3.10.2.

**The card on its own.** `SeatLayerPickerTablePrompt` asks for the guests on the card
of §3.13.11, with the same words and no view. The ready-made layouts use it only
where they have no seat card of their own to ask: the host replaces that card, has
switched it or the question about a seat off, or gives a table prompt of its own.
While it is up the seat card does not ask about that table. Its answer is
`strings.addTableFor`; for a table the buyer holds already it is
`strings.keepGuests` or `strings.changeGuests`, with `strings.removeTable` beside it.
The way out gives back the table that was pressed.

#### 3.13.13 Seats already in checkout

The hold belongs to the host from the moment it is handed off, and the runtime
refuses to grow or shrink it from the picker: `hold_owned_by_host` (a cart
control), `hold_selection_mismatch` (Continue with a selection the hold does
not cover), `hold_already_active` (a second hold). None of these is a failure
the buyer can read as one, so the inline action bar says the STATE instead —
`strings.holdInCheckoutTitle` / `strings.holdInCheckoutBody` with one action,
`strings.releaseAndChangeSeats`, which rejects the handoff
(`picker.rejectHandoff { holdId }`) so the seats go back on sale and the buyer
picks again; the notice clears when the release lands. With no handoff to
give back (`hold_already_active` on a picker-owned hold) the bar says
`strings.holdAlreadyHeldTitle` / `strings.holdAlreadyHeldBody` and offers
nothing but dismiss. The runtime's own sentence is never shown. Option A — the
picker extending a host-owned hold — was not taken: it would change who owns
the hold after handoff, which is checkout's contract, not the picker's.

Dart file: `lib/src/picker/picker_errors.dart`.

#### 3.13.14 What a refused action says

After the map is ready, a failure is said in the inline action error in the web
picker's own sentence, in the buyer's language. The machine code and the
server's message go to the host's `onError`, never to the buyer. A sentence the
page wrote for the buyer comes first. Then, where the code names its own
sentence, the code decides; otherwise the action does.

| What came back | What the buyer reads |
|---|---|
| `details.buyerMessage`, with any code | that sentence, as it is: the page wrote it for the buyer, in the buyer's language |
| `line_waiting` | the refusal's own message (§3.13.15); never that seats were taken |
| no connection, no answer, a 5xx page, a 503, a command that timed out | `checkConnection` |
| `maintenance_mode` | the operator's notice; else `maintenancePaused(minutes)` from `retryAfterS`, rounded up; else `maintenancePausedShortly` |
| `event_closed`, "seat sales are closed" | `salesClosedToast` |
| `guests_only` / `guest_choice_closed` | `guestsOnly` / `guestChoiceClosed` |
| `rate_limited` | `tooManyAttempts` |
| `companion_pair_required` / `ticket_option_not_applicable` | `companionPairRequired` / `ticketOptionNotApplicable` |
| `channel_paused`; `buyer_access_revoked`; an expired or invalid session; `buyer_access_*_mismatch`, `access_provider_unavailable` | the access panel's title and body for paused; revoked; expired; not verified |
| `seat_held_for_renewal` | `seatHeldForRenewal` |
| `hold_quantity_exceeded`, when the limit comes with it | `maxTicketsForOrder(limit)` / `maxOneTicketForOrder` |
| `channel_access_denied` | `accessUnverifiedCopy` |
| `hold_not_active` / `hold_not_found`, `legacy_hold_requires_restart` | `holdExpired` / `savedSeatsNotRestored` |
| `order_edit_in_progress`, `event_not_found`, `key_not_found`, `key_revoked`, `mode_mismatch`, `org_mismatch`, `credit_limit_reached`; `forbidden` and `not_found` on a hold or Best Available | `eventUnavailable` |
| Best Available: `not_enough_together` / `sold_out` / anything else | `couldNotFindSeatsTogether(n)` / `ticketTypeSoldOut` / `seatsNoLongerAvailableTryAnother` |
| a removal, anything else | `couldNotRemoveLabel(line)`; a standing place by its area |
| more time, anything else | `couldNotAddMoreTime` |
| a hold, with seats named (the first three, standing places left out) | `labelNoLongerAvailable` / `labelsNoLongerAvailable` |
| `not_for_sale`, with no seat named | `seatUnavailable` |
| a hold, anything else | `seatsJustTaken` |
| a call made wrongly, or a page the app cannot speak to (`sl_incompatible`, `unsupported_*`, `read_only`, `destroyed`, `bad_payload`, `handoff_not_owned`, `table_quantity_rejected`, a missing or invalid argument, an idempotency key used twice) | `eventUnavailable` |
| anything else | `checkConnection` |

A removal and more time keep their own sentence for the codes from
`seat_held_for_renewal` to `eventUnavailable`.

The last two rows answer nobody: the action's own sentence would not be true.
"Anything else" is a failure that may pass (a transport or decoding fault, a
map still loading, a page's fallback code, an exception of the app's own
checkout) and any code the picker does not know, outside a hold, Best
Available, a removal and more time. The error's own line is never drawn.

A sentence wraps and is never cut, and the button under it stays in reach.
Under the cart row on a phone the bar stands whole wherever the screen has
room for it, the open list giving way first; its words scroll only where the
whole bar would take the map below its top line (60). In the wide panel the
words take at most 15 per cent of the screen's height (84 at least) and scroll
past it.

Dart file: `lib/src/picker/picker_error_words.dart`.

#### 3.13.15 The waiting line

An event with a waiting line lets buyers hold only in their turn (capability
`waiting-line-v1`). The page runs the line; native draws what it says.
`snapshot.line` is null on every other event. On one with a line it is
`{ button, note, turn }`, each of them nullable, and `evt picker.line { line }`
carries the same object whenever it changes, once a second during a countdown,
with no snapshot. The last of the two received is the truth. New words, a new
fill or a new second redraw only the button, the note and the turn below, never
the whole picker. Only a part that comes or goes redraws the rest, once: the
sales-closed words, the cart row and the header stand on it. All words arrive in
the page's language, ready to print: they are not in the string table.

- **Button** (`line.button { words, fill, joins }`). The checkout button says
  `words`, in the collapsed bar, in the open sheet and in the wide panel, with an
  empty cart too. It is disabled, unless `joins` is true: then it is the primary
  button, and a press sends `picker.joinLine`, once, disabled until the answer.
  `fill` (0 to 100, or null) is painted on the disabled button's own ground, from
  the reading start: the accent at 30 per cent opacity over `fill` per cent of
  the width, under the words, inside the button's corner. Over a fill the words
  are `color.*.text`: the disabled button's own ink measures under 3:1 there.
  Digits are of one width, so a countdown moves nothing beside it. Long words
  take two lines and are never cut. An open seat card holds a button that joins,
  as it holds every other.
- **Note** (`line.note { heading, sentence }`). The card of
  `SeatLayerPickerSalesClosedStatement` (§3.13.4) with these two texts, in its
  place. In the wide panel it stands above the cart, under the best-seats form.
  On a phone it stands directly above the cart row, in both states of the sheet,
  and scrolls only where the screen has no room for it (§3.13.14).
- **Turn** (`line.turn { words, endsAt }`). The header's hold pill (§3.13.6) with
  `words` before the clock, counting to `endsAt` (milliseconds, this device's
  clock), with the same last minute. The words take at most 40 per cent of the
  screen's width; the clock is never cut. It stops at 0:00 until the page says
  what follows. A hold's own clock takes the pill: never two.
- **Message** (`evt picker.notice { message, tone }`). One toast (§3.12) in the
  tone given: `neutral`, `success` or `warning`. `success` also plays
  `haptics.holdCreated`: it says that the buyer's turn has come, and the phone may
  be lying on a table.
- **Sales closed.** While `line.button` or `line.note` is there, nothing else on
  the picker says that sales are closed: no pill, no statement, no toast. The
  sale has not opened yet, and the button says when it does.
- **Choosing while waiting** works as on any event. The cart stays.
- **A hold asked for outside the turn** is refused with `line_waiting`. The
  buyer reads the refusal's own sentence (§3.13.14) and keeps the cart. The seats
  are free: never say that they were taken.
- **Seats already held** keep their own button and clock, whatever `line` says.
- **Accessibility.** The button's words are its name and no live region: they
  change every second. The note is announced once, when it appears. The turn's
  pill reads its words and the time left, as the hold's does.

Dart files: `lib/src/picker/picker_waiting_line.dart` (what the page says),
`lib/src/picker/picker_line_note.dart`, `lib/src/picker/picker_page_messages.dart`
(the page's message and the limit below).

#### 3.13.16 The ticket limit on the map

The page answers a tap past the order's limit with `evt selection.limit
{ maxSelection }` and selects nothing. Say it in a warning toast:
`strings.maxTicketsForOrder` with the number, `strings.maxOneTicketForOrder` for
one. Without a number say nothing. A second tap replaces the toast, never stacks
a second, and starts its time again. A host that listens to the limit still
hears it.

#### 3.13.17 Whole suites

An event can sell a section as one suite: all of its seats to one buyer
(capability `whole-suites-v1`). The page keeps the seats together: a tap takes or
gives back all of them, and a limit counts a suite as one ticket. Native draws
them as ONE thing and never shows one seat of a suite or a part of its price.

`snapshot.suites[]` lists each suite that is chosen or held: `{ id, name, guests,
guestsText, kindText, placeText, includedText, addText, removeText, price,
currency, labels, seatIds }`. A seat of `selection.seats[]` that stands for one
carries `suite { id, name, seats }`, also in `evt seat.retap`, and each cart line
of it carries `suiteId`. The words arrive in the page's language.

- **Seat card** (§3.8). One card for the suite, on the first of its new seats.
  - First line: `name`, then `guestsText` ("Suite 4 · 8 guests"; without the page's
    words `strings.guestsWord` with `guests`), and `price`, the price of the whole
    suite. Under it `kindText` in the place of the category. No ticket type to
    choose.
  - Under those lines `placeText`, then `includedText`, each on lines of its own in
    the style of a seat note without an icon, and left out when null. The seat's
    own notes are left out: they are about one seat.
  - The photograph and the 3D button are those of the seat the card stands on.
  - Primary answer `addText`; on the card that asks to remove, `removeText`.
  - `Cancel` on a new suite and `removeText` on a chosen one send one command for
    the seat the card stands on, by the way a single seat goes
    (`picker.removeCartLine`, §3.8.4a): the page gives back the suite.
  - One answer is the answer for all of its seats. A suite given back and tapped
    again is asked about again.
  - The chip that flies to the row (§3.8.4) carries `name`.
- **Cart.** The lines of one `suiteId` are one card, where the first of them
  stood, in the shape of every cart card (§3.10.2): the category's dot and
  `name`, then `guestsText · kindText`, with `placeText` on a line of its own
  when there is one, and `price`. It has no eye and no notes. Its × says `removeText` and `name`, and sends one removal
  for any one of its lines, by the way a single line is removed. A tap on the
  card does what a tap on a seat's does: the map frames the first seat of the
  suite (`picker.frameSeat`, §3.10.2).
- **Count.** `cart.countText` ("1 suite · 12 guests") takes the place of the
  ticket count wherever the picker prints one: the cart row, the wide panel's
  total line and the booked screen (§3.13.10), which keeps the words the cart had
  when it was handed over. Where it does not fit on the row's line it takes two,
  over the total. Null: the picker's own words.
- **The names under the count** (§3.9) say a suite's `name` once, and never
  its rows or seats. The booked screen's list has one pill for it.
- **The order's limit** counts a suite as one ticket: a standing area offers
  `maxSelection` less the other tickets and less one for each suite.
- **A refusal** that names seats (§3.13.14) names a suite once, by `name`.
- **A suite whose card is still open** is not in the cart yet: hide all of its
  lines, and take its `price` off `cart.total`. While a card asks about something
  new, the cart keeps the `countText` it had before the card opened; if a line
  goes meanwhile, the picker's own words count what is left.
- **For a moment `suites` can lack a suite** that a seat names. The card then
  shows `suite.name` and `suite.seats`, and a band with the category's name and
  no price, until the next snapshot. Its button says `strings.select`, on the
  remove card `strings.removeSeat`. A cart card has no price either, and says
  `strings.guestsWord` with the number.
- **The handoff** keeps one line per seat, each with `suite` (`{ id, name, seats }`).

Dart file: `lib/src/picker/picker_suites.dart`.

#### 3.13.18 A ticket offer

An early bird, or any offer the organizer runs for a time. The page reads it and
counts it down. The picker prints `snapshot.offer` and `onOffer` as they are and
works nothing out.

- **Banner** `SeatLayerPickerOfferBanner`, while `snapshot.offer` is there:
  `kicker` (11 / w700, the accent's readable ink), the mark and `name` (14 /
  w800), `line` (12, muted, tabular figures). Padding `size.offerPad`, corner
  `radius.peekButton`. A hairline border of the accent at 34 per cent over a
  ground of the accent at 8 per cent on `color.*.surface`.
  - `earlyBird`: the ground is `color.*.offerGold` at 14 per cent fading to 4,
    from the top start to the bottom end, over `color.light.background` or
    `color.dark.surface`, and the border the same gold at 58 per cent.
  - `detail` stands behind an "i" of 18 at the top end, in a reach of
    `size.minimumHitTarget`, named `detailLabel`, with its expanded state. It
    opens under the words, behind a hairline, and a new minute keeps it open.
  - Without `kicker` the offer is on some ticket types only: one row, the mark
    and `name` at the start and `line` at the end, on two lines where it does
    not fit.
  - It is read as one: `kicker`, `name`, `line`. It is not announced again with
    each minute.
  - On wide it is the first thing in the panel, over "Ticket prices". On a phone
    it is the first thing in the open sheet, and the collapsed sheet has none.
- **Mark.** An ordinary offer: a ticket tag, stroked in the accent's readable
  ink. An early bird: the orange tag with a per cent sign, filled from
  `color.*.offerGoldDeep` to `color.*.offerGold`. `size.offerMarkSize`, in the
  banner `size.offerMarkLargeSize` for the early bird. The path data is the web's.
- **Prices.** `onOffer` on a category or a ticket type is there only while an
  offer sets that price.
  - Chip: `previousPrice` struck through before the amount, w500, muted. No mark.
  - Wide row: the mark after the name, `previousPrice` (11, muted, struck
    through) before the amount.
  - Ticket type on the seat card: the mark (13) and the offer's name (11 / w700)
    beside the type's name, and under it where one line has no room for both.
  - Cart card: the mark after the name.
  - Each of them reads out the offer's name. A sold-out price shows neither the
    mark nor the price before.

Dart files: `lib/src/picker/picker_offer.dart`,
`lib/src/picker/picker_offer_banner.dart`.

#### 3.13.19 A suite without a price

An organizer can let buyers ask for a suite instead of selling it at a price
(capability `suite-ask-v1`). A press on one puts nothing in the cart: the page
lights all of its seats and sends `evt suite.ask { suite }`, and the picker shows
a card and a form for it.

- **Who asks.** The page sends the event only to a picker that says
  `init.config.askForSuites: true`. The ready-made layout says so, unless
  `showConfirmCard` is off; a layout of the host's own says so on its request
  (`suiteRequests: true`). A read-only picker never does.
- **What arrives.** `{ id, name, guests, guestsText, kindText, placeText,
  includedText, priceText, askText, categoryKey, seatId, seatIds, form { title,
  about, name, email, phone, message, back, send, sent, done, limits { name, email,
  phone, message } } }`. All words are ready to print. Null is left out.
- **Card** `SeatLayerSuiteRequestCard`: the phone's seat card (§3.8) in its box, its
  type and its motion.
  - Small line: the dot of the category, `kindText · guestsText`. Under it `name`, and
    `priceText` as a small line of its own: it is a sentence, no figure to line up.
  - `placeText` and `includedText` as on a suite's card (§3.13.17). No view on top.
  - Answers: the way out in the corner, one way to look, and `askText` without a tick.
    The way to look is `strings.lookAround` and flies to `seatId`; without 3D, and in
    the 3D view, it is `strings.viewFromHere`, from `seatId`.
  - It stands at the foot of the screen on every width, also beside the wide panel,
    because the page reports no point for its seats. The map is panned clear of it
    (`picker.frameSeat` with `seatId`, §3.8.2). No glass and no wash.
  - It leaves by its cross, by a press beside it, by a push down, by Back and by a press on
    another place. All of them send `picker.deselectObjects` with `seatId`, which
    takes the light off the suite. Another suite without a price replaces it with no
    word to the page. On a new page it is gone.
  - It is no question about the cart: `confirmSelection` does not switch it off.
- **Form.** `askText` opens it over the whole picker, as a modal of its own.
  - A sheet at the foot, 640 wide at most, with a handle. In a window at least 600 wide
    and 600 high a dialog 440 wide in the middle. Corners `radius.card`, side padding
    18, ground `color.*.surface`.
  - `title` (18 / w800) over `about` (13, muted), then the four fields 14 apart: the
    name of the field over it (13 / w600, muted), a box at least 48 high, corner
    `radius.control`, text 16, a border of the muted ink at 60 per cent, 2 points of the
    accent while it is typed in. `message` shows two lines and grows to five.
  - Each field has its keyboard and what the system fills in: a name, an email address,
    a phone number. It takes no more than `limits` says.
  - `name` has the focus when the form opens, except with a screen reader, which starts
    at the title.
  - `back` and `send` stand under the fields, 48 high, and stay while the fields scroll.
    Where the keyboard leaves less than 300 they scroll too.
  - The form stands over the keyboard. The picker behind it keeps its size, or the map
    would fit itself anew.
  - Back, the system's Back and a press beside it bring the card again. What was typed
    is there the next time, as long as the card is.
- **Sending.** `cmd picker.requestSuite { suiteId, name, email, phone, message }`. The
  page checks the answers. While it asks, `send` turns a ring and takes no second press.
  - `{ sent: false, fields { name?, email? }, messageText? }`: each line of `fields`
    stands under its field (13 / w600, `color.*.error`), whose border takes the same
    colour, and the first of them gets the focus. Typing in a field takes its line away.
    `messageText` stands over the buttons and is read out. No answer from the page:
    `strings.checkConnection` there.
  - `{ sent: true }`: in the form's place a tick on a disc of 52 of the accent at 14 per
    cent, `name`, `sent`, and `done` as wide as the form. `sent` is read out. The haptic
    is the one of "Add seat". `done`, Back and a press beside it all close the form and
    the card, for the organizer has the request. A buyer who had gone back to the card
    meanwhile sees it too.
- A layout of the host's own may draw both itself, from the controller:
  `suiteRequest`, `sendSuiteRequest`, `dismissSuiteRequest`.

Dart files: `lib/src/picker/picker_suite_request.dart`,
`lib/src/picker/picker_suite_request_card.dart`,
`lib/src/picker/picker_suite_request_form.dart`.

### 3.14 3D chrome

**Name** `SeatLayerVenue3D` · **slot** `pillStyle` · **file**
`lib/src/picker/picker_venue_3d.dart`

**Both widths.** The phone and the wide composition draw the same chrome over the
scene. On wide it stands `size.mapAnchorInset` from the map's edges.

**Glass recipe.** All 3D chrome wears one **dark glass** whatever the resolved
mode is, because it floats over a rendered venue:
ground `color.dark.immersiveGlass`, hairline
`color.dark.immersiveGlassBorder`, ink `color.dark.immersiveGlassInk`, blur
`size.immersiveGlassBlur`. Captions use the deeper
`color.dark.immersiveCaption`, `…Border`, `…Ink` with
`size.immersiveCaptionBlur`. A shared helper draws it once so no surface
re-mixes it.

**Back pill** — top-left, height `size.immersiveBackPillHeight`, `radius.pill`,
label at `size.immersiveBackFontSize`, chevron at `size.immersiveBackIconSize`.
Copy `strings.backToVenue`. Drawn **only while the buyer is sitting in an exact
seat** — it is the way out of a seat, not out of the scene.

**Badge stacking.** The test chip owns the same corner. It steps below the back
pill by the pill's height plus `size.mapAnchorGap`, and only while the pill is
actually drawn.

**Deck** — the bottom row: a caption chip naming the seat, then previous seat,
`strings.openVenue360`, next seat, and recentre. Chips are
`size.immersiveNavChipHeight` tall with `size.immersiveNavChipPaddingX` padding
and `size.immersiveNavChipFontSize` labels, at `radius.pill`; the close control
is `size.immersiveNavCloseSize`. Every one keeps a `size.minimumHitTarget`
reach. Copy `strings.previousSeat`, `strings.nextSeat`, `strings.recentre`.
The stepper is disabled in venue mode. The chip with a word shrinks its word a
little where the row is wider than the screen, before the row scrolls.

**Without a target the deck is not drawn** where the page names the scene's
places (`venue-3d-places-v1`) and the map's own column stands over the scene
(§3.5): two sets of zoom buttons are one too many. The deck's row of `−`,
`strings.fitWholeVenue` and `+` stays on an older page and in a layout that draws
no column.

**Caption** — `size.immersiveCaptionFontSize` on the caption glass at
`radius.chip`, naming the seat and `strings.viewFromYourSeat`. Short of room it
leaves those last words out, and then takes a second line: the section, the row
and the seat are never cut. A screen reader always hears the whole sentence.

**Nav mode** — `SeatLayerPicker3DNavigationModeButton`: a **labelled pair** on
the glass, top-end of the scene, on the phone and on wide — `strings.orbitMode`
| `strings.panMode`, the selected half filled with
`color.dark.immersiveModeSelected` at `radius.pill`. The pair is inset
`size.immersiveModePairPadding`; each half is at least
`size.immersiveModeSegmentHeight` tall (it grows with the text rather than
clipping it at large text sizes) with
`size.immersiveModeSegmentPaddingX` of padding and an
`size.immersiveNavChipFontSize` w600 label, inside a reach at least
`size.minimumHitTarget` wide and tall. While the picker is busy both halves
are dimmed and say they are disabled to assistive technology. Pressing the unselected half switches the
one-finger gesture; the drag hints `strings.rotateVenue` /
`strings.moveVenue` are each half's accessible hint. An icon that flipped
between two drawings never said which gesture a drag would make.

**Only under the older gestures.** The pair is drawn only when the host boots
the scene with `touchNavigation3D: 'classic'`. The runtime's default touch
gestures (`'map'`, runtime 1.0.0) move the venue under a finger, turn it with
a two-finger twist and tilt it with a two-finger drag, and never ask the drag
mode what a finger does, so a Rotate / Move choice would change nothing. The
pair is not drawn there, on the phone or on wide, as the web picker leaves it
out on touch. Init config `enable3DCrowd: false` turns the standing crowd off.

**Where the words do not fit, glyphs.** The pair is laid out in the room the
scene's top row leaves it: the scene's width less `size.mapAnchorInset` at both
ends, less the back pill and `size.mapAnchorGap` while the pill is up, and
never less than two `size.minimumHitTarget` halves. Where the labelled pair
(each half its words plus its padding, at least a touch target wide) measures
wider than that room at the buyer's text size, each half draws its glyph
instead — a 360° turn for `strings.orbitMode`, a four-way move for
`strings.panMode` — at `size.immersiveModeIconSize`, the selected half still
filled. The words stay: each half is named `strings.orbitMode` /
`strings.panMode` to assistive technology and shows it as a tooltip on a long
press. A pair with no bound at all (a host's own column) keeps its words.

**Motion.** The chrome settles on `motion.duration.immersive`. The recentre
control arrives with a single spin on `motion.curve.spring`.

**Capabilities.** `venue-3d-v1` for the scene, `venue-3d-controls-v1` for the
deck. Both, plus `capabilities.venue3d`, must hold.

**Commands.** `picker.showSeatIn3D`, `picker.openVenue360`,
`picker.setBuyerView`, `picker.recentre3D`.

### 3.15 Seat-view chrome

**Name** `SeatLayerSeatViewChrome` · **slot** `seatViewChromeStyle` · **file**
`lib/src/picker/picker_seat_view_chrome.dart`

The native caption strip drawn over the 2D view-from-seat panorama: the seat's
identity, `strings.viewFromYourSeat`, a disclosure badge and a drag hint, on the
caption glass at `radius.chip`.

**Capability.** `native-seat-view-chrome-v1`. A runtime advertising it is asked
at `init` to suppress its own words. Consequently, a host that hides this strip
**owns the disclosure itself** — turning the native strip off does not give the
words back to the runtime.

### 3.16 The Season page

**Name** `SeatLayerSeasonPicker` · **show** `showSeatLayerSeasonPicker` ·
**file** `lib/src/season/seat_layer_season_picker.dart`

A Season (one package of dates, the same seat for every date) is drawn by the
pinned `season.html` (contract `seatlayer-season-surface-v1`, capabilities
`season-surface-v1` and `season-app-shell-v1`), booted with `appBar: true`: the
package step, the dates, the map and the cart are the page's. The app draws only
what stands around it. A page that lists `season-app-shell-v2` honours `appBar`
and hides its own name row, hold clock and full-screen control (the row stays
only to carry Sales closed or the offer to extend a hold); an older page ignores
it and shows them.

**Bar.** §3.1's header, the same layout and numbers: brand mark, name, the
hold pill, the dismiss control. No new tokens.
- Name: `season.status`'s `season.name` (every status once the Season is read)
  when the page sends it, else the loading words `strings.chooseSeats`. Brand: its `branding` (`brandName`,
  `logoUrl`, `accent`, the event's field names), else the seat glyph.
- Hold pill: from `season.hold` / `season.holdChanged` to `null` or
  `season.holdExpired`, counting the handoff's `expiresAt`.

**Frame.** The same route frame as the event page: top and side safe areas on
the page's own ground, the bottom one sent to the page with
`season.setViewportInsets` (its cart docks over the home indicator, on the
cart's own ground where the page honours `appBar`). The app adds no band.

**Close.** The dismiss control and system Back send `season.requestClose`,
every press: the page may ask the buyer to release or keep the seats, so the
command has no deadline. `closed`, `released` and `booked` close the screen;
`kept` closes it and reports the operation id; `stayed` (a second press while
the question is up, which dismisses it) stays.

**Could not load.** A Season the page cannot mount renders nothing and fails
the handshake (`sys.error`, `sys.incompatible` or no answer in time). Under the
bar stands the event picker's own failure view (`SeatLayerPickerErrorView`,
§3.13.2: `strings.mapDidNotLoad`, `strings.checkConnection`, `strings.retry`),
no new words or tokens. Retry boots a new page; the dismiss
control closes at once (`closed`), as there is no page to ask. A page that
could not load because nothing answered gets §3.4.2's offline panel instead,
with its retries at 10 and 20 s, then every 30 s, while the app is in front;
one whose server failed says `strings.mapDidNotLoad` without
`strings.checkConnection`. A `failed`
status after `ready` is the page's own (a hold it could not make) and stays on
the page.

**Connection.** The page (`connection-state-v1`) draws its own connection
status on its map's top line, where §3.4.2 puts the event page's: only the page
knows where that line and its Map/3D control are. The app does not send
`init.config.connectionStatus`. It follows `connection.changed` for the bar:
while the page says `offline` or `reconnecting`, a hold pill that reaches
`0:00` stays at `0:00` in grey (§3.13.6) until the page says what became of the
hold.

**Follows the app.** The boot side goes in `init.config.theme`; a later flip is
`season.setThemeMode`, in place. The app going to the background and coming back
is `season.lifecycle`.

**Checkout.** `season.continue` hands the hold to the app (once per operation
id); the app's server books it, then `season.markBooked`. `season.status`
`booked` for a hold the page made is `onBooked`.

### 3.17 The run page

**Name** `SeatLayerRunPicker` · **show** `showSeatLayerRunPicker` · **file**
`lib/src/run/seat_layer_run_picker.dart`

A run (a few performances sold to one buyer as one hold) is drawn by the pinned
`group.html` (contract `seatlayer-group-surface`, capabilities
`group-surface-v1` and `group-app-shell-v1`), booted with `header: false`,
`appBar: true` and `checkout: handoff`: the map, the seat card and the cart are
the page's. A page that says
`group-app-shell-v2` honours `appBar` and hides its own name row, steps, hint
line and key; the seat card is a bottom sheet on a phone. A 1.0.0 page ignores
`appBar` and shows them.

**Bar.** §3.1's header, as on the Season page (§3.16), no new tokens. Name:
`group.ready`'s `performanceGroup.name`, else the loading words
`strings.chooseSeats` until it arrives. Brand: `group.status`'s `branding` when
a page sends it, else the run name's letter. Hold pill: `group.hold` /
`group.holdChanged` to `null` or `group.holdExpired`; a resumed hold
(`initialOperationId`) is read once with `group.getHeldOrder` at ready.

**Frame.** §3.16's route frame. The page fits the web view (`group-app-shell-v2`),
but the web view passes it no bottom safe area (`env(safe-area-inset-bottom)` is
0 on iOS and Android). A page that lists `group.setViewportInsets` in its
commands runs to the bottom edge: the picker sends it the bottom safe area
(`{top: 0, right: 0, bottom, left: 0}`) after `group.ready` and again whenever
it changes (rotation), and the page keeps its cart clear of the home indicator
/ gesture bar on the cart's own ground (§4.6: one surface owns the bottom
inset). For a page without the command, or one that refuses the inset, the app
keeps the page above the bottom safe area, on `color.*.surface` (the cart's).

**Close.** The dismiss control and system Back send `group.destroy`, once, and
close when it answers: as on the event picker, seats not handed off are
released, and a hold handed off or booked is kept. There is no question to the
buyer.

**One side.** The page boots on the app's side and stays on it, the bar and
frame included: runtime 1.0.0's run page has no command to repaint in place,
and a reload would take the buyer's seats. The app going to the background and
coming back is `group.lifecycle`.

**Could not load.** As §3.16: the failure view (§3.13.2) under the bar, or the
offline panel for a page that could not load for want of a network; Retry
boots a new page, the dismiss control closes at once.

**Connection.** As §3.16: the page draws its status on its map's top line, with
the run's own lines in it (securing, the answer missing, the reference to
quote, and its Try again); the app keeps the hold pill at a grey `0:00` while
the line is down.

**Checkout.** `group.checkout` hands the hold to the app (once per operation
id; it carries no price); the app's server prices and books it, then
`group.markBooked`. `group.booked` is `onBooked`, once per operation.

---

## 4. Porting checklist

Platform-neutral concerns every SDK must solve the same way.

**4.1 Tokens generator.** `tokens.json` is the input, not a reference. Generate
a typed constant set per platform at build time and read every number through
it. Never transcribe a value into a view. The generated file is checked in and
regenerated, never hand-edited. (Flutter: `lib/src/picker/picker_tokens.g.dart`.)

**4.2 Style slots.** Expose the same named slots so one element can be restyled
without replacing the widget that draws it: primary action, secondary action,
the sheet's own button, icon buttons, chip shape, legend chip, floor strip, seat-view
chrome, dock bar, confirm card, sheet, header, pill, and the map scrim colour.
Each slot is *partial* — an unset field keeps the spec's value. Each element that
owns a slot also takes a per-instance override that wins over the theme.

**4.2a Typography is inherited on exactly one platform.** Every text style in
the picker passes the theme's `fontFamily`, which is **null** by default. On
Flutter a null family merges with the `DefaultTextStyle` above the picker, so
the picker silently takes the host app's typography. A platform with no such
inheritance — React Native, SwiftUI, Compose — draws its own system face
instead, and the same screen measures differently. Neither is a bug; the
contract is that a host which wants its own face passes `fontFamily` on the
theme, explicitly, on every platform.

**4.2b A painted border and a boxed border are not the same border.** A Flutter
`DecoratedBox` (or a `Material(shape:)`) paints its line without taking room
from the child, so every padding this document states beside a hairline is
measured from the **outer** edge. A platform whose border boxes its content
must subtract the line from that padding — the test chip's 8 and 10 (§3.4) and
the legend chip's 7 and 9 (§3.2) become 7/9 and 6/8 — or the element comes out
two points wide with its word a point late. The exception is stated where it
applies: where the spec says the bed is measured **inside** the line, as the
Map/3D track's 3 pt bed is (§3.3), the line is already part of the measured
height and nothing is subtracted.

**4.3 String overrides.** Every buyer-facing string in `strings` is overridable,
individually, without replacing the set. Counted strings need one/other forms
(and the plural categories the platform's own locale rules require); the
English defaults choose between their `…One` and `…Other` tokens by the same
plural rule as every other locale, never by `count == 1`. The counted strings
are `ticketCount`, `seatsFree`, `seatsLeftInSection`, `findBestSeats`,
`reselectSeats`, `holdLapsedStillFree`, `holdLapsedSomeTaken`,
`holdLapsedAllTaken`, `removeTickets`, `holdMinutesLeft`, `holdSecondsLeft`,
`holdLapsedBody`, `seatsNotRecovered`, `accessibleSections`, `placesAvailable`,
`activeFilters`, `accessibilityFiltersActive` and `onlyLeft`. Sentences only an app draws come from the runtime's app
strings, with every category its locale's rule produces; a sentence a locale's
source does not carry yet (today `backToSeatMap`) draws English there. `onlyLeft`
is the same counted sentence as `seatsLeftInSection` ("8 seats left"), and
`accessNeedWithCount` joins the need and its count with the locale's own pair
separator ("Wheelchair · 2"; Japanese "・"). The
shipped translations carry every form the runtime has (`zero`, `one`, `two`,
`few`, `many`, `other`) and choose by the locale's CLDR category for the
count, exactly as the runtime's `Intl.PluralRules` does; a form a dictionary
lacks falls back to `other`. A port checks its rules against
`test/fixtures/plural_categories.json`, the categories `Intl.PluralRules` gives
every shipped locale for a fixed list of counts. Access-need
names are overridable by need. The picker ships localized defaults; a host
override always wins.

**4.4 Reduced motion.** One accessor decides. Read the platform's own
"reduce motion" setting and route every duration through it, so a surface cannot
forget. Motion with no reduced form is skipped, and anything sequenced behind it
must run immediately instead.

**4.5 Haptics gate.** One host switch turns the whole vocabulary off, and the
platform's own setting turns it off again. Firing is best-effort and failure is
swallowed at the call site of the platform channel, not at the caller — these
calls fail asynchronously, and nothing that depends on the buyer's seats may
fail because a phone declined to buzz. Decide *which* cue in a pure policy
object, separate from the code that fires one, and honour the seeding rule: the
first snapshot of a session fires nothing.

**4.6 Safe areas.** One surface owns the bottom inset at any moment (§2.5).
Height ceilings add the inset rather than eating into content. The top inset
belongs to the header.

**4.6a One touch, one surface.** The map is a platform view on every mobile
platform, and the native chrome drawn over it is not. Hold §2.4's three rules on
the port: the map takes part in gesture resolution for every touch inside its
band, it claims eagerly except where the press landed on chrome, and chrome over
the map is always a control that competes for the touch. Verify it on a device —
a tap on a corner disc must step the camera and select nothing.

**4.7 Prewarm, adopt-after-layout, reveal-after-framing.** Three separate
things, in this order:

1. *Prewarm* — a host may start a runtime page ahead of time; it lives on a
   short TTL and is discarded under memory pressure.
2. *Adopt after layout* — claim the warm page only once the picker has a size.
   Adopting before layout answers the runtime's hello with an init at zero size,
   so the chart paints small and then re-fits in front of the buyer.
3. *Reveal after framing* — keep the loading surface up until the runtime
   reports it has framed the map inside the native chrome, with a short backstop
   for a runtime that never answers, then fade.

A host may also name the event before the runtime does, so the header does not
swap its title a second after opening.

**4.8 Hold ownership.** Two owners, and they behave differently:

- **picker-owned** — the native chrome shows the countdown pill, may extend it,
  and releases seats when a line is removed.
- **host-owned** — a hold handed in by the host is verified with the server and
  always treated as host-owned. Native controls never release or mutate it —
  no extend, no release from a cart row — but the header's countdown pill is
  still drawn (§3.1), because the buyer's time is running whoever holds it.

The hold id itself is delivered **only** at the checkout handoff
(`checkout-handoff-v1`); ordinary snapshots never expose that booking
capability. If the host refuses the handoff, reject it
(`checkout-handoff-reject-v1`) so the hold is not stranded. Keep booking
credentials off the device. Capability `hold-ownership-v1`, and
`hold-selection-v1` for holding a named selection.

### 4.9 Known gaps waiting on runtime fields

These are designed but cannot be built until the runtime reports the data. Do
not fake them, and do not design around their absence as if it were permanent.

- **Previous prices on the price rail.** The web rail strikes a previous
  price. Natively this needs a per-category previous price, which the snapshot
  does not carry. (The sold-out half is built: `free`, under
  `category-availability-v1`, separates *zero* from *not reported*; §3.2.)
- **The camera's fit pose, `map.atVenueFit`, on every move.** It is reported
  with a change of rung only, so no disc dims from it (§3.5). What still reads
  it is the step a system Back press takes on the map, from the snapshot's `map`
  object as an optional boolean. A runtime that does not report it leaves the
  field absent, and the SDK falls back to `map.canZoomOut` rather than reading
  the absence as a pose. Absent must never be read as
  `false`, and the SDK must never infer a pose from scale, rung or what happens
  to be on screen — only a pose the engine reports is a pose.
- **A premium quick-pick chip on the best-seats card.** The web card offers one
  as a shortcut; the bridge snapshot carries **no chart-level premium fact**, so
  the native side cannot tell a chart with premium seats from one without, and a
  chip that offered premium on a chart that has none would be a door into an
  empty room. It needs a per-chart "this chart has premium seats" flag on the
  snapshot before it can be drawn. §3.11.
- **Shortening a cart line by fact.** The web cart drops the least useful part
  of a position line when the column runs out of room; the SDK has no measured
  ladder for it and **truncates with an ellipsis** instead, on both the name and
  the position line. That is honest but coarser than the web: it can lose the
  seat number rather than the venue phrase. §3.10.2.
- **3D section stops.** The immersive scene's caption can name a stop, but the
  list of stops a venue offers is not in the snapshot, so the deck cannot offer
  section-to-section travel.
- **Opening the confidence passport.** The teaser itself is built (§3.8.7), but
  the passport it names is a modal the RUNTIME owns and the bridge exposes no
  command to open it. Until one exists the teaser is a button only where a host
  has taken `onSeatConfidence` and can present the disclosure itself; with no
  host it is a static information row. A control that opens nothing is worse
  than a line of text.
- **Save to compare on the 3D seat card.** The web card's compare action reads
  and writes comparison state the runtime keeps for itself; the snapshot
  reports neither the saved set nor a command to change it, so the native card
  does not draw the action. It is not a styling gap: a compare button that
  cannot say what is already saved would be lying.

### 4.10 Accessibility

The picker is one screen with many surfaces, and most of what a buyer who is
not looking at it needs is a property of the WHOLE screen rather than of any
one component: the order the surfaces are read in, which of them speak without
being asked, how far the type may grow, where focus goes when a surface hands
the screen back. Those are specified here, once, and every port owes all of
them. Per-component notes stay with their component in §3.

**One reading order.** Assistive technology walks the picker in the buyer's own
order — header, price rail, map, the chrome standing on the map, the section
dock where a host opted into one, any prompt, notices, the cart — and never in
paint order. By default there is no dock on any width, so that rung is simply empty
and the map's chrome is read straight into the prompts and the cart. The phone
composition is a column with a stack in the middle, and a stack's paint order
puts the dock between two halves of the map's chrome and the seat card after
the toast that answers it. Every surface therefore declares its place:

| Order | Surface |
| --- | --- |
| 100 | header |
| 200 | price rail, and the Map/3D control that shares its band |
| 300 | the map, and everything stacked on it |
| 400 | map chrome: floor rail, test chip, corner controls, 3D and seat-view chrome |
| 500 | section dock (host opt-in; no width mounts one by default) |
| 600 | seat card, general-admission and table prompts |
| 700 | toasts, hold prompts, buyer-facing state overlays |
| 800 | cart sheet |

The wide layout has two regions side by side. Each is a group of its own, the
map with what stands on it first and the panel after it: read line by line
across both, the seat card is heard between two headings of the panel. Inside a
group the order is the drawn one, and an open prompt hides the map under it.

Two rules make this work in practice. Sibling surfaces are either **all**
ordered or none are — a group with some ordered members falls back to geometry
for the rest, which is how the map came to be read before the prices. And the
order is declared once, at the composition root: each component is also
mountable on its own, where there is no order to join. Dart file:
`lib/src/picker/picker_a11y.dart`.

**What each surface says.**

- *Map* — the page's own buttons (`screen-reader-map-v1`). When the platform's
  screen reader goes on, the SDK sends `picker.setScreenReader { on: true }`;
  the page puts a button over every section, standing area and free seat, a
  heading at every row, and answers once they are there. The group is named
  after the venue by the page, and a seat says its row, number, category, price
  and notes. From that answer on the native region has no name of its own and
  the screen reader goes into the web view. `{ on: false }` is sent only to a
  page that was told `true`, and a page loaded again is told again. After a card
  the page puts the reader back on the seat, so the native side leaves the focus
  alone.
  Until the answer, on a page without the capability, after a refusal, and in
  3D, the map is ONE node named `strings.venueMap` with the venue's name, and a
  hint (`strings.venueMapHint`) that says the seats are picked with the controls
  around it. The view from a seat keeps the page's own close button reachable.
- *Live regions*, and only these three among the surfaces that are always up
  (the dock's is there only where a host opted into a dock; a default picker
  has two): the foot's total line, the section dock's name and seats-left, and the
  hold countdown. Each changes without the buyer touching it, and none says so
  any other way. A surface that ARRIVES unasked — a buyer-facing state, a hold
  notice, a toast, the best-seats count — is live as well; a notice that is part
  of a surface's own statement (the card's seat-note bands) is not.
- *The hold countdown is throttled.* `m:ss` read aloud is a time of day. The
  pill announces `strings.holdMinutesLeft` at each minute mark, and
  `strings.holdSecondsLeft` for every second of the last minute, where the
  buyer is owed the count. Unchanged text is not re-announced, so the throttle
  IS the policy — a live region fed a running clock speaks once a second for a
  quarter of an hour.
- *Toasts* are announced outright as well as being live regions: a toast that
  arrives and leaves inside four seconds, inside a cross-fade, is a window a
  live region cannot be relied on to catch.
- *The seat card is a dialog*: it names itself with the identity sentence
  (section, row, seat, category, price — §3.8.6), it scopes the route, and both
  answers are custom actions on it so a rotor can say yes or no without hunting
  for the buttons. While it is up, everything painted before it — the map, its
  chrome, the dock — is hidden from assistive technology, exactly as a modal
  route hides the page under it. Toasts and the cart stay audible: the toast is
  the answer to the press, and the cart is what the seat is being added to.
  Inside it the seat is read first, then its price, its category, the notes and
  the ticket types, then close, 3D and the answer. Each is a node of its own,
  the answers are announced as buttons, and a ticket type is said once.
- *Every control is a button* with a name, and a state where it has one:
  pressed, selected, expanded, toggled.

**A surface that lists everything must still fit the screen.** Twelve
accommodation rows is the widest case the picker has, and it is the case a
wheelchair user meets. The accessibility sheet answers it with four rules, all
of them portable:

- it is **bounded to the screen** — `size.accessSheetMaxHeightFraction`,
  floored at `size.accessSheetMinHeight`, never taller than the screen — and
  the provision list **scrolls inside** that bound rather than the sheet
  growing;
- **every row is 50 high and grows only where its short name wraps**, with any
  sentence it needs behind an ⓘ that opens
  *under* the row it belongs to;
- **the whole line toggles**, so the target is the words and not the
  20-point switch at the end of it, and each row's count keeps its own
  trailing column so the figures line up down the sheet;
- **a provision the venue has but has sold out of stays**, named, dimmed and
  reading `0` — removing it would claim the venue has no such seats, which is
  a different fact — and the two switches that recolour or filter the MAP sit
  above the provisions, which have their own `strings.showSeatsFor` heading,
  so the switches do not read as two more provisions.

Unbounded and multi-line, the same list took the whole screen on a phone and
put its first two rows — the wheelchair and companion filters, the two rows the
sheet exists for — off the top of the web's popover entirely. The full anatomy
is in §3.5.

**Dynamic type.** Every string scales with the platform's text-size setting, to
a ceiling per surface (`type.scaleClamp` — rail, dock, peek and card at 1.3, the
way back and the deck of the 3D scene as the rail; sheet rows and buyer-facing
states at 1.6). A clamp is a statement about a
layout, not a preference: past it the surface clips, and a buyer who cannot read
a clipped price is worse off than one reading a slightly smaller one. Prompts
and dialogs have no clamp: they own the screen and they scroll.

Heights follow the type. Every fixed height around text — the rail band and its
chips, the dock bar, the collapsed cart, cart rows, the best-seats controls, the
card's action row — is `base × the surface's clamped scale`, so the box grows
with what is in it. Two consequences a port must not miss: the dock's reported
viewport band (§2.3) has to be the height it actually draws, or a focused
section lands under a dock that grew; and at the platform default of 1.0 every
one of these is unchanged, which is what keeps the goldens still.

**Focus.** The seat card's first focusable is `Add seat`, not `Cancel` — the
drawn order is the other way round, and the two orders are allowed to disagree.
Escape, and the platform's back gesture, give the seat back. When a decision
surface hands the screen back — accepted or cancelled — focus returns to the
map region rather than falling to the top of the tree, and a toast's action
returns focus to whatever had it before the press.

**Bold text.** The platform's `bold text` setting moves every weight in the
picker two steps up, clamped at 900. Flutter honours the setting in exactly one
widget, so the picker asks for itself; a port on a platform that applies it
automatically should let the platform do it rather than double it.

**Reduced motion** is §1.6 and `motion.reducedMotion`, and it is deliberately
not repeated here: one setting with two homes is a setting a surface will read
from the wrong one.

---

## 5. Capability index

| Capability | What it enables |
| --- | --- |
| `native-chrome-contract-v1` | the runtime suppresses its own buyer chrome; native owns header, rail, dock, tray, prompts |
| `viewport-insets-v1` | native reports the bands its chrome covers, so framing lands inside them |
| `seat-screen-point-v1` | the seat's screen point, so the glass behind the fixed seat card leaves that seat clear and follows it when reporting the sheet's band re-frames the map |
| `category-availability-v1` | live per-category free counts behind the rail's strike-through, the card's `N left` and the sold-out predicate |
| `access-needs-v1` | the chart's own access needs, in the runtime's order, with live free counts |
| `accessibility-focus-v1` | the filter's own camera flight, `picker.focusAccessibilityFilter`, and the accessible-section tour behind the sheet's count chip and the map's stepper |
| `section-access-counts-v1` | `sections[].accessibleFree`, behind the stepper's "N sections" and the dock's `· ♿ N` |
| `availability-refresh-v1` | a re-read of live availability on resume, and the outcome that explains a lapsed hold |
| `chart-load-trace-v1` | what the load cost, handed to the host's analytics |
| `native-seat-view-chrome-v1` | the runtime suppresses its seat-view words; native draws the caption strip |
| `floor-stack-v1` | the floor list and the active floor for the floor rail |
| `venue-3d-v1`, `venue-3d-controls-v1` | the immersive scene and its deck |
| `seat-view-v1` | the 2D view-from-seat panorama |
| `seat-view-thumbnail-v1` | the seat's authored photograph, its distance to the stage and its confidence disclosure (§3.8.7) |
| `seats-together-v1` | several seats beside each other on one card: `picker.setSelectionFocus { seatId, count }` and `selection.together` (§3.8.3a) |
| `resale-together-v1` | seats that a holder sells on: `selection.seats[].resale`, and `whole` on `selection.together` where they go only together (§3.8.3c) |
| `seat-still-3d-v1`, `seat-still-map-v1` | the view from a seat as a picture, `picker.seatStill`: over the 3D scene, and with the flat map up (`features.seatStillOnMap`) (§3.8.7) |
| `table-quantity-v1` | the table guest-count prompt |
| `hold-ownership-v1`, `hold-selection-v1` | who owns a hold, and holding a named selection |
| `checkout-handoff-v1`, `checkout-handoff-reject-v1` | the hold crossing to the host, and giving it back |
| `cart-line-held-v1` | `cart.items[].held`: while a hold runs, whether the line is on it. A line that is not can be removed and changed, also where the host owns the hold (§3.10.2) |
| `cart-line-remove-v1` | removing a cart line the selection cannot name |
| `host-pricing-v1` | the host's own category and tier prices (`pricing.categories`) and, from runtime 1.0.0, single-seat and table prices by label (`pricing.objects`: a number, or `{ tiers }`) on the rail, the seat card, the cart and the handoff, sent in `init.config.pricing` and changed live with `picker.setPricing`; a category the host leaves out keeps the chart's price, a seat listed in `objects` wins over its category, and an older runtime keeps the chart's prices for all |
| `waiting-line-v1` | a big on-sale's waiting line: `snapshot.line`, `evt picker.line`, `evt picker.notice`, `picker.joinLine` (§3.13.15) |
| `whole-suites-v1` | a section sold as one: `snapshot.suites`, `cart.countText`, `suiteId` on cart lines, `suite` on seats (§3.13.17) |
| `ticket-offer-v1` | a ticket offer in the page's words: `snapshot.offer`, `onOffer` on categories and their ticket types (§3.13.18) |
| `category-prices-v1` | what the places on sale cost: `priceMin` and `priceMax` on categories, and `wholeSuites` (§3.2) |
| `suite-ask-v1` | a suite buyers ask the organizer for: `init.config.askForSuites`, `evt suite.ask`, `picker.requestSuite` (§3.13.19) |
| `venue-3d-places-v1` | the levels and zones of the 3D view, `map.view3dPlaces`; `picker.setFloor` and `picker.focusSection` go to them, and the accessibility and price filters work inside 3D |
| `screen-reader-map-v1` | the page's own buttons over the map for VoiceOver and TalkBack: `picker.setScreenReader { on }` (§4.10) |
| `first-view-v1` | what the picker opens on: `init.config.initialBuyerView`, `"chart"` (the default: what the chart's author chose), `"map"` or `"venue3d"`; left out where the app switched 3D off |
| `hold-mark-booked-v1` | `picker.markBooked { holdId? }`: the host's server booked the hold; the runtime settles it and the booked state follows (§3.13) |

A capability the runtime does not advertise is a feature that is **not offered**,
never a feature that fails.

Three commands carry no capability string, because they change nothing a
snapshot reports; their presence in the `hello` **command table** is the whole
contract, and a runtime answering `unsupported_command` for one of them anyway
leaves nothing on screen for the buyer to read (runtime 0.80.2+):

| Command | What it enables |
| --- | --- |
| `picker.setSelectionFocus { seatId \| null, count? }` | the seat a card is asking about is painted as the candidate — thick double ring, halo, neighbours paled (§3.8.2); with `count`, the seats beside it too (§3.8.3a) |
| `picker.setBlockedRegions { rects }` | the runtime's own tap guard under native chrome over the map (§2.4) |
| `picker.frameSeat { seatId, fraction?, animate?, gestures? }` | the pan that keeps a tapped seat above the fixed sheet at unchanged zoom, and its restore (§3.8.2) |
