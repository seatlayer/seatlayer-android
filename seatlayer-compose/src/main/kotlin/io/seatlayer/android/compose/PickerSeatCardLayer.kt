package io.seatlayer.android.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.seatlayer.android.SeatLayerPickerCartLanding
import io.seatlayer.android.SeatLayerPickerHapticCue
import io.seatlayer.android.SeatLayerPickerPrompt
import io.seatlayer.android.setSelectionFocus
import kotlinx.coroutines.launch

/**
 * The seat card over the map, and all that goes with it: the glass behind it, the pan
 * that keeps the seat in sight, the seat's name to the page, and the ticket that flies to
 * the cart.
 *
 * It stays while the view from a seat is up: the card stands down for that, and is back
 * with everything the buyer has set on it. [part] is the piece an app replaces to draw a
 * card of its own.
 */
@Composable
internal fun PickerSeatCardLayer(
    place: PickerCardPlace,
    part: SeatLayerPickerPart,
    builders: SeatLayerPickerBuilders,
    modifier: Modifier = Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    if (!scope.options.chrome.showConfirmCard) return
    val suiteAsked = scope.suiteOnCard != null
    val presentation = scope.state.presentation
    val candidate = scope.seatOnCard(scope.options.seatCardAsksForGuests(builders))
        // One card at a time: the newest press is the one that is asked about.
        .takeIf { !suiteAsked && presentation.activePrompt !is SeatLayerPickerPrompt.GeneralAdmission }
    val answers = rememberPickerSeatAnswers()
    // The card stays for the length of its own sweep after the seat is in the cart: the
    // cart is told on the press, and only the departure waits.
    val ask = rememberPickerSeatAsk(candidate, answers) ?: answers.taken
    PickerSeatFocus(ask)
    if (!place.beside) {
        LaunchedEffect(ask?.question) {
            if (ask != null) scope.controller.emitHaptic(SeatLayerPickerHapticCue.CardArrived)
        }
        PickerLiftGivenBack(standing = ask != null || suiteAsked)
    }
    val card = rememberPickerCardStand(ask)
    if (card == null || scope.state.seatView != null) return
    val flight = rememberPickerSeatFlight(card.ask).takeIf { !place.beside }
    val close = suspend { answers.close(scope, card.ask) }
    val content: @Composable () -> Unit = {
        card.Content(card.ask.question) {
            SeatLayerPickerPart(part, builders[part]) {
                PickerSeatCard(
                    ask = card.ask,
                    onAnswer = { answers.give(scope, card.ask, flight) },
                    onClose = close,
                    onRemove = { answers.remove(scope, card.ask) },
                    style = scope.styles[part],
                    wide = place.beside,
                )
            }
        }
    }
    Box(modifier.fillMaxSize().pickerCardFades(card)) {
        if (place.beside) {
            CardBesideSeat(card, content)
        } else {
            CardOverFoot(card, place, onAway = { close() }, content)
        }
    }
}

/**
 * The lift is given back only once nothing is standing on it: a map moving under a chip
 * still in flight reads as two motions fighting.
 */
@Composable
private fun PickerLiftGivenBack(standing: Boolean) {
    val controller = LocalSeatLayerPickerScope.current.controller
    val presentation = LocalSeatLayerPickerScope.current.state.presentation
    val landing = presentation.cartLanding
    LaunchedEffect(standing, landing, presentation.seatLift != null) {
        val busy = landing == SeatLayerPickerCartLanding.Flying ||
            landing == SeatLayerPickerCartLanding.Landed
        if (!standing && !busy) controller.restoreSeatLift()
    }
}

