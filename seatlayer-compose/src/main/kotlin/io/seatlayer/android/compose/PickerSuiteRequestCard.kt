package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import io.seatlayer.android.SeatLayerPickerController
import io.seatlayer.android.SeatLayerPickerHapticCue
import io.seatlayer.android.SeatLayerPickerSuiteRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The suite the buyer has pressed, which the organizer sells on request.
 *
 * It draws `SeatLayerPickerController.suiteRequest`, and nothing without one.
 * Its button opens the form, over the whole picker, and the form sends the
 * request; × takes the card down. The ready-made picker places it at the foot of
 * the map. In a layout of your own, put it over the map and switch on
 * [SeatLayerPickerOptions.suiteRequests].
 */
@Composable
public fun SeatLayerSuiteRequestCard(
    modifier: Modifier = Modifier,
    style: SeatLayerPickerPartStyle? = null,
) {
    val scope = LocalSeatLayerPickerScope.current
    // Above the card's own coming and going: what it starts outlives it.
    val coroutineScope = rememberCoroutineScope()
    val form = LocalPickerSuiteForm.current ?: rememberPickerSuiteForm(scope)
    val suite = scope.suiteOnCard ?: return
    val shows = scope.options.seatCard
    val resolvedStyle = style
        ?: scope.styles.parts[SeatLayerPickerPart.SuiteRequest]
        ?: scope.styles[SeatLayerPickerPart.ConfirmCard]

    LaunchedEffect(suite.id) {
        scope.controller.emitHaptic(SeatLayerPickerHapticCue.CardArrived)
    }

    val ask = { form.open = true }
    val leave = {
        coroutineScope.launch { scope.performAction { scope.controller.dismissSuiteRequest() } }
        true
    }
    val names = PickerSeatCardNames(
        place = pickerFacts(suite.kindText.takeIf { shows.showCategory }, suite.guestsText),
        title = suite.name,
    )
    val price = suite.priceText.takeIf { shows.showPrice && it.isNotEmpty() }
    val category = scope.state.snapshot?.categories?.firstOrNull { it.key == suite.categoryKey }
    val notes = listOfNotNull(suite.placeText, suite.includedText)
    PickerCardShell(
        question = suite.id,
        name = scope.strings.seatIdentity(
            listOfNotNull(names.title, names.place.ifEmpty { null }, price),
        ),
        ways = PickerCardWays(
            answer = suite.askText,
            onAnswer = ask,
            onClose = {
                scope.controller.emitHaptic(SeatLayerPickerHapticCue.CardCancelled)
                leave()
            },
        ),
        style = resolvedStyle,
        modifier = modifier,
    ) { close ->
        PickerCardFace(
            content = PickerCardContent(
                head = { besideClose ->
                    PickerSeatCardHead(
                        names = names,
                        color = (parseColor(category?.color.orEmpty()) ?: scope.theme.accent)
                            .takeIf { shows.showCategory },
                        price = price?.let { PickerSeatCardPrice(it) },
                        besideClose = besideClose,
                        // "Price on request" is a sentence, and no figure to line up.
                        priceQuiet = true,
                    )
                },
                parts = if (notes.isEmpty()) emptyList() else listOf({ SeatLayerSuiteNotes(notes) }),
                answer = { PickerSeatCardPrimary(label = suite.askText, onClick = ask) },
                labels = listOf(suite.askText),
                look = scope.lookAt(suite, coroutineScope),
            ),
            ground = resolvedStyle.containerColor ?: scope.theme.surface,
            onClose = close,
        )
    }

    if (form.open) {
        PickerSuiteFormWindow(
            suite = suite,
            form = form,
            onClosed = {
                form.open = false
                // The organizer has it: the card would only ask again.
                if (form.sent) leave()
            },
        )
    }
}

/**
 * One way to look before asking: around the suite in 3D, or the view from the seat that
 * was pressed inside it and where the event has no 3D.
 */
private fun SeatLayerPickerScope.lookAt(
    suite: SeatLayerPickerSuiteRequest,
    coroutineScope: CoroutineScope,
): PickerCardLook? {
    val busy = state.presentation.actionInFlight
    return when {
        offersVenue3D && state.snapshot?.map?.isVenue3D != true ->
            strings.aroundLook(look(coroutineScope) { showSeatIn3D(suite.seatId) }.takeIf { !busy })
        offersSeatView ->
            strings.fromHereLook(look(coroutineScope) { openSeatView(suite.seatId) }.takeIf { !busy })
        else -> null
    }
}

/** A look at a suite no seat of which is chosen yet, so the app hears of no seat. */
private fun SeatLayerPickerScope.look(
    coroutineScope: CoroutineScope,
    command: suspend SeatLayerPickerController.() -> Unit,
): () -> Unit = { coroutineScope.launch { performAction { controller.command() } } }
