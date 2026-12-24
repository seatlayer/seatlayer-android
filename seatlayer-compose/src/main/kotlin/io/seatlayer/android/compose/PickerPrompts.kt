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
import io.seatlayer.android.SeatLayerPickerGeneralAdmissionArea
import io.seatlayer.android.SeatLayerPickerPrompt
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import kotlin.math.ceil
import kotlinx.coroutines.launch

@Composable
public fun SeatLayerPickerGeneralAdmissionPrompt(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    val prompt = scope.state.presentation.activePrompt as?
        SeatLayerPickerPrompt.GeneralAdmission ?: return
    Dialog(onDismissRequest = scope.stateHolder::dismissGeneralAdmissionCandidate) {
        GeneralAdmissionDialog(prompt.area, modifier)
    }
}

@Composable
private fun GeneralAdmissionDialog(
    area: SeatLayerPickerGeneralAdmissionArea,
    modifier: Modifier,
) {
    val scope = LocalSeatLayerPickerScope.current
    val maximum = minOf(
        area.available ?: scope.state.snapshot?.maxSelection ?: 10,
        scope.state.snapshot?.maxSelection ?: 10,
    ).coerceAtLeast(1)
    var quantity by remember(area.id, maximum) { mutableIntStateOf(1) }
    var tier by remember(area.id) { mutableStateOf(area.tiers.firstOrNull()) }
    val coroutineScope = rememberCoroutineScope()
    val presses = LocalPickerPresses.current
    PromptSurface(modifier) {
        Text(
            area.label ?: scope.strings.generalAdmission,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        area.available?.let { free ->
            Text(
                scope.strings.placesAvailable(free),
                color = scope.theme.mutedText,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(12.dp))
        QuantityStepper(
            value = quantity,
            minimum = 1,
            maximum = maximum,
            label = scope.strings.chooseTickets,
            fewerLabel = scope.strings.fewerTickets,
            moreLabel = scope.strings.moreTickets,
            onValue = { quantity = it },
        )
        if (area.tiers.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            TierChoices(
                tiers = area.tiers,
                selectedTierId = tier?.id,
                currency = area.currency ?: scope.state.snapshot?.currency.orEmpty(),
                enabled = !scope.state.presentation.actionInFlight,
                onTierSelected = { id -> tier = area.tiers.firstOrNull { it.id == id } },
            )
        }
        Spacer(Modifier.height(16.dp))
        PromptActions(
            confirmLabel = scope.strings.addTickets,
            onCancel = scope.stateHolder::dismissGeneralAdmissionCandidate,
            onConfirm = {
                coroutineScope.launch {
                    presses.waitingFor {
                        scope.performAction {
                            scope.controller.setGeneralAdmissionQuantity(
                                areaId = area.id,
                                quantity = quantity,
                                tierId = tier?.id,
                                ttlMillis = scope.options.holdTtl?.inWholeMilliseconds?.toInt(),
                            )
                        }
                    }
                }
            },
        )
    }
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
