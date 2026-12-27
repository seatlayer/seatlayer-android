package io.seatlayer.android

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch

/*
 * Presses on places that cannot be bought now. They open no card and leave the cart
 * as it is, and the picker says why.
 */

/** Why a press on the map was not taken; see [SeatLayerPickerStateHolder.refusedPresses]. */
@JvmInline
public value class SeatLayerPickerRefusedPress(public val raw: String) {
    public companion object {
        /** Sales are closed. What is in the cart stays there, and can still be taken out. */
        public val SalesClosed: SeatLayerPickerRefusedPress = SeatLayerPickerRefusedPress("salesClosed")

        /** The standing area has no place left that the buyer could have. */
        public val SoldOut: SeatLayerPickerRefusedPress = SeatLayerPickerRefusedPress("soldOut")
    }
}

/**
 * Gives a press back while sales are closed.
 *
 * The page chooses the seat all the same, and reports it as chosen until it has taken
 * the word back. The picker leaves it out of every snapshot meanwhile, so there is no
 * card about it and no cart has it.
 */
internal class SeatLayerPressesGivenBack(private val controller: SeatLayerPickerController) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** The labels on their way back to the page. */
    private val leaving = mutableSetOf<String>()

    /** [now] without what was pressed since [before], which goes back to the page once. */
    fun takeOut(before: SeatLayerPickerState, now: SeatLayerPickerSnapshot): SeatLayerPickerSnapshot {
        val pressed = if (controller.stateHolder.behavior.readOnly) emptyList() else before.pressedSince(now)
        val labels = pressed.map(SeatLayerPickerSelectedSeat::label)
        val new = synchronized(leaving) {
            leaving.retainAll(labels.toSet())
            labels.filter(leaving::add)
        }
        if (new.isNotEmpty()) giveBack(new)
        return if (pressed.isEmpty()) now else now.without(pressed, before.snapshot)
    }

    /** A press on a seat that the page has not taken back yet is asked for once more. */
    fun again(seat: SeatLayerPickerSelectedSeat): Boolean =
        synchronized(leaving) { seat.label in leaving }.also { if (it) giveBack(listOf(seat.label)) }

    fun reset() {
        scope.coroutineContext.cancelChildren()
        synchronized(leaving) { leaving.clear() }
    }

    private fun giveBack(labels: List<String>) {
        controller.stateHolder.refuse(SeatLayerPickerRefusedPress.SalesClosed)
        scope.launch {
            runCatching {
                controller.answeredMutation(
                    "picker.deselectObjects",
                    jsonObject("objects" to jsonStrings(labels)),
                )
                // From here on a snapshot with one of them reports another press.
                synchronized(leaving) { leaving.removeAll(labels.toSet()) }
            }
        }
    }
}

/** Whether nothing can be bought. Before a sale opens its page says closed too, and its [line] speaks. */
internal fun SeatLayerPickerSnapshot.refusesPresses(line: SeatLayerWaitingLine?): Boolean =
    event.salesClosed && line?.speaks != true

/** Whether [area] gets no card, because its answer could only be refused. It says why. */
internal fun SeatLayerPickerStateHolder.refusesArea(
    area: SeatLayerPickerGeneralAdmissionArea,
): Boolean {
    val snapshot = state.value.snapshot ?: return false
    when {
        snapshot.refusesPresses(waitingLine.value) -> refuse(SeatLayerPickerRefusedPress.SalesClosed)
        snapshot.limitClosesArea(area) -> reachLimit(snapshot.maxSelection)
        snapshot.amountsOf(area) == null -> refuse(SeatLayerPickerRefusedPress.SoldOut)
        // The page adds standing places to the hold there is, and this one is the app's.
        snapshot.hold.active && snapshot.hold.owner == "host" -> recordActionError(
            SeatLayerException.Bridge(
                BridgeErrorDetails(
                    code = SeatLayerPickerErrorCodes.HOLD_OWNED_BY_HOST,
                    message = "The hold belongs to the app's checkout.",
                    retryable = false,
                    conflicts = emptyList(),
                    metadata = null,
                ),
            ),
        )
        else -> return false
    }
    return true
}

/** The seats that [now] has and no cart had, while sales are closed. */
private fun SeatLayerPickerState.pressedSince(
    now: SeatLayerPickerSnapshot,
): List<SeatLayerPickerSelectedSeat> {
    val before = snapshot ?: return emptyList()
    if (!now.refusesPresses(now.line)) return emptyList()
    // A hold that has just come back brings its seats along.
    if (now.hold.active && !before.hold.active) return emptyList()
    val kept = presentation.confirmedCart(before).items + now.cartLines.filter { it.held == true }
    return now.selection.filter { seat ->
        seat.status != "held" && kept.none { SeatLayerPickerProjections.isTicketOf(it, seat) }
    }
}

private fun SeatLayerPickerSnapshot.without(
    pressed: List<SeatLayerPickerSelectedSeat>,
    before: SeatLayerPickerSnapshot?,
): SeatLayerPickerSnapshot {
    val cart = SeatLayerPickerProjections.confirmedCart(cartLines, null, suites, pressed)
    return copy(
        selection = selection - pressed.toSet(),
        selectionValidity = before?.selectionValidity,
        ticketCount = cart.totals.quantity,
        cartLines = cart.items,
        cartTotal = cart.totals.total,
        suites = suites.filter { suite -> cart.items.any { it.isOfSuite(suite.id) } },
        cartCountText = before?.cartCountText,
        together = null,
    )
}
