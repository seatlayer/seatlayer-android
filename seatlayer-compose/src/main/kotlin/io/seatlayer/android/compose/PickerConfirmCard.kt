package io.seatlayer.android.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerCategoryTier
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.seatNotes
import kotlinx.coroutines.launch

/**
 * The phone's one-seat decision surface.
 *
 * A buyer who has just tapped a seat is answering one question — this seat,
 * this price, yes or no — so the card is read top to bottom as that question:
 * where the seat is and what it costs, what is special about it, and then the
 * answers in one row.
 *
 * The seat is named in one sentence after a dot in its category's colour, the
 * colour it is painted on the map. Where its ticket types each have a price,
 * those rows say the prices and the first line says none, unless the rows have to
 * scroll: then the line has the price of the type that is chosen.
 *
 * The same card asks the opposite question about a seat already in the cart
 * ([SeatLayerPickerCardIntent.Remove]), raised by a second tap on it. Same box,
 * same identity, same price; only the primary answer changes, and Cancel keeps
 * the seat rather than dropping it. Two surfaces for one gesture would be a
 * second thing to learn for no gain.
 *
 * On an event that sells whole suites, a seat of one stands for all of it: the
 * card names the suite, says its one price and offers no ticket type.
 */
@Composable
public fun SeatLayerConfirmCard(
    modifier: Modifier = Modifier,
    style: SeatLayerPickerPartStyle? = null,
    compact: Boolean = false,
) {
    SeatCard(modifier, style, wide = false)
}

@Composable
private fun SeatCard(modifier: Modifier, style: SeatLayerPickerPartStyle?, wide: Boolean) {
    val scope = LocalSeatLayerPickerScope.current
    val answers = rememberSeatCardAnswers()
    val seat = scope.state.presentation.candidateSeat ?: return
    val intent = scope.state.presentation.cardIntent
    SeatLayerConfirmCardBody(
        seat = seat,
        intent = intent,
        modifier = modifier,
        style = style,
        immersive = false,
        wide = wide,
        answered = false,
        onAnswered = { answers.give(scope, it, intent) },
    )
}

/** Wide-layout form of the same confirmation state and commands. */
@Composable
public fun SeatLayerPickerSeatConfirmation(
    modifier: Modifier = Modifier,
    style: SeatLayerPickerPartStyle? = null,
) {
    val scope = LocalSeatLayerPickerScope.current
    SeatCard(
        modifier = modifier,
        style = style ?: scope.styles[SeatLayerPickerPart.SeatConfirmation],
        wide = true,
    )
}

/**
 * The card over one named seat.
 *
 * [onAnswered] is given the seat with the ticket type chosen here.
 *
 * [answered] is the card's own latch rather than a snapshot fact: the cart is
 * told on the press, and only the card's departure waits for the sweep, so the
 * card has to keep drawing itself for a moment after the seat has stopped being
 * a candidate.
 *
 * [wide] is the card of the wide layout: a little broader, and with both ways to
 * look at the seat in its answer row.
 */
