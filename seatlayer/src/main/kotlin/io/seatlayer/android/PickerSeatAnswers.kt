package io.seatlayer.android

/*
 * Which seats the picker is allowed to ask a question about.
 *
 * A seat that is sold, blocked, or in another buyer's hold is inert. The engine
 * swallows the tap, and this is the same rule kept on the native side for the
 * case an older runtime still reports one.
 */

/**
 * Whether a card may stand over [status].
 *
 * `booked` and `blocked` never raise one. `held` raises one only while the
 * picker's OWN hold is active, because that is when the buyer's own seats
 * report as held and the card is what offers them back. A status this build
 * does not recognise is left alone: an unknown word is not a reason to swallow
 * a seat the runtime selected, and every runtime shipped before the field omits
 * it entirely.
 *
 * There is deliberately no "held by another buyer" and no "already booked"
 * card, and no string for one. A reason the buyer can do nothing about is worse
 * than being left on the map.
 */
public fun seatLayerPickerMayAskAboutSeat(
    status: String?,
    ownHoldActive: Boolean,
): Boolean = when (status) {
    null -> true
    SEAT_STATUS_BOOKED, SEAT_STATUS_BLOCKED -> false
    SEAT_STATUS_HELD -> ownHoldActive
    else -> true
}

/** The seat may be asked about, given the picker's own hold. */
internal fun SeatLayerPickerSelectedSeat.mayBeAskedAbout(ownHoldActive: Boolean): Boolean =
    seatLayerPickerMayAskAboutSeat(status, ownHoldActive)

/**
 * Puts [table] in the cart for [guests], in the ticket type [tierId], and answers the
 * question about it and no other.
 *
 * For a card of your own, with the table it asks about: the buyer may have pressed
 * another one by the time the page has answered. It throws where the page refuses, and
 * the question is still open then.
 */
public suspend fun SeatLayerPickerController.confirmTable(
    table: SeatLayerPickerSelectedSeat,
    guests: Int,
    tierId: String? = null,
    ttlMillis: Int? = null,
) {
    answersOnTheWay.sending(table.label) {
        if (tierId != null && tierId != table.tierId) setSeatTier(table.id, tierId)
        setTableQuantity(table.label, guests, ttlMillis)
        stateHolder.answer(table)
    }
}

/**
 * The seat a new card stands over: the last one tapped that [mayAsk] allows.
 *
 * One tap on a whole suite selects all of its seats. They are one question, so
 * the card stands on the first of them. So are the seats [together], and theirs
 * is asked of the one the buyer pressed.
 */
internal fun List<SeatLayerPickerSelectedSeat>.seatToAskAbout(
    together: SeatLayerSeatsTogether? = null,
    mayAsk: (SeatLayerPickerSelectedSeat) -> Boolean,
): SeatLayerPickerSelectedSeat? {
    firstOrNull { it.id == together?.seatId }?.takeIf(mayAsk)?.let { return it }
    // The others of a question the buyer has just answered were answered with it.
    val tapped = lastOrNull { it.id !in together?.seatIds.orEmpty() && mayAsk(it) } ?: return null
    val suiteId = tapped.suite?.id ?: return tapped
    return first { it.suite?.id == suiteId && mayAsk(it) }
}

/**
 * The seats that count as answered: those in [answered], the other seats of a
 * suite one of them belongs to, those chosen [together] with the pressed one, and
 * those that are sold only with one of them, which may join it later.
 */
internal fun List<SeatLayerPickerSelectedSeat>.answeredIdentities(
    answered: Set<String>,
    together: SeatLayerSeatsTogether? = null,
): Set<String> {
    val seats = filter { SeatLayerPickerProjections.seatIdentity(it) in answered }
    val suiteIds = seats.mapNotNull { it.suite?.id }.toSet()
    val alongside = together?.seatIds?.takeIf { seats.any { it.id == together.seatId } }.orEmpty()
    val soldWith = seats.flatMap { it.resale?.seatIds.orEmpty() }.toSet()
    return filter { seat ->
        seat in seats || seat.suite?.id in suiteIds || seat.id in alongside || seat.id in soldWith
    }.mapTo(linkedSetOf(), SeatLayerPickerProjections::seatIdentity)
}

private const val SEAT_STATUS_BOOKED = "booked"
private const val SEAT_STATUS_BLOCKED = "blocked"
private const val SEAT_STATUS_HELD = "held"
