package io.seatlayer.android.compose

import androidx.compose.ui.graphics.Color
import io.seatlayer.android.SeatLayerPickerCardIntent
import io.seatlayer.android.SeatLayerPickerCartLine
import io.seatlayer.android.SeatLayerPickerHapticCue
import io.seatlayer.android.SeatLayerPickerProjections
import io.seatlayer.android.SeatLayerPickerRemovalPhase
import io.seatlayer.android.SeatLayerPickerSeatNote
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.SeatLayerPickerTicketIdentity
import io.seatlayer.android.SeatLayerPriceOffer
import io.seatlayer.android.priceOfferOf
import io.seatlayer.android.removeTogether
import io.seatlayer.android.seatsSoldWith
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * One ticket of the cart: what it says, what it costs and what the buyer can do
 * with it, on a card of its own and on the card of its row.
 */
internal class PickerCartTicket(
    /** The ticket itself, whatever line it arrives on. */
    val identity: SeatLayerPickerTicketIdentity,
    val words: PickerCartWords,
    val amount: String,
    /** Whether [amount] is a price to count: "4 × €80", and never "4 × Free". */
    val priced: Boolean,
    val offer: SeatLayerPriceOffer?,
    val color: Color?,
    /** Whether the ticket is on a hold that has been handed to the host. */
    val held: Boolean,
    /**
     * Whether the picker keeps other tickets of the cart and not this one: the
     * buyer chose it after the hold. It has a dashed outline.
     */
    val unheld: Boolean,
    /** What the organizer said about the seat. */
    val notes: List<SeatLayerPickerSeatNote>,
    /** The whole ticket as one sentence. */
    val spoken: String,
    /** What the × is called, or null where the buyer cannot remove anything. */
    val removeLabel: String?,
    /** Whether the buyer has asked for it to go and the page has not answered yet. */
    val removing: Boolean,
    /** Whether a swipe removes it. */
    val swipes: Boolean,
    val remove: () -> Unit,
    /** Opens the view from the seat, where it has one. */
    val openView: (() -> Unit)?,
    /** Takes the map to the seat, where the map has it. */
    val showOnMap: (() -> Unit)?,
    /** Raises the card that changes how many come to the table, where another number could. */
    val change: (() -> Unit)? = null,
) {
    /** What a screen reader calls that: which table it is about. */
    fun changeLabel(strings: SeatLayerPickerStrings): String =
        "${strings.changeWord}: " +
            (listOf(words.name) + words.facts.map(PickerCartFact::text)).joinToString(", ")
}

/** The ticket of [line], resolved from the line and the seat behind it. */
@Suppress("LongMethod", "CyclomaticComplexMethod")
internal fun SeatLayerPickerScope.cartTicket(
    line: SeatLayerPickerCartLine,
    coroutineScope: CoroutineScope,
    changesGuests: Boolean = false,
    /** The tickets of this cart that are asked for already, also those that wait their turn. */
    leaving: MutableList<SeatLayerPickerTicketIdentity>? = null,
): PickerCartTicket {
    val snapshot = state.snapshot
    val seat = pickerSeatBehind(line, snapshot?.selection.orEmpty())
    val category = snapshot?.categories?.firstOrNull { it.key == line.categoryKey }
    val suite = pickerSuiteBehind(line, snapshot)
    val words = pickerCartWords(line, seat, snapshot, strings)
    // A line of a suite carries a part of the price, so until the page has said
    // the whole of it the card says none.
    val amount = when {
        suite == null -> pickerMoney(line.total, line.currency)
        suite.told == null -> ""
        else -> pickerMoney(suite.told.price, suite.told.currency)
    }
    // A whole suite has a price of its own, which no category's offer sets.
    val offer = snapshot?.priceOfferOf(line.categoryKey, line.tierId).takeIf { suite == null }
    // One line of the same standing tickets stands for all of them.
    val standing = pickerStandingKey(line)
    val behind = pickerStandingBehind(line, snapshot?.cartLines.orEmpty())
    // The first of the same standing tickets may go while the others stay.
    val identity = standing?.let { SeatLayerPickerTicketIdentity("standing:$it", null, null, null) }
        ?: SeatLayerPickerProjections.ticketIdentity(line)
    val undo = state.presentation.removalUndo
    // Seats that are sold only together leave together.
    val soldWith = seat?.resale?.seatIds.orEmpty()
    val removing = leaving != null && identity in leaving || undo != null &&
        (
            behind.any { SeatLayerPickerProjections.sameTicket(undo.line, it) } ||
                suite != null && undo.line.suiteId == suite.id ||
                undo.line.seatId in soldWith
            ) &&
        undo.phase == SeatLayerPickerRemovalPhase.AwaitingRemove
    // What the organizer said about one seat of a suite is not about the suite.
    val notes = seat?.takeIf { suite == null }?.cartNotes(strings).orEmpty()
    val removable = !options.readOnly
    val ofTheHost = snapshot?.hold?.owner == "host"
    // A host-owned hold is not the picker's to change — unless the host has said the
    // checkout came back, which is what excuses the whole gate. A ticket that is not on
    // it is the buyer's own.
    val changeable = removable &&
        (state.presentation.canMutateCart(snapshot) || ofTheHost && line.held == false)
    fun press(action: suspend () -> Unit): () -> Unit = {
        coroutineScope.launch { performAction(action) }
    }
    return PickerCartTicket(
        identity = identity,
        words = words,
        amount = amount,
        priced = line.total > 0 && amount.isNotEmpty(),
        offer = offer,
        color = parseColor(category?.color.orEmpty()),
        held = ofTheHost && line.held != false,
        // With a hold of the host's the lock says which tickets are on it, and
        // the others need no mark.
        unheld = !ofTheHost && line.held == false,
        notes = notes,
        spoken = pickerCartSpokenLabel(
            words = words,
            categoryLabel = category?.label.takeIf { suite == null },
            amount = amount,
            notes = notes,
            strings = strings,
            offer = offer?.name,
        ),
        removeLabel = when {
            !removable -> null
            soldWith.size > 1 -> strings.removeSeats(soldWith.size)
            else -> pickerCartRemoveLabel(line, seat, suite, words, strings)
        },
        removing = removing,
        swipes = changeable && !removing,
        remove = {
            if (!removing) {
                leaving?.add(identity)
                coroutineScope.launch {
                    if (standing == null) removeFromCart(line, seat) else removeStanding(behind)
                }.invokeOnCompletion { leaving?.remove(identity) }
            }
        },
        openView = seat?.id?.takeIf { suite == null && canOpenSeatView(seat) }?.let { seatId ->
            press { controller.openSeatView(seatId) }
        },
        // The map pans the seat into the middle of the band the chrome leaves,
        // and the sheet stays where the buyer put it: checking one seat after
        // another should not cost four taps.
        showOnMap = seat?.id?.let { seatId ->
            press {
                controller.frameSeat(
                    seatId = seatId,
                    fraction = SEATLAYER_SHEET_RESTORE_FRACTION,
                )
            }
        },
        change = seat?.takeIf { changesGuests && changeable && snapshot?.partyMayChange(it) == true }
            ?.let { table ->
                press { controller.openSeatCard(table, SeatLayerPickerCardIntent.Remove) }
            },
    )
}

