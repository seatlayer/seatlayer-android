# Moving from 0.x to 1.0

1.0 is 0.9 without the old names, and with callbacks that say as much as those of
the other SeatLayer SDKs. An app that uses `SeatLayerPicker` with `onCheckout`,
`onClose` and `onError` builds as it is.

**Start from 0.9.0.** Android Studio crosses out every name that is gone in 1.0 and
offers its replacement ("Replace with…"). Once nothing is crossed out, change the
version.

```kotlin
implementation("io.seatlayer:seatlayer-android-compose:1.0.0")
```

## Callbacks

| 0.9 | 1.0 |
| --- | --- |
| `onContinue = { startCheckout() }` | `onContinue = { handoff -> startCheckout(handoff) }` |
| `onAccessExpired = { signInAgain() }` | `onAccessExpired = { event -> if (!event.refreshed) signInAgain() }` |
| `onAccessUnavailable = { reason: String? -> … }` | `onAccessUnavailable = { event -> … event.reason … }` |
| `onSelectedObjectUnavailable = { labels -> … }` | `onSelectedObjectUnavailable = { event -> … event.labels … }` |
| `onSeatViewOpened = { seatId -> … }` | `onSeatViewOpened = { seat -> … seat.id … }` |

- `onContinue` comes only after `onCheckout` has taken the hold without an error. It
  also came when the checkout had failed.
- `onAccessExpired` and `onAccessUnavailable` are the page's own events. In 0.9 they
  were read from the state of the map, and both could come for one refusal.
- `onSeatViewOpened` also comes when the buyer goes to look around in 3D.
- `unavailableSelections` of `SeatLayerPickerStateHolder` has the same event, and
  `accessExpirations` and `accessUnavailability` are new beside it.

## Renewing the buyer's access

`refreshAccess()` of the picker's controller now does what its name says, as in the
other SDKs: it asks your token provider again and tells whether the access is back.
In 0.9 it read again which seats are free. That is `refreshAvailability()`.

```kotlin
// 0.9
controller.refreshAccess()          // read the free seats again

// 1.0
controller.refreshAvailability()    // read the free seats again
val back = controller.refreshAccess() // renew the buyer's access: true or false
```

## Names that are gone

| 0.9 | 1.0 |
| --- | --- |
| `removeCartLine(label)` | `removeObject(label)` |
| `setLimitedViewFilter(enabled)` | `setLimitedViewHidden(enabled)` |
| `setVenue3DNavigationMode(mode)` | `set3DNavigationMode(mode)` |
| `setInteractionEnabled(enabled)` | `setMapInteractionEnabled(enabled)` |
| `holdGeneralAdmission(…)` of the picker | `setGeneralAdmissionQuantity(…)` |
| `rejectHandoff(holdId)` | `rejectCheckoutHandoff(handoff)` |
| `setCartExpanded(expanded)` | `setCartSheetExpanded(expanded)` |
| `dismissActionError()` | `dismissError()` |
| `presentation.pendingSeat` | `presentation.candidateSeat` |
| `options.enableVenue3D`, `options.holdTtlMillis` | `enable3D`, `holdTtl` |
| `chrome.header`, `chrome.priceLegend`, … | `showHeader`, `showPriceRail`, … |
| `theme.onSurface`, `theme.muted`, `theme.cornerRadius` | `text`, `mutedText`, `radius` |
| `SeatLayerPickerMoneyFormatter` | `SeatLayerMoneyFormatter` |
| `SeatLayerPickerMapControls(modifier, layout)` | `SeatLayerPickerMapControls(modifier)` |
| `strings.row`, `strings.seat`, `strings.cart`, … | `rowWord`, `seatWord`, `chooseTickets`, … |

`SeatLayerController`, the controller of `SeatLayerView`, has not changed.

The rules for the words of the ready-made parts, such as `seatLayerCheckoutCtaState`
and `seatLayerPickerAccessTelling`, are not public any more.

## Settings that did nothing

Delete them. The picker looks the same without them.

- `SeatLayerPickerAttribution` and `showAttribution`.
- `compact` of `SeatLayerPickerHeader`, `SeatLayerPickerCartList`,
  `SeatLayerPickerCartSheet` and `SeatLayerConfirmCard`.
- `keepsSlotWhenRetired` of `SeatLayerPickerZoomInButton`.

```kotlin
// 0.9
SeatLayerPickerHeader(onClose, compact = true)
SeatLayerPickerCartSheet(
    compact = true,
    cartList = { SeatLayerPickerCartList(compact = true) },
)

// 1.0
SeatLayerPickerHeader(onClose)
SeatLayerPickerCartSheet()
```
