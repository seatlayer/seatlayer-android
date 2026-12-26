package io.seatlayer.android.compose

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import io.seatlayer.android.SeatLayerPickerMapCorner
import io.seatlayer.android.SeatLayerPickerPhase
import kotlinx.coroutines.launch

@Composable
internal fun BoxScope.CompactChrome(
    builders: SeatLayerPickerBuilders,
    low: Boolean,
    bottomPadding: Dp,
    onTopMeasured: (Int) -> Unit,
    onBottomMeasured: (Int) -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    val snapshot = scope.state.snapshot
    val panorama = scope.state.seatView != null
    val venue3D = snapshot?.map?.isVenue3D == true
    val regularMap = !panorama && !venue3D
    val isList = snapshot?.map?.isList == true
    // The 3D view names its places: the map's own buttons stand over it.
    val inScene = !panorama && snapshot?.map?.scenePlaces != null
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
    val chrome = scope.options.chrome
    // The way back to the venue, on the phone only where an app asks for it.
    val backOnTop = chrome.overviewControlFor(phone = true) &&
        snapshot?.map?.focusedSection != null
    val switchUp = chrome.showViewModeControl && (scope.options.enable3D || scope.hasViews)
    val stripUp = pickerFloorStripWanted(chrome, builders, phone = true) &&
        snapshot?.map.levelsToChoose.size > 1
    // A phone held sideways has a wide and low map: what stands at its top stands in the
    // corners, beside the venue. Only the strip of levels goes across, and the list, which
    // has the whole width, starts under them.
    val inCorners = low && !stripUp && !isList
    // What stands there keeps its size from the map to the list, and so is not measured anew.
    LaunchedEffect(inCorners) {
        if (regularMap) onTopMeasured(if (inCorners) 0 else topLine.below)
    }
    val density = LocalDensity.current
    val edge = with(density) { SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp.roundToPx() }
    // What a piece [width] wide takes of the line, with the map's margin beside it.
    fun taken(width: Int): Int = if (width > 0) width + edge else 0
    // The column of discs stays under what stands on its side of the map's top.
    val ceiling = max(
        if (switchUp && scope.hasViews) {
            PICKER_UNDER_VIEW_MODE
        } else {
            0.dp
        },
        if (regularMap && stripUp) {
            with(density) { topLine.below.toDp() } + SeatLayerSizeTokens.ZOOM_COLUMN_GAP.dp
        } else {
            0.dp
        },
    )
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
                    onTopMeasured(if (inCorners) 0 else it.size.height)
                },
            horizontalAlignment = Alignment.End,
        ) {
            // The test chip shares the map's top line with the Map/3D control, and
            // goes under it where the way back to the venue stands at its start.
            Box(Modifier.fillMaxWidth()) {
                if (!backOnTop) {
                    PickerMapChromeRegion(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .pickerClearOfSwitch(topLine)
                            .padding(
                                start = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp,
                                top = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp,
                            )
                            .onSizeChanged { topLine.start = taken(it.width) },
                    ) {
                        SeatLayerPickerTestModeIndicator(compact = true)
                    }
                }
                if (switchUp) {
                    PickerMapChromeRegion(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(
                                end = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp,
                                top = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp,
                            )
                            .onSizeChanged { topLine.end = taken(it.width) },
                    ) {
                        SeatLayerPickerViewModeControl(compact = true)
                    }
                }
            }
            if (stripUp) {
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
            if (backOnTop) {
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
        }

        if (regularMap) {
            PickerConnectionStatusOnMap(
                line = topLine,
                // The way back to the venue stands at the start of the line.
                startTaken = backOnTop,
            )
        }

        // The discs step out of the way of a seat card: a column of controls poking
        // out beside the card asking about a seat read as clutter, and none of them
        // may be pressed while it asks. They FADE rather than unmount, so nothing
        // moves under a thumb already reaching for one.
        val cardUp = scope.cardOverMap
        if (scope.state.isReady && (regularMap || inScene)) {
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
                // It fills the map itself, so that it keeps its places in a
                // wrapper of the app's own too.
                Box(
                    Modifier
                        .fillMaxSize()
                        .pickerReadingOrder(SeatLayerPickerReadingOrder.MAP_CHROME)
                        .pickerFadeUnderCard(cardUp),
                ) {
                    PickerCornerControls(
                        edgeInset = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp,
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
                        ceiling = ceiling,
                    )
                }
            }
        }

        if (dockVisible) {
            SeatLayerPickerPart(
                SeatLayerPickerPart.DockBar,
                builders[SeatLayerPickerPart.DockBar],
            ) {
                // In a box as large as the map, a wrapper of the app's own leaves
                // it at the foot.
                Box(Modifier.fillMaxSize()) {
                    PickerMapChromeRegion(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .pickerReadingOrder(SeatLayerPickerReadingOrder.DOCK)
                            .onGloballyPositioned { onBottomMeasured(it.size.height) },
                    ) { SeatLayerDockBar() }
                }
            }
        }
    }
}

