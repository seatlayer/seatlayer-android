package io.seatlayer.android.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import io.seatlayer.android.SeatLayerPickerAmounts
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerSnapshot
import io.seatlayer.android.amountsOf

/*
 * A table that is sold as one: what it is called, who comes to it, and which card asks
 * for that number.
 */

/** Whether this is a table that is sold as one, with all its chairs or to a party of any size. */
internal val SeatLayerPickerSelectedSeat.isTableSoldAsOne: Boolean
    get() = objectType == "table" && !bookingMode.isNullOrBlank()

/**
 * What the table is called: "Table 5", and its name alone where that has the word already.
 *
 * The page sends such a table with its name as the row and no seat number.
 */
internal fun pickerTableName(
    seat: SeatLayerPickerSelectedSeat,
    strings: SeatLayerPickerStrings,
): String = pickerTableName(
    listOf(seat.rowLabel, seat.displayLabel)
        .firstNotNullOfOrNull { it?.trim()?.ifEmpty { null } }
        ?: seat.buyerFacingLabel.trim(),
    strings,
)

internal fun pickerTableName(name: String, strings: SeatLayerPickerStrings): String {
    val word = pickerWordInSentence(strings.tableWord)
    return if (name.startsWith("$word ", ignoreCase = true)) name else "$word $name".trim()
}

/** The guests of a table that is sold as one to a party of any size it has room for. */
internal data class PickerTableParty(
    val amounts: SeatLayerPickerAmounts,
    /** How many come. */
    val guests: Int,
    /** How many the cart has the table for. Null while it is not there. */
    val had: Int? = null,
) {
    /** Whether the buyer says how many come, also where the order has no room for another number. */
    val chooses: Boolean get() = amounts.takesOtherParties
}

/** Whether a table takes parties of more than one size, whatever the order has room for. */
private val SeatLayerPickerAmounts.takesOtherParties: Boolean
    get() = least < (available ?: most)

/**
 * The guests the card asks for, as [snapshot] has room for them. Null for a seat, and for
 * a table that is sold with all its chairs.
 */
internal fun PickerSeatAsk.party(snapshot: SeatLayerPickerSnapshot?): PickerTableParty? {
    if (seat.suite != null) return null
    val amounts = snapshot?.amountsOf(seat) ?: return null
    val had = if (removing) question.had ?: snapshot.guestsInCart(seat) else null
    val guests = question.guests ?: had ?: seat.quantity ?: amounts.least
    return PickerTableParty(amounts, guests.coerceIn(amounts.least, amounts.most), had)
}

private fun SeatLayerPickerSnapshot.guestsInCart(table: SeatLayerPickerSelectedSeat): Int? =
    cartLines.firstOrNull { it.label == table.label }?.quantity ?: table.quantity

/** Whether a party of another size could have [table], which the cart has already. */
internal fun SeatLayerPickerSnapshot.partyMayChange(table: SeatLayerPickerSelectedSeat): Boolean =
    table.suite == null && amountsOf(table)?.takesOtherParties == true

/** One guest more ([step] 1) or fewer (-1), from the number asked for last. */
internal fun SeatLayerPickerScope.stepGuests(ask: PickerSeatAsk, step: Int) {
    if (ask.question.answering) return
    val party = ask.party(stateHolder.state.value.snapshot) ?: return
    ask.question.guests = (party.guests + step).coerceIn(party.amounts.least, party.amounts.most)
    ask.question.refusal.forget(this)
}

/** What the button says on the card about a table. */
internal fun pickerTableAnswer(
    party: PickerTableParty?,
    removing: Boolean,
    strings: SeatLayerPickerStrings,
): String = when {
    party?.chooses != true -> if (removing) strings.removeTable else strings.addTable
    !removing -> strings.addTableFor(party.guests)
    else -> party.keepOrChange(strings)
}

/** "Keep 4 guests", and "Change to 5 guests" for any other number than the cart has. */
internal fun PickerTableParty.keepOrChange(strings: SeatLayerPickerStrings): String =
    strings.guestCount(guests).let { if (guests == had) strings.keepGuests(it) else strings.changeGuests(it) }