/** The card at the foot, the glass behind it, and the way out beside it ([onAway]). */
@Composable
private fun BoxScope.CardOverFoot(
    card: PickerCardStand<PickerSeatAsk>,
    place: PickerCardPlace,
    onAway: suspend () -> Unit,
    content: @Composable () -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    val seat = card.ask.seat
    val snapshot = scope.state.snapshot
    val immersive = snapshot?.map?.isVenue3D == true
    val stage = place.stage
    var anchorDy by remember(snapshot?.revision) { mutableFloatStateOf(0f) }
    if (!card.leaving) {
        PickerLiftOverCard(
            seatId = seat.id,
            band = stage.band(place.topInset),
            mapHeight = stage.mapHeight,
            topInset = place.topInset,
            bottomInset = place.bottomInset,
            immersive = immersive,
        ) { moved -> anchorDy += moved }
    }
    val coroutineScope = rememberCoroutineScope()
    val leave by rememberUpdatedState(onAway)
    val around = if (card.leaving) {
        Modifier
    } else {
        Modifier.pointerInput(card.ask.question) {
            detectTapGestures { coroutineScope.launch { leave() } }
        }
    }
    if (immersive || !scope.options.seatCardGlass) {
        // In the scene the seat is the picture: there is nothing to dim, and the
        // seat's point on the flat map would cut the hole somewhere else.
        Box(Modifier.matchParentSize().then(around))
        if (immersive && !card.leaving) PickerWayBackOverCard()
    } else {
        SeatLayerSpotlightGlass(
            seat = seat,
            // From the picker as the card knows it: on its way out the light stays as it was.
            asked = pickerSeatsAsked(seat, card.ask.intent, card.scope.state.snapshot),
            anchorDy = anchorDy,
            modifier = Modifier.matchParentSize().then(around),
        )
    }
    PickerCardAtFoot(place, card.leaving) {
        // The ticket leaves from the card's own centre: the box the buyer has
        // pressed, not the middle of a screen the card does not fill.
        Box(
            Modifier
                .pickerCardRises(card)
                .pickerFlightOrigin(LocalSeatLayerPickerFlight.current),
        ) { content() }
    }
}

/**
 * The wide map's card, beside its seat. The map keeps its colours: the seat is right
 * there to see. Without a point for the seat the card stands in the middle, over a wash.
 */
@Composable
private fun CardBesideSeat(card: PickerCardStand<PickerSeatAsk>, content: @Composable () -> Unit) {
    val scope = LocalSeatLayerPickerScope.current
    val seat = card.ask.seat
    val focusPoint = scope.stateHolder.focusPoint.collectAsState()
    val placed by remember(seat, focusPoint) {
        derivedStateOf { seatLayerSpotlightCentre(seat, 0f, focusPoint.value) != null }
    }
    // A second press names the table without its size: the snapshot still knows that.
    val drawn = scope.state.snapshot?.selection?.firstOrNull { it.id == seat.id } ?: seat
    PickerBesideSeat(
        seat = { seatLayerSpotlightCentre(seat, 0f, focusPoint.value) },
        table = drawn.screenSize?.let { DpSize(it.width.dp, it.height.dp) },
        modifier = if (placed) Modifier else Modifier.background(scope.confirmScrim()),
    ) {
        PickerMapChromeRegion(Modifier.pickerCardRises(card)) { content() }
    }
}

/**
 * Names the seat of [ask] to the page, which marks it among the others and says where it
 * stands on every camera frame.
 *
 * With "Seats together" on the card the page is asked for one seat, and answers how many
 * there can be. For a table it is told how many guests come, and marks as many chairs. A
 * focus is cleared only where this card has set it.
 */
@Composable
internal fun PickerSeatFocus(ask: PickerSeatAsk?) {
    val scope = LocalSeatLayerPickerScope.current
    val together = scope.options.seatCard.showSeatsTogether && ask?.removing == false
    var named by remember(scope.stateHolder) { mutableStateOf(false) }
    val guests by rememberUpdatedState(ask?.party(scope.state.snapshot)?.guests)
    LaunchedEffect(ask?.question, scope.stateHolder) {
        val seat = ask?.seat
        if (seat != null) {
            named = true
            snapshotFlow { guests ?: 1.takeIf { together } }.collect { count ->
                runCatching {
                    if (count != null) {
                        scope.controller.setSelectionFocus(seat.id, count)
                    } else {
                        scope.controller.setSelectionFocus(seat.id)
                    }
                }
            }
        } else if (named) {
            named = false
            runCatching { scope.controller.forgetSelectionFocus() }
        }
    }
}

/**
 * Sends what the card [ask] has added to the cart, as a chip in the category's colour,
 * which is the colour its seats have on the map. Null where nothing on the screen moves:
 * no landing is begun then, and nothing waits for one.
 */
@Composable
private fun rememberPickerSeatFlight(ask: PickerSeatAsk): PickerSeatFlight? {
    if (pickerReducedMotion()) return null
    val scope = LocalSeatLayerPickerScope.current
    val state = LocalSeatLayerPickerFlight.current
    val category = scope.state.snapshot?.categories?.firstOrNull { it.key == ask.seat.categoryKey }
    val color = parseColor(category?.color.orEmpty()) ?: scope.theme.accent
    return PickerSeatFlight { seats ->
        state.launch(
            label = if (seats.size > 1) {
                scope.strings.ticketCount(seats.size)
            } else {
                ask.seat.suite?.name ?: ask.seat.buyerFacingLabel
            },
            color = color,
        )
    }
}
