package io.seatlayer.android.compose

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.seatlayer.android.SeatLayerPickerHapticCue
import io.seatlayer.android.SeatLayerPickerSuiteRequest
import kotlin.math.roundToInt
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
    val resolvedStyle = style
        ?: scope.styles.parts[SeatLayerPickerPart.SuiteRequest]
        ?: scope.styles[SeatLayerPickerPart.ConfirmCard]
    val immersive = scope.state.snapshot?.map?.isVenue3D == true
    val primaryFocus = remember { FocusRequester() }
    var engaged by remember(suite.id) { mutableStateOf(false) }

    LaunchedEffect(suite.id) {
        scope.controller.emitHaptic(SeatLayerPickerHapticCue.CardArrived)
    }

    val ask = {
        engaged = true
        form.open = true
    }
    val close: () -> Unit = {
        scope.controller.emitHaptic(SeatLayerPickerHapticCue.CardCancelled)
        coroutineScope.launch {
            scope.performAction { scope.controller.dismissSuiteRequest() }
        }
    }
    val facts = listOf(suite.name, suite.guestsText)
    PickerCardBox(
        name = (facts + suite.kindText + suite.priceText)
            .filter(String::isNotEmpty)
            .joinToString(PICKER_FACT_SEPARATOR),
        answers = listOf(
            CustomAccessibilityAction(suite.askText) {
                ask()
                true
            },
            CustomAccessibilityAction(scope.strings.cancel) {
                close()
                true
            },
        ),
        maxWidth = if (immersive) {
            SeatLayerSizeTokens.CONFIRM_CARD_IMMERSIVE_MAX_WIDTH
        } else {
            SeatLayerSizeTokens.CONFIRM_CARD_MAX_WIDTH
        },
        style = resolvedStyle,
        modifier = modifier.pickerPushedAway(suite.id, close),
    ) {
        val category = scope.state.snapshot?.categories?.firstOrNull { it.key == suite.categoryKey }
        SeatLayerSeatCardHead(
            place = PickerSeatPlace(section = suite.name, place = suite.guestsText),
            spoken = facts.filter(String::isNotEmpty).joinToString(PICKER_FACT_SEPARATOR),
            color = parseColor(category?.color.orEmpty()) ?: scope.theme.accent,
            category = suite.kindText.ifEmpty { null },
            priceWords = suite.priceText,
        )
        val notes = listOfNotNull(suite.placeText, suite.includedText)
        if (notes.isNotEmpty()) {
            PickerCardScroll(
                scroll = rememberScrollState(),
                ground = resolvedStyle.containerColor ?: scope.theme.surface,
                modifier = Modifier.weight(1f, fill = false),
            ) {
                Spacer(Modifier.height(PICKER_CARD_PART_GAP))
                SeatLayerSuiteNotes(notes, compact = immersive)
            }
        }
        SeatLayerConfirmActions(
            primaryLabel = suite.askText,
            primaryLabels = listOf(suite.askText),
            cancelLabel = scope.strings.cancel,
            destructive = false,
            answered = false,
            sweep = 0f,
            invite = !engaged,
            enabled = true,
            onCancel = close,
            onPrimary = ask,
            modifier = Modifier.padding(PICKER_CARD_GUTTER),
            look = scope.lookAt(suite, immersive) { look ->
                engaged = true
                coroutineScope.launch { scope.performAction(look) }
            },
            primaryFocus = primaryFocus,
            mark = false,
        )
    }
    SeatLayerFocusPrimaryOnArrival(primaryFocus, suite.id)

    if (form.open) {
        PickerSuiteFormWindow(
            suite = suite,
            form = form,
            onClosed = {
                form.open = false
                // The organizer has it: the card would only ask again.
                if (form.sent) {
                    coroutineScope.launch {
                        scope.performAction { scope.controller.dismissSuiteRequest() }
                    }
                }
            },
        )
    }
}

/**
 * One way to look before asking, from the seat that was pressed: the venue in 3D,
 * or the view from there inside it and where the venue has no 3D.
 */
private fun SeatLayerPickerScope.lookAt(
    suite: SeatLayerPickerSuiteRequest,
    immersive: Boolean,
    go: (suspend () -> Unit) -> Unit,
): SeatLayerCardLook? {
    val offered = state.snapshot?.capabilities.orEmpty()
    val busy = state.presentation.actionInFlight
    return when {
        !immersive && options.enable3D && controller.supportsVenue3D && "venue3d" in offered -> {
            val open = { go { controller.showSeatIn3D(suite.seatId) } }
            SeatLayerCardLook(
                glyph = SeatLayerPickerGlyph.Cube,
                label = strings.seeItIn3D,
                spoken = strings.seeItIn3D,
                onClick = open.takeIf { !busy },
            )
        }
        options.enableSeatView && controller.supportsSeatView && "seatView" in offered -> {
            val open = {
                go {
                    controller.openSeatView(suite.seatId)
                    callbacks.onSeatViewOpened(suite.seatId)
                }
            }
            SeatLayerCardLook(
                glyph = SeatLayerPickerGlyph.Eye,
                label = strings.viewFromHere,
                spoken = strings.viewFromThisSeat,
                onClick = open.takeIf { !busy },
            )
        }
        else -> null
    }
}

/** Follows a finger down, and is away with it where the push was meant. */
@Composable
private fun Modifier.pickerPushedAway(key: Any, onAway: () -> Unit): Modifier {
    var pushed by remember(key) { mutableFloatStateOf(0f) }
    val density = LocalDensity.current.density
    val still = pickerReducedMotion()
    return offset { IntOffset(0, (pickerCardPushed(pushed) * density).roundToInt()) }
        .draggable(
            state = rememberDraggableState { pushed += it / density },
            orientation = Orientation.Vertical,
            onDragStopped = { velocity ->
                if (pickerCardPushedAway(pushed, velocity / density)) {
                    onAway()
                } else if (still) {
                    pushed = 0f
                } else {
                    animate(pushed, 0f) { value, _ -> pushed = value }
                }
            },
        )
}

/**
 * How far the card moves when it has been pushed [drag] dp.
 *
 * With the finger until it is far enough down to let go of, and a third of that
 * afterwards. Upward it barely moves: there is nothing above to drag it towards.
 */
internal fun pickerCardPushed(drag: Float): Float = when {
    drag <= 0f -> drag / 6
    drag <= PUSHED_AWAY -> drag
    else -> PUSHED_AWAY + (drag - PUSHED_AWAY) / 3
}

/** Whether a card let go of after [drag] dp, at [velocity] dp a second, leaves. */
internal fun pickerCardPushedAway(drag: Float, velocity: Float): Boolean =
    drag >= PUSHED_AWAY || velocity >= FLICKED_AWAY

/** Farther than a thumb resting on the card drifts, and still one easy flick. */
private const val PUSHED_AWAY = 72f
private const val FLICKED_AWAY = 700f
