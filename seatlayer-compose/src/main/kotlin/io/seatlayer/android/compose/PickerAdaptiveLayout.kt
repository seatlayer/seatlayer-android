package io.seatlayer.android.compose

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.seatlayer.android.SeatLayerPickerPhase
import kotlinx.coroutines.launch

@Composable
internal fun androidx.compose.foundation.layout.BoxScope.CompactChrome(
    builders: SeatLayerPickerBuilders,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onTopMeasured: (Int) -> Unit,
    onBottomMeasured: (Int) -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    val snapshot = scope.state.snapshot
    val panorama = scope.state.seatView != null
    val venue3D = snapshot?.map?.isVenue3D == true
    val regularMap = !panorama && !venue3D
    // The dock bar is off unless a host asks for it: the section it names is
    // already on the map, under the buyer's thumb.
    val dockVisible = regularMap &&
        scope.options.showDockBar == true &&
        snapshot?.map?.rung == "seats" &&
        snapshot.map.focusedSectionId != null

    LaunchedEffect(regularMap, scope.state.isReady) {
        if (!regularMap) onTopMeasured(0)
    }
    LaunchedEffect(dockVisible) {
        if (!dockVisible) onBottomMeasured(0)
    }
    // Modality is set HERE, at the parent that owns the map and the chrome
    // standing on it, and never inside a surface: while a decision surface
    // holds the screen, everything painted before it is inert to assistive
    // technology. The card below is deliberately outside this band — it is the
    // surface asking the question.
    val covered = pickerDecisionSurfaceUp()
    val topLine = remember { PickerMapTopLine() }
    Box(
        Modifier
            .matchParentSize()
            .pickerReadingOrder(SeatLayerPickerReadingOrder.MAP_CHROME)
            .pickerHiddenFromAccessibility(covered),
    ) {
        // A tap on the venue is the way an open sheet is put away. The map itself
        // is already inert while the sheet is open, so the tap has to be caught
        // here rather than answered by the renderer.
        if (regularMap && scope.state.presentation.cartExpanded) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(Unit) {
                        detectTapGestures { scope.controller.setCartSheetExpanded(false) }
                    },
            )
        }
        // Only chrome drawn OVER the map is counted here. The header, the price
        // rail and the cart sheet are rows of the same column as the map surface,
        // so the map already begins and ends where they do — measuring them again
        // would frame every section into a band that does not exist.
        if (regularMap) Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .pickerReadingOrder(SeatLayerPickerReadingOrder.MAP_CHROME)
                .onGloballyPositioned {
                    topLine.below = it.size.height
                    onTopMeasured(it.size.height)
                },
            horizontalAlignment = Alignment.End,
        ) {
            if (scope.options.enable3D && scope.options.chrome.showViewModeControl) {
                PickerMapChromeRegion(
                    modifier = Modifier
                        .onSizeChanged { topLine.end = it.width }
                        .padding(
                            end = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp,
                            top = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp,
                        ),
                ) {
                    SeatLayerPickerViewModeControl(compact = true)
                }
            }
            if (
                pickerFloorStripWanted(scope.options.chrome, builders, phone = true) &&
                snapshot?.map?.floors.orEmpty().pickerAuthoredFloors().size > 1
            ) {
                PickerMapChromeRegion(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = SeatLayerSizeTokens.MAP_ANCHOR_GAP.dp),
                ) {
                    SeatLayerPickerPart(
                        SeatLayerPickerPart.FloorStrip,
                        builders[SeatLayerPickerPart.FloorStrip],
                    ) { SeatLayerFloorStrip(compact = true) }
                }
            }
            PickerMapChromeRegion(
                modifier = Modifier
                    .align(Alignment.Start)
                    .padding(
                        start = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp,
                        top = SeatLayerSizeTokens.MAP_ANCHOR_GAP.dp,
                    ),
            ) {
                SeatLayerPickerTestModeIndicator(compact = true)
            }
        }

        if (regularMap) {
            PickerConnectionStatusOnMap(
                line = topLine,
                // The way back to the venue stands at the start of the line.
                startTaken = snapshot?.map?.focusedSection != null &&
                    scope.options.chrome.overviewControlFor(phone = true),
            )
        }

        // The discs step out of the way of a seat card: a column of controls poking
        // out beside the card asking about a seat read as clutter, and none of them
        // may be pressed while it asks. They FADE rather than unmount, so nothing
        // moves under a thumb already reaching for one.
        val cardUp = scope.state.presentation.candidateSeat != null &&
            scope.options.chrome.showConfirmCard
        if (scope.state.isReady && regularMap) {
            PickerMapLevels(
                builders = builders,
                phone = true,
                bottomBand = bottomPadding,
                cardUp = cardUp,
                modifier = Modifier.pickerReadingOrder(SeatLayerPickerReadingOrder.MAP_CHROME),
            )
        }
        if (scope.state.isReady && scope.options.chrome.showMapControls) {
            SeatLayerPickerPart(
                SeatLayerPickerPart.MapControls,
                builders[SeatLayerPickerPart.MapControls],
            ) {
                SeatLayerPickerMapControls(
                    modifier = Modifier
                        .matchParentSize()
                        .pickerReadingOrder(SeatLayerPickerReadingOrder.MAP_CHROME)
                        .pickerFadeUnderCard(cardUp),
                    compact = true,
                    bottomInset = bottomPadding,
                    // The turnkey phone layout draws the Map/3D control on the top
                    // band itself, so the two can never land on top of each other
                    // whatever the translated labels measure.
                    includeViewModeControl = false,
                    accessibilityControl = {
                        SeatLayerPickerPart(
                            SeatLayerPickerPart.AccessibilityFilters,
                            builders[SeatLayerPickerPart.AccessibilityFilters],
                        ) { SeatLayerPickerAccessibilityFilters(compact = true) }
                    },
                )
            }
        }

        if (dockVisible) {
            SeatLayerPickerPart(
                SeatLayerPickerPart.DockBar,
                builders[SeatLayerPickerPart.DockBar],
            ) {
                PickerMapChromeRegion(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .pickerReadingOrder(SeatLayerPickerReadingOrder.DOCK)
                        .onGloballyPositioned { onBottomMeasured(it.size.height) },
                ) { SeatLayerDockBar() }
            }
        }
    }

    // The card is a fixed sheet at the foot of the map, not a centred modal:
    // the MAP moves to keep the seat clear of it. It is mounted for a retap
    // even with no pending add, or the runtime reports the second tap and
    // nothing appears.
    if ((regularMap || venue3D) && scope.options.chrome.showConfirmCard) {
        SeatLayerConfirmCardLayer(
            bottomBand = if (dockVisible) bottomPadding else 0.dp,
            modifier = Modifier.pickerReadingOrder(SeatLayerPickerReadingOrder.PROMPT),
            immersive = venue3D,
        ) { seat, intent, answered, onAnswered ->
            SeatLayerPickerPart(
                SeatLayerPickerPart.ConfirmCard,
                builders[SeatLayerPickerPart.ConfirmCard],
            ) {
                SeatLayerConfirmCardBody(
                    seat = seat,
                    intent = intent,
                    answered = answered,
                    onAnswered = onAnswered,
                    modifier = if (venue3D) Modifier.pickerSceneCardWidth() else Modifier,
                    immersive = venue3D,
                )
            }
        }
    }
}

