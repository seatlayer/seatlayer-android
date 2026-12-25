package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.seatNotes
import io.seatlayer.android.seatStill
import io.seatlayer.android.supportsSeatStill
import io.seatlayer.android.supportsSeatStillOnMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The seat card: one question about the seat the buyer has pressed.
 *
 * From top to bottom it is the view from the seat, where the seat is, what it is called
 * and what it costs, what is worth knowing about it, and the answer. It draws
 * `SeatLayerPickerPresentation.candidateSeat`, and nothing without one.
 *
 * The same card asks the opposite question about a seat that is in the cart already
 * ([SeatLayerPickerCardIntent.Remove]), raised by a second press on it. Closing it then
 * keeps the seat.
 *
 * On an event that sells whole suites, a seat of one stands for all of it: the card
 * names the suite, says its one price and offers no ticket type.
 *
 * In a layout of your own, put it over the map. It takes the room its parent gives it,
 * at most 72 per cent of the screen; short of room it goes without the view, and then
 * its words scroll. For "Seats together", ask the page for one seat when the card opens:
 * `controller.setSelectionFocus(seat.id, count = 1)`. [SeatLayerPickerOptions.seatCard]
 * says what the card shows.
 *
 * [compact] is retained for source compatibility; nothing reads it.
 */
@Composable
public fun SeatLayerConfirmCard(
    modifier: Modifier = Modifier,
    style: SeatLayerPickerPartStyle? = null,
    @Suppress("UNUSED_PARAMETER") compact: Boolean = false,
) {
    CandidateSeatCard(modifier, style, wide = false)
}

/** The same card as the wide layout draws it, to stand beside its seat. */
@Composable
public fun SeatLayerPickerSeatConfirmation(
    modifier: Modifier = Modifier,
    style: SeatLayerPickerPartStyle? = null,
) {
    val scope = LocalSeatLayerPickerScope.current
    CandidateSeatCard(
        modifier = modifier,
        style = style ?: scope.styles[SeatLayerPickerPart.SeatConfirmation],
        wide = true,
    )
}

/** The card in a layout that has none of the ready-made picker's around it. */
@Composable
private fun CandidateSeatCard(modifier: Modifier, style: SeatLayerPickerPartStyle?, wide: Boolean) {
    val scope = LocalSeatLayerPickerScope.current
    val answers = rememberPickerSeatAnswers()
    val ask = rememberPickerSeatAsk(scope.state.presentation.candidateSeat, answers)
    // The view from the seat answers what the card asks, and the card is back after it.
    if (ask == null || scope.state.seatView != null) return
    // Another question is another card, from its first line.
    key(ask.question) {
        PickerSeatCard(
            ask = ask,
            onAnswer = { answers.give(scope, ask) },
            onClose = { answers.close(scope, ask) },
            modifier = modifier,
            style = style,
            wide = wide,
        )
    }
}

/** The question of the card about [seat], as the picker asks it now. */
@Composable
internal fun rememberPickerSeatAsk(
    seat: SeatLayerPickerSelectedSeat?,
    answers: PickerSeatAnswers,
): PickerSeatAsk? {
    val intent = LocalSeatLayerPickerScope.current.state.presentation.cardIntent
    val question = rememberPickerSeatQuestion(seat, intent, answers.closed)
    return seat?.let { PickerSeatAsk(it, intent, question) }
}

