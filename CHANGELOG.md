# Changelog

## 1.0.0

The picker looks and works as in 0.9, and from here on an update of 1.x builds without a
change in your app: [what 1.x promises](README.md#what-1x-promises). Some apps have a few
lines to change: [moving from 0.x to 1.0](docs/migration-1.0.md).

**The map: 1.7.19 to 1.8.0**

**Changed**

- **The callbacks say as much as those of the other SDKs.** `onContinue` brings the
  handoff, and comes only once `onCheckout` has taken it. `onAccessExpired`,
  `onAccessUnavailable` and `onSelectedObjectUnavailable` bring the page's own event, with
  the reason. `onSeatViewOpened` brings the seat, and also comes when the buyer goes to
  look around in 3D.
- **`refreshAccess()` of the picker renews the buyer's access** and says whether it is
  back. It used to read the free seats again: that is `refreshAvailability()` now.
- **"Refresh access" on the picker's panel asks your token provider,** so a buyer whose
  access ran out is back without the map loading again.

**Removed**

- The names that were marked as deprecated since 0.4. Each had its new name beside it.
- `SeatLayerPickerAttribution`, `showAttribution`, `compact` of the header, the cart and
  the seat card, and `keepsSlotWhenRetired`, which did nothing.
- The rules for the words of the ready-made parts are not public any more:
  `seatLayerCheckoutCtaState`, `seatLayerPickerAccessTelling`, `seatLayerHoldLapseBody`,
  `seatLayerHoldExtendAnswer` and the two constants of the hold prompt.

**Fixed**

- **A card that is being answered takes no more presses.** A press on its picture just
  after the X opened the 3D view of a seat that was left.
- **The view from a seat in 3D looks at the part above the card.** What the buyer wants to
  see stood behind it.
- **A press on a section shows no seat's name first.** The name of the seat under the
  finger stood there for a moment.
- **A turned tablet keeps the seat of an open card in sight.**
- **The whole venue stays in the 3D picture** when the buyer presses a stand, a price or a
  ticket.
- **A Season or a run on a phone:** the number of tickets in the cart is never cut, and a
  long date fits on its button.

## 0.9.0

**The map: 1.7.16 to 1.7.19**

**Added**

- **Choose from a list.** With a map page that names `seat-list-v1` the Map | 3D control
  has a third part, List: the sections, the rows of the one that is open, and a button for
  every free seat. It is for a buyer who knows the row already, and for one who gets on
  better with a list than with a map. The seat card, the filters and the cart are the ones
  of the map, TalkBack goes into the list, and Back goes from the rows to the sections and
  on to the map. In your own layout: `setBuyerView("list")`, `supportsSeatList` and
  `snapshot.map.isList`.
- **`initialBuyerView = SeatLayerInitialBuyerView.List` opens the picker in the list,**
  with a map page that names `first-view-list-v1`. An older page opens on the map.
- **`enableList = false` in `SeatLayerPickerOptions` takes the list out,** for a picker
  with only the map and 3D.
- **3D opens at once from the map.** The venue is drawn behind the map while the buyer
  looks at it, and again when they come back to the app.
- **A Season or a run opens with the seat card of any event:** the view from the seat, the
  price for the dates chosen, the ticket types and seats together. The dates open in the
  card, and a press on one leaves it out.
- **A very large hall opens sooner in a Season or a run.**
- **`open3DFromSeats = 500` opens a large hall in 3D,** where the chart's author left
  "Opens in" on Automatic, with a map page that names `first-view-by-size-v1`. A smaller
  hall opens in the map, as every such chart did.
- **`leaveSlow3D = true` leaves 3D where the device draws it too slowly,** with a map
  page that names `leave-slow-3d-v1`. A picker that opened in 3D goes back to the map and
  a message says why. A buyer who pressed 3D, or chose a seat in it, stays.
- **`unselectableAsUnavailable = true` in the picker's options shows the seats left out of
  `selectableObjects` as unavailable,** on the map, in 3D and in the list, with a map page
  that names `unselectable-unavailable-v1`. They looked free, and a press on one did
  nothing.

**Improved**

- **The cart takes much less room.** The seats of one row share a card: "215 · Row 28"
  and "4 × €80" once, and each seat as its number with a × of its own. Seats with
  different prices stand beside theirs, and seats with a note or a view to open are
  listed one under the other. A ticket alone in its row is one line instead of two. The
  line under the total names the section and a shared row once as well: "215 · Row 28 ·
  5, 6, 10".
- **Standing tickets have the seat card.** It says what the place is and costs, and how
  many tickets are left, and the button carries the number and the total: "Add 2 tickets ·
  €50". At the limit of the order it says why the count stops. An area that is sold to one
  party asks for its guests. `SeatLayerPickerGeneralAdmissionPrompt` is that card in a
  layout of your own too, and an answer the server refuses now leaves it up and says why.
  A `generalAdmissionPrompt` of your own has the room of the seat card, over the cart.
- **A table that is sold as one has the whole seat card,** with the view from it.
  "Guests" asks how many come, "2 to 6 at this table", the price is the one of them all,
  and the button says "Add table for 4". A table sold whole says that nobody else sits
  there. At the limit of the order the card says why the count stops, and an answer the
  server refuses leaves it up with the reason.
- **The guests of a table can be changed in the cart.** "Table V6 · 4 guests · Change"
  opens the card again, with "Keep 4 guests", "Change to 5 guests" and "Remove table". A
  second press on the table does the same. In a cart of your own, `changesGuests` of
  `SeatLayerPickerCartList` puts "Change" there where `SeatLayerConfirmCard` stands too.
- **The map goes with the card of a table,** with a map page that names `table-card-v1`. As
  many chairs are marked as guests come, a table at the edge of the screen comes into sight
  as a whole, and on a wide screen the card leaves its chairs free. For a card of your own:
  `setSelectionFocus(table.id, count = guests)`, and `screenSize` of the table.
- **`SeatLayerConfirmCard` asks about a table of any size.** A layout of your own needs no
  `SeatLayerPickerTablePrompt` beside it, and where that is up, the card leaves the table
  to it. The ready-made picker uses the prompt where you replace the seat card, switch it
  or `confirmSelection` off, or give a `tablePrompt`. A layout that asks in a dialog of its
  own gives the card `asksForGuests = false`. For a card of your own,
  `snapshot.amountsOf(table)` gives the fewest and the most guests a buyer can ask for, and
  `controller.confirmTable(table, guests)` answers.
- **A press on a standing area with nothing left to choose asks nothing.** A short message
  says why: it is sold out, or the order is full. For a card of your own,
  `snapshot.amountsOf(area)` gives the least and the most a buyer can ask for, and an area
  has its `displayLabel`, `displayType`, `entrance`, `bookingMode`, `minOccupancy`,
  `maxOccupancy`, `wheelchairPlaces` and `wheelchairAvailable`.
- **Standing tickets that are the same are one line in the cart,** "Dance Floor · 3
  tickets", and one × takes them off. With a map page that names `cart-lines-remove-v1`
  that is one command. The list of booked tickets shows them once too. In your own cart:
  `controller.removeCartLines(labels)`, or `controller.removeTogether(lines)`, which marks
  them as leaving meanwhile. They come without an Undo: a standing ticket has no place on
  the map that could be chosen again.
- **`SeatLayerPickerPrewarmer.prewarm(context, configuration)` prepares the picker of one
  event.** The page is kept for the next picker, and with a page that names
  `page-prepare-v1` the event's map is there already. `cancelPrewarm()` lets it go.
- **A ticket added after the seats were held looks like one.** Its outline is dashed, and
  the button says "Secure 2 more & checkout". Where your app has the hold, only the seats
  on it have the lock, and the new ones can be swiped out of the cart again. It needs a
  map page that names `cart-line-held-v1`. In your own cart: `held` on a cart line.
- **New tickets land in the cart one after the other,** as in the other SDKs. They were
  there at once.
- **The map comes sooner,** with a map page that names `page-prepare-v1`. It asks for the
  event while it loads, not after it.

**Fixed**

- **Under the total a table is "Table 7".** It said "7", which reads like a row or a
  seat. The cart named it right already.
- **A chair of table 5 says "Table 5, seat 3" on its card.** It said "Row 5".
- **Back in 3D closes the seat card first,** before it leaves the 3D view.
- **The lock beside "Sales are closed" is closed.** Its arch stood clear of the body.
- TalkBack no longer reads the number of a table twice on its remove button.
- **On a tablet a small hall can be zoomed out again.** `−` stayed off after `+` until a
  card was opened and closed.
- **A seat nobody has is "available" in English, never "free".** "Free" is the word for
  a price of 0. It stood beside the kinds of seat in the accessibility list, and in the
  words after a hold has ended.
- **The number of seats in the accessibility list is never cut.** Longer words, Greek
  ones for example, take their room from the name beside them, and in large type the
  number stands under the name. A long name wraps and is not cut either.
- **The picker says why tickets can not be bought.** An event that has not opened yet
  reads "Sales haven't opened yet", one whose online sales are over "Online sales have
  closed" with the box office where it sells on, and a past one "This event has ended"
  with its date. All three read as an event whose sales had closed. It needs a map page
  that sends `event.salesState`; an older page keeps the words it had. New:
  `SeatLayerPickerEventDetails.salesState` and `venueSelling`.
- The card about closed sales shows the event's date, and the venue only where there is
  no date.
- "Find seats together" is not drawn while sales are closed, and the side panel of a
  tablet says why tickets can not be bought.
- Long words about closed sales leave the event's name its half of the header.
- **An event whose sales are closed is not called sold out.** "Sold out" stood over the
  whole map. The map stays in sight, and the header and the cart say that sales are
  closed. Seats that are held already can still be paid for.
- **A press while sales are closed chooses nothing,** and a short message says why. In a
  layout of your own, `stateHolder.refusedPresses` reports it.
- **Two tickets taken out of the cart one right after the other both leave it.** The second
  one stayed.
- **A ticket that leaves the cart closes its place.** The cards under it jumped up. A
  swiped card goes on out, and comes back if its ticket stays. A red bar stood in its
  place until the page had removed the ticket, and for good where it could not.
- **A ticket can be swiped away in a right-to-left language.** The card went against the
  finger, so it never left the cart.
- **The card of a table that is sold whole says what all of its guests cost.** It gave
  the price of one guest, and the cart then the whole amount. The price of one stands
  over it.
- **A map page that Android ended is loaded again.** Android ends the process that draws
  the map when it needs the memory. The picker then showed its error view, and "Try
  again" crashed the app. Now the map loads by itself, when the buyer can see it, and
  takes up the hold the buyer had at your checkout. After "Try again" the hold is taken
  up as well. `SeatLayerView.load` works again after such an end too.
- **The season picker and the run picker load such a page again too,** on the buyer's last
  hold. They showed the error view and waited for "Try again". A season opens on the light
  or dark side it had, also after "Try again".
- **Coming back to the app reports no error for such a page.** `onError` got a "SeatLayer
  picker is not ready" while the map was loading again.
- **Back closes the picker of a small hall.** Where all seats show with the whole hall on
  the screen, Android's Back button did nothing at all.
- **A phone held sideways keeps the phone's layout.** It got the side panel of a
  tablet, for which it is not tall enough, and the seat card covered the seat it
  asked about. `SeatLayerPickerOptions(layout = SeatLayerPickerLayoutMode.Wide)`
  still asks for the panel.
- **Held sideways the seat stays in view over its card.** On a low map the map did not
  move at all. The venue has the whole height there, beside the buttons in the corners,
  which go on in a second column where one does not fit under Map / 3D.
- **The test badge shares the map's top line with Map / 3D** on a phone, where both fit.
  It took a line of its own.
- **A message on a phone's map stands over the level button.** It covered the
  button's words.
- **In 3D the pressed seat stays in view over its card,** with a map page that names
  `seat-over-card-3d-v1`. A seat low in the view was covered by its own card. For a card
  of your own there is `seatOverCard3D()` with `supportsSeatOverCard3D`. It is so again
  when the buyer comes back from the view of a seat.
- **A lost connection and a test event are told in 3D too.** Both stood over the flat
  map only.
- **The ticket stays readable until it lands in the cart, and the number answers it.**
  The ticket faded on its way, and the total in the cart never grew.
- **"Back to venue" takes one press while a seat card is up,** and the card stays.
  The first press closed the card and gave the seat back.
- **The row of buttons in the view from a seat fits a phone.** "Show whole venue" ran off
  its edge and did the same as "Back to venue", so it is drawn over the whole venue only.
- **No wheelchair on the map of a venue without accessible seats.** The button
  opens only how the map is drawn there, and has two sliders for a mark now.
- **A picker that opens in 3D shows no flat map first.** The venue is built beside the map,
  and its picture stays until 3D stands. The page
  opens in the app's colours, so it builds 3D once. For a map view of your own:
  `SeatLayerPickerStateHolder.opensWithTheme()`.
- **A Season lists only the ticket types it sells.** The others stood there without a use.
- **A hold whose answer never came is asked for again,** and the buyer keeps the seats they
  had when other seats are taken instead.
- **"Look around" and "Add table for 2" stand beside each other wherever both fit.** On a
  tablet they stood under one another, and the higher card covered chairs of its own table.
- **A press right after a card has closed counts.** The map took none for half a second,
  so a buyer who closed one seat and pressed the next had to press again.
- **A curved block carries its name in its middle.**
- **The thin lines over a ticket's notes and between the filters are as light as every
  other line.** They were drawn almost black.

## 0.8.0

**The map: 1.7.14 to 1.7.16**

**Added**

- **A new seat card.** It opens with the view from the seat, edge to edge, and
  then says "Seat 12" with its section, row and price. A photograph of the venue
  comes first; without one the page draws the view, on the map too with a page that
  names `seat-still-map-v1`. Before, a buyer saw a small picture at best, and had to
  fly to a seat in 3D and back to know what it sees. The card closes by its cross,
  by a press beside it or by a push down. A seat without a view has the same card
  without the picture.
- **Seats together.** With a page that names `seats-together-v1` the card has a
  count: a buyer who wants three seats presses plus twice, sees the free seats beside
  theirs light up on the map, and adds all three with one press. The card says which
  seats they are and what they cost, and one ticket type counts for all of them. The
  light on the map behind the card covers all the seats it asks about. Nothing is in
  the cart until the press on "Add".
- **Seats that their holders sell on.** With map 1.7.15 a resale seat has two arrows
  on the map, and the card and the cart say "Resale". Seats that one holder sells
  together are one question on the card, with their names, their price and "Add 2
  seats", and one press in the cart takes them all out.
  `SeatLayerPickerSelectedSeat.resale` names the seats that go together,
  `snapshot.seatsSoldWith(seat)` gives them, and `together.whole` says that there is
  no other number of them.
- **Where the seat is:** the card says that a seat is on the aisle, which entrance
  leads to it, and how many sides of a booth are open, where the page knows it.
- **`SeatLayerPickerOptions(seatCard = SeatLayerSeatCardOptions(...))`** says what
  the card shows (the view, the price, the category, seats together, the entrance)
  and adds one or two lines of your own about a seat.
- **For your own card:** `SeatLayerPickerController.seatStill()` answers the view
  from a seat as a JPEG, with `supportsSeatStill` for 3D and `supportsSeatStillOnMap`
  for the map. `setSelectionFocus(seatId, count = 3)` asks for seats beside each
  other, with `supportsSeatsTogether`, and `snapshot.together`
  (`SeatLayerSeatsTogether`) names them.

**Improved**

- **3D opens sooner.** With a page that names `prepare-3d-v1` the venue is built
  while the buyer looks at the map, and a press on 3D only draws it.
  `SeatLayerPickerOptions(prepare3D = false)` waits for the press.
- **The whole venue stands clear of the map's buttons** where there is room above
  them, as on the web, and is as large as before. Your own layout can say what its
  buttons cover with `SeatLayerPickerViewportInsets.corner`.
- **An open seat card stands still.** The ring that ran out from "Add seat" again and
  again is gone, so a card that waits for an answer costs no drawing.
- **Loading leaves the phone to the map.** The drawing of a venue that stands there
  while the map loads is only painted as it moves, and so is the dot of a hold in
  its last minute. Before, both were built again for every frame.
- **The open cart on a phone shows as much of its list as on the web:** 240 points
  before it scrolls, where it was 227.

**Fixed**

- **The ticket types on the seat card cost what the cart says.** While an offer ran,
  the card listed each type at its price before the offer, and the cart had the
  price to pay. With map 1.7.16 both say the price to pay, and so does a standing
  area.
- **Colour-blind-safe colours in 3D.** The venue in 3D takes the ticket colours of
  the map when the setting is on.
- **A light picker stays light over a chart with a dark ground.** The chart's own
  ground was painted behind the prices, the cart and the map, with the light side's
  dark words on it. As on the web, light or dark now decides the ground, its words
  and its lines, and the organizer's branding the accent.
- **Words on a pale accent can be read.** Where the organizer's accent has no ink of
  its own, or one that cannot be read on it, the picker takes white or a near-black.

## 0.7.0

**The map: 1.7.9 to 1.7.14**

Every page loads at `https://cdn.seatlayer.io/seatlayer-js@1.7.14/`.

- **3D says as much as the map.** A zone has its name and what it starts at, a
  row with room its letter, and every free chair its number up close. Areas,
  stages, gates and signs are named, and free accessible places are marked
  from the first view on.
- **3D moves with less work.** While the hall moves, only the chairs in the
  picture are drawn, and of a far chair only the sides that face the eye. On a
  slow phone the light is filtered in a cheaper way.
- **3D stands on the ground its map has.** A light map has a light hall and a
  dark one a dark hall, also when the theme changes while 3D is open. Before, 3D
  did not follow the colours of the app.
- **A taken seat in 3D** is folded and dark grey, and a free one stands open in
  the full colour of its ticket. A seat somebody else takes while the buyer
  looks gets the ring it has on the map.
- **A press in 3D** takes a booth anywhere on it, and a whole suite on its room.
  A press while the camera flies to a seat is not lost.
- **On the map** a tap beside a block opens it, and a phone turned on its side
  and back shows the part it showed before.
- **"Find best seats"** offers only the zones the event sells from, and a
  balcony right over the stalls too. It looks for the needs the buyer chose
  under accessibility, and gives wheelchair spaces and companion seats to others
  last.
- **The page's advice reaches the buyer** as a short message: that the seats
  found include a wheelchair space nobody asked for, that some seats are no
  longer theirs, or that a companion ticket needs the place beside it. Before,
  the picker showed none of them.
- **Sports fields and race tracks** are drawn on the map and in 3D, with the
  names of their stands.
- **Sofas for two** are drawn as such, and the chairs at a rectangular table
  face the table.
- **The price of a buyer's private channel** shows before the hold too, not only
  after it.
- **A hold whose answer breaks off on the way** counts as a lost connection, not
  as a refusal, so a buyer no longer meets their own seats as taken. A seat
  given back without an answer is remembered.

**Added**

- **Ticket offers,** with a page that names `ticket-offer-v1`. While an early
  bird or another offer runs, a banner says its name, its price, how many
  tickets are left and the time left. It stands over the prices beside the map,
  and at the top of the phone's open cart. A price on offer has the offer's
  mark, and the price before it is struck through beside it: in the price chips
  and in the price list. A ticket type on offer says so on the seat card, and a
  ticket in the cart has the mark. All words come from the page, in its
  language. Before, only the new price was shown.
- **For your own layout with an offer:** `SeatLayerPickerOfferBanner`,
  `SeatLayerPickerSnapshot.offer` (`SeatLayerTicketOffer`), `priceOfferOf()`,
  and `SeatLayerPickerCategory.onOffer` and `SeatLayerPickerCategoryTier.onOffer`
  (`SeatLayerPriceOffer`).
- **The picker opens in 3D where the chart says so,** with a page that names
  `first-view-v1`. A chart whose author chose "Opens in 3D" always opened on the
  map in an app. `SeatLayerPickerOptions(initialBuyerView = ...)` takes
  `SeatLayerInitialBuyerView.Chart` (the default), `.Map` or `.Venue3D`.
- **Levels and zones inside 3D,** with a page that names `venue-3d-places-v1`.
  The level button stands over the 3D view too, says "Levels & zones" and lists
  both, each zone with what it starts at. A choice flies there. The accessibility
  button and the zoom buttons keep their places from the map, in place of the
  row at the foot of the 3D view, and the accessibility and price filters work in
  3D. Before, a buyer had to go back to the map for any of them.
- **For your own layout in 3D:** `SeatLayerPickerMapState.view3DPlaces`
  (`SeatLayerPickerVenuePlaces`), and `SeatLayerVenue3D(modifier,
  showSceneControls = false)` to leave out its own zoom buttons.
- **Choosing seats with TalkBack,** with a page that names
  `screen-reader-map-v1`. Every section, standing area and free seat of the map is
  a button inside it, and every row a heading: "Row A, Seat 12, Standard, €45,
  Wheelchair space". A press opens the section or the seat card, and afterwards
  the reader is back on the seat. Before, the map was one node that named the
  venue, and a buyer who does not see it could only take the best seats.
  For a map view of your own: `SeatLayerPickerController.supportsScreenReader`
  and `setScreenReaderEnabled(enabled)`.
- `SeatLayerPickerOptions(enable3DCrowd = false)` draws no people in the standing
  areas of the 3D venue.
- **A price of 0 reads "Free",** in the prices, on the seat card, in the ticket
  types and in the cart. Where everything is free the prices name the categories
  only, under "Seat categories". An app with its own price formatter still writes 0
  itself. The words are `SeatLayerPickerStrings.free` and `seatCategories`.
- **Asking for a suite without a price,** with a page that names `suite-ask-v1`.
  An organizer can sell a suite on request. A press on one opens a card with its
  guests, where it is, what comes with it and "Price on request", and a form for a
  name, an email address, a phone number and a message. The organizer answers by
  email. Before, such a press did nothing.
  `SeatLayerPickerOptions(suiteRequests = false)` switches it off.
- **For your own layout with such a suite:**
  `SeatLayerPickerOptions(suiteRequests = true)`, the composable
  `SeatLayerSuiteRequestCard`, and `SeatLayerPickerController.suiteRequest`
  (`SeatLayerPickerSuiteRequest`), `sendSuiteRequest()`, `dismissSuiteRequest()`
  and `leaveSuiteRequest()`. `SeatLayerPickerBuilders(suiteRequest = ...)` replaces
  the card in the ready-made layout.
- **Prices as the web picker lists them,** with a page that names
  `category-prices-v1`. A category's price now covers the seats that have a price
  of their own, private channels and whole suites, and follows what is still on
  sale. The list beside the map prints both ends, "€30–€40"; a chip keeps "€30+".
  Whole suites have a line of their own where single seats of their category sell
  too, and read "On request" while buyers ask the organizer. For your own layout:
  `SeatLayerPickerCategory.wholeSuites` (`SeatLayerCategorySuites`) and `hasPrice`.
- **The venue's own blocks while the map loads,** with a page that names
  `venue-sketch-v1`. The loading picture was the same for every venue. Now it
  gives way to this venue's blocks, in the place the map will take, a second or
  more before a large map is there. A loading picture of your own
  (`SeatLayerPickerBuilders(loading = ...)`) stays as it is. For your own layout:
  `SeatLayerPickerMap(showVenueWhileLoading = true)` and
  `SeatLayerPickerStateHolder.venueShown`. For a map view of your own:
  `SeatLayerPickerStateHolder.venueSketch` (`SeatLayerVenueSketch`).

**Deprecated names stay one more release.** The 0.4.0 forwarders still work in
0.7.0 and are removed in 0.8.0.

**Changed**

- **Your app can replace every part of the picker.** The builders `holdLapse` and
  `actionError` did nothing, unless `showTicketPanel` was off. They work now.
  `accessPanel`, `bookedOverlay` and `toast` are new. `toast` can wrap or remove
  the short messages; their text is not handed over.
  `SeatLayerPickerController.retry()` did nothing either. It loads the map again
  now, in the ready-made picker and with `SeatLayerPickerMap`, once for each call:
  use it in an error view or an access panel of your own. The picker's own "Try
  again" for paused sales did nothing, and access that could not be refreshed did
  not load the map again. Both work now.
  `mapControls` and `dockBar` keep their place when you wrap them.
  On a tablet your own `accessibilityFilters` stands in the map's column of
  buttons, in place of the ready-made button. It stood in the side panel beside it.
  Passing other builders while the picker is open no longer loads the map anew.
- After "Back to map" on the thank-you, TalkBack reads the map and its buttons again.
  They stayed hidden from it. `controller.bookedHandoff` is null from then on.
- **One finger moves the 3D venue** in every direction, as on the map. It turned
  the venue, and a small button at the top changed that to moving. Now a pinch
  zooms, a two-finger twist turns the venue and a two-finger drag tilts it, as on
  the web, and the button is gone.
  `SeatLayerPickerOptions(touchNavigation3D = SeatLayer3DTouchNavigation.Classic)`
  keeps the earlier gestures with their button.

**Fixed**

- **`onChartLoad` has its times.** `tapToReadyMs`, `hostMs`, `ready` and
  `readyTiming` were null on every load, because the page reports a load just
  before it is ready. A successful load is now handed over once the picker is
  ready. A failed one still comes at once.
- `bootMs`, `documentMs` and `handshakeMs` were null when the page measured a
  fraction, for example 804.9. They are rounded.
- TalkBack says "Sold out" on a price chip with nothing left, as in the list beside
  the map. It said "0".
- After "Try again" the new map hears what the picker's buttons cover of it, as the
  first one does. It heard of it only when that had changed.
- A tap on the loading picture no longer reaches the map under it.

## 0.6.0

**Change this in your app before you update**

- **Call `markBooked(holdId)` after your server has booked.** `onBooked` and
  "You're all set" now come only after that call. Without it neither of them
  appears. They also came when a hold left the map for another reason, and the
  buyer read that tickets were confirmed with nothing booked. Take a sale from
  your own server, never from `onBooked`.

**The map: 1.2.1 to 1.7.9**

Every page loads at `https://cdn.seatlayer.io/seatlayer-js@1.7.9/`.

- **The 3D view looks closer to the real place.** Open-air venues have a lower
  sun and shade, tall stands have a roof you see from below, grass is mown in
  bands, and courts, ice and tracks have their own surface. A chart with a brand
  colour, a logo or a name shows them on the boards. The colourblind-safe
  colours reach the stands in 3D too.
- **A venue whose levels lie around one another opens on all of them.** It
  opened on its lowest level. Levels drawn one above the other still open on the
  lowest.
- **An area that is not for sale** reads "SOLD OUT" on the map, and a free
  standing place reads "Free".
- **A busy hold tries again by itself,** for up to 30 seconds. The seats stay in
  the cart.
- **Exact totals.** 19.99 + 12.50 is 32.49, never 32.489999999999995.
- **A Season opens on its packages:** one card for each, with its dates and its
  lowest price. One press opens its seats.
- **A run shows its dates above the map,** each with "Available", "Selling fast"
  or "Sold out". With a date open, one tap on a free seat puts it in the cart
  for that date.
- **Runs and Seasons follow other buyers live.** A seat someone else takes turns
  grey in about half a second, not up to 5 seconds, on up to 8 dates. Their hold
  clocks count on SeatLayer's time, so a phone with a wrong clock shows the
  right time left.

**Added**

- **A waiting line on a big on-sale,** with a page that names
  `waiting-line-v1`. The checkout button says what the page says, for example
  "Opens in 12:05" or "320 ahead of you", and fills up as the buyer comes
  nearer. A box above the cart says when tickets go on sale. In the buyer's
  turn the clock in the header counts it down, and a message says that the turn
  has come, with a haptic. A buyer whose turn went by can join again with one
  press. Buyers choose seats while they wait, and seats already held keep their
  button and clock. Before the sale opens the picker no longer says that sales
  are closed. All words come from the page, in its language.
- **For your own layout with a waiting line:**
  `SeatLayerPickerStateHolder.waitingLine` (`SeatLayerWaitingLine` with
  `button`, `note` and `turn`), `joiningLine` and `notices`,
  `SeatLayerPickerController.joinLine()` and `supportsWaitingLine`,
  `SeatLayerPickerSnapshot.line`, and the Compose part
  `SeatLayerPickerLineNote`. During a countdown only `waitingLine` changes
  every second.
- **The connection is said on the map,** with a page that names
  `connection-state-v1`: "You’re offline" three seconds after the line goes,
  "Updating…" while it comes back, and "Back online" for a moment once the
  seats were read again. With seats held it adds "Your seats are still held."
  until the clock reaches 0:00. It stands on the map's top line, goes under it
  where its words do not fit, and takes no touches.
- **Your app needs `ACCESS_NETWORK_STATE`** in its manifest for "You’re
  offline". Without it the web view never learns that the phone went offline,
  and the map only says "Updating…". The sample app now asks for it.
- **Opening without a connection** shows "You’re offline" with a sign, "Check
  your connection and try again." and "Try again". The picker also tries again
  by itself after 10 and 20 seconds, then every 30, while the app is in front.
  The run and Season pickers do the same. The `SeatLayerException.Transport`
  your app gets has an `IOException` as its cause.
- **For your own layout:** `connection` (`SeatLayerConnectionState`) on
  `SeatLayerPickerController`, `SeatLayerRunController` and
  `SeatLayerSeasonController`, `connectionShown` and `supportsConnectionState`
  on `SeatLayerPickerController`, `SeatLayerPickerMapState.connection`, and the
  Compose part `SeatLayerPickerConnectionStatus`. On a run or a Season the page
  draws its own status over its map.
- **Your own prices are shown.** `SeatLayerPickerOptions(pricing = ...)` had no
  effect. With a page that names `host-pricing-v1` its prices now stand in place
  of the chart's on the price rail, the seat card, the cart and the checkout
  handoff, and its `formatter` writes every amount. New is
  `SeatLayerPickerPricing.objects`: prices of single seats and tables by label,
  with `SeatLayerSeatPricing(60.0)` or `SeatLayerSeatPricing.tiers(...)`. A
  seat's own price wins over its category's. They are for display only: you
  charge from your server.
- **`SeatLayerPickerController.setPricing(...)`** changes these prices while the
  picker is open, without loading the page again; null gives the chart's own
  back. `supportsHostPricing` says whether the page takes them.
- **`SeatLayerPickerController.markBooked(holdId)`,** with a page that names
  `hold-mark-booked-v1`: call it after your server has booked. The map shows the
  seats booked, the clock stops, the hold is never released, and "You're all
  set" opens at once. It answers false, and changes nothing, for another hold or
  no hold. `supportsMarkBooked` says whether the page has it.
- **Whole suites,** with a page that names `whole-suites-v1`. An event can sell
  a section as one suite, all its seats to one buyer. One tap opens one card for
  the suite, with its guests, its price, where its seats are and what comes with
  it. The cart shows it as one card and counts "1 suite · 8 guests". Cancel,
  Remove and the × give back the whole suite. Before, the picker opened a card
  for each seat, one after the other, and showed the price of one seat.
- **For your own layout and checkout with suites:**
  `SeatLayerPickerSnapshot.suites` (`SeatLayerPickerSuite`), `suiteOf(seat)` and
  `cartCountText`, `SeatLayerPickerSelectedSeat.suite`,
  `SeatLayerPickerCartLine.suite` and `suiteId`, and
  `SeatLayerPickerPresentationState.cartCountText`. The checkout handoff keeps
  one line per seat, each with its part of the price and its `suite`.
- **The ticket limit is said on the map.** A tap past the event's limit shows
  "You can select up to 4 tickets for this order." where nothing happened
  before. In a layout of your own, `SeatLayerPickerStateHolder.selectionLimits`
  reports it.
- **Six more languages:** Hindi, Indonesian, Korean, Malay, Thai and
  Vietnamese.
- **More of the picker is translated.** The standing-area and table cards, the
  accessibility sheet and its button, the floor button and the crosses that
  put a message away said English words in every language. They now speak the
  picker's language, and counts read "1 place" and "3 places". The new words are
  on `SeatLayerPickerStrings`, for example `offline` or `ticketPrices`; change
  them with `overrides` of `localized`, or with
  `copy(more = more.copy(offline = "…"))`.
- **The date of the event:** `SeatLayerPickerEventDetails.startsAtLabel`, as the
  page writes it in the event's own time zone. On a tablet the header's second
  line reads "date · venue", or the part of it the page sent. `hideEventDetails`
  leaves the line out.
- **`showSectionNavigator`** in `SeatLayerPickerChromeOptions` lists the sections
  in the side panel of a tablet. It is off. The list is there without it for a
  buyer with a screen reader, and where you give your own `sectionNavigator`
  builder.

**Changed**

- **No "Powered by SeatLayer".** The line is gone from the foot of the cart, the
  tablet's side panel and the map, on every plan. `SeatLayerPickerAttribution`
  is deprecated and draws nothing, and `showAttribution` has no effect. Remove
  them from your app when it suits you.
- **A calmer seat card.** One compact card: "Stalls D · Row D · Seat 6" after
  the category's dot, the price at the end, the category small under it, and one
  row with a square to close it, "See it in 3D" and "Add seat". The three
  labelled cells and the band in the category's colour are gone. The close
  button shows a cross and is still called Cancel for a screen reader. A long
  section name wraps and keeps the row and the seat together on a line of their
  own. Ticket types each say their own price, so the first line leaves it to
  them. Where the screen is too short to show all of them, they scroll, the end
  of the list fades, and the first line has the price of the chosen type. The card that asks to remove a seat shows a bin on its button. Where the
  answers do not fit in one row, at a very large text size, they stack.
- **The veil over the map behind the seat card is lighter,** and stays clear in
  a circle around the seat. Your own `scrim` colour is used as before.
- **The tablet's seat card stands beside its seat** and never covers it, for
  adding and for removing. It stood in the middle of the map, over a veil. The
  map keeps its colours now, and its buttons step aside while the card asks.
- **A calmer side panel on tablets.** "Ticket prices" stands over a list with one
  price on each line: the category's dot, its name and its price. A press on a
  line shows that category on the map, as the chips did. "Your seats" stands over
  the best-seats card, and over the tickets once there are any: the card is
  there while the cart is empty, as on a phone and on the web. The panel always
  ends with the count, the total and the button, also before the first seat, when
  the button is off. The list of sections is gone from it unless you ask for it
  with `showSectionNavigator`. While the map loads the panel shows its shape in
  grey. Your own builders and styles work as before.
- **The map's buttons on a tablet** stand in the lower corner by the side panel,
  with the way back at the top of the column and the zoom at its foot.
- **For your own styles:** the seat card is up to 330 dp wide (was 310) and up
  to 372 beside its seat on a tablet, and a ticket type is at least 44 dp tall
  (was 38). The side panel of the wide layout is 360 dp wide
  (`SeatLayerPickerStyles.panelWidth`, was 310). Every slot and size you set
  yourself works as before.
- **Cart lines that say the whole place.** The first line is the category's dot
  and the section's name, which wraps where it is long. Under it stand
  "Row D · Seat 6", the price and the ×, so the seat number is never cut. The
  line read "D · 6 · Stalls" and was cut on a narrow phone. A table, a whole
  suite and a standing area take the same two lines. A ticket type the buyer
  chose ends the line. A card is at least 58 dp tall (was 52).
- **Lighter buttons on the map.** The round buttons, the price chips' rail, the
  accessibility stepper and Map | 3D stand on white, or on a raised dark in the
  dark look, with a soft shadow and almost no outline. The buttons are 40 dp
  across (were 36), and a button with nothing to do is faded as a whole and
  keeps its place: "Zoom in" left a gap there. Where the phone asks for more
  contrast the outline is there, in the text colour. The button for the whole
  venue shows the corners of a frame.
- **One small level button on a phone.** A venue with levels has a button in the
  map's lower corner with the name of the level, and a press opens the list,
  with "All levels" first where the page can show them at once. The strip across
  the top of the map is gone, so the venue has that room. A tablet keeps the
  strip in its side panel, and your own `floorStrip` builder is drawn as before.
  **To keep the strip on a phone** set `showFloorStripOnPhone = true` in
  `SeatLayerPickerChromeOptions`; `floorStripFor(phone)` says what is drawn.
  `SeatLayerPickerFloorSelector` in your own layout is this button too, and it
  takes the `FloorSelector` style.
- **The picker keeps your light or dark look in 3D.** The price chips' rail
  turned dark in the 3D venue. It now stays as it is over the map, as the header
  and the cart do, and only the scene's own controls are dark glass. Map | 3D
  is there too, in the upper corner, so one press goes back to the map; the
  ready-made picker had it on the flat map only.
- **Very large text fits where it was cut:** the letter in the header's mark and
  the words on Map | 3D.
- **"All levels"** names the view of all levels at once, in all 43 languages, as
  on the web. It read "All floors" (`allFloors`).
- **A hold or a search for seats that takes long says so.** After ten seconds
  without an answer the small message by the button reads "This is taking longer
  than usual. Please wait…". Nothing is sent again, and the command's own time
  limit is as before.
- **A press without an answer is told in the small message,** with an amber
  outline: "Check your connection and try again." The red line stays for what a
  server refused. `SeatLayerPickerActionError` in your own layout says both, as
  before. The outline of `SeatLayerPickerToastTone.Warning` is the theme's
  `warning` colour now; it was the accent.
- **A checkout the server failed can be pressed once more.** The small message
  reads "Couldn’t reach checkout." with "Try again", which is the same press on
  the picker's own button. Where your app starts the checkout itself, there is
  no "Try again".
- **A refused action is said in the buyer's own words.** The red line in the
  cart says what happened to the seats, the limit, the access or the connection,
  in the picker's language, for example "D-12 is no longer available. Choose
  another seat." It could show the server's own text or an error code. Where the
  page writes a sentence for the buyer (`details.buyerMessage`), the picker says
  that sentence. A long one wraps and is never cut.
- `onError` still gets the raw error. It now also gets the refusals of a
  removal, an undo and a confirmation, which the picker kept to itself. For your
  own error UI, `buyerMessage` on a `SeatLayerException` is the page's sentence
  or null, `SeatLayerPickerErrorCodes.LINE_WAITING` is a hold asked for outside
  the buyer's turn, and `SeatLayerPickerPresentationState.lastActionFailure`
  says what the buyer had asked for.
- `onSeatSelected` and `onSeatRemoved` are called only when the picker took the
  answer. They were also called for one the server refused. `onSeatSelected` gets
  the seat in the ticket type the buyer chose, with that type's price.
- **`onBooked` and "You're all set" (behaviour change)** come only when the page
  says that the hold is booked, with a page that names `hold-mark-booked-v1`. It
  does so after your server has booked and you call `markBooked`. They also came
  when the hold left the map for another reason, and the buyer read that their
  tickets were confirmed with nothing booked. A hold is told once. Take a sale
  from your own server, never from `onBooked`.
- **The phone's cart is one row.** The count, the total and the names of the
  seats stand at the start and the checkout button at the end, in place of two
  lines over a button as wide as the screen, so the map gets more room. The
  circle at the start opens and closes the list, and so do the words; the arrow
  over the sheet's edge is gone. With very large text the button goes under the
  words. Every style slot works as before, and a checkout button of your own
  that fills its width stands under the words. After a sale has closed the row
  says so, without a button that can do nothing.
- **While the connection is down** a hold clock that reaches 0:00 stays at 0:00
  in grey until the server has said what became of the seats, on the event, run
  and Season pickers.
- **A slow opening** says "The seat map is taking longer to load. Please wait…"
  from 8 seconds. A page whose server failed no longer sends the buyer to check
  their connection.

**Deprecated names stay one more release.** The 0.4.0 forwarders still work in
0.6.0. They are removed in 0.8.0, one release later than planned.

**Fixed**

- **The tickets in the tablet's side panel** stand in line with the rest of the
  panel, with a small gap over them. They touched what stood there.
- **The ticket type chosen on the seat card is the one that is bought.** The
  card showed the price of the chosen type, and the seat went into the cart with
  the type it came with.
- **The wide layout's seat card answers.** On tablets "Add seat" and "Remove
  seat" did nothing.
- **A seat tapped in the 3D venue opens its card on tablets too.** Nothing
  opened there before. On phones the scene's own buttons lay over the card and
  took the presses meant for "Cancel" and "Add seat". The scene is no longer
  dimmed around the card.
- **Messages are shown in the 3D venue and in the view from a seat,** above the
  controls at the foot of it. The ticket limit, a message from the page and the
  way to undo a removal were said only on the flat map.
- **The system's back gesture keeps the seat when a Remove card is open.** It
  gave the seat back.
- On tablets a screen reader reaches the seat card. It was hidden with the map
  behind it.
- **On tablets the side panel's parts stand clear of its edges.** The best-seats
  form, the floors and the cards touched them.
- **Large text in the tablet's side panel.** The checkout button and the
  best-seats button show all their words on two lines. They were cut. Above a
  text size of 1.3 the prices and the tickets scroll together over the button,
  because the tickets had no room left.
- **The 3D venue on a narrow phone** always shows the whole seat, for example
  "Golden Circle · Row B · Seat 4", and keeps its buttons on the screen at a
  large text size. The seat was cut and the last button was pushed off the edge.
- **The buttons under the question for a table's guests or a standing area**
  stand one over the other at a large text size, where a long word broke in the
  middle.
- **Places without a number are no longer called "free entry"** in 17 languages,
  where the words said that the tickets cost nothing. In Italian they read "Posti
  non numerati" (`generalAdmission`).
- **Hungarian speaks to the buyer formally,** in the picker as on the map.
- **Level names are whole in the list of levels.** A long one was cut. The list
  also keeps the text size you give the picker.
- **A pale or a very dark brand colour** still shows which ticket type is chosen,
  which level is on and which button on the map is on. "Remove seat" is readable
  in the dark look.
- **Screen readers read the seat card in order:** the seat, its price and its
  category, then the ticket types and the answers. "Add seat" and "Remove seat"
  are announced as buttons.
- **Map | 3D and the accessibility button are drawn once on tablets,** on the
  map with the other controls. They were in the side panel too. An app that
  hides or replaces the map's controls keeps them in the panel.
- After a whole suite was removed the message says its name, beside "Undo". It
  said that one ticket was removed.

## 0.5.0

**Season and run pickers**

- **`SeatLayerSeasonPicker`** opens a Season: a package of dates sold as the
  same seat for every date. **`SeatLayerRunPicker`** opens a run: a few
  performances sold to one buyer as one hold. Each is the event picker's bar
  (brand mark, name, hold clock, close) over SeatLayer's Season or run page,
  which draws the packages or performances, the map and the cart. They are the
  same pages the iOS, React Native and Flutter SDKs open.
- `onContinue` hands over the hold: your server books it by `operationId`, at
  your prices, then the app calls `markBooked`. Closing a Season with seats
  held asks the buyer to release or keep them, and `onClose` says which
  (`SeatLayerSeasonClose`). Closing a run releases the seats that were not
  handed off.
- `SeatLayerSeasonController` and `SeatLayerRunController` are the headless
  APIs, with the same commands and events as on iOS. `SeatLayerSeasonMapView`
  and `SeatLayerRunMapView` host the pages in a View layout.
- The Season page follows the system between light and dark without a reload.
  A page the system ended opens again on the buyer's last hold after Try
  again.
- The renderer loads only three pinned pages at the map version: `mobile.html`,
  `season.html` and `group.html`.

**The map: 1.2.0 to 1.2.1**

Every page loads at `https://cdn.seatlayer.io/seatlayer-js@1.2.1/`. 1.2.1
changes Season and run pages only.

**Deprecated names stay one more release.** The 0.4.0 forwarders still work in
0.5.0. They are removed in 0.8.0, later than planned.

**A table booked as one**

- **A table booked as one, on the seat card,** says how many guests it takes
  and its name: "Gallery | Guests 4 | Table T2", or "Guests 2–6" where the
  buyer chooses how many. It read "Row T2 | Seat T2". The table's name shows
  with or without a section, and the card's spoken name says the same cells.
  The Remove card over a party table names the party it carries. The words
  are new strings, `SeatLayerPickerStrings.guestsWord` and `tableWord`.

## 0.4.0

Runtime pin 1.2.0, up from 0.71.5. The public API takes the names every
SeatLayer buyer SDK shares, and every number and word the native chrome draws
now comes from one locked design source.

- **The picker reads what a seat actually is.** A seat's accommodations, its
  wheelchair provision, a restricted or obstructed view, a premium seat and the
  organizer's own note arrive with the seat and are modelled as notes in one
  fixed reading order, over the twelve accommodations the runtime reports, on
  `SeatLayerPickerSelectedSeat.seatNotes()`. The picker also reads the
  whole-venue and zoom-ceiling camera facts, per-section accessible counts,
  where a seat is on screen, and the seat-view thumbnail with its distance and
  how the view was produced. An older runtime simply sends none of it.
- **Every ticket is its own line in the cart.** The collapsed run the ticket
  list used to draw hid the seat a buyer was looking for behind a summary they
  then had to open, and a row they cannot act on directly is not a shorter
  list.
- **No section dock bar by default on any width.** The section it named is
  already on the map, under the buyer's thumb. `showDockBar = true` brings it
  back for a host that wants it.
- **The fit control became the whole-venue disc**, at the foot of the map's own
  control column and always live whatever the camera last reported, so a pinch
  can never strand a buyer with no way back to the venue.
  `showZoomToFitControl` is its switch.
- **`SeatLayerPickerStyles.scrimColor`** names the wash drawn over the map
  while a card is up. Unset, it takes the design source's own confirm scrim
  over the theme's background, so the wash stays in step with a rebranded
  picker.
- **The theme's brand mark is a composable slot**, not an image URL the SDK
  decides the shape of: a mark is a wordmark, a painter or a whole row
  depending on the brand.
- **The option and callback surface is the shared one.**
  `SeatLayerPickerOptions` gains `eventName`, `pricing` (per-category and
  per-tier price overrides with the money formatter), `showBookedOverlay`,
  `showDockBar`, `showExtendHoldPrompt`, `seatCardGlass`,
  `persistColorblindPreference` and `manageSystemOverlays`;
  `SeatLayerPickerCallbacks` gains `onBooked`, `onSeatConfidence`,
  `onSectionFocused`, `onSeatSelected`, `onSeatRemoved`, `onSeatViewOpened`,
  `onHoldExpired`, `onAccessExpired`, `onAccessUnavailable`,
  `onSelectedObjectUnavailable`, `onSelectionValidityChanged`,
  `onThemeResolved` and `onContinue`. A host can wire a moment once and not
  again at the release that starts raising it.
- **The controller reaches three newer runtime commands**, each gated on the
  runtime's own command table and a no-op without it: the tapped seat can be
  marked as the candidate (`picker.setSelectionFocus`), native chrome can tell
  the map which rectangles it covers (`picker.setBlockedRegions`), and one seat
  can be brought into the free part of the map (`picker.frameSeat`). It also
  reads the `seat.retap` event, gains `releasePickerOwnedHold`, `emitHaptic`,
  `retry`, `setCartSheetDetent`, the seat-card and seat-lift presentation
  calls, and `supportsAccessNeeds` / `supportsAccessibilityFocus` /
  `supportsSectionAccessCounts` / `supportsSeatViewThumbnail`.
- **The seat card is rebuilt to the anatomy the design source describes.**
  Section, row and seat read as one identity line; the category and price sit
  in a full-bleed band; each accommodation, view restriction and organizer note
  draws its own mark from one shared per-attribute icon set rather than a
  wheelchair for everything. Ink is contrast-checked against the ground it
  actually paints on, the card plays its own haptic cues, the view passport is
  offered only where a host can open it, and no card is raised on a seat nobody
  can take. The card is pinned at the foot of the map and the MAP moves to keep
  the seat clear of it.
- **The clear circle behind the seat card stays on its seat.** With a runtime
  that names `seat-focus-point-v1`, the runtime reports where the card's seat
  is on every camera frame (`picker.focusPoint`, read as
  `SeatLayerPickerStateHolder.focusPoint`) and the circle is drawn there. It
  was placed from the last snapshot plus the card's own pans, so a move the
  page made by itself left the circle where the seat had been, and the card
  asking to remove a seat, whose second tap reports no point, stood over flat
  glass. An older runtime places it as before.
- **The seat card shows the view it is selling.** Where the runtime reports
  authored seat photographs, the card carries the picture full-bleed with the
  ways into it on its own corners and the measured distance to the stage
  printed on it; where it reports none, the card is a row shorter and the 3D
  way in moves into the decision row rather than a placeholder being drawn. The
  bytes come over a buyer-scoped transport of the SDK's own — the reference is
  an event-scoped API path, validated against this event before any request is
  made, cached for the session, shared between cards asking for the same
  picture, and carried by a bearer that is re-minted before it lapses and never
  reaches a URL. Every failure is simply "no photograph".
- **The confirmed ticket flies to the summary that counted it.** A labelled
  chip in the seat's own category colour leaves the card for the cart's total
  line, and the chip itself reports its arrival: the count and total swell on
  the landing, and only then does the map give back the lift it took to keep
  the seat clear. Under reduced motion no chip is made and nothing waits on
  one.
- **The phone map has one anchored control column.** The Map/3D control, the
  floor strip and the test badge each hold their own anchor, the discs are
  drawn from the design tokens, and the whole column crossfades and goes inert
  under a seat card so nothing reflows under a thumb already reaching for it.
  The header, the price rail and the ticket panel are rows of the map's own
  column, so the map begins and ends where they do.
- **The ticket panel is one surface with a footer-only rest.** The checkout
  footer is drawn in both sheet states — a buyer holding seats could not see
  the button that takes their money — the sheet can be dragged between its
  detents, a tap on the venue puts it away, and removing a ticket tells the
  host which seat it was.
- **One toast band says every transient sentence**, including the undo window
  after a removal and the outcome of asking for more time. It sits above the
  seat card rather than across its buttons.
- **The buyer-facing states are designed statements**, not a map full of
  disabled controls: sold out, a completed booking, a lapsed seat session with
  one way back, a closed sale stated in the ticket panel as well as the wide
  panel, and an offer of more time inside the last minute of a hold. Each
  renders nothing at all when its own condition is false.
- **The accessibility sheet is switch rows that apply live**, each row wearing
  its own provision's mark with the number of seats free, a sold-out provision
  going dark rather than disappearing, and the colour choice beside them.
- **The hold countdown is drawn for a host-owned hold too.** The buyer's time
  is running whoever holds the seats; only the offer of more time is withheld
  from a hold the picker cannot mutate.
- **The whole picker is one accessible screen, not a pile of controls.** What a
  seat card, the ticket sheet, the accessibility sheet or a buyer state covers
  is inert to a screen reader while it is up, so a swipe cannot wander into a
  map the buyer cannot act on. The picker declares one reading order — header,
  price rail, map, the map's controls, the dock, prompts, notices, the sheet —
  rather than inheriting whatever order the layout happens to produce. The map
  is named as one region with the actions it offers, instead of inventing a
  control per seat on a canvas that has none. Every control carries a name, the
  seat card is announced as a dialog its answers can be reached from, and
  closing a sheet returns focus to the map rather than to the top of the
  screen. There are exactly two live regions — the toast band and the hold
  countdown — so an announcement is never said twice.
- **Every surface grows with the platform text setting, to its own ceiling.**
  Type scales with the buyer's setting and each surface clamps where it would
  otherwise push its own controls off the screen. Bold text is left to the
  platform rather than being re-implemented, and the reduced-motion setting is
  now read in one place, so a single system switch quiets every animation the
  picker plays.
- **A buyer who came back to a checkout the host is holding can still act.**
  A resumed host-owned hold no longer leaves Continue dead and the cart frozen:
  the picker distinguishes a hold it may mutate from one it may not, and only
  withholds what it genuinely cannot do.
- **A cart card prints the short row word**, so a ticket reads the way the
  venue labels it rather than in the long form.
- **The empty ticket tray keeps its own ceiling** instead of stretching to the
  height a full tray would take.
- **Native chrome that sits over a lowered map still swallows its own taps.**
  The region registry treats a lowered map cover as authoritative, so a control
  standing over the map cannot leak a tap to the seat underneath it.
- **A picker with no host-named locale uses the generated token table** rather
  than falling back to English, so all 37 dictionaries are reachable without
  the host naming one.
- **Tokens, strings and 37 locale dictionaries are generated** from a checked-in
  design source under `Design/`, locked by a four-key SHA-256 file and shared
  with the other SeatLayer buyer SDKs. The generated Kotlin is checked in and
  the release gate re-runs the generators, so a hand-edited constant cannot
  ship.
- **The offline JavaScript fixture is gone.** The SDK vendors no JavaScript: it
  loads the one pinned, immutable hosted runtime page, like every other
  SeatLayer buyer SDK.
- The release gate is split. `checkFast` runs on every push — unit and
  screenshot tests, the design lock, the generators, the public API and raw
  ABI dumps, hygiene and the source-line limit — and `validateRelease` runs on
  a tag. `./gradlew validate` is still both. JitPack is no longer configured;
  Maven Central is the only supported channel.

**The map: 1.2.0**

The picker loads `https://cdn.seatlayer.io/seatlayer-js@1.2.0/mobile.html`.
Wire names are unchanged.

- A command that can place a hold waits at least 45 seconds: `picker.continue`,
  `picker.holdSelection`, `picker.holdGA`, `picker.bestAvailable`,
  `picker.setTableQuantity`, `picker.resumeHold`, `picker.extendHold`, and the
  raw view's `hold`, `holdGA`, `bestAvailable`, `resumeHold` and `extendHold`.
  The map waits up to 40 seconds for the server, so a shorter limit reported a
  hold that worked as failed, and the map kept that hold. Other commands keep
  `commandTimeoutMillis`, 15 seconds by default.
- The map has 45 seconds to report ready (`handshakeTimeoutMillis`, was 30). A
  ready that arrives after the picker gave up is ignored; Try again opens a new
  page.
- In 3D the picker keeps the gestures its Orbit / Move control drives.
- A second tap on a whole or party table in the cart opens the Remove card, as
  it does for a seat. Cancel keeps the table and its guest count; Remove takes
  the whole table out.
- The map reports where the seat a card asks about is on every camera frame
  (`seat-focus-point-v1`, `picker.focusPoint`), so the clear circle behind the
  card stays on its seat (above).
- What else changed on the map is in the
  [changelog](https://docs.seatlayer.io/changelog/).

**Renamed.** The old names are kept as `@Deprecated` forwarders, which
0.5.0, 0.6.0 and 0.7.0 keep too; they are removed in 0.8.0. See
[the 0.3.x migration guide](docs/migration-0.4.md) for the full table.
`SeatLayerPickerOptions.enableVenue3D` becomes `enable3D`; `holdTtlMillis: Int?`
becomes `holdTtl: Duration?`; all sixteen `SeatLayerPickerChromeOptions` flags
take their `showX` names, and a seventeenth, `showZoomToFitControl`, is new; `SeatLayerPickerTheme.onSurface`, `muted` and
`cornerRadius` become `text`, `mutedText` and `radius`;
`SeatLayerPickerMoneyFormatter` becomes `SeatLayerMoneyFormatter`; and eleven
controller methods take their shared names, including `setLimitedViewFilter` →
`setLimitedViewHidden`, `holdGeneralAdmission` → `setGeneralAdmissionQuantity`,
`refreshAvailability` → `refreshAccess` and `rejectHandoff` →
`rejectCheckoutHandoff`. No bridge wire name changed: only the Kotlin names
moved.

**Breaking.** `SeatLayerPickerDenseRun` and
`SeatLayerPickerProjections.denseRuns` are removed with the dense ticket list.
`SeatLayerPickerChromeOptions.dock` and `.fit` no longer control anything: the
dock bar moved to `SeatLayerPickerOptions.showDockBar` and is off by default on
every width, and the fit control's switch is now `showZoomToFitControl`
(`SeatLayerPickerFitControl` remains public for a host-owned layout).
`showOverviewControl`, `showZoomControls`, `showZoomToFitControl` and
`showColorblindControl` read `Boolean?`, where null means "whatever this width
should do". `SeatLayerPickerZoomControls` is replaced by the individual
`SeatLayerPickerZoomInButton` and `SeatLayerPickerZoomOutButton`.
`SeatLayerPickerUndoNotice` remains, for a host that places it itself, but it
draws through the toast card and no longer takes a duration: the undo window is
the design source's own. `SeatLayerPickerToastLayer` is the surface a picker
that does not place parts by hand wants, and it says the undo sentence along
with every other transient one.
`SeatLayerPickerTheme` requires the new field names when constructed
positionally.

## 0.3.5

- Clarifies the Android and Jetpack Compose package names and descriptions on
  Maven Central, with direct links to the Kotlin integration guide.
- Refreshes README setup and customization guidance. Both artifacts keep the
  same runtime and public APIs as 0.3.4.

## 0.3.4

- Adds `io.seatlayer:seatlayer-android-compose`, including the ready-made
  adaptive `SeatLayerPicker`, 25 independent replacement builders, per-part
  styles, themes, localized strings, and a View/XML host.
- Adds the protocol-2 headless picker to `seatlayer-android`: immutable snapshot
  state, a serialized semantic controller, native presentation reducers, and a
  map-only `SeatLayerPickerMapView` for fully custom Compose or View layouts.
- Adds native buyer flows for confirmation and tiers, GA and variable tables,
  best available, dense cart and remove/undo, checkout handoff/rejection, hold
  lapse recovery, floors/sections, accessibility filters, 2D/3D navigation,
  native seat-view chrome, lifecycle reconciliation, and predictive Back.
- Adds source-locked native design tokens and 37 locale dictionaries with
  generated Kotlin verification tasks.
- Moves the native picker to the pinned `seatlayer-js@0.71.5/mobile.html`
  protocol-2 runtime while keeping the existing raw `SeatLayerView` on its
  separate protocol-1 contract.
- Consolidates both surfaces on one hardened renderer host and adds in-memory
  protocol-2 buyer-access renewal without leaking bearer or provider errors.
- Adds credential-free asynchronous Android System WebView engine prewarm,
  honest engine/page/session result fields, load-to-ready trace sections, and a
  release-like cold/warm/prewarmed Macrobenchmark target.
- Adds instrumented Compose accessibility regression coverage for control
  labels, toggle state, and Android 48dp minimum targets.
- Adds ready-widget UI regression coverage for loading, retry,
  empty/sales-closed, venue/floor/section navigation, tiers, GA/tables, cart and
  hold recovery, 3D/panorama chrome, compact/wide layout, RTL, and large text.
- Replaces the generic loading spinner with the established Web-style faint
  venue silhouette and restrained indeterminate progress line, and keeps cart
  chrome absent until the picker is ready.
- Aligns the compact edge-to-edge ticket dock with Flutter/React Native's
  square geometry so renderer pixels cannot appear as dark corner wedges.
- Keeps the renderer session movable across compact/wide adaptive branches,
  preserving live cart state through host-handled rotation and window resize.
- Capability-gates panorama hardware/predictive Back through the additive
  `picker.closeSeatView` command; older runtimes receive no unknown command and
  retain their runtime-owned close control.
- Removes duplicate renderer-authored All floors sentinels, preserves checkout
  priority in short wide windows, and improves status/action contrast and
  large-font confirmation spacing.
- Extends release validation and Maven Central publication to build, lint,
  test, generate POMs, and publish both aligned Android artifacts.
- Adds a dedicated `0.2.x` migration guide and checked-in external coordinate
  consumers for raw Java, raw Kotlin, ready-made Compose, and custom Compose;
  the raw consumer gate also rejects any accidental Compose dependency.
- Keeps the sample generic and runnable across ready/branded/custom Compose,
  ready/custom View, and raw integrations without embedding host credentials.
- Documents native-versus-renderer ownership, every public integration path,
  all 25 replacement parts, controller groups, lifecycle, accessibility, and
  immersive capability gates.

## 0.2.0

- Uses pinned `seatlayer-js@0.66.0/mobile.html` at `https://cdn.seatlayer.io`.
  Buyer access must be minted for that exact allowed origin.
- Separates the hosted runtime version (`0.66.0`) from the retained verified
  fixture version (`0.59.0`) while preserving the old constant as deprecated.
- Adds renewable private buyer access, programmatic selection/category
  controls, exact-count validators, typed validity/access events, and
  fail-closed capability negotiation.
- Locks both bridge messages and top-level navigation to the hosted origin/page.
- Restores the runnable consumer sample and compiles it against the new
  selection-policy API as part of the release validation task.

## 0.1.3

- Updated the vendored buyer runtime to `seatlayer-js@0.59.0` (sha256
  `89bc29fb…`), pulled from the production CDN and byte-verified against the
  published release. Brings the mobile buyer round and the engine fixes that
  reach every surface — section focus frames the section rather than its whole
  zone, the price filter dims section blocks and not only seats, and map type
  is sized for the device.
- Fixed `SEATLAYER_BUNDLED_WEB_VERSION`, which still read `0.30.1` while the
  package actually shipped `0.48.1`. Anything reading that constant for
  diagnostics was being told the wrong runtime. `docs/bridge.md` carried the
  same stale number.

## 0.1.2

- Updated the vendored buyer runtime to `seatlayer-js@0.48.1` (sha256
  `b459b0b6…`) for the current responsive picker, access-token, checkout, and
  duplicate-title behavior.
- Corrected the runtime SDK version constant and installation documentation to
  match the released package.

## 0.1.1

- Re-vendored the buyer bundle at `seatlayer-js@0.35.0` (sha256 `814657ba…`),
  up from 0.30.1.

## 0.1.0 — 2026-07-26

- Initial public preview.
- Native Kotlin `SeatLayerView` and coroutine-based controller.
- Secure, origin-restricted AndroidX WebKit bridge.
- Holds, best available, GA, tiers, floors, view modes, and zoom commands.
- Typed events, structured errors, command correlation, and stale-event guards.
- Vendored SeatLayer Web SDK `0.30.1` and sample Android application.