/**
 * How many discs the phone column carries.
 *
 * Three: the accessibility disc at its head, `+`, and the whole venue. `+`
 * keeps its slot when it retires, so this figure does not move with the camera.
 */
internal fun compactMapControlCount(chrome: SeatLayerPickerChromeOptions): Int =
    (if (chrome.showAccessibilityControl) 1 else 0) +
        (if (chrome.zoomControlsFor(phone = true)) 1 else 0) +
        (if (chrome.zoomToFitControlFor(phone = true)) 1 else 0)

internal fun compactMapControlsRequiredHeight(controlCount: Int): androidx.compose.ui.unit.Dp =
    if (controlCount <= 0) {
        0.dp
    } else {
        (
            controlCount * SeatLayerSizeTokens.MAP_CONTROL_SIZE +
                (controlCount - 1) * SeatLayerSizeTokens.ZOOM_COLUMN_GAP
            ).dp
    }

/** Takes every touch inside, without moving the nodes underneath it. */
internal fun Modifier.pickerSwallowTouches(swallow: Boolean): Modifier =
    if (!swallow) {
        this
    } else {
        this.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial)
                        .changes
                        .forEach(PointerInputChange::consume)
                }
            }
        }
    }

/** Whether the ready-made layout draws the strip of levels. An app's own is drawn on every width. */
internal fun pickerFloorStripWanted(
    chrome: SeatLayerPickerChromeOptions,
    builders: SeatLayerPickerBuilders,
    phone: Boolean,
): Boolean = chrome.floorStripFor(phone) ||
    (chrome.showFloorStrip && builders[SeatLayerPickerPart.FloorStrip] != null)