/** The card that asks [ask]. [wide] is that of the wide layout, which stands beside its seat. */
@Composable
internal fun PickerSeatCard(
    ask: PickerSeatAsk,
    onAnswer: () -> Unit,
    onClose: suspend () -> Boolean,
    modifier: Modifier = Modifier,
    style: SeatLayerPickerPartStyle? = null,
    wide: Boolean = false,
) {
    val scope = LocalSeatLayerPickerScope.current
    val strings = scope.strings
    val shows = scope.options.seatCard
    val snapshot = scope.state.snapshot
    val (seat, intent, question, answered) = ask
    val resolvedStyle = style ?: scope.styles[SeatLayerPickerPart.ConfirmCard]
    val seats = pickerSeatsAsked(seat, intent, snapshot)
    val suite = pickerSuiteBehind(seat, snapshot)
    val tiers = if (suite == null) seat.tiers else emptyList()
    val tierId = question.tierId?.takeIf { id -> tiers.any { it.id == id } } ?: seat.pickerTierId()
    val category = snapshot?.categories?.firstOrNull { it.key == seat.categoryKey }
    val names = pickerSeatCardNames(
        seats = seats,
        snapshot = snapshot,
        strings = strings,
        category = (if (suite == null) category?.label else suite.told?.kindText)
            .takeIf { shows.showCategory },
        suite = suite,
        inCart = ask.removing,
    )
    val price = if (shows.showPrice) scope.pickerSeatCardPrice(seats, tierId, suite) else null
    // Not while the picker is about to do what this very card has asked for.
    val busy = scope.state.presentation.actionInFlight && !question.answering && !answered
    val label = when {
        ask.removing && seats.size > 1 -> strings.removeSeats(seats.size)
        ask.removing -> suite?.told?.removeText ?: strings.removeSeat
        suite != null -> suite.told?.addText ?: strings.select
        seats.size > 1 -> strings.addSeats(seats.size)
        seat.objectType == "seat" || seat.objectType == null -> strings.addSeat
        else -> strings.select
    }
    val look = pickerSeatLook(seat, question, busy, wide)
    val sight = pickerSeatSight(seat, question, look, busy)
    PickerCardShell(
        question = question,
        name = strings.seatIdentity(
            listOfNotNull(names.title, names.place.ifEmpty { null }, price?.whole),
        ),
        ways = PickerCardWays(
            answer = label,
            onAnswer = onAnswer,
            onClose = onClose.takeIf { !busy && !answered },
        ),
        style = resolvedStyle,
        modifier = modifier,
        wide = wide,
    ) { leave ->
        PickerCardFace(
            content = PickerCardContent(
                head = { besideClose ->
                    PickerSeatCardHead(
                        names = names,
                        color = (parseColor(category?.color.orEmpty()) ?: scope.theme.accent)
                            .takeIf { shows.showCategory },
                        price = price,
                        besideClose = besideClose,
                    )
                },
                parts = pickerSeatCardParts(ask, seats.size, suite, tierId, busy || answered),
                answer = {
                    PickerSeatCardPrimary(
                        label = if (answered) strings.added else label,
                        onClick = onAnswer,
                        answered = answered,
                        quiet = ask.removing,
                    )
                },
                labels = listOf(label),
                receipt = strings.added.takeIf { !ask.removing },
                look = look,
                view = sight?.let { { on -> PickerSeatCardView(it, question, on) } },
                viewHeight = if (wide) {
                    SeatLayerSizeTokens.CONFIRM_VIEW_WIDE_HEIGHT.dp
                } else {
                    SeatLayerSizeTokens.CONFIRM_PHOTO_HEIGHT.dp
                },
                overMap = snapshot?.map?.isVenue3D != true,
            ),
            ground = resolvedStyle.containerColor ?: scope.theme.surface,
            onClose = leave,
        )
    }
}

/** What is worth knowing about the seat, and what can be chosen, from top to bottom. */
@Composable
private fun pickerSeatCardParts(
    ask: PickerSeatAsk,
    seatCount: Int,
    suite: PickerSuiteFace?,
    tierId: String?,
    idle: Boolean,
): List<@Composable () -> Unit> {
    val scope = LocalSeatLayerPickerScope.current
    val shows = scope.options.seatCard
    val snapshot = scope.state.snapshot
    val (seat, intent, question) = ask
    return buildList {
        // What the organizer said about one seat of a suite is not about the suite.
        if (suite != null) {
            if (suite.notes.isNotEmpty()) add { SeatLayerSuiteNotes(suite.notes) }
        } else {
            val notes = listOfNotNull(seat.resaleNote(seatCount, scope.strings)) +
                seat.seatNotes().filter { shows.showEntrance || it.key != ENTRANCE_NOTE }
            if (notes.isNotEmpty()) add { SeatLayerSeatNotes(notes) }
            // One ticket type alone is no choice: only what it asks of the buyer is said. A
            // ticket in the cart has its type already.
            val tiers = seat.tiers.takeUnless { ask.removing }.orEmpty()
            val told = tiers.singleOrNull()?.guidance(scope.strings)
            if (tiers.size > 1) {
                add {
                    SeatTierChoices(
                        seat = seat,
                        selectedTierId = tierId,
                        onTierSelected = { question.tierId = it },
                        enabled = !idle && !question.answering,
                        showPrice = shows.showPrice,
                    )
                }
            } else if (told != null) {
                add { SeatLayerPickerText(told, style = pickerSoftNoteStyle()) }
            }
        }
        // Said where a model is on the screen to be honest about.
        val confidence = seat.seatViewConfidence.takeIf {
            snapshot?.map?.isVenue3D == true && scope.controller.supportsSeatViewThumbnail
        }
        if (confidence != null) {
            // Without an app to open the passport it is a sentence, and no button.
            val open = scope.callbacks.onSeatConfidence
            add {
                PickerQuietBox(
                    title = confidence.headline,
                    detail = confidence.modeledTarget?.takeIf(String::isNotBlank) ?: confidence.reality,
                    trailing = scope.strings.passport.takeIf { open != null },
                    onClick = open?.let { { it(confidence) } },
                )
            }
        }
        val own = shows.ownWords(seat, intent)
        if (own.isNotEmpty()) add { PickerQuietBox(title = own.first(), detail = own.getOrNull(1)) }
        val together = snapshot?.together?.takeIf {
            !ask.removing && shows.showSeatsTogether && it.seatId == seat.id && it.most > 1 &&
                !it.whole
        }
        if (together != null) {
            add {
                PickerSeatsTogetherRow(
                    count = question.askedSeats ?: seatCount,
                    most = together.most,
                    onStep = { step: Int -> scope.stepSeats(ask, step) }
                        .takeIf { !idle && !question.answering },
                )
            }
        }
    }
}

