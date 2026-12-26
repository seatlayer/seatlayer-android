package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.seatlayer.android.SeatLayerPickerAmounts
import io.seatlayer.android.SeatLayerPickerGeneralAdmissionArea
import io.seatlayer.android.SeatLayerPickerPrompt
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.amountsOf
import kotlin.math.ceil
import kotlinx.coroutines.launch

/**
 * Asks how many tickets of the standing area the buyer has pressed, in the look of the
 * seat card. An area that is sold to one party asks for its guests.
 *
 * It draws nothing while no area is asked about. The ready-made picker shows it over its
 * map; in a layout of your own it opens over the whole screen, so it can stand anywhere
 * in it. [SeatLayerPickerOptions.seatCard] says what it shows, as for a seat.
 */
@Composable
public fun SeatLayerPickerGeneralAdmissionPrompt(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    val area = (scope.state.presentation.activePrompt as? SeatLayerPickerPrompt.GeneralAdmission)?.area
    val question = rememberPickerPlacesQuestion(area?.id)
    val amounts = area?.let { scope.state.snapshot?.amountsOf(it) }
    val ask = if (area == null || amounts == null) null else PickerAreaAsk(area, amounts, question)
    PickerPromptCard(ask, onAway = { ask?.leave(scope) }) { asked, wide ->
        PickerAreaCard(asked, modifier, wide)
    }
}

/** The standing area the card is about, and what can be asked for there. */
private class PickerAreaAsk(
    val area: SeatLayerPickerGeneralAdmissionArea,
    val amounts: SeatLayerPickerAmounts,
    override val question: PickerPlacesQuestion,
) : PickerPlacesAsk {
    fun leave(scope: SeatLayerPickerScope) {
        if (question.leave(scope)) scope.stateHolder.dismissGeneralAdmissionCandidate()
    }
}

@Composable
private fun PickerAreaCard(ask: PickerAreaAsk, modifier: Modifier, wide: Boolean) {
    val scope = LocalSeatLayerPickerScope.current
    val presses = LocalPickerPresses.current
    val area = ask.area
    val question = ask.question
    val tier = area.tiers.firstOrNull { it.id == question.tierId } ?: area.tiers.firstOrNull()
    val quantity = question.count(ask.amounts)
    PickerPlacesCard(
        words = scope.areaWords(area, ask.amounts, quantity, tier),
        choice = PickerPlacesChoice(
            categoryKey = area.categoryKey,
            currency = area.currency ?: scope.state.snapshot?.currency.orEmpty(),
            tiers = area.tiers,
            tier = tier,
            amounts = ask.amounts,
        ),
        question = question,
        part = SeatLayerPickerPart.GeneralAdmissionPrompt,
        wide = wide,
        onAnswer = {
            question.answer(scope, presses) {
                scope.controller.setGeneralAdmissionQuantity(
                    areaId = area.id,
                    quantity = quantity,
                    tierId = tier?.id,
                    ttlMillis = scope.options.holdTtl?.inWholeMilliseconds?.toInt(),
                )
            }
        },
        onClose = { ask.leave(scope) },
        modifier = modifier,
    )
}

@Composable
public fun SeatLayerPickerTablePrompt(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    val prompt = scope.state.presentation.activePrompt as?
        SeatLayerPickerPrompt.Table ?: return
    val coroutineScope = rememberCoroutineScope()
    Dialog(
        onDismissRequest = {
            coroutineScope.launch {
                scope.performAnswered { scope.controller.cancelPendingTable() }
            }
        },
    ) {
        TableDialog(prompt.seat, modifier)
    }
}

