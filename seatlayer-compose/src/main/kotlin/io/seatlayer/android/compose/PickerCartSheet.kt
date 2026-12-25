package io.seatlayer.android.compose

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.seatlayer.android.SeatLayerPickerSheetDetent
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The picker's ticket panel: one surface, in two states.
 *
 * **Collapsed, the sheet is one row** — a circle that opens the list, what the
 * cart holds and what it comes to, and the button. The cards wait behind the
 * circle. A list that
 * unrolled itself every time a seat was added read as a panel the buyer had not
 * opened, so the cart region's height at rest is zero and an add leaves the
 * sheet exactly as it was.
 *
 * There is no peek bar, no second summary and no `From <price>` line. One cart
 * said twice is two things to keep in step, and they drift.
 */
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod")
public fun SeatLayerPickerCartSheet(
    modifier: Modifier = Modifier,
    style: SeatLayerPickerPartStyle? = null,
    cartList: @Composable () -> Unit = { SeatLayerPickerCartList() },
    bestAvailable: @Composable () -> Unit = { SeatLayerBestSeatsForm() },
    checkoutBar: @Composable (onFindBestSeats: () -> Unit) -> Unit = { find ->
        SeatLayerBookButton(onFindBestSeats = find)
    },
    /** Retained for source compatibility: there is one sheet on every width. */
    @Suppress("UNUSED_PARAMETER") compact: Boolean = false,
) {
    val scope = LocalSeatLayerPickerScope.current
    val resolvedStyle = style ?: scope.styles[SeatLayerPickerPart.CartSheet]
    val presentation = scope.state.presentation
    val snapshot = scope.state.snapshot
    val confirmed = presentation.confirmedCart(snapshot)
    val hasTickets = confirmed.items.isNotEmpty()
    val confirming = scope.cartWaitsForCard()
    val reducedMotion = pickerReducedMotion()
    val density = LocalDensity.current.density
    val screenHeight = LocalConfiguration.current.screenHeightDp.toFloat()
    val coroutineScope = rememberCoroutineScope()

    var footHeight by remember { mutableFloatStateOf(0f) }
    var offerNatural by remember { mutableFloatStateOf(0f) }
    var cartNatural by remember { mutableFloatStateOf(0f) }
    var extrasNatural by remember { mutableFloatStateOf(0f) }
    var bodyValue by remember { mutableFloatStateOf(0f) }
    var rest by remember { mutableStateOf(PickerSheetRest.Peek) }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    val detents = pickerSheetDetents(
        screenHeight = screenHeight,
        footHeight = footHeight,
        cartNatural = cartNatural,
        extrasNatural = extrasNatural,
        hasTickets = hasTickets,
        offerNatural = offerNatural,
    )
    // The finger, not the last published answer, decides whether the sheet reads
    // as open: a surface halfway up under a thumb is not shut.
    val open = rest != PickerSheetRest.Peek || bodyValue > PickerSheetDetents.EPSILON

    fun settleTo(target: PickerSheetRest, velocity: Float) {
        rest = target
        scope.controller.setCartSheetDetent(
            if (target == PickerSheetRest.Peek) {
                SeatLayerPickerSheetDetent.Collapsed
            } else {
                SeatLayerPickerSheetDetent.Open
            },
        )
        settleJob?.cancel()
        settleJob = coroutineScope.launch {
            animate(
                initialValue = bodyValue,
                targetValue = detents.heightOf(target),
                initialVelocity = velocity,
                animationSpec = pickerSheetSettleSpec(reducedMotion),
            ) { value, _ -> bodyValue = value }
            bodyValue = detents.heightOf(target)
        }
    }

    fun showList(shown: Boolean) {
        settleTo(if (shown) PickerSheetRest.Content else PickerSheetRest.Peek, 0f)
        scope.controller.setCartSheetExpanded(shown)
    }

    // The host — or the back gesture — asking for a state the sheet is not in.
    // An echo of the sheet's own answer is ignored, or every opening tap would
    // stutter as the answer came back.
    LaunchedEffect(presentation.cartExpanded, detents) {
        val wantsOpen = presentation.cartExpanded
        if (wantsOpen && rest == PickerSheetRest.Peek) {
            settleTo(PickerSheetRest.Content, 0f)
        } else if (!wantsOpen && rest != PickerSheetRest.Peek) {
            settleTo(PickerSheetRest.Peek, 0f)
        } else if (settleJob?.isActive != true) {
            bodyValue = detents.heightOf(rest)
        }
    }
    // A card is the only question on the screen while it is up.
    LaunchedEffect(confirming) {
        if (confirming && presentation.cartExpanded) scope.controller.setCartSheetExpanded(false)
    }

    val belowPeek = min(bodyValue, 0f)
    val shape = RoundedCornerShape(
        topStart = resolvedStyle.cornerRadius ?: scope.styles.sheetRadius,
        topEnd = resolvedStyle.cornerRadius ?: scope.styles.sheetRadius,
    )
    val ground = resolvedStyle.containerColor ?: scope.theme.background
    val hairline = scope.theme.divider

    var dragStart by remember { mutableStateOf(PickerSheetRest.Peek) }
    var raw by remember { mutableFloatStateOf(0f) }
    var travel by remember { mutableFloatStateOf(0f) }
    val dragState = rememberDraggableState { deltaPixels ->
        val delta = -deltaPixels / density
        raw += delta
        travel += delta
        bodyValue = pickerRubberBand(raw, 0f, detents.top)
    }

    // The sheet scrolls, so it carries the higher ceiling; the peek row
    // inside it keeps its own, lower one.
    SeatLayerPickerTypeClamp(SeatLayerTypeTokens.SCALE_CLAMP_SHEET) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .offset { IntOffset(0, (-belowPeek * density).roundToInt()) },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ground, shape)
                    .drawBehind {
                        drawLine(
                            color = hairline,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = 1f,
                        )
                    }
                    .draggable(
                        state = dragState,
                        orientation = Orientation.Vertical,
                        onDragStarted = {
                            settleJob?.cancel()
                            dragStart = rest
                            raw = bodyValue
                            travel = 0f
                        },
                        onDragStopped = { velocityPixels ->
                            val velocity = -velocityPixels / density
                            settleTo(
                                detents.settleWithFloor(bodyValue, velocity, dragStart, travel),
                                velocity,
                            )
                        },
                    ),
            ) {
                PickerCartRegion(
                    height = bodyValue.coerceAtLeast(0f),
                    open = open,
                    hasTickets = hasTickets,
                    cartList = cartList,
                    bestAvailable = bestAvailable,
                    onOfferMeasured = { offerNatural = it },
                    onCartMeasured = { cartNatural = it },
                    onExtrasMeasured = { extrasNatural = it },
                )
                PickerCartBarFoot(
                    showHairline = open && hasTickets,
                    open = open,
                    // A seat card is the only question until it is answered.
                    asking = confirming,
                    // The sheet answers its own controls itself and then publishes
                    // the answer, rather than waiting to be told what it just did.
                    onToggle = { showList(!open) },
                    modifier = Modifier.onGloballyPositioned { footHeight = it.size.height / density },
                ) { checkoutBar { showList(true) } }
            }
        }
    }
}