private suspend fun SeatLayerPickerScope.removeFromCart(
    line: SeatLayerPickerCartLine,
    seat: SeatLayerPickerSelectedSeat?,
) {
    controller.emitHaptic(SeatLayerPickerHapticCue.TicketRemoved)
    val leaving = seat?.let { state.snapshot?.seatsSoldWith(it) }.orEmpty()
    val removed = performAnswered { controller.removeWithUndo(line) }
    // The host is told which seat left, and only where the runtime named one: a
    // line with no seat behind it — a best-available result, a resumed hold —
    // has no seat to hand over.
    if (removed) leaving.forEach(callbacks.onSeatRemoved)
}

/** Takes the standing tickets [lines] off the cart together. */
private suspend fun SeatLayerPickerScope.removeStanding(lines: List<SeatLayerPickerCartLine>) {
    controller.emitHaptic(SeatLayerPickerHapticCue.TicketRemoved)
    val selection = state.snapshot?.selection.orEmpty()
    val leaving = lines.mapNotNull { line -> selection.firstOrNull { it.label == line.label } }
    val removed = performAnswered { controller.removeTogether(lines) }
    if (removed) leaving.forEach(callbacks.onSeatRemoved)
}

/**
 * What the × is called: the words for removing, and what it removes. Named down
 * to the seat, because three buttons in one section that all read "Remove seat"
 * are three identical buttons.
 */
private fun pickerCartRemoveLabel(
    line: SeatLayerPickerCartLine,
    seat: SeatLayerPickerSelectedSeat?,
    suite: PickerSuiteFace?,
    words: PickerCartWords,
    strings: SeatLayerPickerStrings,
): String = if (suite != null) {
    "${suite.told?.removeText ?: strings.removeSeat} ${words.name}"
} else if (line.objectType == "ga") {
    "${strings.removeTickets(line.quantity)} ${words.name}"
} else if (pickerCartTableName(line, seat, strings) != null) {
    "${strings.removeSeat} ${words.name}"
} else {
    listOfNotNull(
        strings.removeSeat,
        words.name,
        words.seatNumber
            ?: (line.seatNumber ?: line.displayLabel ?: line.label).takeIf { it != words.name },
    ).joinToString(separator = " ")
}

/** The eye's three gates: the host allows it, the runtime offers it, the seat has one. */
internal fun SeatLayerPickerScope.canOpenSeatView(seat: SeatLayerPickerSelectedSeat?): Boolean =
    seat?.seatViewThumbnail != null &&
        options.enableSeatView &&
        controller.supportsSeatView &&
        controller.supportsSeatViewThumbnail

/**
 * The seat a cart line is about.
 *
 * Best-available results and resumed holds are in no renderer selection, so a
 * line legitimately finds nothing and the card simply offers less.
 */
internal fun pickerSeatBehind(
    line: SeatLayerPickerCartLine,
    selection: List<SeatLayerPickerSelectedSeat>,
): SeatLayerPickerSelectedSeat? = selection.firstOrNull { it.id == line.seatId }
    ?: selection.firstOrNull { it.label == line.label }
    ?: selection.firstOrNull { it.objectId == line.objectId }
    ?: selection.firstOrNull { it.id == line.objectId }
