package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.seatlayer.android.SeatLayerPickerPhase

/** Whether this part stands in the ready-made layout's wide composition. */
internal val LocalPickerWideLayout: ProvidableCompositionLocal<Boolean> =
    compositionLocalOf { false }

/**
 * The side panel of the wide layout: the prices, the levels, the buyer's seats
 * and, always, the foot with the total and the checkout button.
 */
@Composable
internal fun WideSidePanel(
    builders: SeatLayerPickerBuilders,
    modifier: Modifier = Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    val state = scope.state
    // Until the first snapshot the panel holds the shape it is about to have.
    val waiting = state.snapshot == null &&
        (state.phase == SeatLayerPickerPhase.Idle || state.phase == SeatLayerPickerPhase.Loading)
    Surface(
        modifier = modifier
            .fillMaxHeight()
            .width(scope.styles.panelWidth)
            .pickerPanelEdge(scope.theme.divider),
        color = scope.theme.surface,
        contentColor = scope.theme.text,
    ) {
        if (waiting) PickerPanelLoading() else PickerPanelParts(builders)
    }
}

@Composable
private fun PickerPanelParts(builders: SeatLayerPickerBuilders) {
    val scope = LocalSeatLayerPickerScope.current
    val snapshot = scope.state.snapshot
    val holdsTickets = scope.state.presentation.confirmedCart(snapshot).items.isNotEmpty()
    val inset = Modifier.padding(horizontal = SeatLayerSizeTokens.WIDE_PANEL_PAD_X.dp)
    BoxWithConstraints {
        // A panel this low has room for the tickets or for the ways to choose
        // more, not for both.
        val ticketsOnly = holdsTickets && maxHeight < LOW_PANEL
        Column(Modifier.fillMaxSize()) {
            PickerPanelBody(
                holdsTickets = holdsTickets,
                modifier = Modifier.weight(1f),
                above = {
                    SeatLayerPickerOfferBanner(
                        inset.padding(top = SeatLayerSizeTokens.WIDE_PANEL_PAD_X.dp),
                    )
                    if (!ticketsOnly) PickerPanelChoices(builders)
                    if (holdsTickets || !pickerSaysSalesClosed()) {
                        PickerPanelHeading(
                            words = scope.strings.yourSeats,
                            above = SeatLayerSizeTokens.WIDE_PANEL_SEATS_HEADING_PAD_TOP,
                        )
                    }
                    // The empty cart's way to seats: a ticket takes its place.
                    if (!holdsTickets && scope.options.enableBestAvailable) {
                        SeatLayerPickerPart(
                            SeatLayerPickerPart.BestAvailable,
                            builders[SeatLayerPickerPart.BestAvailable],
                        ) { SeatLayerBestSeatsForm(inset.padding(top = SeatLayerSizeTokens.WIDE_PANEL_GAP.dp)) }
                    }
                },
            ) {
                SeatLayerPickerLineNote(inset.padding(top = SeatLayerSizeTokens.WIDE_PANEL_GAP.dp))
                if (holdsTickets) {
                    SeatLayerPickerPart(
                        SeatLayerPickerPart.CartList,
                        builders[SeatLayerPickerPart.CartList],
                    ) {
                        SeatLayerPickerCartList(
                            // As far from what stands over them as the cards
                            // are from each other, and clear of the foot.
                            inset.padding(
                                top = SeatLayerSizeTokens.CART_CARD_GAP.dp,
                                bottom = SeatLayerSizeTokens.WIDE_PANEL_GAP.dp,
                            ),
                            changesGuests = scope.options.seatCardIsReadyMade(builders),
                        )
                    }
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

/** The prices, the levels, and what an app or a screen reader needs beside them. */
@Composable
private fun ColumnScope.PickerPanelChoices(builders: SeatLayerPickerBuilders) {
    val scope = LocalSeatLayerPickerScope.current
    // The view from a seat fills the map: there is nothing to filter in it.
    if (scope.state.seatView != null) return
    val chrome = scope.options.chrome
    val snapshot = scope.state.snapshot
    val flatMap = snapshot?.map?.isVenue3D != true
    // A 3D view that names its places has the level button for them, and its
    // seats can be filtered as on the map.
    val inScene = snapshot?.map?.scenePlaces != null
    val inset = Modifier.padding(horizontal = SeatLayerSizeTokens.WIDE_PANEL_PAD_X.dp)
    // The map's own column of controls has Map | 3D and the accessibility
    // button, or what the app draws for it. The panel has them only where that
    // column is not drawn, or is the app's own.
    val onMap = chrome.showMapControls && builders[SeatLayerPickerPart.MapControls] == null
    if (flatMap && chrome.showViewModeControl && !onMap && (scope.options.enable3D || scope.hasViews)) {
        SeatLayerPickerViewModeControl(
            Modifier.align(Alignment.CenterHorizontally).padding(10.dp),
        )
    }
    if (chrome.showPriceRail) {
        val forSale = snapshot?.categories.orEmpty().filterNot { it.notForSale }
        if (forSale.isNotEmpty()) {
            PickerPanelHeading(
                words = if (pickerAllFree(forSale)) {
                    scope.strings.seatCategories
                } else {
                    scope.strings.ticketPrices
                },
                above = SeatLayerSizeTokens.WIDE_PANEL_HEADING_PAD_TOP,
            )
        }
        SeatLayerPickerPart(
            SeatLayerPickerPart.Legend,
            builders[SeatLayerPickerPart.Legend],
        ) { PickerPriceList() }
    }
    if (!inScene && pickerFloorStripWanted(chrome, builders, phone = false) &&
        snapshot?.map.levelsToChoose.size > 1
    ) {
        SeatLayerPickerPart(
            SeatLayerPickerPart.FloorStrip,
            builders[SeatLayerPickerPart.FloorStrip],
        ) { SeatLayerFloorStrip(inset.padding(top = SeatLayerSizeTokens.WIDE_PANEL_GAP.dp), compact = false) }
    }
    if (chrome.showSectionNavigator ||
        builders[SeatLayerPickerPart.SectionNavigator] != null ||
        pickerScreenReaderOn()
    ) {
        // It scrolls by itself, so it is given a height wherever it stands.
        Box(Modifier.heightIn(max = SECTIONS_MAX_HEIGHT)) {
            SeatLayerPickerPart(
                SeatLayerPickerPart.SectionNavigator,
                builders[SeatLayerPickerPart.SectionNavigator],
            ) {
                // Its rows have a padding of their own.
                SeatLayerPickerSectionNavigator(Modifier.padding(horizontal = SECTION_ROWS_INSET))
            }
        }
    }
    if ((flatMap || inScene) && chrome.showAccessibilityControl && !onMap) {
        SeatLayerPickerPart(
            SeatLayerPickerPart.AccessibilityFilters,
            builders[SeatLayerPickerPart.AccessibilityFilters],
        ) { SeatLayerPickerAccessibilityFilters(inset.padding(top = SeatLayerSizeTokens.WIDE_PANEL_GAP.dp)) }
    }
}

/**
 * What stands over the foot. The tickets scroll in the height that [above]
 * leaves them. Where that is too little, as at a large text size, everything
 * scrolls as one list: a ticket that cannot be seen cannot be given back.
 */
@Composable
private fun PickerPanelBody(
    holdsTickets: Boolean,
    modifier: Modifier,
    above: @Composable ColumnScope.() -> Unit,
    tickets: @Composable () -> Unit,
) {
    var aboveHeight by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val room = constraints.maxHeight - aboveHeight
        val needed = if (holdsTickets) with(density) { TICKETS_LEAST_HEIGHT.roundToPx() } else 1
        val oneList = density.fontScale > SeatLayerTypeTokens.SCALE_CLAMP_RAIL || room < needed
        val whole = rememberScrollState()
        val own = rememberScrollState()
        Column(
            if (oneList) {
                Modifier.fillMaxWidth().verticalScroll(whole)
            } else {
                Modifier.fillMaxSize()
            },
        ) {
            Column(
                Modifier.fillMaxWidth().onSizeChanged { aboveHeight = it.height },
                content = above,
            )
            Column(
                if (oneList) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(own)
                },
            ) { tickets() }
        }
    }
}

/** What a part of the panel is about, over it. */
@Composable
internal fun PickerPanelHeading(words: String, above: Float) {
    val scope = LocalSeatLayerPickerScope.current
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
        color = scope.theme.mutedText,
        fontSize = SeatLayerSizeTokens.WIDE_PANEL_HEADING_FONT_SIZE.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = scope.theme.fontFamily,
        lineHeight = HEADING_LINE_HEIGHT.em,
    )
}

/** A hairline where the panel meets the map: its start edge, which mirrors with it. */
private fun Modifier.pickerPanelEdge(color: Color): Modifier = drawWithContent {
    drawContent()
    val line = 1.dp.toPx()
    drawRect(
        color = color,
        topLeft = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - line else 0f, 0f),
        size = Size(line, size.height),
    )
}

private const val HEADING_LINE_HEIGHT = 1.2f

/** What the panel's inset is more than the padding of the section rows. */
private val SECTION_ROWS_INSET: Dp = (SeatLayerSizeTokens.WIDE_PANEL_PAD_X - 12f).dp

/** The most of the panel its list of sections takes, as much as its list of prices. */
private val SECTIONS_MAX_HEIGHT: Dp = SeatLayerSizeTokens.WIDE_PRICE_LIST_MAX_HEIGHT.dp

/** Two tickets, the least that reads as a list. */
private val TICKETS_LEAST_HEIGHT: Dp =
    (SeatLayerSizeTokens.CART_CARD_MIN_HEIGHT + SeatLayerSizeTokens.CART_CARD_GAP).dp * 2

/** A window as low as a phone held sideways. */
private val LOW_PANEL: Dp = 520.dp