/**
 * The cards of the phone, on the foot of the screen.
 *
 * It is the MAP that moves, to keep the seat clear of its card. The seat's card is
 * composed also while nothing asks: a second press on a seat in the cart raises it as
 * well.
 */
@Composable
internal fun CompactCards(
    builders: SeatLayerPickerBuilders,
    stage: PickerMapStage,
    topInset: Dp,
    bottomInset: Dp,
) {
    val place = PickerCardPlace(
        stage = stage,
        docked = true,
        topInset = topInset,
        bottomInset = bottomInset,
    )
    Box(Modifier.fillMaxSize().pickerReadingOrder(SeatLayerPickerReadingOrder.PROMPT)) {
        PickerSeatCardLayer(place, SeatLayerPickerPart.ConfirmCard, builders)
        PickerSuiteRequestLayer(place, builders)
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

internal fun compactMapControlsRequiredHeight(controlCount: Int): Dp =
    if (controlCount <= 0) {
        0.dp
    } else {
        (
            controlCount * SeatLayerSizeTokens.MAP_CONTROL_SIZE +
                (controlCount - 1) * SeatLayerSizeTokens.ZOOM_COLUMN_GAP
            ).dp
    }

/** The same for the column over a 3D scene, on either width. */
internal fun pickerSceneColumnHeight(
    chrome: SeatLayerPickerChromeOptions,
    wide: Boolean,
): Dp {
    if (!wide) return compactMapControlsRequiredHeight(compactMapControlCount(chrome))
    val count = listOf(
        chrome.zoomToFitControlFor(phone = false),
        chrome.showViewModeControl,
        chrome.colorblindControlFor(phone = false),
        chrome.showAccessibilityControl,
    ).count { it } + if (chrome.zoomControlsFor(phone = false)) 2 else 0
    return if (count == 0) {
        0.dp
    } else {
        (count * SeatLayerSizeTokens.MAP_CONTROL_SIZE).dp + PICKER_RAIL_GAP * (count - 1)
    }
}

/**
 * What the phone's column covers, from the map's bottom right corner, with the
 * air a venue keeps from it. Null where the app has turned all its discs off.
 * Read from right to left the column stands in the other corner, so only its
 * height counts.
 */
internal fun compactMapCorner(
    chrome: SeatLayerPickerChromeOptions,
    direction: LayoutDirection,
): SeatLayerPickerMapCorner? {
    val discs = compactMapControlCount(chrome)
    if (!chrome.showMapControls || discs == 0) return null
    val edge = SeatLayerSizeTokens.MAP_ANCHOR_INSET + PICKER_VENUE_AIR
    val across = edge + SeatLayerSizeTokens.MAP_CONTROL_SIZE
    return SeatLayerPickerMapCorner(
        width = if (direction == LayoutDirection.Ltr) across.toDouble() else 0.0,
        height = edge + compactMapControlsRequiredHeight(discs).value.toDouble(),
    )
}

/** The least room between a venue and the column, as on the web. */
private const val PICKER_VENUE_AIR = 8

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
internal fun BoxScope.WideMapChrome(
    builders: SeatLayerPickerBuilders,
    onListInsets: (top: Int, foot: Int) -> Unit = { _, _ -> },
) {
    val scope = LocalSeatLayerPickerScope.current
    val panorama = scope.state.seatView != null
    val venue3D = scope.state.snapshot?.map?.isVenue3D == true
    val regularMap = !panorama && !venue3D
    // The 3D view names its places: the map's own buttons stand over it.
    val inScene = !panorama && scope.state.snapshot?.map?.scenePlaces != null
    val topLine = remember { PickerMapTopLine() }
    var railHeight by remember { mutableIntStateOf(0) }
    PickerWideListInsets(
        isList = regularMap && scope.state.snapshot?.map?.isList == true,
        top = topLine.below,
        foot = railHeight,
        onMeasured = onListInsets,
    )
    if (!regularMap && !inScene) return

    if (regularMap) {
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
    }
    // The controls leave while a card asks, as on the phone: the card may stand
    // where they are.
    val cardUp = scope.cardOverMap
    if (scope.state.isReady) {
        PickerMapLevels(builders, phone = false, bottomBand = 0.dp, cardUp = cardUp)
    }
    if (scope.options.chrome.showMapControls && scope.state.isReady) {
        SeatLayerPickerPart(
            SeatLayerPickerPart.MapControls,
            builders[SeatLayerPickerPart.MapControls],
        ) {
            // In a box as large as the map, a wrapper of the app's own leaves the
            // rail in its corner.
            Box(Modifier.fillMaxSize()) {
                PickerRailControls(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .onSizeChanged { railHeight = it.height }
                        .padding(
                            end = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp,
                            bottom = SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp,
                        )
                        .pickerFadeUnderCard(cardUp),
                    accessibilityControl = {
                        SeatLayerPickerPart(
                            SeatLayerPickerPart.AccessibilityFilters,
                            builders[SeatLayerPickerPart.AccessibilityFilters],
                        ) { SeatLayerPickerAccessibilityFilters(compact = true) }
                    },
                    // The scene has its own button for that in the corner over the rail.
                    dragModes = false,
                )
            }
        }
    }
}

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

/** What stands over the map on every width: the controls of a scene, and the prompts. */
@Composable
internal fun BoxScope.PickerMapOverlays(
    builders: SeatLayerPickerBuilders,
    wide: Boolean,
    sceneFoot: PickerSceneFoot,
) {
    val scope = LocalSeatLayerPickerScope.current
    val panorama = scope.state.seatView != null
    val venue3D = scope.state.snapshot?.map?.isVenue3D == true
    // The map's own column stands over the scene, so the scene leaves its row of
    // zoom buttons out. On a wide map the column has the way back to the map too.
    val sceneColumn = !panorama && scope.options.chrome.showMapControls &&
        scope.state.snapshot?.map?.scenePlaces != null
    val switchInColumn = sceneColumn && wide && builders[SeatLayerPickerPart.MapControls] == null
    val sceneLine = remember { PickerMapTopLine() }
    val sceneEdge = with(LocalDensity.current) { SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp.roundToPx() }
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
            scope.options.chrome.showViewModeControl && !switchInColumn
        sceneFoot.top = if (switchHere) {
            (SeatLayerSizeTokens.MAP_CONTROL_SIZE + SeatLayerSizeTokens.MAP_ANCHOR_GAP).dp
        } else {
            0.dp
        }
        sceneFoot.column = if (sceneColumn) {
            pickerSceneColumnHeight(scope.options.chrome, wide) +
                SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp
        } else {
            0.dp
        }
        if (switchHere) {
            PickerMapChromeRegion(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(SeatLayerSizeTokens.MAP_ANCHOR_INSET.dp)
                    .onSizeChanged { sceneLine.end = it.width + sceneEdge },
            ) { SeatLayerPickerViewModeControl(compact = true) }
        } else {
            sceneLine.end = 0
        }
        if (venue3D && !panorama) PickerSceneTruths(sceneLine, wide)
        SeatLayerPickerPart(
            SeatLayerPickerPart.Venue3D,
            builders[SeatLayerPickerPart.Venue3D],
        ) { SeatLayerVenue3D(Modifier, showSceneControls = !sceneColumn) }
        SeatLayerPickerPart(
            SeatLayerPickerPart.SeatViewChrome,
            builders[SeatLayerPickerPart.SeatViewChrome],
        ) { SeatLayerSeatViewChrome() }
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
}

/**
 * What the picker says over the map: messages, and the states that cover it. It stands
 * above a card, for a message is the reply to the press that opened the card.
 */
@Composable
internal fun BoxScope.PickerMapNotices(
    builders: SeatLayerPickerBuilders,
    wide: Boolean,
    bottomPadding: Dp,
    cardBand: Dp,
    sceneFoot: PickerSceneFoot,
    framing: Boolean,
) {
    val scope = LocalSeatLayerPickerScope.current
    val panorama = scope.state.seatView != null
    val venue3D = scope.state.snapshot?.map?.isVenue3D == true
    val immersive = panorama || venue3D
    SeatLayerSelectionFlight(wide = wide, bottomPadding = bottomPadding)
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
            PickerHoldLapsePart(Modifier.width(360.dp))
            PickerActionErrorPart(Modifier.width(360.dp))
        }
        // ONE surface owns transient speech. The toast band is it, so anything
        // that would otherwise announce for itself — the extend-hold card among
        // them — says its sentence through this same queue. A press inside the
        // 3D venue or the view from a seat is answered there too, above the
        // controls that stand at the foot of it.
        val cardUp = !panorama && (
            scope.cardOverMap || (!venue3D && scope.state.presentation.candidateSeat != null)
            )
        // On a phone a message is as wide as the map, so it stands over the level button.
        val levels = if (wide || panorama) null else pickerLevelButtonFoot(
            map = scope.state.snapshot?.map,
            chrome = scope.options.chrome,
            ownStrip = builders[SeatLayerPickerPart.FloorStrip] != null,
            phone = true,
        )
        val levelsBand = levels?.let { bottomPadding + it + SeatLayerSizeTokens.LEVEL_BUTTON_HEIGHT.dp } ?: 0.dp
        PickerToastLayer(
            modifier = Modifier.align(Alignment.BottomCenter),
            bottomInset = if (cardUp) {
                max(bottomPadding, cardBand)
            } else {
                max(levelsBand, pickerNoticeInset(bottomPadding, sceneFoot.height, panorama))
            },
            lifted = false,
            queue = toasts,
            builder = builders[SeatLayerPickerPart.Toast],
        )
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
        if (scope.state.pickerAccessUnavailable()) {
            SeatLayerPickerPart(
                SeatLayerPickerPart.AccessPanel,
                builders[SeatLayerPickerPart.AccessPanel],
            ) { SeatLayerPickerAccessPanel() }
        }
        PickerBookedOverlay(builder = builders[SeatLayerPickerPart.BookedOverlay])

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
            ) { SeatLayerPickerErrorView(onRetry = scope.controller::retry) }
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