/**
 * The two ceilings and the open height, from one measurement.
 *
 * Every height here is the CART REGION's height above the collapsed block, so
 * the collapsed detent is zero rather than a number to keep in step with the
 * foot it would otherwise have to predict.
 */
internal fun pickerSheetDetents(
    screenHeight: Float,
    footHeight: Float,
    cartNatural: Float,
    extrasNatural: Float,
    hasTickets: Boolean,
    offerNatural: Float = 0f,
): PickerSheetDetents {
    val fraction = if (hasTickets) {
        SeatLayerSizeTokens.SHEET_MAX_HEIGHT_FRACTION
    } else {
        SeatLayerSizeTokens.EMPTY_TRAY_MAX_HEIGHT_FRACTION
    }
    val ceiling = if (hasTickets) {
        SeatLayerSizeTokens.SHEET_MAX_HEIGHT
    } else {
        SeatLayerSizeTokens.EMPTY_TRAY_MAX_HEIGHT
    }
    val maxSheet = min(screenHeight * fraction, ceiling)
    val maxBody = (maxSheet - footHeight).coerceIn(0f, screenHeight)
    // Its padding is part of what the list may take, then the region scrolls.
    val tray = if (cartNatural > 0f) {
        SeatLayerSizeTokens.CART_TRAY_PAD_TOP + CartSheetLiterals.LIST_PAD_BOTTOM
    } else {
        0f
    }
    val openNatural = offerNatural +
        min(cartNatural + tray, CartSheetLiterals.LIST_MAX_HEIGHT) + extrasNatural
    val fullCeiling =
        (screenHeight * SeatLayerSizeTokens.SHEET_FULL_HEIGHT_FRACTION - footHeight)
            .coerceIn(0f, screenHeight)
    return PickerSheetDetents(
        content = min(openNatural, maxBody).coerceIn(0f, maxBody),
        full = min(openNatural, fullCeiling).coerceAtLeast(0f),
    )
}

