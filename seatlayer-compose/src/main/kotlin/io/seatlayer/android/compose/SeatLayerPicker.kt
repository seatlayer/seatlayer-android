package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import io.seatlayer.android.ReadyInfo
import io.seatlayer.android.SeatLayerChartLoad
import io.seatlayer.android.SeatLayerConfiguration
import io.seatlayer.android.SeatLayerException
import io.seatlayer.android.SeatLayerPickerCheckoutHandoff
import io.seatlayer.android.SeatLayerPickerHold
import io.seatlayer.android.SeatLayerPickerMapCorner
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.SeatLayerPickerStateHolder
import io.seatlayer.android.SeatLayerPickerThemeMode
import io.seatlayer.android.SeatLayerPickerViewportInsets

/** Complete ready-made native picker, composed exclusively from public parts. */
@Composable
public fun SeatLayerPicker(
    configuration: SeatLayerConfiguration,
    modifier: Modifier = Modifier,
    themeMode: SeatLayerPickerThemeMode = SeatLayerPickerThemeMode.Auto,
    theme: SeatLayerPickerTheme? = null,
    strings: SeatLayerPickerStrings = pickerDefaultStrings(),
    options: SeatLayerPickerOptions = SeatLayerPickerOptions(),
    styles: SeatLayerPickerStyles = SeatLayerPickerStyles(),
    moneyFormatter: SeatLayerMoneyFormatter = SeatLayerMoneyFormatter.localized(),
    builders: SeatLayerPickerBuilders = SeatLayerPickerBuilders(),
    stateHolder: SeatLayerPickerStateHolder = rememberSeatLayerPickerStateHolder(
        configuration,
        options,
    ),
    onCheckout: suspend (SeatLayerPickerCheckoutHandoff) -> Unit = {},
    onError: (SeatLayerException) -> Unit = {},
    onReady: (ReadyInfo) -> Unit = {},
    onSnapshot: (SeatLayerPickerSnapshot) -> Unit = {},
    onSelectionChanged: (List<SeatLayerPickerSelectedSeat>) -> Unit = {},
    onHoldChanged: (SeatLayerPickerHold) -> Unit = {},
    onClose: () -> Unit,
    onChartLoad: (SeatLayerChartLoad) -> Unit = {},
) {
    val callbacks = remember(
        onCheckout,
        onError,
        onReady,
        onChartLoad,
        onSnapshot,
        onSelectionChanged,
        onHoldChanged,
        onClose,
    ) {
        SeatLayerPickerCallbacks(
            onCheckout = onCheckout,
            onClose = onClose,
            onError = onError,
            onReady = onReady,
            onChartLoad = onChartLoad,
            onSnapshot = onSnapshot,
            onSelectionChanged = onSelectionChanged,
            onHoldChanged = onHoldChanged,
        )
    }
    SeatLayerPickerScope(
        configuration = configuration,
        options = options,
        stateHolder = stateHolder,
        themeMode = themeMode,
        theme = theme,
        strings = strings,
        styles = styles,
        moneyFormatter = moneyFormatter,
        callbacks = callbacks,
    ) {
        SeatLayerReadyMadePicker(modifier = modifier, builders = builders)
    }
}

