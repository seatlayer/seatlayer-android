package io.seatlayer.android.compose

import io.seatlayer.android.SeatLayerPickerAmounts
import io.seatlayer.android.SeatLayerPickerCategoryTier
import io.seatlayer.android.SeatLayerPickerGeneralAdmissionArea
import io.seatlayer.android.SeatLayerPickerSeatNote
import io.seatlayer.android.SeatLayerPickerSeatNoteTone
import io.seatlayer.android.SeatLayerPickerSelectedSeat
import io.seatlayer.android.seatNotes

/*
 * What the card says that asks how many: its names, what it costs, the row that
 * counts, and its button.
 */

/** What there is to say about one place, for the number and the ticket type chosen now. */
internal data class PickerPlacesWords(
    val names: PickerSeatCardNames,
    /** Null where the page has not said it, or the card leaves it out. */
    val price: PickerSeatCardPrice?,
    /** The price is a sentence ("€25 per guest"), and stands small under the name. */
    val priceQuiet: Boolean,
    val notes: List<SeatLayerPickerSeatNote>,
    val count: PickerCountWords,
    val answer: String,
)

/** Whether an area is sold to one party, which has it to itself. */
internal val SeatLayerPickerGeneralAdmissionArea.takesOneParty: Boolean
    get() = bookingMode == WHOLE || bookingMode == VARIABLE

/** The card about [area], for [quantity] tickets of [tier]. */
internal fun SeatLayerPickerScope.areaWords(
    area: SeatLayerPickerGeneralAdmissionArea,
    amounts: SeatLayerPickerAmounts,
    quantity: Int,
    tier: SeatLayerPickerCategoryTier?,
): PickerPlacesWords {
    val shows = options.seatCard
    val currency = tier?.currency ?: area.currency ?: state.snapshot?.currency.orEmpty()
    val one = (tier?.price ?: area.price).takeIf { shows.showPrice }
    val total = one?.let { pickerMoney(it * quantity, currency) }
    val kind = area.displayType?.trim()?.ifEmpty { null } ?: strings.generalAdmission
    val name = listOf(area.displayLabel, area.label).firstNotNullOfOrNull { it?.trim()?.ifEmpty { null } }
    val party = area.takesOneParty
    val each = one?.let { pickerMoney(it, currency) }
    return PickerPlacesWords(
        names = PickerSeatCardNames(place = if (name == null) "" else kind, title = name ?: kind),
        price = each?.let { PickerSeatCardPrice(if (party) strings.perGuestPrice(it) else it) },
        priceQuiet = party,
        notes = area.notes(strings).filter { shows.showEntrance || it.tone != SeatLayerPickerSeatNoteTone.Place },
        count = if (party) {
            PickerCountWords(
                title = strings.numberOfGuests,
                fewer = strings.fewerGuests,
                more = strings.moreGuests,
                detail = strings.chooseMinMaxGuests(amounts.least, amounts.most)
                    .takeIf { area.bookingMode == VARIABLE },
            )
        } else {
            PickerCountWords(
                title = strings.howManyTickets,
                fewer = strings.fewerTickets,
                more = strings.moreTickets,
                detail = amounts.left(quantity, state.snapshot?.maxSelection, strings),
            )
        },
        answer = when {
            area.bookingMode == WHOLE -> pickerFacts(strings.bookWholeArea, total)
            party -> pickerFacts(strings.bookWord, total)
            total == null -> strings.addTickets
            else -> strings.addTicketsFor(quantity, total)
        },
    )
}

/** The card about [table], for the guests of [party], in the words of the seat card. */
internal fun SeatLayerPickerScope.tableWords(
    table: SeatLayerPickerSelectedSeat,
    party: PickerTableParty,
    tier: SeatLayerPickerCategoryTier?,
): PickerPlacesWords {
    val shows = options.seatCard
    val snapshot = state.snapshot
    val category = snapshot?.categories?.firstOrNull { it.key == table.categoryKey }
    return PickerPlacesWords(
        names = pickerSeatCardNames(
            seats = listOf(table),
            snapshot = snapshot,
            strings = strings,
            category = category?.label.takeIf { shows.showCategory },
        ),
        price = if (shows.showPrice) {
            pickerSeatCardPrice(listOf(table), tier?.id, suite = null, guests = party.guests)
        } else {
            null
        },
        priceQuiet = false,
        notes = table.seatNotes().filter { shows.showEntrance || it.key != ENTRANCE_NOTE },
        count = guestsRow(party),
        answer = if (party.had == null) {
            pickerTableAnswer(party, removing = false, strings)
        } else {
            party.keepOrChange(strings)
        },
    )
}

/** How many tickets are left, until the order's own limit is what stops the buyer. */
private fun SeatLayerPickerAmounts.left(
    quantity: Int,
    limit: Int?,
    strings: SeatLayerPickerStrings,
): String? {
    val free = available
    return when {
        quantity < most || (free != null && free <= most) -> free?.let(strings::seatsLeft)
        else -> strings.orderLimit(limit ?: most)
    }
}

/** "You can select up to 4 tickets for this order." */
internal fun SeatLayerPickerStrings.orderLimit(tickets: Int): String =
    if (tickets == 1) maxOneTicketForOrder else maxTicketsForOrder(tickets)

/** The wheelchair spaces of the area, and the way in to it. */
private fun SeatLayerPickerGeneralAdmissionArea.notes(
    strings: SeatLayerPickerStrings,
): List<SeatLayerPickerSeatNote> = listOfNotNull(
    SeatLayerPickerSeatNote(
        key = "access:$WHEELCHAIR",
        iconKey = WHEELCHAIR,
        labelKey = WHEELCHAIR,
        tone = SeatLayerPickerSeatNoteTone.Access,
        note = strings.seatsLeft((wheelchairAvailable ?: 0).coerceAtLeast(0)),
    ).takeIf { (wheelchairPlaces ?: 0) > 0 },
    entrance?.trim()?.ifEmpty { null }?.let { way ->
        SeatLayerPickerSeatNote(
            key = "place:$ENTRANCE",
            iconKey = ENTRANCE,
            labelKey = ENTRANCE,
            tone = SeatLayerPickerSeatNoteTone.Place,
            note = way,
        )
    },
)

private const val WHOLE = "whole"
private const val VARIABLE = "variable"
private const val WHEELCHAIR = "wheelchair"
private const val ENTRANCE = "entrance"