/**
 * The scrolling window the cards live in.
 *
 * The offer's banner and the extras stay laid out while the sheet is shut —
 * offstage, not unmounted — so the sheet always knows how tall it would open to
 * and opens straight to it rather than springing to a guess and correcting.
 */
@Composable
private fun PickerCartRegion(
    height: Float,
    open: Boolean,
    hasTickets: Boolean,
    cartList: @Composable () -> Unit,
    bestAvailable: @Composable () -> Unit,
    onOfferMeasured: (Float) -> Unit,
    onCartMeasured: (Float) -> Unit,
    onExtrasMeasured: (Float) -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    val density = LocalDensity.current.density
    val scrollState = rememberScrollState()
    LaunchedEffect(hasTickets) { if (!hasTickets) onCartMeasured(0f) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height.dp)
            .clipToBounds()
            .verticalScroll(scrollState),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (open) 1f else 0f)
                    .onGloballyPositioned { onOfferMeasured(it.size.height / density) },
            ) {
                SeatLayerPickerOfferBanner(
                    Modifier.padding(
                        start = SeatLayerSizeTokens.CART_TRAY_PAD_X.dp,
                        end = SeatLayerSizeTokens.CART_TRAY_PAD_X.dp,
                        top = SeatLayerSizeTokens.CART_TRAY_PAD_TOP.dp,
                        // The tickets keep their own distance; the form has none.
                        bottom = if (hasTickets) 0.dp else SeatLayerSizeTokens.CART_TRAY_PAD_TOP.dp,
                    ),
                )
            }
            if (hasTickets) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = SeatLayerSizeTokens.CART_TRAY_PAD_X.dp,
                            end = SeatLayerSizeTokens.CART_TRAY_PAD_X.dp,
                            top = SeatLayerSizeTokens.CART_TRAY_PAD_TOP.dp,
                            bottom = CartSheetLiterals.LIST_PAD_BOTTOM.dp,
                        ),
                ) {
                    // The cap is on the CARDS, not on the tray around them: the
                    // gutters are chrome, and counting them into the cap is what
                    // turns "three cards and a sliver" into two and a half.
                    Box(
                        modifier = Modifier.onGloballyPositioned {
                            onCartMeasured(it.size.height / density)
                        },
                    ) { cartList() }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = SeatLayerSizeTokens.CART_TRAY_PAD_X.dp,
                        end = SeatLayerSizeTokens.CART_TRAY_PAD_X.dp,
                        bottom = SeatLayerSizeTokens.CART_TRAY_PAD_BOTTOM.dp,
                    )
                    .alpha(if (open) 1f else 0f)
                    .onGloballyPositioned { onExtrasMeasured(it.size.height / density) },
            ) {
                Column(Modifier.fillMaxWidth()) {
                    // A closed sale is stated where the buyer is looking for a
                    // way to pay, not only in the wide panel: the phone's foot
                    // holds a button that can do nothing, and the sentence
                    // above it is why.
                    SeatLayerPickerSalesClosedStatement()
                    if (!hasTickets) {
                        // An empty tray says how a seat gets into it. Spoken
                        // only: the form under it is the visible answer, and a
                        // sentence printed above it would say twice what the
                        // button already says once.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics {
                                    contentDescription = scope.strings.emptyTrayHint
                                },
                        ) { bestAvailable() }
                    }
                }
            }
        }
    }
}

/**
 * Numbers the design source keeps as file-local constants.
 *
 * Reported as a tokens.json gap. A constant invented here would be a design
 * decision the design source never took.
 */
internal object CartSheetLiterals {
    /** The open list: three cards and a good part of the fourth. */
    const val LIST_MAX_HEIGHT = 240f

    /** The last card stands as clear of the foot as the first of the map. */
    const val LIST_PAD_BOTTOM = 10f
    const val SEAT_LINE_FONT_SIZE = 12f
    const val SEAT_LINE_WEIGHT = 600
    const val SEAT_LINE_PAD_TOP = 3f
    const val COUNT_GAP = 6f
    const val SWELL_SCALE = 0.3f
    const val SWELL_PEAK = 0.45f
}