@Composable
internal fun androidx.compose.foundation.layout.BoxScope.WideMapChrome(
    builders: SeatLayerPickerBuilders,
) {
    val scope = LocalSeatLayerPickerScope.current
    val panorama = scope.state.seatView != null
    val venue3D = scope.state.snapshot?.map?.isVenue3D == true
    val regularMap = !panorama && !venue3D
    if (!regularMap) return

    val topLine = remember { PickerMapTopLine() }
    Box(
        Modifier.align(Alignment.TopStart).onSizeChanged {
            topLine.start = it.width
            topLine.below = it.height
        },
    ) {
        SeatLayerPickerTestModeIndicator(
            modifier = Modifier.padding(
                start = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp,
                top = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp,
            ),
            compact = false,
        )
    }
    PickerConnectionStatusOnMap(line = topLine, maxWidth = CONNECTION_STATUS_WIDE_MAX.dp)
    // The controls leave while a card asks, as on the phone: the card may stand
    // where they are.
    val cardUp = scope.state.presentation.candidateSeat != null &&
        scope.options.chrome.showConfirmCard
    if (scope.state.isReady) {
        PickerMapLevels(builders, phone = false, bottomBand = 0.dp, cardUp = cardUp)
    }
    if (scope.options.chrome.showMapControls && scope.state.isReady) {
        SeatLayerPickerPart(
            SeatLayerPickerPart.MapControls,
            builders[SeatLayerPickerPart.MapControls],
        ) {
            SeatLayerPickerMapControls(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp)
                    .pickerFadeUnderCard(cardUp),
                compact = false,
            )
        }
    }
}