@Composable
internal fun SeatLayerPickerScope.SeatLayerReadyMadePicker(
    modifier: Modifier,
    builders: SeatLayerPickerBuilders,
) {
    // Read when the page opens, which the map below starts.
    SideEffect {
        stateHolder.layoutAsksForSuites = options.suiteRequestsFor(readyMadeLayout = true)
    }
    var topChromePixels by remember { mutableIntStateOf(0) }
    var rightChromePixels by remember { mutableIntStateOf(0) }
    var bottomChromePixels by remember { mutableIntStateOf(0) }
    var corner by remember { mutableStateOf<SeatLayerPickerMapCorner?>(null) }
    var lastInsets by remember(controller) {
        mutableStateOf<SeatLayerPickerViewportInsets?>(null)
    }
    // One map for as long as the picker stands: other builders do not open it anew.
    val currentBuilders by rememberUpdatedState(builders)
    val movableMap = remember {
        movableContentOf<Modifier, PickerVenueInsets?> { mapModifier, venueInsets ->
            SeatLayerPickerPart(
                part = SeatLayerPickerPart.Map,
                builder = currentBuilders[SeatLayerPickerPart.Map],
            ) {
                PickerMapSurface(
                    modifier = mapModifier,
                    reloadKey = Unit,
                    // A loading picture of the host's own stays over the page.
                    showVenueWhileLoading = currentBuilders[SeatLayerPickerPart.Loading] == null,
                    venueInsets = venueInsets,
                )
            }
        }
    }
    val density = LocalDensity.current.density
    val blockedRegions = rememberPickerBlockedRegions()
    // False until the first viewport-inset report lands with the picker ready.
    // The first snapshot arrives before the runtime has been told what the
    // native chrome covers, and a map revealed on that snapshot alone is shown
    // at one framing and re-fitted in the next — which reads as the screen
    // loading twice.
    var mapFramed by remember(controller) { mutableStateOf(false) }

    SeatLayerPickerLifecycle()
    SeatLayerPickerBackHandler()
    SeatLayerPickerHapticEffects()

    val immersiveInspection = state.seatView != null ||
        state.snapshot?.map?.isVenue3D == true
    val panorama = state.seatView != null
    val interactionBlocked = state.presentation.cartExpanded ||
        (!immersiveInspection &&
            (state.presentation.candidateSeat != null ||
                state.presentation.activePrompt != null))
    LaunchedEffect(interactionBlocked, state.isReady) {
        if (state.isReady) {
            performAction { controller.setMapInteractionEnabled(!interactionBlocked) }
        }
    }

    LaunchedEffect(
        topChromePixels,
        rightChromePixels,
        bottomChromePixels,
        corner,
        density,
        state.isReady,
        controller.supportsViewportInsets,
    ) {
        if (!state.isReady) {
            // The next page is told anew, also where nothing covers its map: it
            // keeps the venue's blocks over the map until it has heard.
            lastInsets = null
            mapFramed = false
            return@LaunchedEffect
        }
        if (!controller.supportsViewportInsets) return@LaunchedEffect
        withFrameNanos { }
        val next = SeatLayerPickerViewportInsets(
            top = topChromePixels / density.toDouble(),
            right = rightChromePixels / density.toDouble(),
            bottom = bottomChromePixels / density.toDouble(),
            corner = corner,
        )
        if (next != lastInsets) {
            performAction { controller.setViewportInsets(next) }
            lastInsets = next
        }
        mapFramed = true
    }

    // A runtime that never answers must not be able to hang the picker on a
    // loading screen, so the wait is bounded.
    LaunchedEffect(state.isReady, controller) {
        if (!state.isReady) return@LaunchedEffect
        kotlinx.coroutines.delay(PICKER_MAP_FRAMING_GRACE_MS)
        mapFramed = true
    }

    // One predicate, read once, for the whole screen: while a surface is
    // holding it, everything painted before that surface is inert to assistive
    // technology. The toast band, the prompts and the cart stay audible —
    // they are the answer, the question and what the seat is added to.
    val covered = pickerDecisionSurfaceUp()
    val suiteForm = rememberPickerSuiteForm(this)
    val still = pickerStandsStill(suiteForm.open)
    val stage = remember { PickerMapStage() }
    val sceneFoot = remember { PickerSceneFoot() }

    CompositionLocalProvider(
        LocalPickerBlockedRegions provides blockedRegions,
        LocalPickerPresses provides remember(controller) { PickerPresses() },
        LocalPickerMapReader provides remember(controller) { PickerMapReader() },
        LocalPickerSuiteForm provides suiteForm,
        LocalPickerBuilders provides builders,
        LocalPickerSceneFoot provides sceneFoot,
    ) {
    BoxWithConstraints(
        modifier = modifier
            .pickerStillSize(still)
            .fillMaxSize()
            .background(theme.background)
            .pickerFootOf(stage) { pickerSafeDrawing(still) },
    ) {
        val wide = pickerLayoutIsWide(
            mode = options.layout,
            width = maxWidth.value,
            breakpoint = styles.wideBreakpoint.value,
            shortestSide = LocalConfiguration.current.smallestScreenWidthDp,
        )
        // A phone held sideways.
        val low = !wide && maxWidth > maxHeight
        // An app's own controls stand where the app puts them.
        val columnCorner = if (wide || builders[SeatLayerPickerPart.MapControls] != null) {
            null
        } else {
            compactMapCorner(options.chrome, LocalLayoutDirection.current)
        }
        if (wide) {
            val coroutineScope = rememberCoroutineScope()
            CompositionLocalProvider(LocalPickerWideLayout provides true) {
            Column(Modifier.fillMaxSize().pickerReadingOrderGroup()) {
                if (!panorama) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .pickerReadingOrder(SeatLayerPickerReadingOrder.HEADER)
                            .pickerHiddenFromAccessibility(covered),
                    ) {
                        PickerHeader(
                            builders = builders,
                            onClose = callbacks.onClose,
                            coroutineScope = coroutineScope,
                            compact = false,
                        )
                    }
                }
                Row(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pickerReadingOrder(SeatLayerPickerReadingOrder.MAP),
                ) {
                    Box(Modifier.weight(1f).fillMaxHeight().pickerReadingOrderGroup()) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .pickerReadingOrder(SeatLayerPickerReadingOrder.MAP)
                                .pickerHiddenFromAccessibility(covered),
                        ) {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .pickerLeavesSuiteOnPress()
                                    .pickerVenueMapRegion()
                                    .pickerMapFocusReturn(covered),
                            ) {
                                movableMap(Modifier.fillMaxSize(), null)
                            }
                            WideMapChrome(builders)
                        }
                        PickerMapOverlays(builders, wide = true, sceneFoot = sceneFoot)
                        // Outside the band above, which is inert while the card asks.
                        WideCards(
                            builders = builders,
                            stage = stage,
                            modifier = Modifier
                                .pickerReadingOrder(SeatLayerPickerReadingOrder.PROMPT),
                        )
                        PickerMapNotices(
                            builders = builders,
                            wide = true,
                            bottomPadding = 0.dp,
                            cardBand = stage.band(0.dp),
                            sceneFoot = sceneFoot,
                            framing = state.isReady && !mapFramed,
                        )
                    }
                    WideSidePanel(
                        builders = builders,
                        modifier = Modifier
                            .pickerReadingOrder(SeatLayerPickerReadingOrder.SHEET),
                    )
                }
            }
            }
        } else {
            val coroutineScope = rememberCoroutineScope()
            Column(Modifier.fillMaxSize().pickerReadingOrderGroup()) {
                if (!panorama) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .pickerReadingOrder(SeatLayerPickerReadingOrder.HEADER)
                            .pickerHiddenFromAccessibility(covered),
                    ) {
                        PickerHeader(
                            builders = builders,
                            onClose = callbacks.onClose,
                            coroutineScope = coroutineScope,
                            compact = true,
                        )
                    }
                }
                if (options.chrome.showPriceRail && state.isReady && mapFramed) {
                    // The header, the price rail and the sheet are ROWS OF ONE
                    // COLUMN with the map: the map surface begins and ends at
                    // their edges, so nothing reads through the rail and the
                    // rail is not part of the band the runtime frames inside.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .pickerReadingOrder(SeatLayerPickerReadingOrder.RAIL)
                            .pickerHiddenFromAccessibility(covered),
                    ) {
                        SeatLayerPickerPart(
                            SeatLayerPickerPart.Legend,
                            builders[SeatLayerPickerPart.Legend],
                        ) { SeatLayerPriceLegend(compact = true) }
                    }
                }
                val topInset = (topChromePixels / density).dp
                val bottomInset = (bottomChromePixels / density).dp
                PickerMapOverCart(
                    stage = stage,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    map = {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .pickerReadingOrder(SeatLayerPickerReadingOrder.MAP),
                        ) {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .pickerReadingOrder(SeatLayerPickerReadingOrder.MAP)
                                    .pickerLeavesSuiteOnPress()
                                    .pickerVenueMapRegion()
                                    .pickerMapFocusReturn(covered)
                                    .pickerHiddenFromAccessibility(covered),
                            ) {
                                movableMap(
                                    Modifier.fillMaxSize(),
                                    pickerVenueInsets(options, columnCorner, low),
                                )
                            }
                            CompactChrome(
                                builders = builders,
                                low = low,
                                bottomPadding = bottomInset,
                                onTopMeasured = { topChromePixels = it },
                                onBottomMeasured = { bottomChromePixels = it },
                            )
                            PickerMapOverlays(builders, wide = false, sceneFoot = sceneFoot)
                        }
                    },
                    cart = {
                        if (
                            options.chrome.showTicketPanel &&
                            state.isReady &&
                            !pickerProvenEmpty()
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .pickerReadingOrder(SeatLayerPickerReadingOrder.SHEET)
                                    // A card stands over it, and it waits for the answer.
                                    .pickerHiddenFromAccessibility(cardOverMap && !panorama),
                            ) {
                                PickerCart(builders, compact = true)
                            }
                        }
                    },
                    over = { CompactCards(builders, stage, topInset, bottomInset) },
                    notices = {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .pickerReadingOrder(SeatLayerPickerReadingOrder.NOTICE),
                        ) {
                            PickerMapNotices(
                                builders = builders,
                                wide = false,
                                bottomPadding = bottomInset,
                                cardBand = stage.band(topInset),
                                sceneFoot = sceneFoot,
                                framing = state.isReady && !mapFramed,
                            )
                        }
                    },
                )
            }
        }

        SideEffect { corner = columnCorner }
        LaunchedEffect(wide) {
            if (wide) {
                topChromePixels = 0
                rightChromePixels = 0
                bottomChromePixels = 0
            } else {
                rightChromePixels = 0
            }
        }

    }
    }
}

/**
 * How long the loading surface waits for the runtime to say it has framed the
 * map inside the native chrome.
 */
internal const val PICKER_MAP_FRAMING_GRACE_MS: Long = 700