/** A press on the plus or the minus of the card [ask], from what the page has said last. */
private fun SeatLayerPickerScope.stepSeats(ask: PickerSeatAsk, step: Int) {
    val now = stateHolder.state.value.snapshot
    val most = now?.together?.takeIf { it.seatId == ask.seat.id }?.most ?: return
    val told = pickerSeatsAsked(ask.seat, ask.intent, now).size
    ask.question.stepSeats(controller, ask.seat.id, step, told, most)
}

/**
 * The one way to look first: around the seat in 3D, or the view from it for a buyer who
 * is there already.
 */
@Composable
private fun pickerSeatLook(
    seat: SeatLayerPickerSelectedSeat,
    question: PickerSeatQuestion,
    busy: Boolean,
    wide: Boolean,
): PickerCardLook? {
    val scope = LocalSeatLayerPickerScope.current
    val inScene = scope.state.snapshot?.map?.isVenue3D == true
    if (scope.offersVenue3D && !scope.looksFrom(seat)) {
        return scope.strings.aroundLook(
            { scope.lookAround(seat.id, question.coroutineScope) }.takeIf { !busy },
        )
    }
    // On the phone's map the view is offered only where the venue has a photograph of it.
    val worth = inScene || wide || seat.seatViewThumbnail != null
    if (!scope.offersSeatView || !worth) return null
    return scope.strings.fromHereLook(
        { scope.lookFrom(seat.id, question.coroutineScope) }.takeIf { !busy },
    )
}

/**
 * The view on top: the venue's own photograph of it, or else the picture the page draws.
 * A buyer who already looks from the seat has the view itself.
 */
@Composable
private fun pickerSeatSight(
    seat: SeatLayerPickerSelectedSeat,
    question: PickerSeatQuestion,
    look: PickerCardLook?,
    busy: Boolean,
): PickerSeatSight? {
    val scope = LocalSeatLayerPickerScope.current
    val loader = rememberSeatLayerBuyerAssetLoader()
    if (!scope.options.seatCard.showView || !scope.offersSeatView || scope.looksFrom(seat)) return null
    val controller = scope.controller
    val inScene = scope.state.snapshot?.map?.isVenue3D == true
    // In the scene the photograph of one seat is not of the whole suite around it.
    val photograph = seat.seatViewThumbnail?.reference
        ?.takeIf { controller.supportsSeatViewThumbnail && !(inScene && seat.suite != null) }
        ?.takeUnless { it in question.missed }
    if (photograph != null) {
        return PickerSeatSight(
            source = photograph,
            load = {
                // One that could not be had is asked for again on the next card.
                decoded(loader.load(photograph)) ?: null.also { loader.evict(photograph) }
            },
            onOpen = { scope.lookFrom(seat.id, question.coroutineScope) }.takeIf { !busy },
            sightline = seat.sightlineMetres,
        )
    }
    val draws = if (inScene) controller.supportsSeatStill else controller.supportsSeatStillOnMap
    if (seat.suite != null || !scope.offersVenue3D || !draws || DRAWN in question.missed) return null
    return PickerSeatSight(
        source = DRAWN,
        load = { decoded(controller.seatStill(seat.id)) },
        onOpen = look?.onClick,
    )
}

/** Whether the buyer looks from [seat] already. */
private fun SeatLayerPickerScope.looksFrom(seat: SeatLayerPickerSelectedSeat): Boolean =
    state.snapshot?.map?.let { it.isVenue3D && it.view3DTargetSeatId == seat.id } == true

private suspend fun decoded(bytes: ByteArray?) =
    bytes?.let { withContext(Dispatchers.Default) { seatLayerDecodeImage(it) } }

/** Where a drawn view comes from: the page, which has one for each seat. */
private const val DRAWN = "drawn"

private const val ENTRANCE_NOTE = "place:entrance"