@Composable
internal fun WideSidePanel(
    builders: SeatLayerPickerBuilders,
    modifier: Modifier = Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    val chrome = scope.options.chrome
    val snapshot = scope.state.snapshot
    val confirmed = scope.state.presentation.confirmedCart(snapshot)
    val immersive = scope.state.seatView != null || snapshot?.map?.isVenue3D == true
    // The map's own column of controls has Map | 3D and the accessibility
    // button. The panel has them only where that column is not drawn, or is the
    // app's own.
    val onMap = chrome.showMapControls && builders[SeatLayerPickerPart.MapControls] == null
    val viewModeHere = chrome.showViewModeControl && !onMap
    val accessHere = chrome.showAccessibilityControl &&
        (!onMap || builders[SeatLayerPickerPart.AccessibilityFilters] != null)
    val inset = Modifier.padding(horizontal = SeatLayerSizeTokens.WIDE_PANEL_PAD_X.dp)
    Surface(
        modifier = modifier.fillMaxHeight().width(scope.styles.panelWidth),
        color = scope.theme.surface,
        contentColor = scope.theme.text,
        shadowElevation = 8.dp,
    ) {
        BoxWithConstraints {
            val prioritiseCart = confirmed.items.isNotEmpty() && maxHeight < 520.dp
            val choosing = !immersive && !prioritiseCart
            Column {
                if (!immersive && scope.options.enable3D && viewModeHere) {
                    SeatLayerPickerViewModeControl(
                        Modifier.align(Alignment.CenterHorizontally).padding(10.dp),
                    )
                }
                if (choosing && chrome.showPriceRail) {
                    if (snapshot?.categories.orEmpty().any { !it.notForSale }) {
                        PickerPanelHeading(
                            words = scope.strings.ticketPrices,
                            above = SeatLayerSizeTokens.WIDE_PANEL_HEADING_PAD_TOP,
                        )
                    }
                    SeatLayerPickerPart(
                        SeatLayerPickerPart.Legend,
                        builders[SeatLayerPickerPart.Legend],
                    ) { SeatLayerPriceLegend(compact = false) }
                }
                if (choosing && pickerFloorStripWanted(chrome, builders, phone = false) &&
                    snapshot?.map?.floors.orEmpty().pickerAuthoredFloors().size > 1
                ) {
                    SeatLayerPickerPart(
                        SeatLayerPickerPart.FloorStrip,
                        builders[SeatLayerPickerPart.FloorStrip],
                    ) { SeatLayerFloorStrip(inset.padding(top = SeatLayerSizeTokens.WIDE_PANEL_GAP.dp), compact = false) }
                }
                if (choosing) {
                    SeatLayerPickerPart(
                        SeatLayerPickerPart.SectionNavigator,
                        builders[SeatLayerPickerPart.SectionNavigator],
                    ) {
                        SeatLayerPickerSectionNavigator(
                            // Its rows have a padding of their own.
                            Modifier.weight(1f).padding(horizontal = PANEL_ROWS_INSET.dp),
                        )
                    }
                } else if (immersive) {
                    Spacer(Modifier.weight(1f))
                }
                if (choosing && accessHere) {
                    SeatLayerPickerPart(
                        SeatLayerPickerPart.AccessibilityFilters,
                        builders[SeatLayerPickerPart.AccessibilityFilters],
                    ) { SeatLayerPickerAccessibilityFilters(inset) }
                }
                PickerPanelHeading(
                    words = scope.strings.yourSeats,
                    above = SeatLayerSizeTokens.WIDE_PANEL_SEATS_HEADING_PAD_TOP,
                )
                if (!immersive && scope.options.enableBestAvailable && confirmed.items.isEmpty()) {
                    SeatLayerPickerPart(
                        SeatLayerPickerPart.BestAvailable,
                        builders[SeatLayerPickerPart.BestAvailable],
                    ) { SeatLayerBestSeatsForm(inset.padding(bottom = SeatLayerSizeTokens.WIDE_PANEL_GAP.dp)) }
                }
                SeatLayerPickerLineNote(inset.padding(bottom = SeatLayerSizeTokens.WIDE_PANEL_GAP.dp))
                if (confirmed.items.isNotEmpty()) {
                    SeatLayerPickerPart(
                        SeatLayerPickerPart.CartList,
                        builders[SeatLayerPickerPart.CartList],
                    ) {
                        SeatLayerPickerCartList(
                            // The last card stands clear of the foot under it.
                            inset
                                .padding(bottom = SeatLayerSizeTokens.WIDE_PANEL_GAP.dp)
                                .then(
                                    if (prioritiseCart) {
                                        Modifier.weight(1f)
                                    } else {
                                        Modifier.heightIn(max = 280.dp)
                                    },
                                ),
                        )
                    }
                }
                SeatLayerPickerSalesClosedStatement(inset)
                SeatLayerPickerPart(
                    SeatLayerPickerPart.CheckoutBar,
                    builders[SeatLayerPickerPart.CheckoutBar],
                ) { SeatLayerPickerCheckoutBar() }
            }
        }
    }
}

/** What a part of the panel is about, over it. */
@Composable
private fun PickerPanelHeading(words: String, above: Float) {
    Text(
        text = words,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = SeatLayerSizeTokens.WIDE_PANEL_PAD_X.dp,
                end = SeatLayerSizeTokens.WIDE_PANEL_PAD_X.dp,
                top = above.dp,
                bottom = SeatLayerSizeTokens.WIDE_PANEL_HEADING_PAD_BOTTOM.dp,
            )
            .semantics { heading() },
        color = LocalSeatLayerPickerScope.current.theme.mutedText,
        fontSize = SeatLayerSizeTokens.WIDE_PANEL_HEADING_FONT_SIZE.sp,
        fontWeight = FontWeight.Bold,
    )
}

/** What the panel's inset is more than the padding of the section rows. */
private const val PANEL_ROWS_INSET = SeatLayerSizeTokens.WIDE_PANEL_PAD_X - 12f

@Composable
internal fun PickerHeader(
    builders: SeatLayerPickerBuilders,
    onClose: () -> Unit,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    compact: Boolean = false,
) {
    val scope = LocalSeatLayerPickerScope.current
    if (!scope.options.chrome.showHeader) return
    SeatLayerPickerPart(
        SeatLayerPickerPart.Header,
        builders[SeatLayerPickerPart.Header],
    ) {
        SeatLayerPickerHeader(
            onClose = {
                coroutineScope.launch { scope.controller.close { onClose() } }
            },
            holdContent = {
                if (scope.options.chrome.showHoldPill) {
                    SeatLayerPickerPart(
                        SeatLayerPickerPart.HoldCountdown,
                        builders[SeatLayerPickerPart.HoldCountdown],
                    ) { SeatLayerPickerHoldCountdown() }
                }
            },
            compact = compact,
        )
    }
}

