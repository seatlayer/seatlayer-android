package io.seatlayer.android.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.seatlayer.android.SeatLayerPickerAmounts
import io.seatlayer.android.SeatLayerPickerGeneralAdmissionArea
import io.seatlayer.android.SeatLayerPickerHapticCue
import io.seatlayer.android.SeatLayerPickerPrompt
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.amountsOf
import kotlin.math.ceil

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
                    ttlMillis = scope.options.holdTtlMillis,
                )
            }
        },
        onClose = { ask.leave(scope) },
        modifier = modifier,
    )
}

/**
 * Asks how many guests come to the table the buyer has pressed, where that is sold as one
 * to a party of any size it has room for. It has the look and the words of the seat card.
 *
 * [SeatLayerConfirmCard] asks that itself, with the view from the table. This is for a
 * layout with another card for its seats: where it stands, the seat card leaves tables to
 * it. It draws nothing while no table is asked about, and opens over the whole screen in a
 * layout of your own.
 */
@Composable
public fun SeatLayerPickerTablePrompt(modifier: Modifier = Modifier) {
    val scope = LocalSeatLayerPickerScope.current
    PickerAsksAboutTables()
    val table = (scope.state.presentation.activePrompt as? SeatLayerPickerPrompt.Table)?.seat
    val question = rememberPickerPlacesQuestion(table?.id)
    val amounts = table?.let { scope.state.snapshot?.amountsOf(it) }
    val ask = if (table == null || amounts == null) null else PickerTableAsk(table, amounts, question)
    PickerPromptCard(ask, onAway = { ask?.leave(scope) }) { asked, wide ->
        PickerTableCard(asked, modifier, wide)
    }
}

/** The table the card is about, and how many can come to it. */
private class PickerTableAsk(
    val table: SeatLayerPickerSelectedSeat,
    val amounts: SeatLayerPickerAmounts,
    override val question: PickerPlacesQuestion,
) : PickerPlacesAsk {
    /** A table that was only pressed goes back. */
    fun leave(scope: SeatLayerPickerScope) {
        if (question.leave(scope)) giveBack(scope)
    }

    /** Takes a table off the buyer's hold. */
    fun remove(scope: SeatLayerPickerScope) {
        if (question.answering) return
        scope.controller.emitHaptic(SeatLayerPickerHapticCue.TicketRemoved)
        giveBack(scope)
    }

    private fun giveBack(scope: SeatLayerPickerScope) =
        question.start { scope.performAnswered { scope.controller.cancelPendingTable() } }
}

@Composable
private fun PickerTableCard(ask: PickerTableAsk, modifier: Modifier, wide: Boolean) {
    val scope = LocalSeatLayerPickerScope.current
    val presses = LocalPickerPresses.current
    val table = ask.table
    val question = ask.question
    val tier = listOf(question.tierId, table.tierId)
        .firstNotNullOfOrNull { id -> table.tiers.firstOrNull { it.id == id } }
        ?: table.tiers.firstOrNull()
    val first = table.quantity ?: ask.amounts.least
    val guests = question.count(ask.amounts, first)
    val party = PickerTableParty(ask.amounts, guests, had = first.takeIf { table.status == HELD })
    PickerPlacesCard(
        words = scope.tableWords(table, party, tier),
        choice = PickerPlacesChoice(
            categoryKey = table.categoryKey,
            currency = table.currency,
            tiers = table.tiers,
            tier = tier,
            amounts = ask.amounts,
            first = first,
        ),
        question = question,
        part = SeatLayerPickerPart.TablePrompt,
        wide = wide,
        onAnswer = {
            question.answer(scope, presses) {
                if (tier != null && tier.id != table.tierId) scope.controller.setSeatTier(table.id, tier.id)
                scope.controller.setTableQuantity(table.label, guests, scope.options.holdTtlMillis)
                scope.controller.confirmPendingTable()
            }
        },
        onClose = { ask.leave(scope) },
        modifier = modifier,
        other = PickerCardLook(
            label = scope.strings.removeTable,
            onClick = { ask.remove(scope) }.takeUnless { question.answering },
        ).takeIf { party.had != null },
    )
}

/** The status of a seat that is on a hold. */
private const val HELD = "held"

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