@Composable
private fun TableDialog(
    seat: SeatLayerPickerSelectedSeat,
    modifier: Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    val minimum = (seat.minOccupancy ?: 1).coerceAtLeast(1)
    val maximum = (
        seat.maxOccupancy ?: seat.capacity ?: scope.state.snapshot?.maxSelection ?: minimum
    ).coerceAtLeast(minimum)
    var quantity by remember(seat.id, minimum, maximum) {
        mutableIntStateOf((seat.quantity ?: minimum).coerceIn(minimum, maximum))
    }
    var tier by remember(seat.id) {
        mutableStateOf(seat.tiers.firstOrNull { it.id == seat.tierId } ?: seat.tiers.firstOrNull())
    }
    val coroutineScope = rememberCoroutineScope()
    val presses = LocalPickerPresses.current
    PromptSurface(modifier) {
        Text(
            seat.buyerFacingLabel,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            scope.strings.chooseTableGuests,
            color = scope.theme.mutedText,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(12.dp))
        QuantityStepper(
            value = quantity,
            minimum = minimum,
            maximum = maximum,
            label = scope.strings.numberOfGuests,
            fewerLabel = scope.strings.fewerGuests,
            moreLabel = scope.strings.moreGuests,
            onValue = { quantity = it },
        )
        if (seat.tiers.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            TierChoices(
                tiers = seat.tiers,
                selectedTierId = tier?.id,
                currency = seat.currency,
                enabled = !scope.state.presentation.actionInFlight,
                onTierSelected = { id -> tier = seat.tiers.firstOrNull { it.id == id } },
            )
        }
        Spacer(Modifier.height(16.dp))
        PromptActions(
            // A table already in the cart is being changed, not chosen.
            confirmLabel = if (seat.quantity != null) {
                scope.strings.updateTable
            } else {
                scope.strings.selectTable
            },
            onCancel = {
                coroutineScope.launch {
                    scope.performAnswered { scope.controller.cancelPendingTable() }
                }
            },
            onConfirm = {
                coroutineScope.launch {
                    presses.waitingFor {
                        scope.performAction {
                            if (tier?.id != seat.tierId) {
                                scope.controller.setSeatTier(seat.id, tier?.id)
                            }
                            scope.controller.setTableQuantity(
                                label = seat.label,
                                quantity = quantity,
                                ttlMillis = scope.options.holdTtl?.inWholeMilliseconds?.toInt(),
                            )
                            scope.controller.confirmPendingTable()
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun PromptSurface(
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = LocalSeatLayerPickerScope.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(scope.styles.cardRadius),
        color = scope.theme.surface,
        contentColor = scope.theme.text,
        shadowElevation = 12.dp,
    ) {
        Column(Modifier.padding(20.dp), content = content)
    }
}

@Composable
private fun QuantityStepper(
    value: Int,
    minimum: Int,
    maximum: Int,
    label: String,
    fewerLabel: String,
    moreLabel: String,
    onValue: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        TextButton(
            onClick = { onValue((value - 1).coerceAtLeast(minimum)) },
            enabled = value > minimum,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        ) { Text("−", Modifier.semantics { contentDescription = fewerLabel }) }
        Text(value.toString(), modifier = Modifier.padding(horizontal = 10.dp))
        TextButton(
            onClick = { onValue((value + 1).coerceAtMost(maximum)) },
            enabled = value < maximum,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        ) { Text("+", Modifier.semantics { contentDescription = moreLabel }) }
    }
}

/**
 * The way out and the answer of a prompt or a form.
 *
 * [waiting] is whether the answer of a form is on its way: it turns a ring then
 * and takes no second press. Null is a prompt, which never waits.
 */
@Composable
internal fun PromptActions(
    confirmLabel: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    cancelLabel: String = LocalSeatLayerPickerScope.current.strings.cancel,
    enabled: Boolean = !LocalSeatLayerPickerScope.current.state.presentation.actionInFlight,
    waiting: Boolean? = null,
) {
    val scope = LocalSeatLayerPickerScope.current
    val cancel: @Composable (Modifier) -> Unit = { modifier ->
        TextButton(
            onClick = onCancel,
            modifier = modifier.heightIn(min = 48.dp),
            shape = RoundedCornerShape(scope.styles.buttonRadius),
        ) { Text(cancelLabel, textAlign = TextAlign.Center) }
    }
    val confirm: @Composable (Modifier) -> Unit = { modifier ->
        Button(
            onClick = { if (waiting != true) onConfirm() },
            enabled = enabled,
            modifier = modifier.heightIn(min = 48.dp),
            shape = RoundedCornerShape(scope.styles.buttonRadius),
        ) {
            if (waiting == true) {
                CircularProgressIndicator(
                    modifier = Modifier.size(PROMPT_RING),
                    color = LocalContentColor.current,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(PROMPT_RING_GAP))
            }
            Text(confirmLabel, textAlign = TextAlign.Center)
        }
    }
    // Two words may stand on two lines, but a word broken in the middle cannot be
    // read: where the widest does not fit half the row, the answers stack.
    val word = pickerWidestWord(
        listOf(cancelLabel, confirmLabel),
        MaterialTheme.typography.labelLarge,
    ) + if (waiting == null) 0.dp else PROMPT_RING + PROMPT_RING_GAP
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (word > (maxWidth - PROMPT_ANSWER_GAP) / 2 - PROMPT_ANSWER_PADDING * 2) {
            Column(verticalArrangement = Arrangement.spacedBy(PROMPT_ANSWER_GAP)) {
                confirm(Modifier.fillMaxWidth())
                cancel(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(PROMPT_ANSWER_GAP)) {
                cancel(Modifier.weight(1f))
                confirm(Modifier.weight(1f))
            }
        }
    }
}

/** The width of the widest single word in [labels], written in [style]. */
@Composable
internal fun pickerWidestWord(labels: List<String>, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val widest = labels.maxOf { measurer.measure(it, style).multiParagraph.minIntrinsicWidth }
    return with(LocalDensity.current) { ceil(widest).toDp() }
}

private val PROMPT_ANSWER_GAP = 8.dp

/** What a filled button keeps clear at each of its sides. */
private val PROMPT_ANSWER_PADDING = 24.dp
private val PROMPT_RING = 16.dp
private val PROMPT_RING_GAP = 8.dp