@Composable
internal fun PickerCart(
    builders: SeatLayerPickerBuilders,
    compact: Boolean = false,
) {
    SeatLayerPickerPart(
        SeatLayerPickerPart.CartSheet,
        builders[SeatLayerPickerPart.CartSheet],
    ) {
        SeatLayerPickerCartSheet(
            cartList = {
                SeatLayerPickerPart(
                    SeatLayerPickerPart.CartList,
                    builders[SeatLayerPickerPart.CartList],
                ) { SeatLayerPickerCartList(compact = compact) }
            },
            bestAvailable = {
                SeatLayerPickerPart(
                    SeatLayerPickerPart.BestAvailable,
                    builders[SeatLayerPickerPart.BestAvailable],
                ) { SeatLayerBestSeatsForm() }
            },
            checkoutBar = { onFindBestSeats ->
                SeatLayerPickerPart(
                    SeatLayerPickerPart.CheckoutBar,
                    builders[SeatLayerPickerPart.CheckoutBar],
                ) { SeatLayerBookButton(onFindBestSeats = onFindBestSeats) }
            },
            compact = compact,
        )
    }
}

@Composable
internal fun androidx.compose.foundation.layout.BoxScope.CommonOverlays(
    builders: SeatLayerPickerBuilders,
    wide: Boolean,
    compact: Boolean,
    bottomPadding: androidx.compose.ui.unit.Dp,
    framing: Boolean = false,
    onRetry: () -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    val panorama = scope.state.seatView != null
    val venue3D = scope.state.snapshot?.map?.isVenue3D == true
    val immersive = panorama || venue3D
    val sceneFoot = remember { PickerSceneFoot() }
    // The overlays are grouped by the rung they are READ at, in the order they
    // are PAINTED. A stack's paint order is not a reading order, and a group
    // with some ordered members falls back to geometry for the rest — so every
    // surface over the map joins one of these bands.
    Box(
        Modifier
            .matchParentSize()
            .pickerReadingOrder(SeatLayerPickerReadingOrder.MAP_CHROME)
            .pickerHiddenFromAccessibility(pickerDecisionSurfaceUp()),
    ) {
        // The way back to the flat map stands in the corner the flat map has it.
        val switchHere = venue3D && !panorama && scope.options.enable3D &&
            scope.options.chrome.showViewModeControl
        sceneFoot.top = if (switchHere) {
            (SeatLayerSizeTokens.MAP_CONTROL_SIZE + SeatLayerSizeTokens.MAP_ANCHOR_GAP).dp
        } else {
            0.dp
        }
        if (switchHere) {
            PickerMapChromeRegion(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp),
            ) { SeatLayerPickerViewModeControl(compact = true) }
        }
        CompositionLocalProvider(LocalPickerSceneFoot provides sceneFoot) {
            SeatLayerPickerPart(
                SeatLayerPickerPart.Venue3D,
                builders[SeatLayerPickerPart.Venue3D],
            ) { SeatLayerVenue3D() }
            SeatLayerPickerPart(
                SeatLayerPickerPart.SeatViewChrome,
                builders[SeatLayerPickerPart.SeatViewChrome],
            ) { SeatLayerSeatViewChrome() }
        }
        SeatLayerSelectionFlight(wide = wide, bottomPadding = bottomPadding)
    }
    Box(
        Modifier
            .matchParentSize()
            .pickerReadingOrder(SeatLayerPickerReadingOrder.PROMPT),
    ) {
        SeatLayerPickerPart(
            SeatLayerPickerPart.GeneralAdmissionPrompt,
            builders[SeatLayerPickerPart.GeneralAdmissionPrompt],
        ) { SeatLayerPickerGeneralAdmissionPrompt() }
        SeatLayerPickerPart(
            SeatLayerPickerPart.TablePrompt,
            builders[SeatLayerPickerPart.TablePrompt],
        ) { SeatLayerPickerTablePrompt() }
    }

    val toasts = rememberSeatLayerPickerToastQueue()
    Box(
        Modifier
            .matchParentSize()
            .pickerReadingOrder(SeatLayerPickerReadingOrder.NOTICE),
    ) {
        // The sheet's own foot carries the lapse notice and the inline action
        // error. They are only raised over the map where there is no foot to
        // hold them, or a buyer with no ticket panel would never be told.
        if (!scope.options.chrome.showTicketPanel) Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(end = if (wide) scope.styles.panelWidth else 0.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SeatLayerPickerPart(
                SeatLayerPickerPart.HoldLapse,
                builders[SeatLayerPickerPart.HoldLapse],
            ) { SeatLayerHoldLapseNotice(Modifier.width(360.dp)) }
            SeatLayerPickerPart(
                SeatLayerPickerPart.ActionError,
                builders[SeatLayerPickerPart.ActionError],
            ) { SeatLayerPickerActionError(Modifier.width(360.dp)) }
        }
        // ONE surface owns transient speech. The toast band is it, so anything
        // that would otherwise announce for itself — the extend-hold card among
        // them — says its sentence through this same queue. A press inside the
        // 3D venue or the view from a seat is answered there too, above the
        // controls that stand at the foot of it.
        val cardUp = !panorama &&
            scope.state.presentation.candidateSeat != null &&
            (!venue3D || scope.options.chrome.showConfirmCard)
        SeatLayerPickerToastLayer(
            modifier = Modifier.align(Alignment.BottomCenter),
            bottomInset = if (cardUp) {
                bottomPadding
            } else {
                pickerNoticeInset(bottomPadding, sceneFoot.height, panorama)
            },
            lifted = cardUp,
            queue = toasts,
        )
    }

    if (!wide && !immersive && (!compact || !scope.options.chrome.showTicketPanel)) {
        Box(
            Modifier
                .matchParentSize()
                .pickerReadingOrder(SeatLayerPickerReadingOrder.MAP_CHROME),
        ) {
            SeatLayerPickerAttribution(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = 8.dp,
                        bottom = bottomPadding + SeatLayerSizeTokens.FOOT_MIN_INSET.dp,
                    ),
                compact = compact,
            )
        }
    }

    // Every map-level state, in the order one may cover another. Each renders
    // nothing when its own condition is false.
    Box(
        Modifier
            .matchParentSize()
            .pickerReadingOrder(SeatLayerPickerReadingOrder.NOTICE),
    ) {
        if (!immersive) {
            SeatLayerPickerSoldOutOverlay()
            if (scope.options.resolvedExtendHoldPrompt(wide)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            start = 14.dp,
                            end = 14.dp,
                            bottom = bottomPadding + 70.dp,
                        ),
                ) {
                    SeatLayerPickerExtendHoldPrompt(
                        onAnnounce = { answer ->
                            answer.announcement?.let {
                                toasts.show(SeatLayerPickerToast(message = it))
                            }
                        },
                    )
                }
            }
        }
        SeatLayerPickerAccessPanel()
        SeatLayerPickerBookedOverlay()

        when (scope.state.phase) {
            SeatLayerPickerPhase.Idle,
            SeatLayerPickerPhase.Loading,
            -> SeatLayerPickerPart(
                SeatLayerPickerPart.Loading,
                builders[SeatLayerPickerPart.Loading],
            ) { SeatLayerPickerLoadingView() }
            is SeatLayerPickerPhase.Failed -> SeatLayerPickerPart(
                SeatLayerPickerPart.Error,
                builders[SeatLayerPickerPart.Error],
            ) { SeatLayerPickerErrorView(onRetry) }
            // Ready, but the runtime has not been told what the chrome covers
            // yet: revealing the map now shows it at one framing and then
            // re-fits it in front of the buyer.
            is SeatLayerPickerPhase.Ready -> if (framing) {
                SeatLayerPickerPart(
                    SeatLayerPickerPart.Loading,
                    builders[SeatLayerPickerPart.Loading],
                ) { SeatLayerPickerLoadingView() }
            } else if (pickerProvenEmpty()) {
                SeatLayerPickerPart(
                    SeatLayerPickerPart.Empty,
                    builders[SeatLayerPickerPart.Empty],
                ) { SeatLayerPickerEmptyView() }
            }
            SeatLayerPickerPhase.Destroyed -> Unit
        }
    }
}