@Composable
internal fun SeatLayerConfirmCardBody(
    seat: SeatLayerPickerSelectedSeat,
    intent: SeatLayerPickerCardIntent,
    answered: Boolean,
    onAnswered: (SeatLayerPickerSelectedSeat) -> Unit,
    modifier: Modifier = Modifier,
    style: SeatLayerPickerPartStyle? = null,
    immersive: Boolean = false,
    wide: Boolean = false,
) {
    val scope = LocalSeatLayerPickerScope.current
    val resolvedStyle = style ?: scope.styles[SeatLayerPickerPart.ConfirmCard]
    val coroutineScope = rememberCoroutineScope()
    val removing = intent == SeatLayerPickerCardIntent.Remove
    val suite = pickerSuiteBehind(seat, scope.state.snapshot)
    val tiers = if (suite == null) seat.tiers else emptyList()
    var selectedTierId by remember(
        seat.id,
        seat.label,
        seat.tierId,
        tiers.map(SeatLayerPickerCategoryTier::id),
    ) {
        mutableStateOf(
            seat.tierId?.takeIf { id -> tiers.any { it.id == id } }
                ?: tiers.firstOrNull()?.id,
        )
    }
    val selectedTier = tiers.firstOrNull { it.id == selectedTierId }
    // The seat's own price is only a part of its suite's.
    val shownPrice = if (suite == null) selectedTier?.price ?: seat.price else suite.told?.price
    val shownCurrency = suite?.told?.currency ?: selectedTier?.currency ?: seat.currency
    val category = scope.state.snapshot?.categories?.firstOrNull { it.key == seat.categoryKey }
    val categoryColor = parseColor(category?.color.orEmpty()) ?: scope.theme.accent
    val categoryName = suite?.told?.kindText ?: category?.label
        ?: seat.categoryKey?.trim()?.ifEmpty { null }
        ?: scope.strings.ticketWord
    // What the organizer said about one seat of a suite is not about the suite.
    val notes = remember(seat) { if (seat.suite == null) seat.seatNotes() else emptyList() }
    val suiteNotes = suite?.notes.orEmpty()
    val hasSeatView = scope.options.enableSeatView && scope.controller.supportsSeatView
    val hasVenue3D = scope.options.enable3D && scope.controller.supportsVenue3D
    // The photograph, the sight line and the disclosure are read only where
    // the runtime says it reports them. An older runtime that says nothing is
    // a card with no strip, never a card with an empty frame — and a stand-in
    // the card could draw for any seat is never offered at all.
    val thumbnails = scope.controller.supportsSeatViewThumbnail
    val thumbnail = if (thumbnails) seat.seatViewThumbnail else null
    // The strip is what `View from here` opens, so it is drawn only where that
    // action AND an authored photograph both exist.
    val realPhoto = thumbnail != null && hasSeatView
    var photoMissed by remember(seat.id, thumbnail?.reference) { mutableStateOf(false) }
    // The sight line rides the strip. With no photograph the strip leaves the
    // card, and a lone measured line is not worth a row of its own.
    val sightlineMetres = if (thumbnails) seat.sightlineMetres else null
    val confidence = if (thumbnails) seat.seatViewConfidence else null
    val onConfidence = scope.callbacks.onSeatConfidence
    val primaryFocus = remember { FocusRequester() }
    val busy = scope.state.presentation.actionInFlight
    val sweep = rememberPressSweep(answered, !pickerReducedMotion())
    var engaged by remember(seat.id) { mutableStateOf(false) }

    val answer = when {
        removing -> suite?.told?.removeText ?: scope.strings.removeSeat
        suite != null -> suite.told?.addText ?: scope.strings.select
        seat.objectType == "seat" || seat.objectType == null -> scope.strings.addSeat
        else -> scope.strings.select
    }
    val primaryLabel = if (answered && !removing) scope.strings.added else answer
    val onCancelAction = {
        engaged = true
        coroutineScope.launch {
            if (removing) {
                // Cancel is a way OUT of the question, not an answer to it:
                // the seat stays.
                scope.controller.dismissSeatRemoval()
            } else {
                scope.performAnswered { scope.controller.cancelPending() }
            }
        }
        Unit
    }
    val onPrimaryAction = {
        engaged = true
        if (!answered) {
            onAnswered(if (selectedTier == null) seat else seat.soldAs(selectedTier))
        }
    }
    // The identity, the category and the price are ONE sentence, and that
    // sentence IS the card's name to assistive technology.
    val identity = seatLayerIdentitySentence(
        seatLayerCardCells(seat, scope.state.snapshot, scope.strings, inCart = removing),
        scope.strings,
    )
    val spokenName = listOfNotNull(
        identity,
        categoryName,
        shownPrice?.let { scope.moneyFormatter.format(it, shownCurrency) },
    ).joinToString(separator = " \u00b7 ")

    val loneTierNote = tiers.singleOrNull()?.let { tier ->
        tier.buyerMessage?.takeIf(String::isNotBlank)
            ?: scope.strings.tierCompanionGuidance.takeIf { tier.restriction == "companion" }
    }
    val tierContent = tiers.size > 1 || loneTierNote != null
    val bodyContent = notes.isNotEmpty() || suiteNotes.isNotEmpty() || tierContent
    // Inside the scene the passport and the view from the seat are ONE row of
    // compact chips. Without a passport the view stands in the answer row.
    val openPassport = onConfidence
    val onPassport: (() -> Unit)? = if (immersive && confidence != null && openPassport != null) {
        { openPassport(confidence) }
    } else {
        null
    }
    val photoUp = !immersive && realPhoto && !photoMissed
    val open3D: () -> Unit = {
        coroutineScope.launch {
            scope.performAction {
                scope.controller.setBuyerView(view = "venue3d", flyToSeatId = seat.id)
            }
        }
        Unit
    }
    val openSeatView: () -> Unit = {
        coroutineScope.launch {
            scope.performAction { scope.controller.openSeatView(seat.id) }
            scope.callbacks.onSeatViewOpened(seat.id)
        }
        Unit
    }
    // The way to look first. The venue in 3D from the flat map, the view from
    // the seat inside the venue. A photograph carries both on itself.
    val seatLook = SeatLayerCardLook(
        glyph = SeatLayerPickerGlyph.Eye,
        label = scope.strings.viewFromHere,
        spoken = scope.strings.viewFromThisSeat,
        onClick = openSeatView.takeIf { !busy },
    ).takeIf { hasSeatView && !photoUp && (wide || immersive) && onPassport == null }
    val venueLook = SeatLayerCardLook(
        glyph = SeatLayerPickerGlyph.Cube,
        label = scope.strings.seeItIn3D,
        spoken = scope.strings.seeItIn3D,
        onClick = open3D.takeIf { !busy },
    ).takeIf { hasVenue3D && !photoUp && !immersive }

    val scroll = rememberScrollState()
    // A ticket type out of view says no price, so the first line does.
    val typesScroll by remember(scroll) { derivedStateOf { pickerOverflows(scroll) } }
    val ground = resolvedStyle.containerColor ?: scope.theme.surface

    PickerCardType {
        Surface(
            // The largest width goes first: after fillMaxWidth it has no effect.
            modifier = modifier
                .widthIn(
                    max = when {
                        immersive -> SeatLayerSizeTokens.CONFIRM_CARD_IMMERSIVE_MAX_WIDTH.dp
                        wide -> SeatLayerSizeTokens.CONFIRM_CARD_WIDE_MAX_WIDTH.dp
                        else -> SeatLayerSizeTokens.CONFIRM_CARD_MAX_WIDTH.dp
                    },
                )
                .fillMaxWidth()
                // A dialog: it names itself, it is traversed first, and both
                // answers are also actions a rotor can reach without hunting
                // for the buttons.
                .semantics {
                    dialog()
                    isTraversalGroup = true
                    traversalIndex = -1f
                    paneTitle = spokenName
                    customActions = listOf(
                        CustomAccessibilityAction(primaryLabel) {
                            onPrimaryAction()
                            true
                        },
                        CustomAccessibilityAction(scope.strings.cancel) {
                            onCancelAction()
                            true
                        },
                    )
                },
            shape = RoundedCornerShape(
                resolvedStyle.cornerRadius ?: SeatLayerRadiusTokens.CONFIRM_CARD.dp,
            ),
            color = ground,
            contentColor = resolvedStyle.contentColor ?: scope.theme.text,
            border = BorderStroke(Dp.Hairline, scope.theme.divider),
            shadowElevation = resolvedStyle.elevation
                ?: SeatLayerElevationTokens.CONFIRM_CARD.dp,
        ) {
            Column(Modifier.fillMaxWidth()) {
                SeatLayerSeatCardHead(
                    place = pickerSeatPlace(
                        seat,
                        scope.state.snapshot,
                        scope.strings,
                        inCart = removing,
                    ),
                    spoken = identity,
                    color = categoryColor,
                    category = categoryName,
                    // Ticket types with a price each say it themselves.
                    price = shownPrice?.takeIf { tiers.size < 2 || typesScroll }
                        ?.let { scope.moneyFormatter.format(it, shownCurrency) },
                )
                if (!immersive && realPhoto && thumbnail != null) {
                    if (photoUp) Spacer(Modifier.height(PART_GAP))
                    SeatLayerConfirmPhotoSlot(
                        thumbnail = thumbnail,
                        missed = photoMissed,
                        sightlineMetres = sightlineMetres,
                        onMissed = { photoMissed = true },
                        onViewFromSeat = openSeatView.takeIf { !busy },
                        onShow3D = open3D.takeIf { hasVenue3D && !busy },
                    )
                }
                // The notes are BANDS, and they sit directly under the seat's
                // name: below the ticket types they would read as a footnote to
                // the prices. They reach both edges, so the body owns no padding
                // and the ticket types carry the card's gutter themselves.
                if (bodyContent) {
                    PickerCardScroll(scroll, ground, Modifier.weight(1f, fill = false)) {
                        if (notes.isNotEmpty() || suiteNotes.isNotEmpty()) {
                            Spacer(Modifier.height(PART_GAP))
                        }
                        SeatLayerSeatNotes(notes, compact = immersive || wide)
                        SeatLayerSuiteNotes(suiteNotes, compact = immersive || wide)
                        if (tierContent) {
                            Column(
                                Modifier.padding(
                                    start = GUTTER,
                                    end = GUTTER,
                                    top = PART_GAP,
                                ),
                            ) {
                                if (tiers.size > 1) {
                                    SeatLayerPickerTierChoices(
                                        seat = seat,
                                        selectedTierId = selectedTierId,
                                        enabled = !busy,
                                        onTierSelected = { selectedTierId = it },
                                    )
                                } else {
                                    SeatLayerConfirmTierNote(loneTierNote.orEmpty())
                                }
                            }
                        }
                    }
                }
                // A disclosure with nowhere to open stays the teaser it has
                // always been: the headline and the detail ARE the information,
                // and a chip saying only one word beside a dead target would
                // say nothing and do nothing.
                if (immersive && confidence != null && onConfidence == null) {
                    SeatLayerConfidenceTeaser(
                        confidence,
                        Modifier.padding(horizontal = GUTTER),
                    )
                }
                if (onPassport != null) {
                    SeatLayerInspectionRow(
                        onPassport = onPassport,
                        onViewFromSeat = openSeatView.takeIf { hasSeatView && !busy },
                        modifier = Modifier.padding(start = GUTTER, end = GUTTER, top = PART_GAP),
                    )
                }
                SeatLayerConfirmActions(
                    primaryLabel = primaryLabel,
                    primaryLabels = if (removing) listOf(answer) else listOf(answer, scope.strings.added),
                    cancelLabel = scope.strings.cancel,
                    destructive = removing,
                    answered = answered,
                    sweep = sweep,
                    invite = !engaged && !answered,
                    enabled = !answered,
                    onCancel = onCancelAction,
                    onPrimary = onPrimaryAction,
                    modifier = Modifier.padding(GUTTER),
                    look = venueLook ?: seatLook,
                    extra = seatLook.takeIf { venueLook != null },
                    primaryFocus = primaryFocus,
                )
            }
        }
    }
    SeatLayerFocusPrimaryOnArrival(primaryFocus, seat.id)
}

/** The card's own gutter: the boxes inside it stand this far from its edge. */
private val GUTTER: Dp = 10.dp

/** The gap over each part under the seat's name. */
private val PART_GAP: Dp = SeatLayerSizeTokens.CONFIRM_HEAD_GAP_BELOW.dp

/** This seat in the ticket type chosen on the card, at that type's price. */
private fun SeatLayerPickerSelectedSeat.soldAs(
    tier: SeatLayerPickerCategoryTier,
): SeatLayerPickerSelectedSeat =
    if (tier.id == tierId) {
        this
    } else {
        copy(tierId = tier.id, price = tier.price, currency = tier.currency ?: currency)
    }

/**
 * The card's own type: it grows with the reader's text size as far as the card
 * has room, and its letters stand as close as the font draws them, so a whole
 * place more often stays on one line.
 */
@Composable
private fun PickerCardType(content: @Composable () -> Unit) {
    SeatLayerPickerTypeClamp(SeatLayerTypeTokens.SCALE_CLAMP_CARD) {
        ProvideTextStyle(TextStyle(letterSpacing = 0.sp), content)
    }
}