/** Both of them, so that the button's row keeps its shape while the buyer counts. */
internal fun PickerTableParty.keepAndChange(strings: SeatLayerPickerStrings): List<String> =
    listOf(copy(guests = had ?: guests), copy(guests = amounts.most, had = null))
        .map { it.keepOrChange(strings) }

/** What the row says that counts the guests of [party]. */
internal fun SeatLayerPickerScope.guestsRow(party: PickerTableParty): PickerCountWords {
    val (least, most, chairs) = party.amounts
    val sit = chairs ?: most
    val limit = state.snapshot?.maxSelection
    return PickerCountWords(
        title = pickerWordInSentence(strings.guestsWord),
        fewer = strings.fewerGuests,
        more = strings.moreGuests,
        detail = when {
            // Where the order has no room for more, the table's own number is not the reason.
            party.guests == most && most < sit && limit != null -> strings.orderLimit(limit)
            least < sit -> strings.atThisTable(least, sit)
            else -> null
        },
    )
}

/** The row that counts the guests of [party], or, for a table that is sold whole, that it is all theirs. */
@Composable
internal fun PickerTableGuests(party: PickerTableParty?, guests: Int, onStep: ((Int) -> Unit)?) {
    val scope = LocalSeatLayerPickerScope.current
    if (party?.chooses != true) {
        val strings = scope.strings
        PickerQuietBox(
            title = strings.wholeTable,
            detail = strings.wholeTableNote(strings.guestCount(guests)),
        )
        return
    }
    PickerCountRow(
        words = scope.guestsRow(party),
        count = party.guests,
        range = party.amounts.least..party.amounts.most,
        onStep = onStep,
        keys = true,
    )
}

/** The table prompts there are in a layout: where there is one, the seat card leaves tables to it. */
@Stable
internal class PickerTablePrompts {
    private var standing by mutableIntStateOf(0)

    val any: Boolean get() = standing > 0

    /** Counts one more until the returned function is called. */
    fun stand(): () -> Unit {
        standing += 1
        return { standing -= 1 }
    }
}

internal val LocalPickerTablePrompts = staticCompositionLocalOf<PickerTablePrompts?> { null }

/** Leaves the questions about tables to the prompt this stands in. */
@Composable
internal fun PickerAsksAboutTables() {
    val prompts = LocalPickerTablePrompts.current ?: return
    DisposableEffect(prompts) {
        val gone = prompts.stand()
        onDispose(gone)
    }
}

/** Whether the ready-made picker has its own seat card, which can ask about any seat again. */
internal fun SeatLayerPickerOptions.seatCardIsReadyMade(builders: SeatLayerPickerBuilders): Boolean =
    chrome.showConfirmCard &&
        builders[SeatLayerPickerPart.ConfirmCard] == null &&
        builders[SeatLayerPickerPart.SeatConfirmation] == null

/** Whether that card also asks how many come to a table that was pressed on the map. */
internal fun SeatLayerPickerOptions.seatCardAsksForGuests(builders: SeatLayerPickerBuilders): Boolean =
    confirmSelection && seatCardIsReadyMade(builders) && builders[SeatLayerPickerPart.TablePrompt] == null

/**
 * The seat the card asks about, or null. A table that waits for the number of its guests
 * is one where [asksForGuests].
 *
 * A ticket of the cart that was asked about goes first, and then what was pressed last.
 */
internal fun SeatLayerPickerScope.seatOnCard(asksForGuests: Boolean): SeatLayerPickerSelectedSeat? {
    val presentation = state.presentation
    val seat = presentation.candidateSeat
    val table = presentation.pendingTable.takeIf { asksForGuests }
    if (seat == null || table == null) return seat ?: table
    if (presentation.cardIntent == SeatLayerPickerCardIntent.Remove) return seat
    val pressed = state.snapshot?.selection.orEmpty().map(SeatLayerPickerSelectedSeat::id)
    return if (pressed.lastIndexOf(table.id) > pressed.lastIndexOf(seat.id)) table else seat
}
